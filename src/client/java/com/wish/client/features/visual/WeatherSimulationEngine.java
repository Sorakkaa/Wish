package com.wish.client.features.visual;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.wish.client.util.IWeatherRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.nio.ByteBuffer;
import java.util.Random;

public final class WeatherSimulationEngine {

    @FunctionalInterface
    public interface VertexUploader {
        void upload(ByteBuffer buffer);
    }

    private static final int MAX_POOL = 12000;
    private static final float NEAR_RADIUS = 22.0f;
    private static final float FAR_RADIUS = 60.0f;
    private static final float NEAR_RADIUS_SQ = NEAR_RADIUS * NEAR_RADIUS;
    private static final float FAR_RADIUS_SQ = FAR_RADIUS * FAR_RADIUS;
    private static final float NEAR_INNER_SQ = (NEAR_RADIUS - 4.5f) * (NEAR_RADIUS - 4.5f);
    private static final float FAR_INNER_SQ = (FAR_RADIUS - 10.0f) * (FAR_RADIUS - 10.0f);
    private static final float INV_NEAR_SPAN = 1.0f / (NEAR_RADIUS * 2.0f);
    private static final float INV_FAR_SPAN = 1.0f / (FAR_RADIUS * 2.0f);
    private static final float SIM_HEIGHT_BELOW = 22.0f;
    private static final float SIM_HEIGHT_ABOVE = 30.0f;
    private static final float EYE_MIN_SQ = 0.35f * 0.35f;
    private static final float EYE_MAX_SQ = 1.35f * 1.35f;
    private static final float TWO_PI_F = (float) (Math.PI * 2.0);

    private static volatile WeatherSimulationEngine activeInstance;

    private final Random rng = new Random();
    private final WeatherWorldCache worldCache = new WeatherWorldCache();
    private final WeatherMeshRenderer meshRenderer = new WeatherMeshRenderer();

    private boolean poolAllocated = false;
    private int initializedCount = 0;
    private int lastSimMode = -1;
    private int lastCacheMode = -1;
    private boolean lastThroughWalls = false;
    private long lastStepNs = 0L;
    private double simClock = 0.0;
    private double lastCamX = Double.NaN;
    private double lastCamY = Double.NaN;
    private double lastCamZ = Double.NaN;
    private ClientLevel lastLevel = null;

    private float[] px;
    private float[] py;
    private float[] pz;
    private float[] seedScale;
    private float[] phase;
    private float[] age;
    private byte[] variant;

    private float[] rainOffsetX;
    private float[] rainOffsetZ;
    private float[] rainVy;
    private float[] rainWindCarry;
    private float[] rainDirX;
    private float[] rainDirY;
    private float[] rainDirZ;
    private float[] rainStretch;
    private int[] rainDirEpoch;
    private int currentRainDirEpoch = 1;
    private float lastRainWindX = Float.NaN;
    private float lastRainWindZ = Float.NaN;

    private float[] snowTimeRate;
    private float[] snowSpinOmega;
    private float[] snowWindCarry;
    private float[] snowBaseVy;
    private float[] snowPh19;
    private float[] snowPh13;

    public WeatherSimulationEngine() {
        activeInstance = this;
    }

    public static void onDisconnect() {
        WeatherSimulationEngine instance = activeInstance;
        if (instance != null) {
            instance.resetSessionState();
        }
    }

    public void resetSessionState() {
        lastLevel = null;
        lastStepNs = 0L;
        lastSimMode = -1;
        initializedCount = 0;
        lastCamX = Double.NaN;
        lastCamY = Double.NaN;
        lastCamZ = Double.NaN;
        worldCache.resetAll();
    }

    public void resetCaches() {
        worldCache.resetAll();
    }

    public void onInactive() {
        lastStepNs = 0L;
        lastSimMode = -1;
    }

    public void close() {
        meshRenderer.close();
        lastLevel = null;
    }

