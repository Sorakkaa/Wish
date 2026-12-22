package com.wish.client.features;

/**
 * Estimates live server TPS using rolling intervals between {@code ClientboundSetTimePacket} updates.
 */
public final class ServerTpsTracker {

    private static final int WINDOW_SIZE = 16;
    private static final double[] SAMPLES = new double[WINDOW_SIZE];

    private static long lastGameTime = -1L;
    private static long lastPacketMs = -1L;
    private static int sampleIndex = 0;
    private static int sampleCount = 0;
    private static volatile double cachedTps = 20.0;

    private ServerTpsTracker() {
    }

    public static void onTimePacket(long gameTime) {
        recordSample(gameTime, System.currentTimeMillis());
    }

    public static synchronized void recordSample(long gameTime, long nowMs) {
        if (lastGameTime >= 0L && lastPacketMs >= 0L) {
            long deltaTicks = gameTime - lastGameTime;
            long deltaMs = nowMs - lastPacketMs;
            if (deltaTicks > 0L && deltaMs >= 200L && deltaMs <= 10_000L) {
                double instantTps = deltaTicks / (deltaMs / 1000.0);
                double clamped = Math.max(0.0, Math.min(20.0, instantTps));
                SAMPLES[sampleIndex] = clamped;
                sampleIndex = (sampleIndex + 1) % WINDOW_SIZE;
                if (sampleCount < WINDOW_SIZE) {
                    sampleCount++;
                }
                double sum = 0.0;
                for (int i = 0; i < sampleCount; i++) {
                    sum += SAMPLES[i];
                }
                cachedTps = sum / sampleCount;
            }
        }
        lastGameTime = gameTime;
        lastPacketMs = nowMs;
    }

    public static double getTps() {
        return cachedTps;
    }

    public static synchronized void reset() {
        lastGameTime = -1L;
        lastPacketMs = -1L;
        sampleIndex = 0;
        sampleCount = 0;
        cachedTps = 20.0;
    }
}
