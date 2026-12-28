package com.wish.client.features.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;

final class CosmeticHaloParticleRenderer {
    private static final ThreadLocal<float[]> HP_UV_SCRATCH = ThreadLocal.withInitial(() -> new float[4]);
    private static final ThreadLocal<float[]> HP_ORB_UV_SCRATCH = ThreadLocal.withInitial(() -> new float[4]);
    private static final ThreadLocal<float[]> HP_SPARK_UV_SCRATCH = ThreadLocal.withInitial(() -> new float[4]);
    private static final ThreadLocal<float[]> HP_POS_SCRATCH = ThreadLocal.withInitial(() -> new float[4]);
    private static final int FULL_BRIGHT = 15728880;

    private CosmeticHaloParticleRenderer() {
    }

    static void renderHalo(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int haloId,
            float floatY,
            float ageTicks
    ) {
        CosmeticHaloRenderer.renderHalo(pose, vc, haloId, floatY, ageTicks, true, true);
    }

    static void renderHaloSolid(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int haloId,
            float floatY,
            float ageTicks
    ) {
        CosmeticHaloRenderer.renderHalo(pose, vc, haloId, floatY, ageTicks, true, false);
    }

    static void renderHaloGlow(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int haloId,
            float floatY,
            float ageTicks
    ) {
        CosmeticHaloRenderer.renderHalo(pose, vc, haloId, floatY, ageTicks, false, true);
    }

