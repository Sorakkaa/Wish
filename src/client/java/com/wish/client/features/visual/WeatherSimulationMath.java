package com.wish.client.features.visual;

public final class WeatherSimulationMath {

    public static final int GRID_HALF = 62;
    public static final int GRID_SIZE = 128;
    public static final int GRID_MASK = GRID_SIZE - 1;

    static final int TRIG_LUT_BITS = 12;
    static final int TRIG_LUT_SIZE = 1 << TRIG_LUT_BITS;
    static final int TRIG_LUT_MASK = TRIG_LUT_SIZE - 1;
    private static final int COS_OFFSET = TRIG_LUT_SIZE >> 2;
    private static final double TWO_PI = Math.PI * 2.0;
    private static final double RAD_TO_LUT = TRIG_LUT_SIZE / TWO_PI;

    private static final float[] SIN_LUT = new float[TRIG_LUT_SIZE];

    public static final float[] VARIANT_U0 = new float[16];
    public static final float[] VARIANT_U1 = new float[16];
    public static final float[] VARIANT_V0 = new float[16];
    public static final float[] VARIANT_V1 = new float[16];

    static {
        for (int i = 0; i < TRIG_LUT_SIZE; i++) {
            SIN_LUT[i] = (float) Math.sin((i * TWO_PI) / TRIG_LUT_SIZE);
        }
        for (int var = 0; var < 16; var++) {
            int col = var & 3;
            int row = (var >>> 2) & 3;
            VARIANT_U0[var] = (col * 64.0f + 2.0f) / 256.0f;
            VARIANT_U1[var] = ((col + 1) * 64.0f - 2.0f) / 256.0f;
            VARIANT_V0[var] = (row * 64.0f + 2.0f) / 256.0f;
            VARIANT_V1[var] = ((row + 1) * 64.0f - 2.0f) / 256.0f;
        }
    }

    private WeatherSimulationMath() {
    }

    public static float fastSin(double rad) {
        int idx = ((int) Math.floor(rad * RAD_TO_LUT)) & TRIG_LUT_MASK;
        return SIN_LUT[idx];
    }

    public static float fastCos(double rad) {
        int idx = (((int) Math.floor(rad * RAD_TO_LUT)) + COS_OFFSET) & TRIG_LUT_MASK;
        return SIN_LUT[idx];
    }

    public static float fastSin(float rad) {
        return fastSin((double) rad);
    }

    public static float fastCos(float rad) {
        return fastCos((double) rad);
    }

    public static float smoothstep(float edge0, float edge1, float x) {
        float t = Math.max(0.0f, Math.min(1.0f, (x - edge0) / (edge1 - edge0)));
        return t * t * (3.0f - 2.0f * t);
    }

    public static int gridSlot(int wx, int wz) {
        return ((wz & GRID_MASK) << 7) | (wx & GRID_MASK);
    }

    public static int mixLongHash(long key, int mask) {
        long h = key * 0x9E3779B97F4A7C15L;
        h ^= (h >>> 32);
        return (int) h & mask;
    }
}