    public void extract(ClientLevel level, Vec3 cameraPos, WeatherRenderState state) {
        IWeatherRenderState ws = (state instanceof IWeatherRenderState s) ? s : null;
        if (ws != null) {
            ws.wish$clearParticles();
        }

        int mode = WeatherManager.getMode();
        if (mode == 0 || ws == null || level == null) {
            state.intensity = 0.0f;
            lastSimMode = mode;
            lastStepNs = 0L;
            return;
        }

        state.intensity = WeatherManager.getRainLevel();
        state.radius = (int) FAR_RADIUS;
        ensurePool();

        float dt = computeDeltaTime();
        WeatherManager.stepWind(dt);
        simClock += dt;

        double camX = cameraPos.x;
        double camY = cameraPos.y;
        double camZ = cameraPos.z;
        int camFloorX = Mth.floor(camX);
        int camFloorY = Mth.floor(camY);
        int camFloorZ = Mth.floor(camZ);

        boolean isSnow = (mode == 2);
        long gameTime = level.getGameTime();
        boolean burst = prepareFrameAndCaches(level, mode, camX, camY, camZ, gameTime);
        worldCache.beginFrame(level, camFloorX, camFloorY, camFloorZ, isSnow, gameTime, burst);

        int baseTarget = isSnow ? 3800 : 4500;
        int targetCount = Math.max(40, Math.min(MAX_POOL, Math.round(baseTarget * WeatherManager.getCount())));
        if (initializedCount < targetCount) {
            for (int i = initializedCount; i < targetCount; i++) {
                spawnParticle(i, level, camX, camY, camZ, camFloorX, camFloorY, camFloorZ, isSnow, true);
            }
            initializedCount = targetCount;
        }

        ws.wish$setSimMode(mode);
        ws.wish$ensureCapacity(targetCount);
        stepParticles(level, ws, targetCount, dt, camX, camY, camZ, camFloorX, camFloorY, camFloorZ, isSnow, gameTime);
    }

    public void prepare(WeatherRenderState state, VertexUploader uploader) {
        meshRenderer.prepare(state, uploader);
    }

    public void render(WeatherRenderState state, RenderPass pass, RenderPipeline pipeline, GpuBuffer vertexBuffer) {
        meshRenderer.render(state, pass, pipeline, vertexBuffer);
    }

    private float computeDeltaTime() {
        long nowNs = System.nanoTime();
        float dt = (lastStepNs == 0L) ? 0.016f : Math.min(0.05f, Math.max(0.0f, (nowNs - lastStepNs) * 1e-9f));
        lastStepNs = nowNs;
        return Minecraft.getInstance().isPaused() ? 0.0f : dt;
    }

    private boolean prepareFrameAndCaches(ClientLevel level, int mode, double camX, double camY, double camZ, long gameTime) {
        boolean throughWalls = WeatherManager.isThroughWalls();
        boolean levelChanged = (level != lastLevel);
        boolean teleported = levelChanged || Double.isNaN(lastCamX)
            || Mth.square(camX - lastCamX) + Mth.square(camY - lastCamY) + Mth.square(camZ - lastCamZ) > 900.0;
        if (lastSimMode != mode || lastThroughWalls != throughWalls || teleported) {
            initializedCount = 0;
            lastSimMode = mode;
            lastThroughWalls = throughWalls;
        }
        boolean burst = false;
        if (teleported || lastCacheMode != mode) {
            if (levelChanged) {
                worldCache.resetAll();
                lastLevel = level;
            } else {
                worldCache.invalidateGridAndLight(gameTime);
            }
            worldCache.forceNextRefresh(gameTime);
            lastCacheMode = mode;
            burst = true;
        }
        lastCamX = camX;
        lastCamY = camY;
        lastCamZ = camZ;
        return burst;
    }