    static void renderParticles(
            PoseStack.Pose pose,
            VertexConsumer vc,
            int particleId,
            float ageTicks
    ) {
        int clampedParticle = PlayerCosmeticsManager.clampId(particleId);
        if (clampedParticle == PlayerCosmeticsManager.PARTICLE_SILK_THREADS_ID) {
            renderSilkThreadParticles(pose, vc, ageTicks);
            return;
        }
        if (clampedParticle == PlayerCosmeticsManager.PARTICLE_FRIEREN_HEXES_ID) {
            renderFrierenDefenseHexParticles(pose, vc, ageTicks);
            return;
        }
        float[] uv = HP_UV_SCRATCH.get();
        float[] orbUv = HP_ORB_UV_SCRATCH.get();
        float[] sparkUv = HP_SPARK_UV_SCRATCH.get();
        float[] posAlpha = HP_POS_SCRATCH.get();
        int cell = switch (particleId) {
            case 1 -> CosmeticAtlasMath.CELL_HEART;
            case 2 -> CosmeticAtlasMath.CELL_EMBER;
            case 3 -> CosmeticAtlasMath.CELL_NOTE;
            case 4 -> CosmeticAtlasMath.CELL_DIAMOND;
            case 5 -> CosmeticAtlasMath.CELL_SNOWFLAKE;
            case 6 -> CosmeticAtlasMath.CELL_LIGHTNING;
            case 7 -> CosmeticAtlasMath.CELL_RING_RUNE;
            case 8 -> CosmeticAtlasMath.CELL_PETAL;
            case 9 -> CosmeticAtlasMath.CELL_STAR_4PT;
            case 10 -> CosmeticAtlasMath.CELL_CRESCENT;
            default -> CosmeticAtlasMath.CELL_ORB;
        };
        CosmeticAtlasMath.getCellUv(cell, uv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        int count = switch (particleId) {
            case 1, 3, 10 -> 18;
            case 4, 6 -> 20;
            default -> 22;
        };
        int baseRgb = PlayerCosmeticsManager.getParticleDefaultRgb(particleId);
        int r = (baseRgb >>> 16) & 0xFF;
        int g = (baseRgb >>> 8) & 0xFF;
        int b = baseRgb & 0xFF;

        for (int i = 0; i < count; i++) {
            PlayerCosmeticsManager.computeParticleOrbitPoint(particleId, i, count, ageTicks, posAlpha);
            int alpha = Math.max(0, Math.min(255, Math.round(posAlpha[3] * 255.0f)));
            if (alpha <= 8) {
                continue;
            }
            float roll = switch (particleId) {
                case 1, 3 -> Mth.sin(ageTicks * 0.14f + i) * 0.20f;
                case 2, 4, 7, 9 -> ageTicks * 0.06f + i * 0.5f;
                case 5, 8 -> ageTicks * 0.07f + i * 0.7f;
                case 6 -> Mth.sin(ageTicks * 0.25f + i * 1.4f) * 0.35f;
                default -> 0.0f;
            };
            float halfSize = switch (particleId) {
                case 1, 8, 10 -> 0.082f;
                case 4, 5, 6 -> 0.088f;
                case 2, 3, 7, 9 -> 0.090f;
                default -> 0.082f;
            };

            float[] mainUv = uv;
            int pr = r, pg = g, pb = b;
            int haloR = r, haloG = g, haloB = b;
            int coreR = Math.min(255, pr + 90), coreG = Math.min(255, pg + 95), coreB = Math.min(255, pb + 90);
            if (particleId == 1) {
                if (i % 3 == 1) { pr = 255; pg = 102; pb = 136; }
                else if (i % 3 == 2) { pr = 255; pg = 58; pb = 92; }
                haloR = pr; haloG = pg; haloB = pb;
                coreR = Math.min(255, pr + 90); coreG = Math.min(255, pg + 95); coreB = Math.min(255, pb + 90);
            } else if (particleId == 2 && i % 2 == 1) {
                pr = 255; pg = 184; pb = 77;
                haloR = pr; haloG = pg; haloB = pb;
                coreR = 255; coreG = 240; coreB = 180;
            } else if (particleId == 3 && i % 2 == 1) {
                pr = 255; pg = 240; pb = 168;
                haloR = pr; haloG = pg; haloB = pb;
                coreR = 255; coreG = 252; coreB = 220;
            } else if (particleId == 4 && i % 2 == 1) {
                pr = 153; pg = 255; pb = 209;
                haloR = pr; haloG = pg; haloB = pb;
                coreR = 225; coreG = 255; coreB = 242;
            } else if (particleId == 5 && i % 2 == 1) {
                pr = 221; pg = 251; pb = 255;
                haloR = pr; haloG = pg; haloB = pb;
                coreR = 245; coreG = 255; coreB = 255;
            } else if (particleId == 6 && i % 2 == 1) {
                pr = 153; pg = 194; pb = 255;
                haloR = pr; haloG = pg; haloB = pb;
                coreR = 225; coreG = 242; coreB = 255;
            } else if (particleId == 7 && i % 2 == 1) {
                pr = 213; pg = 128; pb = 255;
                haloR = pr; haloG = pg; haloB = pb;
                coreR = 245; coreG = 205; coreB = 255;
            } else if (particleId == 8 && i % 2 == 1) {
                pr = 255; pg = 194; pb = 222;
                haloR = pr; haloG = pg; haloB = pb;
                coreR = 255; coreG = 235; coreB = 245;
            } else if (particleId == 9 && i % 2 == 1) {
                pr = 216; pg = 232; pb = 255;
                haloR = pr; haloG = pg; haloB = pb;
                coreR = 255; coreG = 255; coreB = 255;
            } else if (particleId == 10) {
                pr = 36; pg = 30; pb = 48;
                haloR = 115; haloG = 105; haloB = 148;
                coreR = 128; coreG = 118; coreB = 162;
            }

            CosmeticGeometryHelper.emitCameraBillboardQuad(
                    pose, vc, FULL_BRIGHT,
                    posAlpha[0], posAlpha[1], posAlpha[2],
                    halfSize * 1.85f, 0.0f, orbUv, haloR, haloG, haloB,
                    Math.min(255, Math.round(alpha * 0.42f))
            );
            CosmeticGeometryHelper.emitCameraBillboardQuad(
                    pose, vc, FULL_BRIGHT,
                    posAlpha[0], posAlpha[1], posAlpha[2],
                    halfSize, roll, mainUv, pr, pg, pb, alpha
            );
            CosmeticGeometryHelper.emitCameraBillboardQuad(
                    pose, vc, FULL_BRIGHT,
                    posAlpha[0], posAlpha[1], posAlpha[2],
                    halfSize * 0.48f, roll, (particleId == 1 || particleId == 3 || particleId == 8) ? orbUv : mainUv,
                    coreR, coreG, coreB,
                    Math.min(255, Math.round(alpha * 0.88f))
            );
        }

        int sparkleR = (particleId == 10) ? 138 : Math.min(255, r + 45);
        int sparkleG = (particleId == 10) ? 128 : Math.min(255, g + 45);
        int sparkleB = (particleId == 10) ? 172 : Math.min(255, b + 45);
        int sparkleCount = 10;
        for (int s = 0; s < sparkleCount; s++) {
            PlayerCosmeticsManager.computeParticleOrbitPoint(particleId, s, sparkleCount, ageTicks + 14.5f, posAlpha);
            float sx = posAlpha[0] * 1.14f;
            float sy = posAlpha[1] + 0.06f * Mth.cos(ageTicks * 0.17f + s);
            float sz = posAlpha[2] * 1.14f;
            float twinkle = 0.5f + 0.5f * Mth.sin(ageTicks * 0.28f + s * 1.9f);
            int sAlpha = Math.max(0, Math.min(255, Math.round(posAlpha[3] * (0.45f + 0.55f * twinkle) * 235.0f)));
            if (sAlpha <= 10) {
                continue;
            }
            float sSize = 0.048f + 0.020f * twinkle;
            CosmeticHaloRenderer.emitGlowBillboard(pose, vc, sx, sy, sz, sSize, ageTicks * 0.10f + s,
                    orbUv, sparkUv, sparkleR, sparkleG, sparkleB, sAlpha);
        }
    }

    private static void renderFrierenDefenseHexParticles(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float ageTicks
    ) {

        float[] orbUv = HP_ORB_UV_SCRATCH.get();
        float[] sparkUv = HP_SPARK_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_SPARK, sparkUv);

        final int count = 6;
        final float tau = (float) (Math.PI * 2.0);
        final float hexStep = tau / 6.0f;

        for (int i = 0; i < count; i++) {
            float phase = (float) i / (float) count;
            float period = 48.0f + (i % 3) * 10.0f;
            float rawCycle = (ageTicks + phase * period * 2.1f) / period;
            int cycle = Mth.floor(rawCycle);
            float t = rawCycle - cycle;

            float envAlpha = PlayerCosmeticsManager.computeSilkThreadEnvelope(t);
            if (envAlpha <= 0.02f) {
                continue;
            }

            int seed = i * 137 + cycle * 419;
            float hAz = PlayerCosmeticsManager.hash01(seed + 17);
            float hRad = PlayerCosmeticsManager.hash01(seed + 41);
            float hY = PlayerCosmeticsManager.hash01(seed + 67);
            float hSize = PlayerCosmeticsManager.hash01(seed + 97);

            float azimuth = (phase + (hAz - 0.5f) * 0.14f) * tau + ageTicks * 0.012f;
            float radius = 0.62f + hRad * 0.28f;
            float cx = Mth.cos(azimuth) * radius;
            float cy = -0.10f + hY * 0.96f + Mth.sin(ageTicks * 0.08f + i) * 0.04f;
            float cz = Mth.sin(azimuth) * radius;

            float tx = -Mth.sin(azimuth);
            float tz = Mth.cos(azimuth);
            float hexR = (0.14f + hSize * 0.07f) * (0.85f + 0.15f * envAlpha);
            float innerR = hexR * 0.84f;
            float spin = ageTicks * 0.015f * ((i & 1) == 0 ? 1.0f : -1.0f) + i * 0.5f;

            int paneAlpha = Math.max(0, Math.min(255, Math.round(envAlpha * 58.0f)));
            int edgeAlpha = Math.max(0, Math.min(255, Math.round(envAlpha * 215.0f)));

            for (int e = 0; e < 6; e++) {
                float a0 = spin + e * hexStep;
                float a1 = spin + (e + 1) * hexStep;
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

                float ox0 = cx + tx * (c0 * hexR);
                float oy0 = cy + s0 * hexR;
                float oz0 = cz + tz * (c0 * hexR);
                float ox1 = cx + tx * (c1 * hexR);
                float oy1 = cy + s1 * hexR;
                float oz1 = cz + tz * (c1 * hexR);

                float ix0 = cx + tx * (c0 * innerR);
                float iy0 = cy + s0 * innerR;
                float iz0 = cz + tz * (c0 * innerR);
                float ix1 = cx + tx * (c1 * innerR);
                float iy1 = cy + s1 * innerR;
                float iz1 = cz + tz * (c1 * innerR);

                if (paneAlpha > 4) {
                    CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, FULL_BRIGHT,
                            cx, cy, cz,
                            cx, cy, cz,
                            ix1, iy1, iz1,
                            ix0, iy0, iz0,
                            110, 198, 255, paneAlpha);
                }

                CosmeticGeometryHelper.emitQuadWhiteDoubleSided(pose, vc, FULL_BRIGHT,
                        ix0, iy0, iz0,
                        ix1, iy1, iz1,
                        ox1, oy1, oz1,
                        ox0, oy0, oz0,
                        196, 240, 255, edgeAlpha);
            }
        }

