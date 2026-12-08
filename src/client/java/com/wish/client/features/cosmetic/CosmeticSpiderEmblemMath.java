package com.wish.client.features.cosmetic;

public final class CosmeticSpiderEmblemMath {
    public static final int TEXTURE_SIZE = 256;

    private static final int COL_OUTER_RING_BRIGHT = 0xFFE088C8;
    private static final int COL_OUTER_RING_SOFT = 0xFFB85C9E;
    private static final int COL_INNER_RING_BRONZE = 0xFFD47EC0;
    private static final int COL_SPIDER_CREAM = 0xFFFCF0F8;
    private static final int COL_SPIDER_BRONZE = 0xFFD980C8;
    private static final int COL_ABDOMEN_FILL = 0xFFD276BE;

    private static final float AA = 0.012f;

    private CosmeticSpiderEmblemMath() {
    }

    public static int samplePixelAbgr(int x, int y) {
        if (x < 0 || x >= TEXTURE_SIZE || y < 0 || y >= TEXTURE_SIZE) {
            return 0;
        }
        if (x <= 1 || x >= TEXTURE_SIZE - 2 || y <= 1 || y >= TEXTURE_SIZE - 2) {
            return 0;
        }
        float nx = ((x + 0.5f) / TEXTURE_SIZE) * 2.0f - 1.0f;
        float ny = ((y + 0.5f) / TEXTURE_SIZE) * 2.0f - 1.0f;
        int argb = sampleNormalizedArgb(nx, ny);
        return CosmeticAtlasMath.argbToAbgr(argb);
    }

    public static int sampleNormalizedArgb(float nx, float ny) {
        float r = (float) Math.hypot(nx, ny);
        if (r > 0.99f) {
            return 0;
        }
        float ax = Math.abs(nx);

        float dFrontAndAbdomen = sdFrontLegAndAbdomen(ax, ny);
        float dMandibles = sdMandiblesAndEyes(ax, ny);
        float dUpperCream = Math.min(dFrontAndAbdomen, dMandibles);

        float dWideBronzeLeg = sdWideBronzeLeg(ax, ny);
        float dMidCreamLeg = sdMidCreamLeg(ax, ny);
        float dRearCreamLeg = sdRearCreamLeg(ax, ny);
        float dAbdomenInterior = sdAbdomenInterior(ax, ny);

        float dAnySpider = Math.min(
                Math.min(dUpperCream, dWideBronzeLeg),
                Math.min(Math.min(dMidCreamLeg, dRearCreamLeg), dAbdomenInterior)
        );

        float outerMainRing = smoothstep(0.032f + AA, 0.032f - AA, Math.abs(r - 0.895f));
        float outerThinRing = smoothstep(0.012f + AA, 0.012f - AA, Math.abs(r - 0.958f)) * 0.72f;
        float innerBronzeRingRaw = smoothstep(0.028f + AA, 0.028f - AA, Math.abs(r - 0.650f));

        float spiderRingCutout = smoothstep(0.012f, 0.036f, dAnySpider);
        float innerBronzeRing = innerBronzeRingRaw * spiderRingCutout;

        float outR = 0.0f;
        float outG = 0.0f;
        float outB = 0.0f;
        float outA = 0.0f;

        if (outerThinRing > 0.004f) {
            float[] c = blendOver(outR, outG, outB, outA, COL_OUTER_RING_SOFT, outerThinRing);
            outR = c[0]; outG = c[1]; outB = c[2]; outA = c[3];
        }
        if (outerMainRing > 0.004f) {
            float[] c = blendOver(outR, outG, outB, outA, COL_OUTER_RING_BRIGHT, outerMainRing);
            outR = c[0]; outG = c[1]; outB = c[2]; outA = c[3];
        }
        if (innerBronzeRing > 0.004f) {
            float[] c = blendOver(outR, outG, outB, outA, COL_INNER_RING_BRONZE, innerBronzeRing);
            outR = c[0]; outG = c[1]; outB = c[2]; outA = c[3];
        }

        float abdomenFillMask = smoothstep(AA, -AA, dAbdomenInterior) * smoothstep(0.010f, 0.028f, dFrontAndAbdomen);
        if (abdomenFillMask > 0.004f) {
            float[] c = blendOver(outR, outG, outB, outA, COL_ABDOMEN_FILL, abdomenFillMask);
            outR = c[0]; outG = c[1]; outB = c[2]; outA = c[3];
        }

        float bronzeLegMask = smoothstep(AA, -AA, dWideBronzeLeg) * smoothstep(0.010f, 0.030f, dFrontAndAbdomen);
        if (bronzeLegMask > 0.004f) {
            float[] c = blendOver(outR, outG, outB, outA, COL_SPIDER_BRONZE, bronzeLegMask);
            outR = c[0]; outG = c[1]; outB = c[2]; outA = c[3];
        }

        float lowerCreamDist = Math.min(dMidCreamLeg, dRearCreamLeg);
        float lowerCreamCut = smoothstep(0.012f, 0.032f, Math.min(dFrontAndAbdomen, dWideBronzeLeg));
        float lowerCreamMask = smoothstep(AA, -AA, lowerCreamDist) * lowerCreamCut;
        if (lowerCreamMask > 0.004f) {
            float[] c = blendOver(outR, outG, outB, outA, COL_SPIDER_CREAM, lowerCreamMask);
            outR = c[0]; outG = c[1]; outB = c[2]; outA = c[3];
        }

        float topCreamMask = smoothstep(AA, -AA, dUpperCream);
        if (topCreamMask > 0.004f) {
            float[] c = blendOver(outR, outG, outB, outA, COL_SPIDER_CREAM, topCreamMask);
            outR = c[0]; outG = c[1]; outB = c[2]; outA = c[3];
        }

        if (outA <= 0.004f) {
            return 0;
        }
        int a = clampByte(outA * 255.0f);
        int cr = clampByte((outR / outA) * 255.0f);
        int cg = clampByte((outG / outA) * 255.0f);
        int cb = clampByte((outB / outA) * 255.0f);
        return (a << 24) | (cr << 16) | (cg << 8) | cb;
    }

