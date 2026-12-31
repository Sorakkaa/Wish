package com.wish.client.features.visual;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.wish.client.util.IWeatherRenderState;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

import java.util.function.Supplier;

final class WeatherMeshRenderer {

    private static final Identifier WISH_RAIN_64PX = Identifier.fromNamespaceAndPath("wish", "textures/environment/custom_rain.png");
    private static final Identifier WISH_SNOW_64PX = Identifier.fromNamespaceAndPath("wish", "textures/environment/custom_snow.png");
    private static final Supplier<String> WEATHER_PASS_NAME = () -> "Wish Weather Simulation";

    private static final float DIST_BOOST_THRESHOLD_SQ = 14.0f * 14.0f;
    private static final int INITIAL_VERTEX_BYTES = 512 * 4 * 32;

    private final Matrix4f reusableMv = new Matrix4f();
    private ByteBufferBuilder reusableByteBuffer = null;
    private GpuBuffer preparedIndexBuffer = null;
    private IndexType preparedIndexType = IndexType.SHORT;
    private AbstractTexture preparedTexture = null;
    private int preparedIndexCount = 0;

    void close() {
        preparedIndexCount = 0;
        preparedIndexBuffer = null;
        preparedTexture = null;
        if (reusableByteBuffer != null) {
            reusableByteBuffer.close();
            reusableByteBuffer = null;
        }
    }

    void prepare(WeatherRenderState state, WeatherSimulationEngine.VertexUploader uploader) {
        preparedIndexCount = 0;
        preparedIndexBuffer = null;
        preparedTexture = null;
        if (WeatherManager.getMode() == 0 || !(state instanceof IWeatherRenderState ws)) {
            return;
        }
        int count = ws.wish$getParticleCount();
        int simMode = ws.wish$getSimMode();
        if (count <= 0 || simMode == 0) {
            return;
        }

        boolean isSnow = (simMode == 2);
        float userSize = WeatherManager.getSize();
        Minecraft mc = Minecraft.getInstance();

        TextureManager texManager = mc.getTextureManager();
        preparedTexture = texManager.getTexture(isSnow ? WISH_SNOW_64PX : WISH_RAIN_64PX);

        int vertexBytes = count * 4 * DefaultVertexFormat.PARTICLE.getVertexSize();
        if (reusableByteBuffer == null) {
            reusableByteBuffer = new ByteBufferBuilder(Math.max(INITIAL_VERTEX_BYTES, vertexBytes));
        }

        BufferBuilder builder = new BufferBuilder(reusableByteBuffer, PrimitiveTopology.QUADS, DefaultVertexFormat.PARTICLE);
        if (!isSnow) {
            buildRainMesh(builder, ws, count, userSize);
        } else {
            Camera mainCamera = mc.gameRenderer.mainCamera();
            Vector3fc leftVec = mainCamera.leftVector();
            Vector3fc upVec = mainCamera.upVector();
            buildSnowMesh(builder, ws, count, userSize, -leftVec.x(), -leftVec.y(), -leftVec.z(), upVec.x(), upVec.y(), upVec.z());
        }

        try (MeshData mesh = builder.buildOrThrow()) {
            uploader.upload(mesh.vertexBuffer());
            int indexCount = mesh.drawState().indexCount();
            var autoIndices = RenderSystem.getSequentialBuffer(mesh.drawState().primitiveTopology());
            preparedIndexBuffer = autoIndices.getBuffer(indexCount);
            preparedIndexType = autoIndices.type();
            preparedIndexCount = indexCount;
        } finally {
            reusableByteBuffer.clear();
        }
    }

