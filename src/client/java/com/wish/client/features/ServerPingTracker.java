package com.wish.client.features;

import com.wish.client.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

/**
 * Measures real round-trip latency using Minecraft's native ping/pong packets,
 * avoiding Hypixel's spoofed {@code 1ms} tab-list latency.
 */
public final class ServerPingTracker {

    private static final long PROBE_INTERVAL_MS = 5_000L;
    private static final long MAX_VALID_PING_MS = 10_000L;

    private static volatile int lastPingMs = -1;
    private static volatile long lastProbeSentMs = 0L;
    private static volatile long lastPongReceivedMs = 0L;

    private ServerPingTracker() {
    }

    public static void onPongReceived(long packetTimeMillis) {
        long rtt = Util.getMillis() - packetTimeMillis;
        recordRtt(rtt, System.currentTimeMillis());
    }

    public static void recordRtt(long rttMs, long nowMs) {
        if (rttMs >= 0L && rttMs <= MAX_VALID_PING_MS) {
            lastPingMs = (int) rttMs;
            lastPongReceivedMs = nowMs;
        }
    }

    public static int getPingMs() {
        return lastPingMs;
    }

    public static void requestProbe(Minecraft mc) {
        if (mc == null || mc.player == null || mc.player.connection == null || mc.isLocalServer()) {
            return;
        }
        lastProbeSentMs = System.currentTimeMillis();
        mc.player.connection.send(new ServerboundPingRequestPacket(Util.getMillis()));
    }

    public static void onClientTick(Minecraft mc) {
        if (!ModConfig.INSTANCE.enableUtilPing || mc == null || mc.player == null
                || mc.player.connection == null || mc.isLocalServer()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastProbeSentMs >= PROBE_INTERVAL_MS && now - lastPongReceivedMs >= PROBE_INTERVAL_MS) {
            requestProbe(mc);
        }
    }

    public static void reset() {
        lastPingMs = -1;
        lastProbeSentMs = 0L;
        lastPongReceivedMs = 0L;
    }
}