    private void stepParticles(ClientLevel level, IWeatherRenderState ws, int targetCount, float dt,
                               double camX, double camY, double camZ,
                               int camFloorX, int camFloorY, int camFloorZ,
                               boolean isSnow, long gameTime) {
        float windX = WeatherManager.getWindX();
        float windZ = WeatherManager.getWindZ();
        if (!isSnow && (Float.compare(windX, lastRainWindX) != 0 || Float.compare(windZ, lastRainWindZ) != 0)) {
            lastRainWindX = windX;
            lastRainWindZ = windZ;
            currentRainDirEpoch++;
        }

        float minY = (float) camY - SIM_HEIGHT_BELOW;
        float maxY = (float) camY + SIM_HEIGHT_ABOVE;
        ParticleStatus particleStatus = Minecraft.getInstance().options.particles().get();
        int maxSplashes = (isSnow || particleStatus == ParticleStatus.MINIMAL || dt <= 0.0f)
            ? 0
            : (particleStatus == ParticleStatus.DECREASED ? 6 : 14);
        int splashesSpawned = 0;
        boolean throughWalls = lastThroughWalls;

        for (int i = 0; i < targetCount; i++) {
            boolean isOuter = (i % 5) >= 2;
            float zoneRadius = isOuter ? FAR_RADIUS : NEAR_RADIUS;
            float zoneSpan = zoneRadius * 2.0f;
            float invSpan = isOuter ? INV_FAR_SPAN : INV_NEAR_SPAN;

            float vx, vy, vz, spinRad;
            if (!isSnow) {
                vx = windX * rainWindCarry[i] + rainOffsetX[i];
                vy = rainVy[i];
                vz = windZ * rainWindCarry[i] + rainOffsetZ[i];
                spinRad = 0.0f;
            } else {
                double t = simClock * snowTimeRate[i] + phase[i];
                float swirlX = WeatherSimulationMath.fastSin(t) * 0.72f
                    + WeatherSimulationMath.fastCos(t * 0.53 + snowPh19[i]) * 0.42f;
                float swirlZ = WeatherSimulationMath.fastCos(t * 0.91 + 0.7) * 0.72f
                    + WeatherSimulationMath.fastSin(t * 0.61 + snowPh13[i]) * 0.42f;
                float swirlY = WeatherSimulationMath.fastSin(t * 1.45) * 0.22f;
                float windCarry = snowWindCarry[i];
                vx = windX * windCarry + swirlX;
                vy = snowBaseVy[i] + swirlY;
                vz = windZ * windCarry + swirlZ;
                spinRad = (float) (simClock * snowSpinOmega[i] + phase[i]);
            }

            splashesSpawned = advanceAndEmitParticle(
                level, ws, i, isOuter, zoneRadius, zoneSpan, invSpan,
                vx, vy, vz, spinRad, dt, camX, camY, camZ,
                camFloorX, camFloorY, camFloorZ, minY, maxY,
                isSnow, throughWalls, splashesSpawned, maxSplashes, gameTime
            );
        }
    }

    private int advanceAndEmitParticle(ClientLevel level, IWeatherRenderState ws, int i, boolean isOuter,
                                       float zoneRadius, float zoneSpan, float invSpan,
                                       float vx, float vy, float vz, float spinRad, float dt,
                                       double camX, double camY, double camZ,
                                       int camFloorX, int camFloorY, int camFloorZ,
                                       float minY, float maxY,
                                       boolean isSnow, boolean throughWalls,
                                       int splashesSpawned, int maxSplashes, long gameTime) {
        float prevX = this.px[i];
        float prevY = this.py[i];
        float prevZ = this.pz[i];
        float curX = prevX + vx * dt;
        float curY = prevY + vy * dt;
        float curZ = prevZ + vz * dt;
        float curAge = this.age[i] + dt;

        double relX = curX - camX;
        double relZ = curZ - camZ;
        boolean wrapped = false;
        if (relX < -zoneRadius) {
            curX += zoneSpan * (float) Math.ceil((-zoneRadius - relX) * invSpan);
            wrapped = true;
        } else if (relX > zoneRadius) {
            curX -= zoneSpan * (float) Math.ceil((relX - zoneRadius) * invSpan);
            wrapped = true;
        }
        if (relZ < -zoneRadius) {
            curZ += zoneSpan * (float) Math.ceil((-zoneRadius - relZ) * invSpan);
            wrapped = true;
        } else if (relZ > zoneRadius) {
            curZ -= zoneSpan * (float) Math.ceil((relZ - zoneRadius) * invSpan);
            wrapped = true;
        }
        if (wrapped) {
            prevX = curX;
            prevY = curY;
            prevZ = curZ;
            if (curAge < 0.25f) {
                curAge = 0.25f;
            }
        }

        int gridIdx = worldCache.lookupOrUpdateCell(level, Mth.floor(curX), Mth.floor(curZ), isSnow, camFloorX, camFloorY, camFloorZ);
        int surfaceY = worldCache.getGroundY(gridIdx);

        if ((!throughWalls && wrapped && curY <= surfaceY + 0.04f) || curY < minY) {
            spawnParticle(i, level, camX, camY, camZ, camFloorX, camFloorY, camFloorZ, isSnow, false);
            return splashesSpawned;
        }
        if (!throughWalls && (curY <= surfaceY + 0.04f || prevY <= surfaceY + 0.04f)) {
            if (worldCache.detectSegmentImpact(level, prevX, prevY, prevZ, curX, curY, curZ, wrapped, gameTime)) {
                if (!Double.isNaN(worldCache.hitY) && !isSnow && splashesSpawned < maxSplashes && prevY >= worldCache.hitY - 0.20) {
                    double hDistSq = (worldCache.hitX - camX) * (worldCache.hitX - camX) + (worldCache.hitZ - camZ) * (worldCache.hitZ - camZ);
                    if (hDistSq < 484.0 && worldCache.hitY >= camFloorY - 12 && worldCache.hitY <= camFloorY + 14) {
                        worldCache.spawnImpactSplash(level);
                        splashesSpawned++;
                    }
                }
                spawnParticle(i, level, camX, camY, camZ, camFloorX, camFloorY, camFloorZ, isSnow, false);
                return splashesSpawned;
            }
        }
        if (curY > maxY) {
            float wrappedY = minY + (curY - maxY);
            if (throughWalls || wrappedY > surfaceY + 0.4f) {
                curY = wrappedY;
            }
        }

        this.px[i] = curX;
        this.py[i] = curY;
        this.pz[i] = curZ;
        this.age[i] = curAge;

        emitParticleIfVisible(level, ws, i, isOuter, zoneRadius, curX, curY, curZ, curAge,
            vx, vy, vz, spinRad, camX, camY, camZ, surfaceY, gridIdx, isSnow, throughWalls, gameTime);
        return splashesSpawned;
    }