    void render(WeatherRenderState state, RenderPass pass, RenderPipeline pipeline, GpuBuffer vertexBuffer) {
        if (preparedIndexCount <= 0 || preparedIndexBuffer == null || preparedTexture == null
                || vertexBuffer == null || pass == null || pipeline == null
                || WeatherManager.getMode() == 0 || !(state instanceof IWeatherRenderState)) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        GpuSampler weatherSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        GpuBufferSlice transformSlice = RenderSystem.getDynamicUniforms().writeTransform(reusableMv.set(RenderSystem.getModelViewStack()));
        pass.pushDebugGroup(WEATHER_PASS_NAME);
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transformSlice);
        pass.setUniform("Sampler2", mc.gameRenderer.lightmap(), weatherSampler);
        pass.setUniform("Sampler0", preparedTexture.getTextureView(), weatherSampler);
        pass.setIndexBuffer(preparedIndexBuffer, preparedIndexType);
        pass.setVertexBuffer(0, vertexBuffer.slice());
        pass.drawIndexed(preparedIndexCount, 1, 0, 0, 0);
        pass.popDebugGroup();
    }

    private static void buildRainMesh(BufferBuilder builder, IWeatherRenderState ws, int count, float userSize) {
        float[] rx = ws.wish$rx();
        float[] ry = ws.wish$ry();
        float[] rz = ws.wish$rz();
        float[] dx = ws.wish$dx();
        float[] dy = ws.wish$dy();
        float[] dz = ws.wish$dz();
        float[] scaleArr = ws.wish$scale();
        float[] alphaArr = ws.wish$alpha();
        int[] lightArr = ws.wish$light();
        byte[] variantArr = ws.wish$variant();

        for (int i = 0; i < count; i++) {
            float px = rx[i], py = ry[i], pz = rz[i];
            float vx = dx[i], vy = dy[i], vz = dz[i];

            float sx = vy * pz - vz * py;
            float sy = vz * px - vx * pz;
            float sz = vx * py - vy * px;
            float sLenSq = sx * sx + sy * sy + sz * sz;
            if (sLenSq < 1e-6f) {
                sx = 1.0f; sy = 0.0f; sz = 0.0f;
            } else {
                float inv = 1.0f / (float) Math.sqrt(sLenSq);
                sx *= inv; sy *= inv; sz *= inv;
            }

            float horizDistSq = px * px + pz * pz;
            float distBoostW = 1.0f;
            float distBoostL = 1.0f;
            if (horizDistSq > DIST_BOOST_THRESHOLD_SQ) {
                float horizDist = (float) Math.sqrt(horizDistSq);
                distBoostW = 1.0f + Math.min(0.85f, (horizDist - 14.0f) * 0.018f);
                if (horizDist > 18.0f) {
                    distBoostL = 1.0f + Math.min(0.45f, (horizDist - 18.0f) * 0.010f);
                }
            }

            float s = scaleArr[i] * userSize;
            float halfW = 0.044f * s * distBoostW;
            float halfL = 0.34f * s * distBoostL;

            float wx = sx * halfW, wy = sy * halfW, wz = sz * halfW;
            float lx = vx * halfL, ly = vy * halfL, lz = vz * halfL;

            int var = variantArr[i] & 15;
            float u0 = WeatherSimulationMath.VARIANT_U0[var];
            float u1 = WeatherSimulationMath.VARIANT_U1[var];
            float v0 = WeatherSimulationMath.VARIANT_V0[var];
            float v1 = WeatherSimulationMath.VARIANT_V1[var];

            int color = ARGB.white(Math.max(0.0f, Math.min(1.0f, alphaArr[i] * 0.90f)));
            int light = lightArr[i];

            builder.addVertex(px - wx - lx, py - wy - ly, pz - wz - lz).setUv(u0, v0).setColor(color).setLight(light);
            builder.addVertex(px - wx + lx, py - wy + ly, pz - wz + lz).setUv(u0, v1).setColor(color).setLight(light);
            builder.addVertex(px + wx + lx, py + wy + ly, pz + wz + lz).setUv(u1, v1).setColor(color).setLight(light);
            builder.addVertex(px + wx - lx, py + wy - ly, pz + wz - lz).setUv(u1, v0).setColor(color).setLight(light);
        }
    }

    private static void buildSnowMesh(BufferBuilder builder, IWeatherRenderState ws, int count, float userSize,
                                      float camRightX, float camRightY, float camRightZ,
                                      float camUpX, float camUpY, float camUpZ) {
        float[] rx = ws.wish$rx();
        float[] ry = ws.wish$ry();
        float[] rz = ws.wish$rz();
        float[] scaleArr = ws.wish$scale();
        float[] spinArr = ws.wish$spin();
        float[] alphaArr = ws.wish$alpha();
        int[] lightArr = ws.wish$light();
        byte[] variantArr = ws.wish$variant();

        for (int i = 0; i < count; i++) {
            float px = rx[i], py = ry[i], pz = rz[i];
            float spin = spinArr[i];
            float cosA = WeatherSimulationMath.fastCos(spin);
            float sinA = WeatherSimulationMath.fastSin(spin);

            float rvx = camRightX * cosA + camUpX * sinA;
            float rvy = camRightY * cosA + camUpY * sinA;
            float rvz = camRightZ * cosA + camUpZ * sinA;

            float uvx = camUpX * cosA - camRightX * sinA;
            float uvy = camUpY * cosA - camRightY * sinA;
            float uvz = camUpZ * cosA - camRightZ * sinA;

            float horizDistSq = px * px + pz * pz;
            float distBoostS = horizDistSq > DIST_BOOST_THRESHOLD_SQ
                ? 1.0f + Math.min(0.65f, ((float) Math.sqrt(horizDistSq) - 14.0f) * 0.014f)
                : 1.0f;
            float halfS = 0.11f * scaleArr[i] * userSize * distBoostS;
            rvx *= halfS; rvy *= halfS; rvz *= halfS;
            uvx *= halfS; uvy *= halfS; uvz *= halfS;

            int var = variantArr[i] & 15;
            float u0 = WeatherSimulationMath.VARIANT_U0[var];
            float u1 = WeatherSimulationMath.VARIANT_U1[var];
            float v0 = WeatherSimulationMath.VARIANT_V0[var];
            float v1 = WeatherSimulationMath.VARIANT_V1[var];

            int color = ARGB.white(Math.max(0.0f, Math.min(1.0f, alphaArr[i] * 0.94f)));
            int light = lightArr[i];

            builder.addVertex(px - rvx + uvx, py - rvy + uvy, pz - rvz + uvz).setUv(u0, v0).setColor(color).setLight(light);
            builder.addVertex(px - rvx - uvx, py - rvy - uvy, pz - rvz - uvz).setUv(u0, v1).setColor(color).setLight(light);
            builder.addVertex(px + rvx - uvx, py + rvy - uvy, pz + rvz - uvz).setUv(u1, v1).setColor(color).setLight(light);
            builder.addVertex(px + rvx + uvx, py + rvy + uvy, pz + rvz + uvz).setUv(u1, v0).setColor(color).setLight(light);
        }
    }
}