    private static float sdFrontLegAndAbdomen(float ax, float y) {

        float d1 = sdTaperedSegment(ax, y, 0.00f, 0.02f, 0.14f, -0.15f, 0.034f, 0.036f);
        float d2 = sdTaperedSegment(ax, y, 0.14f, -0.15f, 0.27f, -0.32f, 0.036f, 0.037f);
        float d3 = sdTaperedSegment(ax, y, 0.27f, -0.32f, 0.31f, -0.66f, 0.037f, 0.024f);

        float d4 = sdTaperedSegment(ax, y, 0.00f, 0.02f, 0.11f, 0.17f, 0.034f, 0.034f);
        float d5 = sdTaperedSegment(ax, y, 0.11f, 0.17f, 0.145f, 0.31f, 0.034f, 0.035f);
        float d6 = sdTaperedSegment(ax, y, 0.145f, 0.31f, 0.095f, 0.45f, 0.035f, 0.032f);
        float d7 = sdTaperedSegment(ax, y, 0.095f, 0.45f, 0.00f, 0.56f, 0.032f, 0.026f);

        return Math.min(
                Math.min(Math.min(d1, d2), d3),
                Math.min(Math.min(d4, d5), Math.min(d6, d7))
        );
    }

    private static float sdMandiblesAndEyes(float ax, float y) {

        float blade1 = sdTaperedSegment(ax, y, 0.025f, -0.34f, 0.105f, -0.45f, 0.020f, 0.032f);
        float blade2 = sdTaperedSegment(ax, y, 0.105f, -0.45f, 0.118f, -0.56f, 0.032f, 0.010f);
        float pincer = Math.min(blade1, blade2);

        float eye = (float) Math.hypot(ax - 0.064f, y + 0.268f) - 0.040f;
        return Math.min(pincer, eye);
    }

