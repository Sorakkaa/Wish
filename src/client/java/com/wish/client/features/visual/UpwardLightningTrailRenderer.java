package com.wish.client.features.visual;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

final class UpwardLightningTrailRenderer {
    static final float BOLT_LIFE_SEC = 1.65f;
    private static final float UV_PAD = 0.002f;

    private UpwardLightningTrailRenderer() {
    }

    static void emitUpwardLightningFootstep(
            BufferBuilder builder,
            int idx,
            long spawnMs,
            float rx, float ry, float rz,
            float fwdX, float fwdZ,
            float rightX, float rightZ,
            float camRightX, float camRightY, float camRightZ,
            float ageSec,
            float configScale,
            int glowRgb,
            int bodyRgb,
            int coreRgb
    ) {
        float boltAlpha = CatPawTrailMath.computeUpwardBoltAlpha(ageSec, BOLT_LIFE_SEC);
        if (boltAlpha <= 0.01f) {
            return;
        }

        if (ageSec < 0.85f) {
            float rt = ageSec / 0.85f;
            float ringR = (0.075f + rt * 0.105f) * configScale;
            float ringA = clamp01((1.0f - rt) * 0.65f);
            emitHorizontalRing(
                    builder, rx, ry + 0.0015f, rz,
                    fwdX, fwdZ, rightX, rightZ, ringR,
                    0.250f + UV_PAD, 0.250f + UV_PAD, 0.375f - UV_PAD, 0.375f - UV_PAD,
                    packArgb(glowRgb, ringA)
            );
        }

        float growth = CatPawTrailMath.computeUpwardBoltGrowth(ageSec);
        int baseSeed = (int) (spawnMs ^ (spawnMs >>> 32)) ^ (idx * 0x9E3779B9);
        int crackleStep = (int) (ageSec * 4.0f);
        float totalH = (0.28f + hashSigned(baseSeed + 17) * 0.08f) * configScale;
        float driftUp = ageSec * 0.035f;

        final float u0 = 0.75f + UV_PAD;
        final float v0 = 0.75f + UV_PAD;
        final float u1 = 1.00f - UV_PAD;
        final float v1 = 1.00f - UV_PAD;

        final int segments = 3;
        float prevX = rx;
        float prevY = ry + 0.015f + driftUp * 0.35f;
        float prevZ = rz;

        for (int s = 1; s <= segments; s++) {
            float segStartT = (float) (s - 1) / (float) segments;
            float segEndT = (float) s / (float) segments;
            if (growth <= segStartT) {
                break;
            }
            float frac = clamp01((growth - segStartT) / (segEndT - segStartT));
            float taper = 1.0f - segEndT * 0.38f;
            float jitterScale = (s == segments ? 0.055f : 0.075f) * configScale;
            int nodeSeed = baseSeed + s * 131 + crackleStep * 37;
            float jx = hashSigned(nodeSeed) * jitterScale;
            float jz = hashSigned(nodeSeed + 53) * jitterScale;

            float targetX = rx + jx;
            float targetY = ry + 0.015f + totalH * segEndT + driftUp;
            float targetZ = rz + jz;

            float currX = Mth.lerp(frac, prevX, targetX);
            float currY = Mth.lerp(frac, prevY, targetY);
            float currZ = Mth.lerp(frac, prevZ, targetZ);

            emitCameraRibbonSegment(builder, prevX, prevY, prevZ, currX, currY, currZ,
                    camRightX, camRightY, camRightZ,
                    0.036f * taper * configScale, u0, v0, u1, v1, packArgb(glowRgb, boltAlpha * 0.80f));
            emitCameraRibbonSegment(builder, prevX, prevY, prevZ, currX, currY, currZ,
                    camRightX, camRightY, camRightZ,
                    0.012f * taper * configScale, u0, v0, u1, v1, packArgb(coreRgb, boltAlpha));

            prevX = currX;
            prevY = currY;
            prevZ = currZ;
        }
    }

    private static void emitCameraRibbonSegment(
            BufferBuilder builder,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float fallbackRightX, float fallbackRightY, float fallbackRightZ,
            float halfW,
            float u0, float v0, float u1, float v1,
            int argb
    ) {
        if ((argb >>> 24) <= 4) {
            return;
        }
        float sx = bx - ax;
        float sy = by - ay;
        float sz = bz - az;
        float mx = (ax + bx) * 0.5f;
        float my = (ay + by) * 0.5f;
        float mz = (az + bz) * 0.5f;

        float wx = sy * mz - sz * my;
        float wy = sz * mx - sx * mz;
        float wz = sx * my - sy * mx;
        float wLenSq = wx * wx + wy * wy + wz * wz;
        if (wLenSq > 1e-6f) {
            float inv = halfW / Mth.sqrt(wLenSq);
            wx *= inv;
            wy *= inv;
            wz *= inv;
        } else {
            wx = fallbackRightX * halfW;
            wy = fallbackRightY * halfW;
            wz = fallbackRightZ * halfW;
        }

        emitVertex(builder, ax - wx, ay - wy, az - wz, u0, v1, argb);
        emitVertex(builder, bx - wx, by - wy, bz - wz, u0, v0, argb);
        emitVertex(builder, bx + wx, by + wy, bz + wz, u1, v0, argb);
        emitVertex(builder, ax + wx, ay + wy, az + wz, u1, v1, argb);
    }

    private static void emitHorizontalRing(
            BufferBuilder builder,
            float cx, float cy, float cz,
            float fwdX, float fwdZ,
            float rightX, float rightZ,
            float halfSize,
            float u0, float v0, float u1, float v1,
            int argb
    ) {
        if ((argb >>> 24) <= 4) {
            return;
        }
        float fx = fwdX * halfSize;
        float fz = fwdZ * halfSize;
        float rx = rightX * halfSize;
        float rz = rightZ * halfSize;
        emitVertex(builder, cx - rx + fx, cy, cz - rz + fz, u0, v0, argb);
        emitVertex(builder, cx - rx - fx, cy, cz - rz - fz, u0, v1, argb);
        emitVertex(builder, cx + rx - fx, cy, cz + rz - fz, u1, v1, argb);
        emitVertex(builder, cx + rx + fx, cy, cz + rz + fz, u1, v0, argb);
    }

    private static void emitVertex(BufferBuilder builder, float x, float y, float z, float u, float v, int argb) {
        builder.addVertex(x, y, z)
                .setUv(u, v)
                .setColor(argb)
                .setLight(LightCoordsUtil.FULL_BRIGHT);
    }

    private static float hashSigned(int seed) {
        int h = seed;
        h ^= (h >>> 16);
        h *= 0x7FEB352D;
        h ^= (h >>> 15);
        h *= 0x846CA68B;
        h ^= (h >>> 16);
        return ((h & 0x00FFFFFF) / 8388608.0f) - 1.0f;
    }

    private static int packArgb(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(clamp01(alpha) * 255.0f)));
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    private static float clamp01(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }
}
