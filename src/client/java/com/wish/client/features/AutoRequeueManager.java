package com.wish.client.features;

import com.wish.client.WishClient;
import com.wish.client.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

import java.util.Locale;
import java.util.regex.Pattern;

public final class AutoRequeueManager {

    public static final float DEFAULT_DELAY_SEC = 3.0f;
    public static final float MIN_DELAY_SEC = 1.0f;
    public static final float MAX_DELAY_SEC = 10.0f;
    public static final float GHOST_REQUEUE_MIN_DELAY_SEC = 3.0f;
    public static final long INSTANCE_COOLDOWN_MS = 30_000L;
    private static final long READY_FLASH_MS = 1_500L;
    private static final long SPECTATOR_RETRY_WINDOW_MS = 5_000L;
    private static final long SPECTATOR_RETRY_DELAY_MS = 1_500L;
    private static final int MAX_SPECTATOR_RETRIES = 2;

    private static final Pattern DOWNTIME_BODY_PATTERN =
            Pattern.compile("(?i)(?:^|\\s)!dt(?:\\s|$|[!?.:,])");
    private static final Pattern INSTANCE_COOLDOWN_MSG_PATTERN =
            Pattern.compile("(?i)(?:wait|cooldown|another instance)[^0-9]{0,25}(\\d{1,2})\\s*s");

    private static volatile boolean pendingRequeue = false;
    private static volatile long requeueAtMs = 0L;
    private static volatile long instanceCooldownEndMs = 0L;
    private static volatile long cooldownReadyUntilMs = 0L;
    private static volatile boolean wasInInstance = false;
    private static volatile String blockedReason = "";
    private static volatile boolean playerDiedInRun = false;
    private static volatile long lastAutoRequeueSentMs = 0L;
    private static volatile int spectatorRetryCount = 0;
    private static volatile boolean runEndHandled = false;
    private static volatile boolean cooldownTriggeredForInstance = false;
    private static ClientLevel lastLevel = null;

    private AutoRequeueManager() {
    }

    public static float clampDelaySeconds(float sec) {
        if (Float.isNaN(sec) || Float.isInfinite(sec)) {
            return DEFAULT_DELAY_SEC;
        }
        return Math.max(MIN_DELAY_SEC, Math.min(MAX_DELAY_SEC, sec));
    }

    public static float resolveEffectiveDelaySeconds(float configuredDelaySec, boolean playerIsGhost) {
        float base = clampDelaySeconds(configuredDelaySec);
        return playerIsGhost ? Math.max(base, GHOST_REQUEUE_MIN_DELAY_SEC) : base;
    }

