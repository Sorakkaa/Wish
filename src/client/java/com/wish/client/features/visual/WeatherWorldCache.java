package com.wish.client.features.visual;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;

final class WeatherWorldCache {

    private static final int GRID_HALF = WeatherSimulationMath.GRID_HALF;
    private static final int GRID_SPAN = GRID_HALF * 2 + 1;
    private static final int GRID_CELL_COUNT = WeatherSimulationMath.GRID_SIZE * WeatherSimulationMath.GRID_SIZE;
    private static final int OUTER_CELL_TOTAL = GRID_SPAN * GRID_SPAN;
    private static final int CLOSE_GRID_RADIUS = 4;
    private static final int CLOSE_GRID_SPAN = CLOSE_GRID_RADIUS * 2 + 1;
    private static final int CLOSE_CELL_TOTAL = CLOSE_GRID_SPAN * CLOSE_GRID_SPAN;
    private static final int CLOSE_REFRESH_PER_TICK = 9;
    private static final int OUTER_REFRESH_PER_TICK = 48;

    private static final int SPATIAL_CACHE_SIZE = 32768;
    private static final int SPATIAL_CACHE_MASK = SPATIAL_CACHE_SIZE - 1;
    private static final long UNDER_LIGHT_TTL_TICKS = 40L;
    private static final long VOXEL_TTL_TICKS = 20L;
    private static final int UNDER_LIGHT_STEADY_BUDGET = 48;
    private static final int UNDER_LIGHT_BURST_BUDGET = 192;

    private static final byte VOXEL_EMPTY = 1;
    private static final byte VOXEL_FULL = 2;
    private static final byte VOXEL_COMPLEX = 3;

    private final BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();

    private final int[] groundYGrid = new int[GRID_CELL_COUNT];
    private final int[] lightGrid = new int[GRID_CELL_COUNT];
    private final int[] cellWx = new int[GRID_CELL_COUNT];
    private final int[] cellWz = new int[GRID_CELL_COUNT];
    private int closeRefreshCursor = 0;
    private int outerRefreshCursor = 0;
    private long lastRefreshGameTime = Long.MIN_VALUE;

    private final long[] underLightKeys = new long[SPATIAL_CACHE_SIZE];
    private final int[] underLightVals = new int[SPATIAL_CACHE_SIZE];
    private final long[] underLightTicks = new long[SPATIAL_CACHE_SIZE];
    private int underLightSamplesThisTick = 0;
    private int underLightTickBudget = UNDER_LIGHT_STEADY_BUDGET;

    private final long[] voxelKeys = new long[SPATIAL_CACHE_SIZE];
    private final byte[] voxelStates = new byte[SPATIAL_CACHE_SIZE];
    private final long[] voxelTicks = new long[SPATIAL_CACHE_SIZE];

    double hitX = 0.0;
    double hitY = Double.NaN;
    double hitZ = 0.0;
    int hitBx = 0;
    int hitBy = 0;
    int hitBz = 0;

    WeatherWorldCache() {
        resetAll();
    }

    void resetAll() {
        Arrays.fill(cellWx, Integer.MIN_VALUE);
        Arrays.fill(cellWz, Integer.MIN_VALUE);
        Arrays.fill(underLightKeys, Long.MIN_VALUE);
        Arrays.fill(voxelKeys, Long.MIN_VALUE);
        Arrays.fill(voxelStates, (byte) 0);
        lastRefreshGameTime = Long.MIN_VALUE;
        underLightSamplesThisTick = 0;
    }

    void invalidateGridAndLight(long gameTime) {
        Arrays.fill(cellWx, Integer.MIN_VALUE);
        Arrays.fill(cellWz, Integer.MIN_VALUE);
        Arrays.fill(underLightKeys, Long.MIN_VALUE);
        lastRefreshGameTime = gameTime - 1L;
    }

    void forceNextRefresh(long gameTime) {
        lastRefreshGameTime = gameTime - 1L;
    }

