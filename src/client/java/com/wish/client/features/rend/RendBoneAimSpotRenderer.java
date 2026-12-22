package com.wish.client.features.rend;

import com.mojang.blaze3d.pipeline.RenderTarget;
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
import com.wish.client.config.ModConfig;
import com.wish.client.features.SkyblockDetector;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Renders a dynamic 3D aim zone centered on Kuudra P4's hitbox for Bonemerang throws.
 * Displays a translucent cube, crisp camera-facing outline edges, and a center pinpoint
 * that turns bright green when the player is aiming inside the zone.
 */
public final class RendBoneAimSpotRenderer {

    private static final int TOTAL_QUADS = 6 + 12 + 1;
    private static final int VERTICES_PER_QUAD = 4;
    private static final int TOTAL_VERTS = TOTAL_QUADS * VERTICES_PER_QUAD;
    private static final float EDGE_HALF_WIDTH = 0.035f;
    private static final float CENTER_DOT_HALF = 0.09f;

    private static final Vector3f SCRATCH_VEC = new Vector3f();
    private static GpuBuffer vertexBuffer = null;

    private RendBoneAimSpotRenderer() {
    }

    public static void reset() {
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }
    }

    public static void renderWorld(LevelRenderContext context) {
        if (!ModConfig.INSTANCE.enableRendBoneAimSpot || context == null || context.levelState() == null) {
            return;
        }
        if (ModConfig.INSTANCE.rendOnlyInKuudra && !SkyblockDetector.isInKuudra) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }

        KuudraTracker.KuudraState kuudra = RendDebugger.getKuudraState();
        if (!kuudra.present()) {
            return;
        }

        CameraRenderState camState = context.levelState().cameraRenderState;
        if (camState == null || !camState.initialized || camState.pos == null || camState.orientation == null) {
            return;
        }

        RenderTarget target = context.gameRenderer().mainRenderTarget();
        if (target == null || target.getColorTextureView() == null) {
            return;
        }

        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double cx = kuudra.centerX();
        double cy = kuudra.centerY();
        double cz = kuudra.centerZ();

        Entity entity = mc.level.getEntity(kuudra.entityId());
        if (entity != null && entity.isAlive()) {
            cx = Mth.lerp(pt, entity.xo, entity.getX());
            cy = Mth.lerp(pt, entity.yo, entity.getY()) + entity.getBbHeight() * 0.5;
            cz = Mth.lerp(pt, entity.zo, entity.getZ());
        }

        double boxWidth = kuudra.maxX() - kuudra.minX();
        double boxHeight = kuudra.maxY() - kuudra.minY();
        double halfExtent = RendBoneAimSpotMath.computeHalfExtent(
                ModConfig.INSTANCE.rendBoneAimSpotSize,
                boxWidth,
                boxHeight
        );

        Vec3 eyePos = mc.player.getEyePosition(pt);
        Vec3 look = mc.player.getLookAngle();
        boolean aimed = RendBoneAimSpotMath.isAimingAtBox(
                eyePos.x, eyePos.y, eyePos.z,
                look.x, look.y, look.z,
                cx, cy, cz,
                halfExtent,
                RendBoneAimSpotMath.MAX_AIM_RAY_DIST
        );

        int activeRgb = RendBoneAimSpotMath.resolveActiveRgb(aimed, ModConfig.INSTANCE.rendBoneAimSpotColor);
        float fillAlpha = RendBoneAimSpotMath.clampAlpha(ModConfig.INSTANCE.rendBoneAimSpotAlpha);
        int fillArgb = RendBoneAimSpotMath.packArgb(activeRgb, fillAlpha);
        int edgeArgb = RendBoneAimSpotMath.packArgb(activeRgb, RendBoneAimSpotMath.computeOutlineAlpha(fillAlpha));
        int centerArgb = RendBoneAimSpotMath.packArgb(aimed ? 0xFFFFFF : activeRgb, 0.95f);

        float rx = (float) (cx - camState.pos.x);
        float ry = (float) (cy - camState.pos.y);
        float rz = (float) (cz - camState.pos.z);
        float h = (float) halfExtent;

        SCRATCH_VEC.set(1.0f, 0.0f, 0.0f).rotate(camState.orientation);
        float camRightX = SCRATCH_VEC.x;
        float camRightY = SCRATCH_VEC.y;
        float camRightZ = SCRATCH_VEC.z;

        SCRATCH_VEC.set(0.0f, 1.0f, 0.0f).rotate(camState.orientation);
        float camUpX = SCRATCH_VEC.x;
        float camUpY = SCRATCH_VEC.y;
        float camUpZ = SCRATCH_VEC.z;

        int vertexBytes = TOTAL_VERTS * DefaultVertexFormat.POSITION_COLOR.getVertexSize();
        GpuBuffer uploadedVertexBuffer;
        GpuBuffer indexBuffer;
        var indexType = IndexType.SHORT;
        int indexCount;

        try (ByteBufferBuilder bbb = ByteBufferBuilder.exactlySized(vertexBytes)) {
            BufferBuilder builder = new BufferBuilder(bbb, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);
            emitBoxFaces(builder, rx, ry, rz, h, fillArgb);
            emitBoxEdges(builder, rx, ry, rz, h, edgeArgb);
            emitCenterDot(builder, rx, ry, rz, camRightX, camRightY, camRightZ, camUpX, camUpY, camUpZ, centerArgb);

            try (MeshData mesh = builder.build()) {
                if (mesh == null) {
                    return;
                }
                indexCount = mesh.drawState().indexCount();
                if (indexCount <= 0) {
                    return;
                }
                uploadedVertexBuffer = uploadVertexBuffer(mesh.vertexBuffer());
                var autoIndices = RenderSystem.getSequentialBuffer(mesh.drawState().primitiveTopology());
                indexBuffer = autoIndices.getBuffer(indexCount);
                indexType = autoIndices.type();
            }
        }

        GpuBufferSlice transformSlice = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy());
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Wish Rend Bonemerang Aim Spot",
                target.getColorTextureView(),
                Optional.empty(),
                null,
                OptionalDouble.empty()
        )) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.GUI));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transformSlice);
            pass.setIndexBuffer(indexBuffer, indexType);
            pass.setVertexBuffer(0, uploadedVertexBuffer.slice());
            pass.drawIndexed(indexCount, 1, 0, 0, 0);
        }
    }

    private static GpuBuffer uploadVertexBuffer(ByteBuffer data) {
        var device = RenderSystem.getDevice();
        if (vertexBuffer == null || vertexBuffer.isClosed() || vertexBuffer.size() < data.remaining()) {
            if (vertexBuffer != null) {
                vertexBuffer.close();
            }
            vertexBuffer = device.createBuffer(
                    () -> "Wish Rend Aim Spot Vertex Buffer",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                    data.remaining()
            );
        }
        device.createCommandEncoder().writeToBuffer(vertexBuffer.slice(), data);
        return vertexBuffer;
    }

    private static void emitBoxFaces(BufferBuilder builder, float rx, float ry, float rz, float h, int argb) {
        float x0 = rx - h;
        float x1 = rx + h;
        float y0 = ry - h;
        float y1 = ry + h;
        float z0 = rz - h;
        float z1 = rz + h;

        // +Y
        emitVertex(builder, x0, y1, z0, argb);
        emitVertex(builder, x0, y1, z1, argb);
        emitVertex(builder, x1, y1, z1, argb);
        emitVertex(builder, x1, y1, z0, argb);

        // -Y
        emitVertex(builder, x0, y0, z1, argb);
        emitVertex(builder, x0, y0, z0, argb);
        emitVertex(builder, x1, y0, z0, argb);
        emitVertex(builder, x1, y0, z1, argb);

        // +X
        emitVertex(builder, x1, y0, z1, argb);
        emitVertex(builder, x1, y0, z0, argb);
        emitVertex(builder, x1, y1, z0, argb);
        emitVertex(builder, x1, y1, z1, argb);

        // -X
        emitVertex(builder, x0, y0, z0, argb);
        emitVertex(builder, x0, y0, z1, argb);
        emitVertex(builder, x0, y1, z1, argb);
        emitVertex(builder, x0, y1, z0, argb);

        // +Z
        emitVertex(builder, x0, y0, z1, argb);
        emitVertex(builder, x1, y0, z1, argb);
        emitVertex(builder, x1, y1, z1, argb);
        emitVertex(builder, x0, y1, z1, argb);

        // -Z
        emitVertex(builder, x1, y0, z0, argb);
        emitVertex(builder, x0, y0, z0, argb);
        emitVertex(builder, x0, y1, z0, argb);
        emitVertex(builder, x1, y1, z0, argb);
    }

    private static void emitBoxEdges(BufferBuilder builder, float rx, float ry, float rz, float h, int argb) {
        float x0 = rx - h;
        float x1 = rx + h;
        float y0 = ry - h;
        float y1 = ry + h;
        float z0 = rz - h;
        float z1 = rz + h;

        // Bottom 4 edges
        emitEdgeRibbon(builder, x0, y0, z0, x1, y0, z0, argb);
        emitEdgeRibbon(builder, x1, y0, z0, x1, y0, z1, argb);
        emitEdgeRibbon(builder, x1, y0, z1, x0, y0, z1, argb);
        emitEdgeRibbon(builder, x0, y0, z1, x0, y0, z0, argb);

        // Top 4 edges
        emitEdgeRibbon(builder, x0, y1, z0, x1, y1, z0, argb);
        emitEdgeRibbon(builder, x1, y1, z0, x1, y1, z1, argb);
        emitEdgeRibbon(builder, x1, y1, z1, x0, y1, z1, argb);
        emitEdgeRibbon(builder, x0, y1, z1, x0, y1, z0, argb);

        // Vertical 4 edges
        emitEdgeRibbon(builder, x0, y0, z0, x0, y1, z0, argb);
        emitEdgeRibbon(builder, x1, y0, z0, x1, y1, z0, argb);
        emitEdgeRibbon(builder, x1, y0, z1, x1, y1, z1, argb);
        emitEdgeRibbon(builder, x0, y0, z1, x0, y1, z1, argb);
    }

    private static void emitEdgeRibbon(
            BufferBuilder builder,
            float ax, float ay, float az,
            float bx, float by, float bz,
            int argb
    ) {
        float ex = bx - ax;
        float ey = by - ay;
        float ez = bz - az;

        float toCamX = -(ax + bx) * 0.5f;
        float toCamY = -(ay + by) * 0.5f;
        float toCamZ = -(az + bz) * 0.5f;

        float sx = ey * toCamZ - ez * toCamY;
        float sy = ez * toCamX - ex * toCamZ;
        float sz = ex * toCamY - ey * toCamX;

        float lenSq = sx * sx + sy * sy + sz * sz;
        if (lenSq < 1e-8f) {
            return;
        }
        float scale = EDGE_HALF_WIDTH / (float) Math.sqrt(lenSq);
        sx *= scale;
        sy *= scale;
        sz *= scale;

        emitVertex(builder, ax + sx, ay + sy, az + sz, argb);
        emitVertex(builder, bx + sx, by + sy, bz + sz, argb);
        emitVertex(builder, bx - sx, by - sy, bz - sz, argb);
        emitVertex(builder, ax - sx, ay - sy, az - sz, argb);
    }

    private static void emitCenterDot(
            BufferBuilder builder,
            float rx, float ry, float rz,
            float camRightX, float camRightY, float camRightZ,
            float camUpX, float camUpY, float camUpZ,
            int argb
    ) {
        float rwx = camRightX * CENTER_DOT_HALF;
        float rwy = camRightY * CENTER_DOT_HALF;
        float rwz = camRightZ * CENTER_DOT_HALF;

        float uwx = camUpX * CENTER_DOT_HALF;
        float uwy = camUpY * CENTER_DOT_HALF;
        float uwz = camUpZ * CENTER_DOT_HALF;

        emitVertex(builder, rx - rwx - uwx, ry - rwy - uwy, rz - rwz - uwz, argb);
        emitVertex(builder, rx + rwx - uwx, ry + rwy - uwy, rz + rwz - uwz, argb);
        emitVertex(builder, rx + rwx + uwx, ry + rwy + uwy, rz + rwz + uwz, argb);
        emitVertex(builder, rx - rwx + uwx, ry - rwy + uwy, rz - rwz + uwz, argb);
    }

    private static void emitVertex(BufferBuilder builder, float x, float y, float z, int argb) {
        builder.addVertex(x, y, z).setColor(argb);
    }
}