    private void emitParticleIfVisible(ClientLevel level, IWeatherRenderState ws, int i, boolean isOuter, float zoneRadius,
                                       float curX, float curY, float curZ, float curAge,
                                       float vx, float vy, float vz, float spinRad,
                                       double camX, double camY, double camZ,
                                       int surfaceY, int gridIdx, boolean isSnow, boolean throughWalls, long gameTime) {
        float rx = (float) (curX - camX);
        float ry = (float) (curY - camY);
        float rz = (float) (curZ - camZ);
        float horizDistSq = rx * rx + rz * rz;
        float zoneRadiusSq = isOuter ? FAR_RADIUS_SQ : NEAR_RADIUS_SQ;
        if (horizDistSq > zoneRadiusSq) {
            return;
        }

        float eyeDistSq = rx * rx + ry * ry + rz * rz;
        if (eyeDistSq <= EYE_MIN_SQ) {
            return;
        }

        float innerFadeSq = isOuter ? FAR_INNER_SQ : NEAR_INNER_SQ;
        float edgeFade = horizDistSq <= innerFadeSq
            ? 1.0f
            : 1.0f - WeatherSimulationMath.smoothstep(zoneRadius - (isOuter ? 10.0f : 4.5f), zoneRadius, (float) Math.sqrt(horizDistSq));
        float topFade = 1.0f - WeatherSimulationMath.smoothstep(SIM_HEIGHT_ABOVE - 4.5f, SIM_HEIGHT_ABOVE, ry);
        float bottomFade = WeatherSimulationMath.smoothstep(-SIM_HEIGHT_BELOW, -SIM_HEIGHT_BELOW + 3.0f, ry);
        float spawnFade = Math.min(1.0f, curAge * 4.5f);
        float eyeFade = eyeDistSq >= EYE_MAX_SQ
            ? 1.0f
            : WeatherSimulationMath.smoothstep(0.35f, 1.35f, (float) Math.sqrt(eyeDistSq));

        boolean underRoof = (curY < surfaceY);
        float groundFade;
        if (!isSnow || throughWalls) {
            groundFade = 1.0f;
        } else if (!underRoof) {
            groundFade = WeatherSimulationMath.smoothstep(0.0f, 0.45f, curY - surfaceY);
        } else {
            groundFade = worldCache.computeGroundFadeUnderRoof(level, curX, curY, curZ, gameTime);
        }

        float particleAlpha = spawnFade * edgeFade * topFade * bottomFade * eyeFade * groundFade;
        if (particleAlpha <= 0.02f) {
            return;
        }

        int light = underRoof
            ? worldCache.lookupUnderRoofLight(level, Mth.floor(curX), Mth.floor(curY), Mth.floor(curZ), gridIdx, isSnow, gameTime)
            : worldCache.getColumnLight(gridIdx);

        if (isSnow) {
            ws.wish$addParticle(rx, ry, rz, 0.0f, -1.0f, 0.0f, seedScale[i], spinRad, particleAlpha, light, variant[i]);
            return;
        }

        if (rainDirEpoch[i] != currentRainDirEpoch) {
            float speedMag = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
            float invSpeed = 1.0f / speedMag;
            rainDirX[i] = vx * invSpeed;
            rainDirY[i] = vy * invSpeed;
            rainDirZ[i] = vz * invSpeed;
            rainStretch[i] = Math.min(1.45f, speedMag / 22.0f);
            rainDirEpoch[i] = currentRainDirEpoch;
        }

        ws.wish$addParticle(
            rx, ry, rz,
            rainDirX[i], rainDirY[i], rainDirZ[i],
            seedScale[i] * rainStretch[i],
            0.0f,
            particleAlpha,
            light,
            variant[i]
        );
    }

