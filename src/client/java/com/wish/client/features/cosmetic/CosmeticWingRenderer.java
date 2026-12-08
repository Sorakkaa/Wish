package com.wish.client.features.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;

final class CosmeticWingRenderer {
    static final int FULL_BRIGHT = 15728880;
    private static final ThreadLocal<float[]> WING_UV_SCRATCH = ThreadLocal.withInitial(() -> new float[4]);
    private static final ThreadLocal<float[]> WING_ORB_UV_SCRATCH = ThreadLocal.withInitial(() -> new float[4]);
    private static final ThreadLocal<float[]> WING_SPARK_UV_SCRATCH = ThreadLocal.withInitial(() -> new float[4]);

    private CosmeticWingRenderer() {
    }

    private static final float SPIDER_EMBLEM_QUAD_HALF = 0.52f;
    private static final float SPIDER_EMBLEM_CENTER_Y = 0.24f;
    private static final float SPIDER_EMBLEM_BACK_Z = 0.31f;

    static void renderWings(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int light,
            int wingId,
            float baseFlap,
            float tipFold,
            float ageTicks
    ) {
        int clamped = PlayerCosmeticsManager.clampId(wingId);
        if (clamped == PlayerCosmeticsManager.BACK_SPIDER_SIGIL_ID) {
            renderSpiderBackEmblem(pose, vc, light, ageTicks, true, true);
            return;
        }
        if (clamped == PlayerCosmeticsManager.BACK_FRIEREN_STAFF_ID) {
            renderFrierenStaffBack(pose, vc, light, ageTicks, true, true);
            return;
        }
        renderWingSide(pose, vc, light, wingId, baseFlap, tipFold, ageTicks, -1.0f, true, true);
        renderWingSide(pose, vc, light, wingId, baseFlap, tipFold, ageTicks, 1.0f, true, true);
    }

    static void renderWingsSolid(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int light,
            int wingId,
            float baseFlap,
            float tipFold,
            float ageTicks
    ) {
        int clamped = PlayerCosmeticsManager.clampId(wingId);
        if (clamped == PlayerCosmeticsManager.BACK_SPIDER_SIGIL_ID) {
            renderSpiderBackEmblem(pose, vc, light, ageTicks, true, false);
            return;
        }
        if (clamped == PlayerCosmeticsManager.BACK_FRIEREN_STAFF_ID) {
            renderFrierenStaffBack(pose, vc, light, ageTicks, true, false);
            return;
        }
        renderWingSide(pose, vc, light, wingId, baseFlap, tipFold, ageTicks, -1.0f, true, false);
        renderWingSide(pose, vc, light, wingId, baseFlap, tipFold, ageTicks, 1.0f, true, false);
    }

    static void renderWingsGlow(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int wingId,
            float baseFlap,
            float tipFold,
            float ageTicks
    ) {
        int clamped = PlayerCosmeticsManager.clampId(wingId);
        if (clamped == PlayerCosmeticsManager.BACK_SPIDER_SIGIL_ID) {
            renderSpiderBackEmblem(pose, vc, FULL_BRIGHT, ageTicks, false, true);
            return;
        }
        if (clamped == PlayerCosmeticsManager.BACK_FRIEREN_STAFF_ID) {
            renderFrierenStaffBack(pose, vc, FULL_BRIGHT, ageTicks, false, true);
            return;
        }
        renderWingSide(pose, vc, FULL_BRIGHT, wingId, baseFlap, tipFold, ageTicks, -1.0f, false, true);
        renderWingSide(pose, vc, FULL_BRIGHT, wingId, baseFlap, tipFold, ageTicks, 1.0f, false, true);
    }

