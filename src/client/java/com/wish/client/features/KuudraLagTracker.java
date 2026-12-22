package com.wish.client.features;

import com.wish.client.config.ModConfig;
import com.wish.client.util.ChatUtils;
import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Tracks server TPS and total time lost to lag during Hypixel SkyBlock Kuudra runs.
 * Reuses the shared Dungeon lag HUD (HudStateContainer) so there is no duplicate overlay.
 */
public final class KuudraLagTracker {

    private static final long TICK_MS = 50L;
    private static final long CLIENT_FREEZE_THRESHOLD_MS = 500L;
    private static final long SERVER_FREEZE_DISPLAY_MS = 1500L;
    private static final long RUN_RESTART_COOLDOWN_MS = 8000L;

    private static volatile boolean inRun = false;
    private static volatile boolean hasRunEndedThisInstance = false;
    private static volatile boolean endTriggered = false;
    private static volatile long lastRunEndTimeMs = 0L;

    private static long startGameTime = -1L;
    private static long lastGameTime = -1L;
    private static long realStartTimeMs = 0L;
    private static long lastGameTimeChangeMs = 0L;
    private static long lastClientTickMs = 0L;

    private static long clientLagMs = 0L;
    private static long serverLagMs = 0L;

    private KuudraLagTracker() {
    }

    public static boolean isInRun() {
        return inRun;
    }

    public static void onClientTick(Minecraft mc) {
        if (!ModConfig.INSTANCE.enableKuudraLagTracker || !SkyblockDetector.isInKuudra || mc == null || mc.level == null) {
            lastClientTickMs = 0L;
            if (!SkyblockDetector.isInKuudra) {
                reset();
            } else if (!DungeonLagTracker.isInRun()) {
                HudStateContainer.updateLagState(false, 0, null);
            }
            return;
        }

        if (!inRun) {
            if (!DungeonLagTracker.isInRun()) {
                HudStateContainer.updateLagState(false, 0, null);
            }
            return;
        }

        long now = System.currentTimeMillis();
        long currentGameTime = mc.level.getGameTime();

        if (lastClientTickMs > 0L) {
            long clientDelta = now - lastClientTickMs;
            if (clientDelta >= CLIENT_FREEZE_THRESHOLD_MS) {
                clientLagMs += clientDelta;
                if (lastGameTimeChangeMs > 0L) {
                    lastGameTimeChangeMs += clientDelta;
                }
            }
        }
        lastClientTickMs = now;

        if (startGameTime < 0L) {
            startGameTime = currentGameTime;
            lastGameTime = currentGameTime;
            realStartTimeMs = now;
            lastGameTimeChangeMs = now;
        } else if (currentGameTime > lastGameTime) {
            long totalServerExpectedMs = (currentGameTime - startGameTime) * TICK_MS;
            long totalRealElapsedMs = now - realStartTimeMs;
            serverLagMs = computeServerLagMs(totalRealElapsedMs, totalServerExpectedMs, clientLagMs);

            lastGameTime = currentGameTime;
            lastGameTimeChangeMs = now;
        }

        long activeFreezeMs = 0L;
        boolean laggingNow = false;
        if (lastGameTimeChangeMs > 0L) {
            long sinceLastTick = now - lastGameTimeChangeMs;
            if (sinceLastTick > SERVER_FREEZE_DISPLAY_MS) {
                activeFreezeMs = sinceLastTick - 1000L;
                laggingNow = true;
            }
        }

        HudStateContainer.updateLagState(laggingNow, activeFreezeMs, mc.font);
    }

    public static void onScoreboardPhaseLine(String lowerCleanLine) {
        if (!ModConfig.INSTANCE.enableKuudraLagTracker || !SkyblockDetector.isInKuudra) {
            return;
        }
        if (isActivePhaseLine(lowerCleanLine) && !inRun && !hasRunEndedThisInstance) {
            if (System.currentTimeMillis() - lastRunEndTimeMs > RUN_RESTART_COOLDOWN_MS) {
                startRun();
            }
        }
    }