    private void ensurePool() {
        if (poolAllocated) {
            return;
        }
        px = new float[MAX_POOL];
        py = new float[MAX_POOL];
        pz = new float[MAX_POOL];
        seedScale = new float[MAX_POOL];
        phase = new float[MAX_POOL];
        age = new float[MAX_POOL];
        variant = new byte[MAX_POOL];

        rainOffsetX = new float[MAX_POOL];
        rainOffsetZ = new float[MAX_POOL];
        rainVy = new float[MAX_POOL];
        rainWindCarry = new float[MAX_POOL];
        rainDirX = new float[MAX_POOL];
        rainDirY = new float[MAX_POOL];
        rainDirZ = new float[MAX_POOL];
        rainStretch = new float[MAX_POOL];
        rainDirEpoch = new int[MAX_POOL];

        snowTimeRate = new float[MAX_POOL];
        snowSpinOmega = new float[MAX_POOL];
        snowWindCarry = new float[MAX_POOL];
        snowBaseVy = new float[MAX_POOL];
        snowPh19 = new float[MAX_POOL];
        snowPh13 = new float[MAX_POOL];
        poolAllocated = true;
    }

    private void spawnParticle(int i, ClientLevel level,
                               double camX, double camY, double camZ,
                               int camFloorX, int camFloorY, int camFloorZ,
                               boolean isSnow, boolean initialScatter) {
        float zoneRadius = ((i % 5) >= 2) ? FAR_RADIUS : NEAR_RADIUS;
        float ox = (rng.nextFloat() * 2.0f - 1.0f) * zoneRadius;
        float oz = (rng.nextFloat() * 2.0f - 1.0f) * zoneRadius;
        float spawnX = (float) (camX + ox);
        float spawnZ = (float) (camZ + oz);
        int gY = worldCache.getGroundY(
            worldCache.lookupOrUpdateCell(level, Mth.floor(spawnX), Mth.floor(spawnZ), isSnow, camFloorX, camFloorY, camFloorZ)
        );

        float minSpawnY = lastThroughWalls
            ? ((float) camY - SIM_HEIGHT_BELOW)
            : Math.max(gY + 0.4f, (float) camY - SIM_HEIGHT_BELOW);
        float maxSpawnY = (float) camY + SIM_HEIGHT_ABOVE;
        float spawnY;
        if (initialScatter && minSpawnY < maxSpawnY) {
            spawnY = minSpawnY + rng.nextFloat() * (maxSpawnY - minSpawnY);
        } else {
            spawnY = maxSpawnY - rng.nextFloat() * 4.5f;
            if (!lastThroughWalls && spawnY <= gY + 0.4f) {
                spawnY = gY + 0.5f + rng.nextFloat() * 5.0f;
            }
        }

        float sx = rng.nextFloat();
        float ph = rng.nextFloat() * TWO_PI_F;
        px[i] = spawnX;
        py[i] = spawnY;
        pz[i] = spawnZ;
        seedScale[i] = 0.72f + rng.nextFloat() * 0.58f;
        phase[i] = ph;
        age[i] = initialScatter ? 0.5f + rng.nextFloat() : 0.0f;
        variant[i] = (byte) rng.nextInt(16);

        rainOffsetX[i] = (ph - 3.14159f) * 0.16f;
        rainOffsetZ[i] = (sx - 0.5f) * 0.9f;
        rainVy[i] = -(20.5f + sx * 7.5f);
        rainWindCarry[i] = 11.5f + sx * 3.2f;
        rainDirEpoch[i] = 0;

        snowTimeRate[i] = 1.15f + sx * 0.55f;
        snowSpinOmega[i] = 0.65f + (sx - 0.5f) * 1.35f;
        snowWindCarry[i] = 5.6f + sx * 1.8f;
        snowBaseVy[i] = -(1.45f + sx * 1.15f);
        snowPh19[i] = ph * 1.9f;
        snowPh13[i] = -ph * 1.3f;
    }
}