    private static void renderSpiderBackEmblem(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int light,
            float ageTicks,
            boolean renderSolid,
            boolean renderGlow
    ) {
        float floatY = Mth.sin(ageTicks * 0.08f) * 0.016f;
        float zBreathe = SPIDER_EMBLEM_BACK_Z + Mth.cos(ageTicks * 0.08f) * 0.010f;
        float cy = SPIDER_EMBLEM_CENTER_Y + floatY;
        float h = SPIDER_EMBLEM_QUAD_HALF;

        if (renderSolid) {

            CosmeticGeometryHelper.emitQuadDoubleSidedUv(pose, vc, FULL_BRIGHT,
                    -h, cy - h, zBreathe,
                    h, cy - h, zBreathe,
                    h, cy + h, zBreathe,
                    -h, cy + h, zBreathe,
                    0.0f, 0.0f, 1.0f, 1.0f,
                    255, 255, 255, 255);
        }

        if (renderGlow) {

            float[] orbUv = WING_ORB_UV_SCRATCH.get();
            float[] sparkUv = WING_SPARK_UV_SCRATCH.get();
            CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
            CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);
            float ringR = h * 0.90f;
            float spin = ageTicks * 0.025f;
            for (int i = 0; i < 4; i++) {
                float a = spin + i * ((float) (Math.PI * 0.5));
                float sx = Mth.cos(a) * ringR;
                float sy = cy + Mth.sin(a) * ringR;
                float pulse = 0.026f + 0.010f * Mth.sin(ageTicks * 0.18f + i * 1.6f);
                emitWingGlowNode(pose, vc, sx, sy, zBreathe + 0.008f, pulse, ageTicks * 0.05f + i,
                        orbUv, sparkUv, 236, 138, 206, 155);
            }
        }
    }

    private static void renderFrierenStaffBack(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int light,
            float ageTicks,
            boolean renderSolid,
            boolean renderGlow
    ) {

        float floatY = Mth.sin(ageTicks * 0.07f) * 0.010f;
        float z = 0.265f;

        float botX = -0.44f, botY = 1.24f + floatY;
        float topX = 0.44f, topY = -0.14f + floatY;
        float dirX = topX - botX;
        float dirY = topY - botY;
        float len = Mth.sqrt(dirX * dirX + dirY * dirY);
        float ux = dirX / len;
        float uy = dirY / len;

        float rightX = -uy;
        float rightY = ux;

        final float outerR = 0.185f;
        final float innerBezelR = 0.098f;
        final float orbR = 0.078f;

        float gemX = topX + ux * (outerR + 0.024f);
        float gemY = topY + uy * (outerR + 0.024f);

        final float collarAng = (float) Math.atan2(-uy, -ux);
        final float openingAng = (float) Math.atan2(rightY, rightX);

        final float oppOpeningAng = openingAng + (float) Math.PI;
        final float cHalfSpan = (float) Math.toRadians(136.0);

        if (renderSolid) {

            CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, light,
                    botX, botY, z, 0.022f,
                    topX, topY, z, 0.023f,
                    188, 22, 42, 255);

            CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, light,
                    botX - ux * 0.070f, botY - uy * 0.070f, z, 0.032f,
                    botX + ux * 0.045f, botY + uy * 0.045f, z, 0.027f,
                    224, 194, 96, 255);

            CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, light,
                    topX - ux * 0.082f, topY - uy * 0.082f, z, 0.026f,
                    topX + ux * 0.030f, topY + uy * 0.030f, z, 0.038f,
                    236, 206, 108, 255);

            final int arcSegs = 24;
            float prevX = 0.0f, prevY = 0.0f;
            for (int i = 0; i <= arcSegs; i++) {
                float frac = (float) i / (float) arcSegs;
                float ang = oppOpeningAng - cHalfSpan + frac * (cHalfSpan * 2.0f);
                float cx = gemX + Mth.cos(ang) * outerR;
                float cy = gemY + Mth.sin(ang) * outerR;

                float dWrap = Mth.wrapDegrees((float) Math.toDegrees(ang - (oppOpeningAng - 0.15f)));
                boolean isRedWrap = (dWrap >= -58.0f && dWrap <= 22.0f);

                if (i > 0) {
                    float tubeR = isRedWrap ? 0.030f : 0.025f;
                    int r = isRedWrap ? 204 : 240;
                    int g = isRedWrap ? 20 : 210;
                    int b = isRedWrap ? 46 : 112;
                    CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, light,
                            prevX, prevY, z, tubeR,
                            cx, cy, z, tubeR,
                            r, g, b, 255);
                }
                prevX = cx;
                prevY = cy;
            }

            float nubAng = collarAng + (float) Math.PI + (float) Math.toRadians(14.0);
            float nbx = gemX + Mth.cos(nubAng) * (outerR + 0.012f);
            float nby = gemY + Mth.sin(nubAng) * (outerR + 0.012f);
            float ntx = gemX + Mth.cos(nubAng) * (outerR + 0.042f);
            float nty = gemY + Mth.sin(nubAng) * (outerR + 0.042f);
            CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, light,
                    nbx, nby, z, 0.018f,
                    ntx, nty, z, 0.013f,
                    244, 214, 118, 255);

            final int innerSegs = 18;
            float ipx = 0.0f, ipy = 0.0f;
            for (int i = 0; i <= innerSegs; i++) {
                float ang = (i * (float) (Math.PI * 2.0)) / innerSegs;
                float cx = gemX + Mth.cos(ang) * innerBezelR;
                float cy = gemY + Mth.sin(ang) * innerBezelR;
                if (i > 0) {
                    CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, light,
                            ipx, ipy, z, 0.014f,
                            cx, cy, z, 0.014f,
                            244, 214, 118, 255);
                }
                ipx = cx;
                ipy = cy;
            }

            float[] spokeAngles = {
                    collarAng,
                    collarAng + (float) Math.toRadians(92.0),
                    collarAng + (float) Math.toRadians(180.0)
            };
            for (float sa : spokeAngles) {
                float sx0 = gemX + Mth.cos(sa) * innerBezelR;
                float sy0 = gemY + Mth.sin(sa) * innerBezelR;
                float sx1 = gemX + Mth.cos(sa) * (outerR - 0.010f);
                float sy1 = gemY + Mth.sin(sa) * (outerR - 0.010f);
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, light,
                        sx0, sy0, z, 0.010f,
                        sx1, sy1, z, 0.010f,
                        244, 214, 118, 255);
            }

            final int sphereSlices = 6;
            for (int s = 0; s < sphereSlices; s++) {
                float t0 = -1.0f + (2.0f * s) / sphereSlices;
                float t1 = -1.0f + (2.0f * (s + 1)) / sphereSlices;
                float r0 = orbR * Mth.sqrt(Math.max(0.0f, 1.0f - t0 * t0));
                float r1 = orbR * Mth.sqrt(Math.max(0.0f, 1.0f - t1 * t1));
                float shade = 0.78f + 0.22f * ((t0 + t1) * 0.5f + 1.0f) * 0.5f;
                int cr = Math.min(255, Math.round(215 * shade));
                int cg = Math.min(255, Math.round(18 * shade));
                int cb = Math.min(255, Math.round(32 * shade));
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                        gemX + ux * (t0 * orbR), gemY + uy * (t0 * orbR), z, Math.max(0.006f, r0),
                        gemX + ux * (t1 * orbR), gemY + uy * (t1 * orbR), z, Math.max(0.006f, r1),
                        cr, cg, cb, 255);
            }

            float wrapKnotX = gemX + Mth.cos(collarAng + 0.10f) * outerR;
            float wrapKnotY = gemY + Mth.sin(collarAng + 0.10f) * outerR;
            float wave = Mth.sin(ageTicks * 0.13f) * 0.030f;
            emitRibbonTail(pose, vc, light, wrapKnotX, wrapKnotY, z + 0.018f,
                    0.055f + wave, 0.26f, 0.019f, 204, 20, 46);
        }

        if (renderGlow) {
            float[] orbUv = WING_ORB_UV_SCRATCH.get();
            float[] sparkUv = WING_SPARK_UV_SCRATCH.get();
            CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
            CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

            float gemPulse = 0.100f + 0.015f * Mth.sin(ageTicks * 0.15f);
            emitWingGlowNode(pose, vc, gemX, gemY, z + 0.022f, gemPulse, ageTicks * 0.03f,
                    orbUv, sparkUv, 240, 48, 72, 165);

            float spin = ageTicks * 0.042f;
            for (int i = 0; i < 3; i++) {
                float a = spin + i * ((float) (Math.PI * 2.0 / 3.0));
                float mx = gemX + Mth.cos(a) * 0.230f;
                float my = gemY + Mth.sin(a) * 0.230f;
                float mz = z + Mth.sin(a * 2.0f) * 0.036f;
                float pulse = 0.028f + 0.008f * Mth.sin(ageTicks * 0.20f + i * 2.1f);
                emitWingGlowNode(pose, vc, mx, my, mz, pulse, -ageTicks * 0.05f + i,
                        orbUv, sparkUv, 110, 198, 255, 155);
            }
        }
    }

    private static void emitRibbonTail(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int light,
            float startX, float startY, float startZ,
            float driftX, float dropY, float halfW,
            int r, int g, int b
    ) {
        float midX = startX + driftX * 0.45f;
        float midY = startY + dropY * 0.50f;
        float midZ = startZ + 0.012f;
        float endX = startX + driftX;
        float endY = startY + dropY;
        float endZ = startZ + 0.022f;
        CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, light,
                startX - halfW * 0.7f, startY, startZ,
                startX + halfW * 0.7f, startY, startZ,
                midX + halfW, midY, midZ,
                midX - halfW, midY, midZ,
                r, g, b, 255);
        CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, light,
                midX - halfW, midY, midZ,
                midX + halfW, midY, midZ,
                endX + halfW * 0.35f, endY, endZ,
                endX - halfW * 0.35f, endY, endZ,
                r, g, b, 240);
    }

    private static void renderWingSide(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int light,
            int wingId,
            float baseFlap,
            float tipFold,
            float ageTicks,
            float sideSign,
            boolean renderSolid,
            boolean renderGlow
    ) {
        int id = PlayerCosmeticsManager.clampId(wingId);
        if (id == 0) {
            return;
        }
        float sweep = 0.24f + baseFlap * 0.56f;
        float outerSweep = sweep + tipFold * 0.24f;

        float rx = sideSign * 0.08f;
        float rz = 0.135f;
        float ryTop = -0.46f;
        float ryBot = 0.78f;

        float innerSpan = 0.58f;
        float outerSpan = 0.62f;

        float mx = rx + sideSign * Mth.cos(sweep) * innerSpan;
        float mz = rz + Mth.sin(sweep) * innerSpan;
        float myTop = ryTop - 0.03f;
        float myBot = ryBot + 0.03f;

        float tx = mx + sideSign * Mth.cos(outerSweep) * outerSpan;
        float tz = mz + Mth.sin(outerSweep) * outerSpan;
        float tyTop = myTop - 0.01f;
        float tyBot = myBot + 0.01f;

        if (renderSolid) {
            float[] uv = WING_UV_SCRATCH.get();
            CosmeticWingAtlasMath.getWingUv(id, uv);
            float u0 = uv[0];
            float v0 = uv[1];
            float u1 = uv[2];
            float v1 = uv[3];
            float uMid = (u0 + u1) * 0.5f;

            CosmeticGeometryHelper.emitQuadDoubleSidedUv(pose, vc, light,
                    rx, ryTop, rz,
                    mx, myTop, mz,
                    mx, myBot, mz,
                    rx, ryBot, rz,
                    u0, v0, uMid, v1,
                    255, 255, 255, 255);
            CosmeticGeometryHelper.emitQuadDoubleSidedUv(pose, vc, light,
                    mx, myTop, mz,
                    tx, tyTop, tz,
                    tx, tyBot, tz,
                    mx, myBot, mz,
                    uMid, v0, u1, v1,
                    255, 255, 255, 255);
        }

        if (renderGlow) {
            float[] orbUv = WING_ORB_UV_SCRATCH.get();
            float[] sparkUv = WING_SPARK_UV_SCRATCH.get();
            CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
            int accentCell = switch (id) {
                case 1 -> CosmeticAtlasMath.CELL_HEART;
                case 2 -> CosmeticAtlasMath.CELL_EMBER;
                case 4 -> CosmeticAtlasMath.CELL_RING_RUNE;
                case 5 -> CosmeticAtlasMath.CELL_SNOWFLAKE;
                case 6 -> CosmeticAtlasMath.CELL_LIGHTNING;
                case 8 -> CosmeticAtlasMath.CELL_PETAL;
                case 9 -> CosmeticAtlasMath.CELL_STAR_4PT;
                case 10 -> CosmeticAtlasMath.CELL_CRESCENT;
                default -> CosmeticAtlasMath.CELL_SPARK;
            };
            CosmeticAtlasMath.getCellUv(accentCell, sparkUv);
            int rgb = PlayerCosmeticsManager.getWingDefaultRgb(id);
            int r = (rgb >>> 16) & 0xFF;
            int g = (rgb >>> 8) & 0xFF;
            int b = rgb & 0xFF;
            float tipX = Mth.lerp(0.88f, mx, tx);
            float tipY = Mth.lerp(0.32f, tyTop, tyBot);
            float tipZ = Mth.lerp(0.88f, mz, tz);
            emitWingGlowNode(pose, vc, tipX, tipY, tipZ, 0.052f, ageTicks * 0.05f * sideSign,
                    orbUv, sparkUv, r, g, b, 200);
        }
    }

    static void emitWingGlowNode(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float x, float y, float z,
            float size,
            float roll,
            float[] orbUv,
            float[] sparkUv,
            int r, int g, int b, int a
    ) {
        CosmeticGeometryHelper.emitCameraBillboardQuad(pose, vc, FULL_BRIGHT, x, y, z, size * 1.45f, 0.0f,
                orbUv, r, g, b, Math.min(255, Math.round(a * 0.42f)));
        CosmeticGeometryHelper.emitCameraBillboardQuad(pose, vc, FULL_BRIGHT, x, y, z, size * 0.72f, roll,
                sparkUv, Math.min(255, r + 55), Math.min(255, g + 55), Math.min(255, b + 55), a);
    }
}