    private static float sdWideBronzeLeg(float ax, float y) {

        float d1 = sdTaperedSegment(ax, y, 0.08f, 0.08f, 0.25f, -0.04f, 0.033f, 0.036f);
        float d2 = sdTaperedSegment(ax, y, 0.25f, -0.04f, 0.48f, -0.14f, 0.036f, 0.034f);
        float d3 = sdTaperedSegment(ax, y, 0.48f, -0.14f, 0.66f, -0.15f, 0.034f, 0.028f);
        float d4 = sdTaperedSegment(ax, y, 0.66f, -0.15f, 0.78f, -0.11f, 0.028f, 0.018f);
        return Math.min(Math.min(d1, d2), Math.min(d3, d4));
    }

    private static float sdMidCreamLeg(float ax, float y) {

        float d1 = sdTaperedSegment(ax, y, 0.17f, 0.05f, 0.34f, 0.05f, 0.030f, 0.034f);
        float d2 = sdTaperedSegment(ax, y, 0.34f, 0.05f, 0.44f, 0.24f, 0.034f, 0.035f);
        float d3 = sdTaperedSegment(ax, y, 0.44f, 0.24f, 0.54f, 0.41f, 0.035f, 0.030f);
        float d4 = sdTaperedSegment(ax, y, 0.54f, 0.41f, 0.63f, 0.48f, 0.030f, 0.020f);
        return Math.min(Math.min(d1, d2), Math.min(d3, d4));
    }

    private static float sdRearCreamLeg(float ax, float y) {

        float d1 = sdTaperedSegment(ax, y, 0.14f, 0.17f, 0.28f, 0.21f, 0.028f, 0.033f);
        float d2 = sdTaperedSegment(ax, y, 0.28f, 0.21f, 0.34f, 0.44f, 0.033f, 0.034f);
        float d3 = sdTaperedSegment(ax, y, 0.34f, 0.44f, 0.43f, 0.67f, 0.034f, 0.021f);
        return Math.min(Math.min(d1, d2), d3);
    }

    private static float sdAbdomenInterior(float ax, float y) {
        if (y < 0.05f || y > 0.54f) {
            return 1.0f;
        }
        float t = (y - 0.06f) / 0.47f;
        float halfW = (float) Math.sin(clamp01(t) * Math.PI) * 0.125f;
        return ax - halfW;
    }

    private static float sdTaperedSegment(
            float px, float py,
            float ax, float ay,
            float bx, float by,
            float ra, float rb
    ) {
        float vx = bx - ax;
        float vy = by - ay;
        float wx = px - ax;
        float wy = py - ay;
        float c2 = vx * vx + vy * vy;
        float t = c2 > 1e-6f ? clamp01((wx * vx + wy * vy) / c2) : 0.0f;
        float dist = (float) Math.hypot(px - (ax + t * vx), py - (ay + t * vy));
        float rad = ra + (rb - ra) * t;
        return dist - rad;
    }

    private static float[] blendOver(float dstR, float dstG, float dstB, float dstA, int srcArgb, float mask) {
        float sa = (((srcArgb >>> 24) & 0xFF) / 255.0f) * clamp01(mask);
        float sr = ((srcArgb >>> 16) & 0xFF) / 255.0f;
        float sg = ((srcArgb >>> 8) & 0xFF) / 255.0f;
        float sb = (srcArgb & 0xFF) / 255.0f;
        float inv = 1.0f - sa;
        return new float[]{
                sr * sa + dstR * inv,
                sg * sa + dstG * inv,
                sb * sa + dstB * inv,
                sa + dstA * inv
        };
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = clamp01((x - edge0) / (edge1 - edge0));
        return t * t * (3.0f - 2.0f * t);
    }

    private static float clamp01(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    private static int clampByte(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }
}