        for (int s = 0; s < 6; s++) {
            float angle = (s * tau) / 6.0f + ageTicks * 0.045f;
            float rad = 0.56f + 0.18f * Mth.sin(ageTicks * 0.07f + s * 1.3f);
            float sx = Mth.cos(angle) * rad;
            float sy = 0.22f + 0.48f * Mth.sin(ageTicks * 0.06f + s * 1.9f);
            float sz = Mth.sin(angle) * rad;
            float twinkle = 0.5f + 0.5f * Mth.sin(ageTicks * 0.22f + s * 2.3f);
            int sAlpha = Math.max(0, Math.min(255, Math.round((0.40f + 0.60f * twinkle) * 210.0f)));
            boolean gold = (s % 3 == 0);
            CosmeticHaloRenderer.emitGlowBillboard(pose, vc, sx, sy, sz,
                    0.040f + 0.016f * twinkle, ageTicks * 0.08f + s, orbUv, sparkUv,
                    gold ? 255 : 132, gold ? 226 : 212, gold ? 140 : 255, sAlpha);
        }
    }

    private static void renderSilkThreadParticles(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float ageTicks
    ) {
        float[] orbUv = HP_ORB_UV_SCRATCH.get();
        CosmeticAtlasMath.getCellUv(CosmeticAtlasMath.CELL_ORB, orbUv);

        final int count = 6;
        final float tau = (float) (Math.PI * 2.0);

        final int glowR = 201, glowG = 59, glowB = 118;
        final int midR = 236, midG = 92, midB = 152;
        final int coreR = 255, coreG = 228, coreB = 240;

        for (int i = 0; i < count; i++) {
            float phase = (float) i / (float) count;
            float period = 42.0f + (i % 4) * 9.0f;
            float rawCycle = (ageTicks + phase * period * 2.7f) / period;
            int cycle = Mth.floor(rawCycle);
            float t = rawCycle - cycle;

            float envAlpha = PlayerCosmeticsManager.computeSilkThreadEnvelope(t);
            if (envAlpha <= 0.02f) {
                continue;
            }

            int baseSeed = i * 113 + cycle * 389;
            float hAz = PlayerCosmeticsManager.hash01(baseSeed + 11);
            float hRad = PlayerCosmeticsManager.hash01(baseSeed + 29);
            float hY = PlayerCosmeticsManager.hash01(baseSeed + 53);
            float hPitch = PlayerCosmeticsManager.hash01(baseSeed + 79);
            float hLen = PlayerCosmeticsManager.hash01(baseSeed + 107);
            float hSkew = PlayerCosmeticsManager.hash01(baseSeed + 131);

            float azimuth = (phase + (hAz - 0.5f) * 0.12f) * tau;
            boolean lowerCross = (i % 3 == 2);
            float radius = lowerCross
                    ? (0.58f + hRad * 0.34f)
                    : (0.54f + hRad * 0.38f);
            float cx = Mth.cos(azimuth) * radius;
            float cy = lowerCross
                    ? (0.62f + hY * 0.52f)
                    : (0.12f + hY * 0.62f);
            float cz = Mth.sin(azimuth) * radius;

            float tx = -Mth.sin(azimuth);
            float tz = Mth.cos(azimuth);
            float rx = Mth.cos(azimuth);
            float rz = Mth.sin(azimuth);
            float sign = ((i + cycle) & 1) == 0 ? 1.0f : -1.0f;
            float pitch = lowerCross
                    ? (0.52f + hPitch * 0.42f)
                    : (0.88f + hPitch * 0.38f);
            float cosP = Mth.cos(pitch);
            float sinP = Mth.sin(pitch);
            float skew = (hSkew - 0.5f) * 0.30f;

            float dx = tx * cosP * sign + rx * skew;
            float dy = sinP;
            float dz = tz * cosP * sign + rz * skew;
            float dLen = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            if (dLen < 1e-4f) {
                continue;
            }
            dx /= dLen;
            dy /= dLen;
            dz /= dLen;

            float fullHalfLen = lowerCross
                    ? (0.88f + hLen * 0.42f)
                    : (1.08f + hLen * 0.48f);

            float startFrac = -1.0f;
            float endFrac = 1.0f;
            if (t < 0.24f) {
                float draw = envAlpha;
                endFrac = -1.0f + 2.0f * draw;
            }
            float ax = cx + dx * (fullHalfLen * startFrac);
            float ay = cy + dy * (fullHalfLen * startFrac);
            float az = cz + dz * (fullHalfLen * startFrac);
            float bx = cx + dx * (fullHalfLen * endFrac);
            float by = cy + dy * (fullHalfLen * endFrac);
            float bz = cz + dz * (fullHalfLen * endFrac);

            float refX = Math.abs(dy) < 0.9f ? 0.0f : 1.0f;
            float refY = Math.abs(dy) < 0.9f ? 1.0f : 0.0f;
            float ux = -dz * refY;
            float uy = dz * refX;
            float uz = dx * refY - dy * refX;
            float uLen = Mth.sqrt(ux * ux + uy * uy + uz * uz);
            if (uLen < 1e-4f) {
                continue;
            }
            ux /= uLen;
            uy /= uLen;
            uz /= uLen;
            float vx = dy * uz - dz * uy;
            float vy = dz * ux - dx * uz;
            float vz = dx * uy - dy * ux;

            float shimmer = 0.90f + 0.10f * Mth.sin(ageTicks * 0.34f + i * 1.9f);
            float effAlpha = envAlpha * shimmer;
            int glowA = Math.min(255, Math.round(effAlpha * 185.0f));
            int midA = Math.min(255, Math.round(effAlpha * 242.0f));
            int coreA = Math.min(255, Math.round(effAlpha * 255.0f));

            emitTaperedBarRibbon(pose, vc, ax, ay, az, bx, by, bz, ux, uy, uz, 0.044f, orbUv, glowR, glowG, glowB, glowA);
            emitTaperedBarRibbon(pose, vc, ax, ay, az, bx, by, bz, vx, vy, vz, 0.044f, orbUv, glowR, glowG, glowB, glowA);

            emitTaperedBarRibbon(pose, vc, ax, ay, az, bx, by, bz, ux, uy, uz, 0.0165f, orbUv, midR, midG, midB, midA);
            emitTaperedBarRibbon(pose, vc, ax, ay, az, bx, by, bz, vx, vy, vz, 0.0165f, orbUv, midR, midG, midB, midA);

            emitTaperedBarRibbon(pose, vc, ax, ay, az, bx, by, bz, ux, uy, uz, 0.0068f, orbUv, coreR, coreG, coreB, coreA);
            emitTaperedBarRibbon(pose, vc, ax, ay, az, bx, by, bz, vx, vy, vz, 0.0068f, orbUv, coreR, coreG, coreB, coreA);
        }
    }

    private static void emitTaperedBarRibbon(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float wx, float wy, float wz,
            float halfW,
            float[] uv,
            int r, int g, int b, int a
    ) {
        if (a <= 4) {
            return;
        }
        float ox = wx * halfW;
        float oy = wy * halfW;
        float oz = wz * halfW;
        float u0 = uv[0];
        float v0 = uv[1];
        float u1 = uv[2];
        float v1 = uv[3];
        float uMid = (u0 + u1) * 0.5f;

        float t1x = Mth.lerp(0.11f, ax, bx);
        float t1y = Mth.lerp(0.11f, ay, by);
        float t1z = Mth.lerp(0.11f, az, bz);
        float t2x = Mth.lerp(0.89f, ax, bx);
        float t2y = Mth.lerp(0.89f, ay, by);
        float t2z = Mth.lerp(0.89f, az, bz);

        CosmeticGeometryHelper.emitQuadDoubleSidedUv(pose, vc, FULL_BRIGHT,
                ax - ox, ay - oy, az - oz,
                t1x - ox, t1y - oy, t1z - oz,
                t1x + ox, t1y + oy, t1z + oz,
                ax + ox, ay + oy, az + oz,
                u0, v0, uMid, v1, r, g, b, a);
        CosmeticGeometryHelper.emitQuadDoubleSidedUv(pose, vc, FULL_BRIGHT,
                t1x - ox, t1y - oy, t1z - oz,
                t2x - ox, t2y - oy, t2z - oz,
                t2x + ox, t2y + oy, t2z + oz,
                t1x + ox, t1y + oy, t1z + oz,
                uMid, v0, uMid, v1, r, g, b, a);
        CosmeticGeometryHelper.emitQuadDoubleSidedUv(pose, vc, FULL_BRIGHT,
                t2x - ox, t2y - oy, t2z - oz,
                bx - ox, by - oy, bz - oz,
                bx + ox, by + oy, bz + oz,
                t2x + ox, t2y + oy, t2z + oz,
                uMid, v0, u1, v1, r, g, b, a);
    }
}