    void beginFrame(ClientLevel level, int camFloorX, int camFloorY, int camFloorZ,
                    boolean isSnow, long gameTime, boolean burst) {
        if (gameTime != lastRefreshGameTime) {
            lastRefreshGameTime = gameTime;
            underLightSamplesThisTick = 0;
            refreshGridIncremental(level, camFloorX, camFloorY, camFloorZ, isSnow);
            underLightTickBudget = burst ? UNDER_LIGHT_BURST_BUDGET : UNDER_LIGHT_STEADY_BUDGET;
        } else if (burst) {
            underLightTickBudget = UNDER_LIGHT_BURST_BUDGET;
        }
    }

    private void refreshGridIncremental(ClientLevel level, int camFloorX, int camFloorY, int camFloorZ, boolean isSnow) {
        int closeCursor = closeRefreshCursor;
        for (int c = 0; c < CLOSE_REFRESH_PER_TICK; c++) {
            int dz = (closeCursor / CLOSE_GRID_SPAN) - CLOSE_GRID_RADIUS;
            int dx = (closeCursor % CLOSE_GRID_SPAN) - CLOSE_GRID_RADIUS;
            int wx = camFloorX + dx;
            int wz = camFloorZ + dz;
            updateGridCell(level, WeatherSimulationMath.gridSlot(wx, wz), wx, wz, isSnow, camFloorY);
            closeCursor++;
            if (closeCursor >= CLOSE_CELL_TOTAL) {
                closeCursor = 0;
            }
        }
        closeRefreshCursor = closeCursor;

        int outerCursor = outerRefreshCursor;
        for (int c = 0; c < OUTER_REFRESH_PER_TICK; c++) {
            int wz = camFloorZ - GRID_HALF + (outerCursor / GRID_SPAN);
            int wx = camFloorX - GRID_HALF + (outerCursor % GRID_SPAN);
            updateGridCell(level, WeatherSimulationMath.gridSlot(wx, wz), wx, wz, isSnow, camFloorY);
            outerCursor++;
            if (outerCursor >= OUTER_CELL_TOTAL) {
                outerCursor = 0;
            }
        }
        outerRefreshCursor = outerCursor;
    }

    int lookupOrUpdateCell(ClientLevel level, int wx, int wz, boolean isSnow,
                           int camFloorX, int camFloorY, int camFloorZ) {
        int cwx = Math.max(camFloorX - GRID_HALF, Math.min(camFloorX + GRID_HALF, wx));
        int cwz = Math.max(camFloorZ - GRID_HALF, Math.min(camFloorZ + GRID_HALF, wz));
        int slot = WeatherSimulationMath.gridSlot(cwx, cwz);
        if (cellWx[slot] != cwx || cellWz[slot] != cwz) {
            updateGridCell(level, slot, cwx, cwz, isSnow, camFloorY);
        }
        return slot;
    }

    int getGroundY(int slot) {
        return groundYGrid[slot];
    }

    int getColumnLight(int slot) {
        return lightGrid[slot];
    }