    public static void onChatMessage(String rawText) {
        if (!ModConfig.INSTANCE.enableKuudraLagTracker || rawText == null || rawText.isEmpty()) {
            return;
        }
        String clean = SkyblockDetector.stripColorCodes(rawText).trim();
        if (clean.isEmpty()) {
            return;
        }

        if (isRunStartMessage(clean)) {
            startRun();
            return;
        }

        if (inRun && !endTriggered && isRunEndMessage(clean)) {
            endTriggered = true;
            CompletableFuture.delayedExecutor(600, TimeUnit.MILLISECONDS, Minecraft.getInstance()).execute(() -> {
                if (!endTriggered) {
                    return;
                }
                long totalLagMs = clientLagMs + serverLagMs;
                String formatted = formatDuration(totalLagMs);

                if (ModConfig.INSTANCE.sendKuudraLagTimeLost) {
                    sendPartyMessage("Time lost to lag: " + formatted);
                }

                inRun = false;
                hasRunEndedThisInstance = true;
                endTriggered = false;
                lastRunEndTimeMs = System.currentTimeMillis();
                if (!DungeonLagTracker.isInRun()) {
                    HudStateContainer.updateLagState(false, 0, null);
                }
            });
        }
    }

    public static void reset() {
        boolean wasRunning = inRun;
        inRun = false;
        hasRunEndedThisInstance = false;
        endTriggered = false;
        startGameTime = -1L;
        lastGameTime = -1L;
        realStartTimeMs = 0L;
        lastGameTimeChangeMs = 0L;
        lastClientTickMs = 0L;
        clientLagMs = 0L;
        serverLagMs = 0L;
        if (wasRunning && !DungeonLagTracker.isInRun()) {
            HudStateContainer.updateLagState(false, 0, null);
        }
    }

    private static void startRun() {
        if (hasRunEndedThisInstance) {
            return;
        }
        inRun = true;
        endTriggered = false;
        startGameTime = -1L;
        lastGameTime = -1L;
        realStartTimeMs = System.currentTimeMillis();
        lastGameTimeChangeMs = 0L;
        lastClientTickMs = 0L;
        clientLagMs = 0L;
        serverLagMs = 0L;
    }

    private static void sendPartyMessage(String message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.player.connection == null) {
            return;
        }
        String safe = ChatUtils.sanitizeForServerChat(message);
        if (!safe.isEmpty()) {
            mc.player.connection.sendCommand("pc " + safe);
        }
    }

    public static long computeServerLagMs(long totalRealElapsedMs, long totalServerExpectedMs, long clientLagMs) {
        long lag = totalRealElapsedMs - (totalServerExpectedMs + clientLagMs);
        return Math.max(0L, lag);
    }

    public static String formatDuration(long totalMs) {
        long safeMs = Math.max(0L, totalMs);
        double seconds = safeMs / 1000.0;
        if (seconds >= 60.0) {
            int minutes = (int) (seconds / 60.0);
            double rem = seconds % 60.0;
            return String.format(Locale.US, "%dm %.2fs", minutes, rem);
        }
        return String.format(Locale.US, "%.2fs", seconds);
    }

    public static boolean isRunStartMessage(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty()) {
            return false;
        }
        return cleanLine.contains("Okay adventurers, I will go and fish up Kuudra")
                || cleanLine.contains("Elle: Okay adventurers, I will go and fish up Kuudra");
    }

    public static boolean isRunEndMessage(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty()) {
            return false;
        }
        return cleanLine.contains("KUUDRA DOWN!")
                || cleanLine.contains("KUUDRA DEFEATED")
                || cleanLine.equalsIgnoreCase("DEFEAT");
    }

    public static boolean isActivePhaseLine(String lowerCleanLine) {
        if (lowerCleanLine == null || lowerCleanLine.isEmpty()) {
            return false;
        }
        return lowerCleanLine.contains("retrieve supplies")
                || lowerCleanLine.contains("build ballista")
                || lowerCleanLine.contains("fuel ballista")
                || lowerCleanLine.contains("stun kuudra")
                || lowerCleanLine.contains("dps kuudra")
                || lowerCleanLine.contains("defeat kuudra");
    }
}