    public static boolean isSelfGhostDeathLine(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty() || cleanLine.indexOf(':') >= 0) {
            return false;
        }
        String stripped = cleanLine.toLowerCase(Locale.ROOT).replace("☠", "").trim();
        return stripped.startsWith("you ") && stripped.contains("became a ghost");
    }

    public static boolean isSelfReviveLine(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty() || cleanLine.indexOf(':') >= 0) {
            return false;
        }
        String lower = cleanLine.toLowerCase(Locale.ROOT);
        return lower.contains("you were revived")
                || lower.contains("you have been revived")
                || lower.contains("you have respawned");
    }

    public static boolean isSpectatorCommandBlockedLine(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty() || cleanLine.indexOf(':') >= 0) {
            return false;
        }
        return cleanLine.toLowerCase(Locale.ROOT)
                .contains("you are not allowed to use that command as a spectator");
    }

    public static boolean isInstanceStartTrigger(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty()) {
            return false;
        }
        String lower = cleanLine.toLowerCase(Locale.ROOT);
        return lower.contains("entering the catacombs")
                || lower.contains("entering master mode")
                || lower.contains("[npc] elle: talk with me to begin")
                || lower.contains("you entered kuudra's hollow")
                || lower.contains("starting in 4 seconds");
    }

    public static int parseInstanceCooldownSeconds(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty()) {
            return -1;
        }
        String lower = cleanLine.toLowerCase(Locale.ROOT);
        if (lower.startsWith("party >") || lower.startsWith("p >")
                || lower.startsWith("guild >") || lower.startsWith("g >")
                || lower.startsWith("officer >") || lower.startsWith("co-op >")
                || lower.startsWith("from ") || lower.startsWith("to ")) {
            return -1;
        }
        var matcher = INSTANCE_COOLDOWN_MSG_PATTERN.matcher(cleanLine);
        if (!matcher.find()) {
            return -1;
        }
        try {
            int sec = Integer.parseInt(matcher.group(1));
            return (sec >= 1 && sec <= 30) ? sec : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    public static long computeRemainingCooldownMs(long nowMs, long endMs) {
        return Math.max(0L, endMs - nowMs);
    }

    public static void startInstanceCooldown(long nowMs, long durationMs) {
        instanceCooldownEndMs = nowMs + Math.max(0L, durationMs);
        cooldownReadyUntilMs = 0L;
    }

    private static void startInstanceCooldownOnce(long nowMs) {
        if (cooldownTriggeredForInstance) {
            return;
        }
        cooldownTriggeredForInstance = true;
        startInstanceCooldown(nowMs, INSTANCE_COOLDOWN_MS);
    }

    public static boolean isRunEndTrigger(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty()) {
            return false;
        }
        String lower = cleanLine.toLowerCase(Locale.ROOT);
        return lower.contains("> extra stats <")
                || lower.contains("kuudra down!")
                || lower.contains("kuudra defeated!");
    }

    public static boolean isPartyDowntimeMessage(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty()) {
            return false;
        }
        int colonIdx = cleanLine.indexOf(':');
        if (colonIdx <= 0 || colonIdx + 1 >= cleanLine.length()) {
            return false;
        }
        String header = cleanLine.substring(0, colonIdx).toLowerCase(Locale.ROOT).trim();
        if (!header.startsWith("party >") && !header.startsWith("p >")) {
            return false;
        }
        String body = cleanLine.substring(colonIdx + 1).trim();
        return DOWNTIME_BODY_PATTERN.matcher(body).find();
    }

    public static boolean isPartyLeaveOrDisbandLine(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty()) {
            return false;
        }
        String lower = cleanLine.toLowerCase(Locale.ROOT);
        return lower.contains("has left the party")
                || lower.contains("has been removed from the party")
                || lower.contains("was kicked from the party")
                || lower.contains("has disconnected, they have 5 minutes")
                || lower.contains("the party was disbanded")
                || lower.contains("you left the party")
                || lower.contains("you have been kicked from the party")
                || (lower.contains("the party leader,") && lower.contains("has disconnected"));
    }

    public static void onDtRequested(String sender, String reason) {
        if (!ModConfig.INSTANCE.enableAutoRequeueCancelOnDt) {
            return;
        }
        String label = (sender != null && !sender.isEmpty()) ? "DT (" + sender + ")" : "DT requested";
        blockedReason = label;
        if (pendingRequeue) {
            pendingRequeue = false;
            WishClient.sendLocalChatMessage("\u00A7e[Wish] Auto Requeue cancelled (DT requested).");
        }
    }

    public static void onChatMessage(String rawText) {
        if (rawText == null || rawText.isEmpty() || rawText.contains("[Wish]")) {
            return;
        }
        String clean = SkyblockDetector.stripColorCodes(rawText).replace('\u00A0', ' ').trim();
        if (clean.isEmpty()) {
            return;
        }

        ModConfig cfg = ModConfig.INSTANCE;
        long now = System.currentTimeMillis();
        if (isInstanceStartTrigger(clean)) {
            playerDiedInRun = false;
            spectatorRetryCount = 0;
            lastAutoRequeueSentMs = 0L;
            runEndHandled = false;
            startInstanceCooldownOnce(now);
        } else {
            int cdSec = parseInstanceCooldownSeconds(clean);
            if (cdSec > 0) {
                startInstanceCooldown(now, cdSec * 1000L);
            }
        }
        boolean inInstance = SkyblockDetector.isInDungeon || SkyblockDetector.isInKuudra;
        if (inInstance) {
            if (isSelfGhostDeathLine(clean)) {
                playerDiedInRun = true;
            } else if (isSelfReviveLine(clean)) {
                playerDiedInRun = false;
            }
        }
        if (isSpectatorCommandBlockedLine(clean)) {
            boolean canRetry = cfg.enableAutoRequeue
                    && inInstance
                    && lastAutoRequeueSentMs > 0L
                    && (now - lastAutoRequeueSentMs) <= SPECTATOR_RETRY_WINDOW_MS
                    && spectatorRetryCount < MAX_SPECTATOR_RETRIES
                    && !(cfg.enableAutoRequeueCancelOnDt && UtilityChatCommands.hasPendingDt())
                    && blockedReason.isEmpty();
            if (canRetry) {
                spectatorRetryCount++;
                pendingRequeue = true;
                requeueAtMs = now + SPECTATOR_RETRY_DELAY_MS;
                instanceCooldownEndMs = 0L;
                WishClient.sendLocalChatMessage("\u00A7e[Wish] Spectator block detected, retrying Auto Requeue in 1.5s...");
            }
        }
        if (cfg.enableAutoRequeueCancelOnDt && isPartyDowntimeMessage(clean)) {
            blockedReason = "DT in party chat";
            if (pendingRequeue) {
                pendingRequeue = false;
                WishClient.sendLocalChatMessage("\u00A7e[Wish] Auto Requeue cancelled (DT in party chat).");
            }
        }

        if (cfg.enableAutoRequeueCancelOnLeave && isPartyLeaveOrDisbandLine(clean)) {
            blockedReason = "Player left / party changed";
            if (pendingRequeue) {
                pendingRequeue = false;
                WishClient.sendLocalChatMessage("\u00A7e[Wish] Auto Requeue cancelled (player left / party changed).");
            }
        }

        if (cfg.enableAutoRequeue && isRunEndTrigger(clean)) {
            if (!SkyblockDetector.isInDungeon && !SkyblockDetector.isInKuudra) {
                return;
            }
            if (runEndHandled) {
                return;
            }
            runEndHandled = true;
            if (cfg.enableAutoRequeueCancelOnDt && UtilityChatCommands.hasPendingDt()) {
                blockedReason = "";
                return;
            }
            if (!blockedReason.isEmpty()) {
                String reason = blockedReason;
                blockedReason = "";
                WishClient.sendLocalChatMessage("\u00A7e[Wish] Auto Requeue skipped (" + reason + ").");
                return;
            }
            float configuredDelaySec = clampDelaySeconds(cfg.autoRequeueDelaySec);
            float delaySec = resolveEffectiveDelaySeconds(cfg.autoRequeueDelaySec, playerDiedInRun);
            spectatorRetryCount = 0;
            pendingRequeue = true;
            requeueAtMs = now + Math.round(delaySec * 1000.0f);
            if (playerDiedInRun && delaySec > configuredDelaySec) {
                WishClient.sendLocalChatMessage(
                        String.format(Locale.ROOT, "\u00A7a[Wish] Auto Requeue in %.1fs (ghost respawn delay)...", delaySec)
                );
            } else {
                WishClient.sendLocalChatMessage(
                        String.format(Locale.ROOT, "\u00A7a[Wish] Auto Requeue in %.1fs...", delaySec)
                );
            }
        }
    }

    public static void onClientTick(Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean inInstance = SkyblockDetector.isInDungeon || SkyblockDetector.isInKuudra;
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            pendingRequeue = false;
            blockedReason = "";
            playerDiedInRun = false;
            spectatorRetryCount = 0;
            lastAutoRequeueSentMs = 0L;
            runEndHandled = false;
            cooldownTriggeredForInstance = false;
            if (inInstance && !wasInInstance) {
                startInstanceCooldownOnce(now);
            }
        } else if (inInstance && !wasInInstance) {
            startInstanceCooldownOnce(now);
        }
        wasInInstance = inInstance;

        if (pendingRequeue) {
            if (!ModConfig.INSTANCE.enableAutoRequeue || !inInstance) {
                pendingRequeue = false;
            } else if (now >= requeueAtMs) {
                pendingRequeue = false;
                lastAutoRequeueSentMs = now;
                if (mc.player.connection != null) {
                    mc.player.connection.sendCommand("instancerequeue");
                }
            }
        }

        if (!ModConfig.INSTANCE.enableAutoRequeue || !ModConfig.INSTANCE.enableAutoRequeueHud) {
            HudStateContainer.updateRequeueCooldownState(false, 0, false, null);
            return;
        }

        long remMs = computeRemainingCooldownMs(now, instanceCooldownEndMs);
        if (remMs > 0L) {
            int deciseconds = (int) ((remMs + 99L) / 100L);
            HudStateContainer.updateRequeueCooldownState(true, deciseconds, false, mc.font);
        } else if (instanceCooldownEndMs > 0L) {
            instanceCooldownEndMs = 0L;
            cooldownReadyUntilMs = now + READY_FLASH_MS;
            HudStateContainer.updateRequeueCooldownState(true, 0, true, mc.font);
        } else if (now < cooldownReadyUntilMs) {
            HudStateContainer.updateRequeueCooldownState(true, 0, true, mc.font);
        } else {
            HudStateContainer.updateRequeueCooldownState(false, 0, false, null);
        }
    }

    public static void reset() {
        pendingRequeue = false;
        requeueAtMs = 0L;
        instanceCooldownEndMs = 0L;
        cooldownReadyUntilMs = 0L;
        wasInInstance = false;
        blockedReason = "";
        playerDiedInRun = false;
        lastAutoRequeueSentMs = 0L;
        spectatorRetryCount = 0;
        runEndHandled = false;
        cooldownTriggeredForInstance = false;
        lastLevel = null;
        HudStateContainer.updateRequeueCooldownState(false, 0, false, null);
    }
}