    private void updateGridCell(ClientLevel level, int slot, int wx, int wz, boolean isSnow, int camFloorY) {
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, wx, wz);
        int lightPosY = Math.max(surfaceY, camFloorY);
        groundYGrid[slot] = surfaceY;
        lightGrid[slot] = sampleLightAt(level, wx, lightPosY, wz, isSnow);
        cellWx[slot] = wx;
        cellWz[slot] = wz;
    }

    int lookupUnderRoofLight(ClientLevel level, int bx, int by, int bz, int gridIdx, boolean isSnow, long gameTime) {
        long key = BlockPos.asLong(bx >> 1, by >> 2, bz >> 1);
        int slot = WeatherSimulationMath.mixLongHash(key, SPATIAL_CACHE_MASK);
        boolean keyMatch = (underLightKeys[slot] == key);
        if (keyMatch && (gameTime - underLightTicks[slot]) < UNDER_LIGHT_TTL_TICKS) {
            return underLightVals[slot];
        }
        if (underLightSamplesThisTick >= underLightTickBudget) {
            return keyMatch ? underLightVals[slot] : lightGrid[gridIdx];
        }
        int sampled = sampleLightAt(level, bx, by, bz, isSnow);
        underLightSamplesThisTick++;
        underLightKeys[slot] = key;
        underLightVals[slot] = sampled;
        underLightTicks[slot] = gameTime;
        return sampled;
    }

    private int sampleLightAt(ClientLevel level, int wx, int wy, int wz, boolean isSnow) {
        int light = LightCoordsUtil.getLightCoords(level, mutablePos.set(wx, wy, wz));
        if (isSnow) {
            int bLight = (LightCoordsUtil.block(light) * 3 + 15) / 4;
            int sLight = (LightCoordsUtil.sky(light) * 3 + 15) / 4;
            light = LightCoordsUtil.pack(bLight, sLight);
        }
        return light;
    }

    boolean detectSegmentImpact(ClientLevel level,
                                float prevX, float prevY, float prevZ,
                                float curX, float curY, float curZ,
                                boolean singleSample, long gameTime) {
        hitY = Double.NaN;
        int steps = 1;
        if (!singleSample) {
            double dx = curX - prevX;
            double dy = curY - prevY;
            double dz = curZ - prevZ;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            steps = Math.max(1, Math.min(6, (int) Math.ceil(dist / 0.40)));
        }
        int minWorldY = level.getMinY();
        for (int s = 1; s <= steps; s++) {
            float t = (float) s / steps;
            double sx = prevX + (curX - prevX) * t;
            double sy = prevY + (curY - prevY) * t;
            double sz = prevZ + (curZ - prevZ) * t;
            int bx = Mth.floor(sx);
            int by = Mth.floor(sy);
            int bz = Mth.floor(sz);
            if (by < minWorldY) {
                return true;
            }
            double hitTop = checkVoxelHitTop(level, sx, sy, sz, bx, by, bz, gameTime);
            if (!Double.isNaN(hitTop)) {
                hitX = sx;
                hitY = hitTop;
                hitZ = sz;
                hitBx = bx;
                hitBy = by;
                hitBz = bz;
                return true;
            }
        }
        return false;
    }

    float computeGroundFadeUnderRoof(ClientLevel level, double x, double y, double z, long gameTime) {
        int bx = Mth.floor(x);
        int by = Mth.floor(y);
        int bz = Mth.floor(z);
        double localX = x - bx;
        double localZ = z - bz;

        double surfaceTop = sampleFloorTopInVoxel(level, bx, by, bz, localX, localZ, y, gameTime);
        if (Double.isNaN(surfaceTop) && (y - by) < 0.45) {
            surfaceTop = sampleFloorTopInVoxel(level, bx, by - 1, bz, localX, localZ, y, gameTime);
        }
        return Double.isNaN(surfaceTop)
            ? 1.0f
            : WeatherSimulationMath.smoothstep(0.0f, 0.45f, (float) (y - surfaceTop));
    }

    void spawnImpactSplash(ClientLevel level) {
        mutablePos.set(hitBx, hitBy, hitBz);
        BlockState bs = level.getBlockState(mutablePos);
        FluidState fs = bs.getFluidState();
        ParticleOptions particle = (fs.is(FluidTags.LAVA) || bs.is(Blocks.MAGMA_BLOCK) || CampfireBlock.isLitCampfire(bs))
            ? ParticleTypes.SMOKE
            : ParticleTypes.RAIN;
        level.addParticle(particle, hitX, hitY + 0.02, hitZ, 0.0, 0.0, 0.0);
    }

    private byte getCachedVoxelState(ClientLevel level, int bx, int by, int bz, long gameTime) {
        long key = BlockPos.asLong(bx, by, bz);
        int slot = WeatherSimulationMath.mixLongHash(key, SPATIAL_CACHE_MASK);
        if (voxelKeys[slot] == key && (gameTime - voxelTicks[slot]) < VOXEL_TTL_TICKS) {
            return voxelStates[slot];
        }
        mutablePos.set(bx, by, bz);
        BlockState bs = level.getBlockState(mutablePos);
        FluidState fs = bs.getFluidState();
        byte state;
        if (fs.isEmpty() && bs.getCollisionShape(level, mutablePos).isEmpty()) {
            state = VOXEL_EMPTY;
        } else if (fs.isEmpty() && bs.isCollisionShapeFullBlock(level, mutablePos)) {
            state = VOXEL_FULL;
        } else {
            state = VOXEL_COMPLEX;
        }
        voxelKeys[slot] = key;
        voxelStates[slot] = state;
        voxelTicks[slot] = gameTime;
        return state;
    }

    private double checkVoxelHitTop(ClientLevel level, double sx, double sy, double sz,
                                    int bx, int by, int bz, long gameTime) {
        byte vState = getCachedVoxelState(level, bx, by, bz, gameTime);
        if (vState == VOXEL_EMPTY) {
            return Double.NaN;
        }
        double localY = sy - by;
        if (vState == VOXEL_FULL) {
            return (localY >= -0.04 && localY <= 1.04) ? (by + 1.0) : Double.NaN;
        }

        mutablePos.set(bx, by, bz);
        BlockState bs = level.getBlockState(mutablePos);
        FluidState fs = bs.getFluidState();
        VoxelShape shape = bs.getCollisionShape(level, mutablePos);
        if (shape.isEmpty() && fs.isEmpty()) {
            return Double.NaN;
        }
        double localX = sx - bx;
        double localZ = sz - bz;
        double fluidH = fs.isEmpty() ? -1.0 : fs.getHeight(level, mutablePos);
        if (!shape.isEmpty()) {
            double maxH = shape.max(Direction.Axis.Y, localX, localZ);
            double minH = shape.min(Direction.Axis.Y, localX, localZ);
            if (maxH >= 0.0 && minH <= 1.0 && localY >= minH - 0.04 && localY <= maxH + 0.04) {
                return by + Math.max(maxH, fluidH);
            }
        }
        if (fluidH > 0.0 && localY <= fluidH + 0.04) {
            return by + fluidH;
        }
        return Double.NaN;
    }

    private double sampleFloorTopInVoxel(ClientLevel level, int bx, int by, int bz,
                                         double localX, double localZ, double y, long gameTime) {
        byte vState = getCachedVoxelState(level, bx, by, bz, gameTime);
        if (vState == VOXEL_EMPTY) {
            return Double.NaN;
        }
        if (vState == VOXEL_FULL) {
            double top = by + 1.0;
            return top <= y + 0.05 ? top : Double.NaN;
        }

        mutablePos.set(bx, by, bz);
        BlockState bs = level.getBlockState(mutablePos);
        FluidState fs = bs.getFluidState();
        VoxelShape shape = bs.getCollisionShape(level, mutablePos);
        if (shape.isEmpty() && fs.isEmpty()) {
            return Double.NaN;
        }
        double fluidTop = fs.isEmpty() ? Double.NaN : by + fs.getHeight(level, mutablePos);
        double shapeTop = Double.NaN;
        if (!shape.isEmpty()) {
            double maxH = shape.max(Direction.Axis.Y, localX, localZ);
            if (maxH >= 0.0 && Double.isFinite(maxH)) {
                shapeTop = by + maxH;
            }
        }
        double top = Double.isNaN(shapeTop) ? fluidTop : (Double.isNaN(fluidTop) ? shapeTop : Math.max(shapeTop, fluidTop));
        return (!Double.isNaN(top) && top <= y + 0.05) ? top : Double.NaN;
    }
}
