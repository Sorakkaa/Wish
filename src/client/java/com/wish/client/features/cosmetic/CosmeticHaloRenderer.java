package com.wish.client.features.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;

final class CosmeticHaloRenderer {
    private static final ThreadLocal<float[]> HALO_AUX_UV_SCRATCH = ThreadLocal.withInitial(() -> new float[4]);
    private static final ThreadLocal<float[]> HALO_ORB_UV_SCRATCH = ThreadLocal.withInitial(() -> new float[4]);
    private static final ThreadLocal<float[]> HALO_SPARK_UV_SCRATCH = ThreadLocal.withInitial(() -> new float[4]);
    private static final int FULL_BRIGHT = 15728880;
    private static final float TAU = (float) (Math.PI * 2.0);

    private CosmeticHaloRenderer() {
    }

    static void renderHalo(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int haloId,
            float floatY,
            float ageTicks,
            boolean renderSolid,
            boolean renderGlow
    ) {
        float centerY = -0.61f + floatY;
        switch (haloId) {
            case 1 -> renderDemonHornsHalo(pose, vc, floatY, ageTicks, renderSolid, renderGlow);
            case 2 -> renderSolarFlareHalo(pose, vc, centerY, ageTicks, renderSolid, renderGlow);
            case 3 -> renderAngelRingHalo(pose, vc, centerY, ageTicks, renderSolid, renderGlow);
            case 4 -> renderRunicSigilHalo(pose, vc, centerY, ageTicks, renderSolid, renderGlow);
            case 5 -> renderFrostDiademHalo(pose, vc, centerY, ageTicks, renderSolid, renderGlow);
            case 6 -> renderCyberVisorHalo(pose, vc, centerY, ageTicks, renderSolid, renderGlow);
            case 7 -> renderVoidCrownHalo(pose, vc, centerY, ageTicks, renderSolid, renderGlow);
            case 8 -> renderSakuraWreathHalo(pose, vc, centerY, ageTicks, renderSolid, renderGlow);
            case 9 -> renderStarlightAstrolabeHalo(pose, vc, centerY, ageTicks, renderSolid, renderGlow);
            case 10 -> renderEclipseHalo(pose, vc, centerY, ageTicks, renderSolid, renderGlow);
            case 11 -> renderRoundShadesHat(pose, vc, renderSolid);
            case 12 -> renderFrierenFlowerCrownHat(pose, vc, ageTicks, renderSolid, renderGlow);
            default -> {}
        }
    }

    private static void renderFrierenFlowerCrownHat(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float ageTicks,
            boolean renderSolid,
            boolean renderGlow
    ) {

        final float crownY = -0.465f;
        final float crownR = 0.322f;
        final int blossoms = 12;

        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        float[] sparkUv = HALO_SPARK_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        if (renderSolid) {

            emitVolumetricTorus(pose, vc, 0.0f, crownY, 0.0f, crownR, 0.018f, 24, 0.0f, 0.02f, 76, 148, 92, 255);
            emitVolumetricTorus(pose, vc, 0.0f, crownY - 0.014f, 0.0f, crownR - 0.005f, 0.010f, 20, 0.35f, -0.02f, 236, 208, 126, 255);

            for (int i = 0; i < blossoms; i++) {
                float a = (i * TAU) / blossoms;
                float ca = Mth.cos(a);
                float sa = Mth.sin(a);
                float by = crownY - 0.018f + Mth.sin(i * 1.9f) * 0.018f;
                float bx = ca * (crownR + 0.024f);
                float bz = sa * (crownR + 0.024f);

                float tx = -sa;
                float tz = ca;

                float leafX = bx + tx * 0.068f;
                float leafZ = bz + tz * 0.068f;
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                        bx, by + 0.010f, bz, 0.014f,
                        leafX, by + 0.018f, leafZ, 0.005f,
                        72, 158, 94, 255);

                boolean lightVariant = (i & 1) == 1;
                int pr = lightVariant ? 168 : 92;
                int pg = lightVariant ? 232 : 196;
                int pb = 255;
                float petalLen = lightVariant ? 0.078f : 0.092f;
                float petalW = 0.032f;

                for (int p = 0; p < 5; p++) {
                    float pa = (p * TAU) / 5.0f + i * 0.42f;
                    float cp = Mth.cos(pa);
                    float sp = Mth.sin(pa);
                    float dx = tx * cp + ca * 0.30f;
                    float dy = sp;
                    float dz = tz * cp + sa * 0.30f;
                    float sideX = -tx * sp;
                    float sideY = cp;
                    float sideZ = -tz * sp;

                    float midX = bx + dx * (petalLen * 0.55f);
                    float midY = by + dy * (petalLen * 0.55f);
                    float midZ = bz + dz * (petalLen * 0.55f);
                    float tipX = bx + dx * petalLen;
                    float tipY = by + dy * petalLen;
                    float tipZ = bz + dz * petalLen;

                    CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, FULL_BRIGHT,
                            bx, by, bz,
                            midX + sideX * petalW, midY + sideY * petalW, midZ + sideZ * petalW,
                            tipX, tipY, tipZ,
                            midX - sideX * petalW, midY - sideY * petalW, midZ - sideZ * petalW,
                            pr, pg, pb, 252);
                }

                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                        bx - ca * 0.006f, by, bz - sa * 0.006f, 0.022f,
                        bx + ca * 0.020f, by - 0.004f, bz + sa * 0.020f, 0.012f,
                        255, 228, 126, 255);
            }
        }

        if (renderGlow) {
            for (int i = 0; i < blossoms; i += 2) {
                float a = (i * TAU) / blossoms;
                float bx = Mth.cos(a) * (crownR + 0.044f);
                float by = crownY - 0.020f + Mth.sin(i * 1.9f) * 0.018f;
                float bz = Mth.sin(a) * (crownR + 0.044f);
                float pulse = 0.042f + 0.014f * Mth.sin(ageTicks * 0.16f + i * 1.3f);
                emitGlowBillboard(pose, vc, bx, by, bz, pulse, ageTicks * 0.04f + i,
                        orbUv, sparkUv, 132, 214, 255, 195);
            }
        }
    }

    private static void renderRoundShadesHat(PoseStack.Pose pose, VertexConsumer vc, boolean renderSolid) {
        if (!renderSolid) {
            return;
        }

        final float lensR = 0.106f;
        final float lensOffsetX = 0.126f;
        final float centerY = -0.562f;
        final float centerZ = -0.278f;
        final float tiltRad = (float) Math.toRadians(24.0);
        final float cosT = Mth.cos(tiltRad);
        final float sinT = Mth.sin(tiltRad);

        final float upY = -cosT;
        final float upZ = sinT;
        final float normY = -sinT;
        final float normZ = -cosT;
        final int segments = 24;
        final float rimTubeR = 0.0105f;

        for (int side = -1; side <= 1; side += 2) {
            float lcx = side * lensOffsetX;

            float prevX = 0.0f, prevY = 0.0f, prevZ = 0.0f;
            for (int i = 0; i <= segments; i++) {
                float a = (i * TAU) / segments;
                float ca = Mth.cos(a);
                float sa = Mth.sin(a);
                float px = lcx + ca * lensR;
                float py = centerY + sa * lensR * upY;
                float pz = centerZ + sa * lensR * upZ;

                if (i > 0) {

                    int rimTone = sa > 0.25f ? 52 : 34;
                    CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                            prevX, prevY, prevZ, rimTubeR,
                            px, py, pz, rimTubeR,
                            rimTone, rimTone - 2, rimTone + 8, 255);

                    float inPrevX = Mth.lerp(0.94f, lcx, prevX);
                    float inPrevY = Mth.lerp(0.94f, centerY, prevY);
                    float inPrevZ = Mth.lerp(0.94f, centerZ, prevZ);
                    float inCurrX = Mth.lerp(0.94f, lcx, px);
                    float inCurrY = Mth.lerp(0.94f, centerY, py);
                    float inCurrZ = Mth.lerp(0.94f, centerZ, pz);

                    int lensTone = sa > 0.0f ? 32 : 48;
                    CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, FULL_BRIGHT,
                            lcx, centerY, centerZ,
                            lcx, centerY, centerZ,
                            inCurrX, inCurrY, inCurrZ,
                            inPrevX, inPrevY, inPrevZ,
                            lensTone + 10, lensTone, lensTone + 14, 232);
                }
                prevX = px;
                prevY = py;
                prevZ = pz;
            }

            float gOff = 0.0045f;
            float gx0 = lcx - 0.058f, gy0 = centerY + 0.048f * upY + normY * gOff, gz0 = centerZ + 0.048f * upZ + normZ * gOff;
            float gx1 = lcx - 0.028f, gy1 = centerY + 0.068f * upY + normY * gOff, gz1 = centerZ + 0.068f * upZ + normZ * gOff;
            float gx2 = lcx + 0.022f, gy2 = centerY + 0.012f * upY + normY * gOff, gz2 = centerZ + 0.012f * upZ + normZ * gOff;
            float gx3 = lcx - 0.008f, gy3 = centerY - 0.008f * upY + normY * gOff, gz3 = centerZ - 0.008f * upZ + normZ * gOff;
            CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, FULL_BRIGHT,
                    gx0, gy0, gz0, gx1, gy1, gz1, gx2, gy2, gz2, gx3, gy3, gz3,
                    215, 205, 230, 86);

            float padX = side * (lensOffsetX - lensR + 0.014f);
            float padY = centerY - 0.028f * upY - normY * 0.018f;
            float padZ = centerZ - 0.028f * upZ - normZ * 0.018f;
            CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                    padX, padY + 0.013f * upY, padZ + 0.013f * upZ, 0.0055f,
                    padX, padY - 0.013f * upY, padZ - 0.013f * upZ, 0.0055f,
                    210, 210, 222, 155);

            float hingeInX = side * (lensOffsetX + lensR);
            float hingeOutX = side * 0.256f;
            float hingeY = centerY + 0.006f * upY;
            float hingeZ = centerZ + 0.006f * upZ;

            float armBendX = side * 0.296f;
            float armBendY = centerY + 0.012f;
            float armBendZ = -0.210f;

            float armMidX = side * 0.296f;
            float armMidY = -0.500f;
            float armMidZ = 0.140f;

            float tipStartX = side * 0.296f;
            float tipStartY = -0.476f;
            float tipStartZ = 0.220f;

            float tipEndX = side * 0.290f;
            float tipEndY = -0.398f;
            float tipEndZ = 0.264f;

            CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                    hingeInX, hingeY, hingeZ, 0.0092f,
                    hingeOutX, hingeY, hingeZ, 0.0092f,
                    38, 36, 46, 255);
            CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                    hingeOutX, hingeY, hingeZ, 0.0072f,
                    armBendX, armBendY, armBendZ, 0.0068f,
                    38, 36, 46, 255);
            CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                    armBendX, armBendY, armBendZ, 0.0065f,
                    armMidX, armMidY, armMidZ, 0.0065f,
                    44, 42, 52, 255);
            CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                    armMidX, armMidY, armMidZ, 0.0085f,
                    tipStartX, tipStartY, tipStartZ, 0.0105f,
                    30, 28, 38, 255);
            CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                    tipStartX, tipStartY, tipStartZ, 0.0105f,
                    tipEndX, tipEndY, tipEndZ, 0.0082f,
                    26, 24, 32, 255);
        }

        float bx0 = -(lensOffsetX - lensR);
        float bx1 = -0.010f;
        float bx2 = 0.010f;
        float bx3 = (lensOffsetX - lensR);
        float byBase = centerY + 0.014f * upY;
        float bzBase = centerZ + 0.014f * upZ;
        float byArch = centerY + 0.036f * upY;
        float bzArch = centerZ + 0.036f * upZ;

        CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                bx0, byBase, bzBase, 0.0082f,
                bx1, byArch, bzArch, 0.0082f,
                46, 44, 56, 255);
        CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                bx1, byArch, bzArch, 0.0082f,
                bx2, byArch, bzArch, 0.0082f,
                56, 54, 68, 255);
        CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                bx2, byArch, bzArch, 0.0082f,
                bx3, byBase, bzBase, 0.0082f,
                46, 44, 56, 255);
    }

    private static void renderAngelRingHalo(PoseStack.Pose pose, VertexConsumer vc, float centerY, float ageTicks, boolean renderSolid, boolean renderGlow) {
        float spin = ageTicks * 0.025f;
        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        float[] sparkUv = HALO_SPARK_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        if (renderSolid) {
            emitVolumetricTorus(pose, vc, 0.0f, centerY, 0.0f, 0.27f, 0.020f, 24, spin, 0.08f, 255, 232, 115, 250);
            for (int i = 0; i < 4; i++) {
                float a = spin + (i * TAU) / 4.0f;
                float rx = Mth.cos(a) * 0.28f;
                float rz = Mth.sin(a) * 0.28f;
                float ry = centerY + Mth.sin(a) * 0.28f * Mth.sin(0.08f);
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                        rx, ry, rz, 0.011f,
                        Mth.cos(a) * 0.37f, ry - 0.015f, Mth.sin(a) * 0.37f, 0.001f,
                        255, 245, 165, 235);
            }
        }
        if (renderGlow) {
            emitGlowTorusAura(pose, vc, 0.0f, centerY, 0.0f, 0.27f, 0.020f, 24, spin, 0.08f, 255, 246, 175, 165);
            for (int i = 0; i < 8; i++) {
                float a = spin * 1.4f + (i * TAU) / 8.0f;
                float mx = Mth.cos(a) * 0.34f;
                float mz = Mth.sin(a) * 0.34f;
                float my = centerY - 0.025f + Mth.sin(ageTicks * 0.16f + i * 0.9f) * 0.030f;
                emitGlowBillboard(pose, vc, mx, my, mz, 0.052f, ageTicks * 0.05f + i, orbUv, sparkUv, 255, 242, 155, 245);
            }
        }
    }

    private static void renderVoidCrownHalo(PoseStack.Pose pose, VertexConsumer vc, float centerY, float ageTicks, boolean renderSolid, boolean renderGlow) {
        float spin = ageTicks * 0.028f;
        float crownY = centerY + 0.04f;
        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        float[] sparkUv = HALO_SPARK_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        if (renderSolid) {
            emitVolumetricTorus(pose, vc, 0.0f, crownY, 0.0f, 0.23f, 0.024f, 16, spin, 0.0f, 52, 18, 92, 255);
        }
        if (renderGlow) {
            emitGlowTorusAura(pose, vc, 0.0f, crownY, 0.0f, 0.23f, 0.024f, 16, spin, 0.0f, 185, 86, 255, 165);
        }

        int peaks = 8;
        for (int i = 0; i < peaks; i++) {
            float a = spin + (i * TAU) / peaks;
            float bx = Mth.cos(a) * 0.23f;
            float bz = Mth.sin(a) * 0.23f;
            boolean mainPeak = (i % 2 == 0);
            float height = mainPeak ? 0.17f : 0.10f;
            float tiltOut = mainPeak ? 0.26f : 0.245f;
            float tx = Mth.cos(a) * tiltOut;
            float tz = Mth.sin(a) * tiltOut;

            if (renderSolid) {
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                        bx, crownY, bz, mainPeak ? 0.024f : 0.017f,
                        tx, crownY - height, tz, 0.002f,
                        mainPeak ? 175 : 132, mainPeak ? 86 : 62, mainPeak ? 255 : 225, 255);
            }
            if (renderGlow) {
                float gemFloat = Mth.sin(ageTicks * 0.14f + i) * 0.015f;
                float gemSize = mainPeak ? 0.056f : 0.038f;
                emitGlowBillboard(pose, vc, tx, crownY - height - 0.040f + gemFloat, tz,
                        gemSize, spin * 2.0f + i, orbUv, sparkUv, 220, 145, 255, mainPeak ? 240 : 190);
            }
        }

        if (renderGlow) {
            for (int i = 0; i < 6; i++) {
                float a = -spin * 1.5f + (i * TAU) / 6.0f;
                float ox = Mth.cos(a) * 0.34f;
                float oz = Mth.sin(a) * 0.34f;
                float oy = crownY - 0.08f + Mth.sin(ageTicks * 0.18f + i * 1.2f) * 0.04f;
                emitGlowBillboard(pose, vc, ox, oy, oz, 0.044f, ageTicks * 0.07f + i, orbUv, sparkUv, 195, 95, 255, 215);
            }
        }
    }

    private static void renderStarlightAstrolabeHalo(PoseStack.Pose pose, VertexConsumer vc, float centerY, float ageTicks, boolean renderSolid, boolean renderGlow) {
        float spinA = ageTicks * 0.032f;
        float spinB = -ageTicks * 0.026f;
        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        float[] sparkUv = HALO_SPARK_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        if (renderSolid) {
            emitVolumetricTorus(pose, vc, 0.0f, centerY, 0.0f, 0.30f, 0.015f, 24, spinA, 0.44f, 242, 247, 255, 250);
            emitVolumetricTorus(pose, vc, 0.0f, centerY, 0.0f, 0.25f, 0.014f, 24, spinB, -0.46f, 210, 226, 252, 245);
            emitVolumetricTorus(pose, vc, 0.0f, centerY, 0.0f, 0.20f, 0.011f, 20, spinA * 1.4f, 0.16f, 248, 252, 255, 242);
        }
        if (renderGlow) {
            emitGlowTorusAura(pose, vc, 0.0f, centerY, 0.0f, 0.30f, 0.015f, 24, spinA, 0.28f, 232, 242, 255, 165);
            emitGlowTorusAura(pose, vc, 0.0f, centerY, 0.0f, 0.25f, 0.014f, 24, spinB, -0.32f, 205, 222, 250, 152);

            emitGlowBillboard(pose, vc, 0.0f, centerY - 0.02f, 0.0f, 0.088f, ageTicks * 0.04f, orbUv, sparkUv, 245, 250, 255, 255);

            int starCount = 10;
            for (int i = 0; i < starCount; i++) {
                float a = spinA * 1.4f + (i * TAU) / starCount;
                float ringR = (i % 2 == 0) ? 0.36f : 0.28f;
                float rx = Mth.cos(a) * ringR;
                float rz = Mth.sin(a) * ringR;
                float ry = centerY + Mth.sin(a + spinB) * 0.09f;
                float pulse = 0.056f + 0.020f * Mth.sin(ageTicks * 0.22f + i * 1.3f);
                emitGlowBillboard(pose, vc, rx, ry, rz, pulse, ageTicks * 0.08f + i, orbUv, sparkUv, 235, 245, 255, 250);
            }
        }
    }

    private static void renderSakuraWreathHalo(PoseStack.Pose pose, VertexConsumer vc, float centerY, float ageTicks, boolean renderSolid, boolean renderGlow) {
        float spin = ageTicks * 0.016f;
        float wreathY = centerY + 0.03f;
        float[] petalUv = HALO_AUX_UV_SCRATCH.get();
        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_PETAL, petalUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);

        if (renderSolid) {
            emitVolumetricTorus(pose, vc, 0.0f, wreathY, 0.0f, 0.26f, 0.018f, 20, spin, 0.05f, 130, 82, 95, 255);
        }
        if (renderGlow) {
            emitGlowTorusAura(pose, vc, 0.0f, wreathY, 0.0f, 0.26f, 0.018f, 20, spin, 0.05f, 255, 165, 215, 165);
        }

        int flowerCount = 8;
        for (int f = 0; f < flowerCount; f++) {
            float a = spin + (f * TAU) / flowerCount;
            float fx = Mth.cos(a) * 0.265f;
            float fz = Mth.sin(a) * 0.265f;
            float fy = wreathY + Mth.sin(a) * 0.05f * 0.265f - 0.015f;

            if (renderSolid) {
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                        fx, fy + 0.01f, fz, 0.014f, fx, fy - 0.012f, fz, 0.014f, 255, 225, 130, 255);

                for (int p = 0; p < 5; p++) {
                    float pa = a + (p * TAU) / 5.0f;
                    float px = fx + Mth.cos(pa) * 0.052f;
                    float pz = fz + Mth.sin(pa) * 0.052f;
                    float py = fy - 0.014f;
                    float sideX = -Mth.sin(pa) * 0.026f;
                    float sideZ = Mth.cos(pa) * 0.026f;

                    CosmeticGeometryHelper.emitQuadDoubleSided(pose, vc, FULL_BRIGHT,
                            fx, fy, fz,
                            px - sideX, py, pz - sideZ,
                            px * 1.02f - fx * 0.02f, py - 0.008f, pz * 1.02f - fz * 0.02f,
                            px + sideX, py, pz + sideZ,
                            petalUv, 255, 155, 200, 245);
                }
            }
            if (renderGlow) {
                CosmeticGeometryHelper.emitCameraBillboardQuad(pose, vc, FULL_BRIGHT,
                        fx, fy - 0.012f, fz, 0.078f, 0.0f, orbUv, 255, 185, 225, 195);
            }
        }

        if (renderGlow) {
            for (int i = 0; i < 8; i++) {
                float a = -spin * 1.4f + (i * TAU) / 8.0f;
                float pr = 0.34f + 0.04f * Mth.sin(ageTicks * 0.11f + i);
                float py = wreathY - 0.04f + Mth.sin(ageTicks * 0.15f + i * 1.3f) * 0.045f;
                emitGlowBillboard(pose, vc, Mth.cos(a) * pr, py, Mth.sin(a) * pr,
                        0.046f, ageTicks * 0.06f + i, orbUv, petalUv, 255, 175, 215, 215);
            }
        }
    }

    private static void renderRunicSigilHalo(PoseStack.Pose pose, VertexConsumer vc, float centerY, float ageTicks, boolean renderSolid, boolean renderGlow) {
        float spin = ageTicks * 0.042f;
        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        float[] sparkUv = HALO_SPARK_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        if (renderSolid) {
            emitVolumetricTorus(pose, vc, 0.0f, centerY, 0.0f, 0.34f, 0.014f, 24, spin, 0.0f, 46, 242, 157, 248);
            emitVolumetricTorus(pose, vc, 0.0f, centerY, 0.0f, 0.22f, 0.011f, 24, -spin, 0.0f, 130, 255, 200, 240);

            for (int i = 0; i < 8; i++) {
                float a0 = spin + (i * TAU) / 8.0f;
                float a1 = spin + ((i + 3) * TAU) / 8.0f;
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                        Mth.cos(a0) * 0.33f, centerY, Mth.sin(a0) * 0.33f, 0.007f,
                        Mth.cos(a1) * 0.33f, centerY, Mth.sin(a1) * 0.33f, 0.007f,
                        95, 252, 185, 238);
            }
        }

        if (renderGlow) {
            emitGlowTorusAura(pose, vc, 0.0f, centerY, 0.0f, 0.34f, 0.014f, 24, spin, 0.0f, 65, 250, 175, 165);
            emitGlowTorusAura(pose, vc, 0.0f, centerY, 0.0f, 0.22f, 0.011f, 24, -spin, 0.0f, 130, 255, 205, 155);
        }

        for (int c = 0; c < 4; c++) {
            float ca = spin * 1.25f + (c * TAU) / 4.0f;
            float cx = Mth.cos(ca) * 0.40f;
            float cz = Mth.sin(ca) * 0.40f;
            float cy = centerY + Mth.sin(ageTicks * 0.18f + c) * 0.025f;
            if (renderSolid) {
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT, cx, cy, cz, 0.024f, cx, cy - 0.045f, cz, 0.001f, 46, 242, 157, 255);
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT, cx, cy, cz, 0.024f, cx, cy + 0.045f, cz, 0.001f, 165, 255, 215, 255);
            }
            if (renderGlow) {
                CosmeticGeometryHelper.emitCameraBillboardQuad(pose, vc, FULL_BRIGHT,
                        cx, cy, cz, 0.072f, 0.0f, orbUv, 82, 255, 185, 130);
            }
        }
        if (renderGlow) {
            for (int i = 0; i < 8; i++) {
                float a = -spin * 1.3f + (i * TAU) / 8.0f;
                float sy = centerY + Mth.sin(ageTicks * 0.20f + i) * 0.032f;
                emitGlowBillboard(pose, vc, Mth.cos(a) * 0.39f, sy, Mth.sin(a) * 0.39f,
                        0.040f, ageTicks * 0.09f + i, orbUv, sparkUv, 110, 255, 198, 215);
            }
        }
    }

    private static void renderSolarFlareHalo(PoseStack.Pose pose, VertexConsumer vc, float centerY, float ageTicks, boolean renderSolid, boolean renderGlow) {
        float spin = ageTicks * 0.030f;
        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        float[] sparkUv = HALO_SPARK_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        if (renderSolid) {
            emitVolumetricTorus(pose, vc, 0.0f, centerY, 0.0f, 0.28f, 0.019f, 24, spin, 0.06f, 255, 172, 32, 252);
            emitVolumetricTorus(pose, vc, 0.0f, centerY - 0.02f, 0.0f, 0.21f, 0.012f, 20, -spin, -0.06f, 255, 224, 96, 245);
        }
        if (renderGlow) {
            emitGlowTorusAura(pose, vc, 0.0f, centerY, 0.0f, 0.28f, 0.019f, 24, spin, 0.06f, 255, 162, 42, 168);
        }

        int rays = 12;
        for (int i = 0; i < rays; i++) {
            boolean major = (i % 2 == 0);
            float a = spin + (i * TAU) / rays;
            float rx = Mth.cos(a) * 0.28f;
            float rz = Mth.sin(a) * 0.28f;
            float ry = centerY + Mth.sin(a) * 0.28f * Mth.sin(0.06f);
            float outR = major ? 0.49f : 0.38f;
            float tx = Mth.cos(a) * outR;
            float tz = Mth.sin(a) * outR;
            float ty = ry - (major ? 0.11f : 0.04f);

            if (renderSolid) {
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                        rx, ry, rz, major ? 0.016f : 0.011f,
                        tx, ty, tz, 0.002f,
                        255, major ? 215 : 148, major ? 76 : 28, 255);
            }
            if (renderGlow && major) {
                emitGlowBillboard(pose, vc, tx, ty, tz, 0.046f, ageTicks * 0.08f + i, orbUv, sparkUv, 255, 205, 78, 220);
            }
        }
    }

    private static void renderFrostDiademHalo(PoseStack.Pose pose, VertexConsumer vc, float centerY, float ageTicks, boolean renderSolid, boolean renderGlow) {
        float spin = ageTicks * 0.022f;
        float diademY = centerY + 0.03f;
        float[] snowUv = HALO_AUX_UV_SCRATCH.get();
        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SNOWFLAKE, snowUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);

        if (renderSolid) {
            emitVolumetricTorus(pose, vc, 0.0f, diademY, 0.0f, 0.25f, 0.017f, 20, spin, 0.0f, 155, 232, 255, 252);
        }
        if (renderGlow) {
            emitGlowTorusAura(pose, vc, 0.0f, diademY, 0.0f, 0.25f, 0.017f, 20, spin, 0.0f, 175, 245, 255, 162);
        }

        int spires = 6;
        for (int i = 0; i < spires; i++) {
            float a = spin + (i * TAU) / spires;
            float bx = Mth.cos(a) * 0.25f;
            float bz = Mth.sin(a) * 0.25f;
            boolean tall = (i % 2 == 0);
            float h = tall ? 0.16f : 0.10f;
            float tx = Mth.cos(a) * 0.28f;
            float tz = Mth.sin(a) * 0.28f;

            if (renderSolid) {
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                        bx, diademY, bz, tall ? 0.020f : 0.015f,
                        tx, diademY - h, tz, 0.002f,
                        tall ? 210 : 145, 246, 255, 255);
            }
            if (renderGlow) {
                emitGlowBillboard(pose, vc, tx, diademY - h - 0.03f, tz,
                        tall ? 0.052f : 0.038f, ageTicks * 0.05f + i, orbUv, snowUv, 195, 248, 255, 225);
            }
        }
    }

    private static void renderDemonHornsHalo(PoseStack.Pose pose, VertexConsumer vc, float floatY, float ageTicks, boolean renderSolid, boolean renderGlow) {
        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        float[] sparkUv = HALO_SPARK_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        float hornSpin = ageTicks * 0.035f;
        float ringY = -0.66f + floatY;
        if (renderSolid) {
            emitVolumetricTorus(pose, vc, 0.0f, ringY, 0.06f, 0.20f, 0.011f, 20, hornSpin, -0.18f, 220, 28, 72, 240);
        }
        if (renderGlow) {
            emitGlowTorusAura(pose, vc, 0.0f, ringY, 0.06f, 0.20f, 0.011f, 20, hornSpin, -0.18f, 255, 58, 110, 172);
        }

        for (int s = -1; s <= 1; s += 2) {
            float sx = s;
            float p0x = sx * 0.20f, p0y = -0.44f + floatY, p0z = -0.14f;
            float p1x = sx * 0.29f, p1y = -0.57f + floatY, p1z = -0.09f;
            float p2x = sx * 0.34f, p2y = -0.71f + floatY, p2z = 0.01f;
            float p3x = sx * 0.30f, p3y = -0.84f + floatY, p3z = 0.13f;
            float p4x = sx * 0.23f, p4y = -0.92f + floatY, p4z = 0.21f;

            if (renderSolid) {
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT, p0x, p0y, p0z, 0.042f, p1x, p1y, p1z, 0.033f, 52, 10, 20, 255);
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT, p1x, p1y, p1z, 0.033f, p2x, p2y, p2z, 0.023f, 118, 16, 38, 255);
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT, p2x, p2y, p2z, 0.023f, p3x, p3y, p3z, 0.013f, 208, 28, 72, 255);
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT, p3x, p3y, p3z, 0.013f, p4x, p4y, p4z, 0.002f, 255, 76, 128, 255);
            }
            if (renderGlow) {
                float pulse = 0.055f + 0.014f * Mth.sin(ageTicks * 0.22f + s);
                emitGlowBillboard(pose, vc, p4x, p4y, p4z, pulse, ageTicks * 0.07f * sx, orbUv, sparkUv, 255, 68, 120, 235);
                emitGlowBillboard(pose, vc, p2x, p2y, p2z, 0.065f, 0.0f, orbUv, orbUv, 255, 42, 92, 115);
            }
        }
    }

    private static void renderCyberVisorHalo(PoseStack.Pose pose, VertexConsumer vc, float centerY, float ageTicks, boolean renderSolid, boolean renderGlow) {
        float spin = ageTicks * 0.045f;
        float[] bladeUv = HALO_AUX_UV_SCRATCH.get();
        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        float[] sparkUv = HALO_SPARK_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_HALO_BAND, bladeUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        if (renderSolid) {
            emitVolumetricTorus(pose, vc, 0.0f, centerY, 0.0f, 0.32f, 0.015f, 6, spin, 0.42f, 77, 136, 255, 252);
            emitVolumetricTorus(pose, vc, 0.0f, centerY - 0.02f, 0.0f, 0.26f, 0.012f, 6, -spin * 1.2f, -0.42f, 145, 200, 255, 245);
        }
        if (renderGlow) {
            emitGlowTorusAura(pose, vc, 0.0f, centerY, 0.0f, 0.32f, 0.015f, 6, spin, 0.42f, 92, 158, 255, 172);
            emitGlowTorusAura(pose, vc, 0.0f, centerY - 0.02f, 0.0f, 0.26f, 0.012f, 6, -spin * 1.2f, -0.42f, 145, 205, 255, 155);
        }

        for (int i = 0; i < 4; i++) {
            float a = -spin + (i * TAU) / 4.0f;
            float rx = Mth.cos(a) * 0.37f;
            float rz = Mth.sin(a) * 0.37f;
            float ry = centerY + Mth.sin(a) * 0.05f;
            float tx = Mth.cos(a + 0.35f) * 0.37f;
            float tz = Mth.sin(a + 0.35f) * 0.37f;
            if (renderSolid) {
                CosmeticGeometryHelper.emit3DBoneSegment(pose, vc, FULL_BRIGHT,
                        rx, ry, rz, 0.012f, tx, ry - 0.025f, tz, 0.004f,
                        (i % 2 == 0) ? 77 : 145, (i % 2 == 0) ? 136 : 200, 255, 255);
            }
            if (renderGlow) {
                emitGlowBillboard(pose, vc, rx, ry, rz, 0.044f, ageTicks * 0.09f + i, orbUv, sparkUv,
                        (i % 2 == 0) ? 95 : 165, (i % 2 == 0) ? 155 : 215, 255, 225);
            }
        }
    }

    private static void renderEclipseHalo(PoseStack.Pose pose, VertexConsumer vc, float centerY, float ageTicks, boolean renderSolid, boolean renderGlow) {
        float spin = ageTicks * 0.028f;
        float[] crescentUv = HALO_AUX_UV_SCRATCH.get();
        float[] orbUv = HALO_ORB_UV_SCRATCH.get();
        float[] sparkUv = HALO_SPARK_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_CRESCENT, crescentUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        if (renderSolid) {
            emitVolumetricTorus(pose, vc, 0.0f, centerY, 0.0f, 0.29f, 0.020f, 24, spin, 0.10f, 22, 18, 30, 255);
            emitVolumetricTorus(pose, vc, 0.0f, centerY - 0.02f, 0.0f, 0.33f, 0.010f, 24, -spin * 1.2f, -0.14f, 138, 128, 172, 248);
            CosmeticGeometryHelper.emitCameraBillboardQuad(pose, vc, FULL_BRIGHT,
                    0.0f, centerY - 0.14f, 0.0f, 0.115f, spin * 0.5f, crescentUv, 152, 142, 186, 255);
        }
        if (renderGlow) {
            emitGlowTorusAura(pose, vc, 0.0f, centerY, 0.0f, 0.29f, 0.020f, 24, spin, 0.10f, 96, 86, 130, 165);
            emitGlowTorusAura(pose, vc, 0.0f, centerY - 0.02f, 0.0f, 0.33f, 0.010f, 24, -spin * 1.2f, -0.14f, 152, 142, 186, 150);
            emitGlowBillboard(pose, vc, 0.0f, centerY - 0.14f, 0.0f, 0.095f, 0.0f, orbUv, crescentUv, 145, 135, 182, 215);
        }

        for (int i = 0; i < 6; i++) {
            float a = spin * 1.5f + (i * TAU) / 6.0f;
            float rx = Mth.cos(a) * 0.37f;
            float rz = Mth.sin(a) * 0.37f;
            float ry = centerY - 0.02f + Mth.sin(ageTicks * 0.14f + i) * 0.032f;
            boolean silver = (i % 2 == 0);
            if (renderSolid) {
                CosmeticGeometryHelper.emitCameraBillboardQuad(pose, vc, FULL_BRIGHT, rx, ry, rz,
                        0.048f, ageTicks * 0.06f + i, crescentUv,
                        silver ? 152 : 42, silver ? 142 : 36, silver ? 186 : 58, 245);
            }
            if (renderGlow) {
                emitGlowBillboard(pose, vc, rx, ry, rz, 0.046f, ageTicks * 0.08f + i, orbUv, sparkUv,
                        silver ? 168 : 96, silver ? 158 : 86, silver ? 202 : 130, 210);
            }
        }
    }

    private static void emitGlowTorusAura(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float cx, float cy, float cz,
            float majorR,
            float baseTubeR,
            int segments,
            float spinRad,
            float tiltRad,
            int r, int g, int b, int alpha
    ) {
        emitVolumetricTorus(pose, vc, cx, cy, cz, majorR, baseTubeR * 2.1f, segments, spinRad, tiltRad, r, g, b, alpha);
        emitVolumetricTorus(pose, vc, cx, cy, cz, majorR, baseTubeR * 3.3f, segments, spinRad, tiltRad,
                r, g, b, Math.max(40, Math.round(alpha * 0.48f)));
    }

    static void emitGlowBillboard(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float x, float y, float z,
            float halfSize,
            float rollRad,
            float[] orbUv,
            float[] spriteUv,
            int r, int g, int b, int alpha
    ) {
        CosmeticGeometryHelper.emitCameraBillboardQuad(
                pose, vc, FULL_BRIGHT, x, y, z, halfSize * 2.15f, 0.0f,
                orbUv, r, g, b, Math.min(255, Math.round(alpha * 0.65f)));
        CosmeticGeometryHelper.emitCameraBillboardQuad(
                pose, vc, FULL_BRIGHT, x, y, z, halfSize * 1.15f, rollRad,
                spriteUv, Math.min(255, r + 45), Math.min(255, g + 45), Math.min(255, b + 45), Math.min(255, alpha + 20));
    }

    static void emitVolumetricTorus(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float cx, float cy, float cz,
            float majorR,
            float tubeR,
            int segments,
            float spinRad,
            float tiltRad,
            int r, int g, int b, int a
    ) {
        float prevTiltY = 0f;
        float prevOutX = 0f, prevOutZ = 0f, prevInX = 0f, prevInZ = 0f;
        for (int i = 0; i <= segments; i++) {
            float theta = spinRad + (i * TAU) / segments;
            float c = Mth.cos(theta);
            float s = Mth.sin(theta);
            float tiltY = cy + s * majorR * Mth.sin(tiltRad);

            float outR = majorR + tubeR;
            float inR = majorR - tubeR;
            float outX = cx + c * outR;
            float outZ = cz + s * outR;
            float inX = cx + c * inR;
            float inZ = cz + s * inR;

            if (i > 0) {
                CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, FULL_BRIGHT,
                        prevOutX, prevTiltY - tubeR, prevOutZ,
                        outX, tiltY - tubeR, outZ,
                        inX, tiltY - tubeR, inZ,
                        prevInX, prevTiltY - tubeR, prevInZ,
                        r, g, b, a);
                CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, FULL_BRIGHT,
                        prevInX, prevTiltY + tubeR, prevInZ,
                        inX, tiltY + tubeR, inZ,
                        outX, tiltY + tubeR, outZ,
                        prevOutX, prevTiltY + tubeR, prevOutZ,
                        Math.max(10, Math.round(r * 0.72f)), Math.max(10, Math.round(g * 0.72f)), Math.max(10, Math.round(b * 0.72f)), a);
                CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, FULL_BRIGHT,
                        prevOutX, prevTiltY + tubeR, prevOutZ,
                        outX, tiltY + tubeR, outZ,
                        outX, tiltY - tubeR, outZ,
                        prevOutX, prevTiltY - tubeR, prevOutZ,
                        Math.max(10, Math.round(r * 0.90f)), Math.max(10, Math.round(g * 0.90f)), Math.max(10, Math.round(b * 0.90f)), a);
                CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, FULL_BRIGHT,
                        prevInX, prevTiltY - tubeR, prevInZ,
                        inX, tiltY - tubeR, inZ,
                        inX, tiltY + tubeR, inZ,
                        prevInX, prevTiltY + tubeR, prevInZ,
                        Math.max(10, Math.round(r * 0.85f)), Math.max(10, Math.round(g * 0.85f)), Math.max(10, Math.round(b * 0.85f)), a);
            }
            prevTiltY = tiltY;
            prevOutX = outX;
            prevOutZ = outZ;
            prevInX = inX;
            prevInZ = inZ;
        }
    }
}
