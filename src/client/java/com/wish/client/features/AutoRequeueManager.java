package com.wish.client.features;

import com.wish.client.WishClient;
import com.wish.client.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Automatically queues {@code /instancerequeue} after Dungeon or Kuudra runs,
 * canceling if someone requests downtime ({@code !dt} / {@code dt} / {@code downtime})
 * or leaves/disconnects/is kicked/disbands the party.
 */
public final class AutoRequeueManager {

    public static final float DEFAULT_DELAY_SEC = 3.0f;
    public static final float MIN_DELAY_SEC = 1.0f;
    public static final float MAX_DELAY_SEC = 10.0f;

    private static final Pattern DOWNTIME_BODY_PATTERN =
            Pattern.compile("(?i)(?:^|\\s)!dt(?:\\s|$|[!?.:,])");

    private static volatile boolean pendingRequeue = false;
    private static volatile long requeueAtMs = 0L;
    private static volatile String blockedReason = "";
    private static ClientLevel lastLevel = null;

    private AutoRequeueManager() {
    }

    public static float clampDelaySeconds(float sec) {
        if (Float.isNaN(sec) || Float.isInfinite(sec)) {
            return DEFAULT_DELAY_SEC;
        }
        return Math.max(MIN_DELAY_SEC, Math.min(MAX_DELAY_SEC, sec));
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
            if (cfg.enableAutoRequeueCancelOnDt && UtilityChatCommands.hasPendingDt()) {
                blockedReason = "";
                WishClient.sendLocalChatMessage("\u00A7e[Wish] Auto Requeue skipped (DT requested).");
                return;
            }
            if (!blockedReason.isEmpty()) {
                String reason = blockedReason;
                blockedReason = "";
                WishClient.sendLocalChatMessage("\u00A7e[Wish] Auto Requeue skipped (" + reason + ").");
                return;
            }
            float delaySec = clampDelaySeconds(cfg.autoRequeueDelaySec);
            pendingRequeue = true;
            requeueAtMs = System.currentTimeMillis() + Math.round(delaySec * 1000.0f);
            WishClient.sendLocalChatMessage(
                    String.format(Locale.ROOT, "\u00A7a[Wish] Auto Requeue in %.1fs...", delaySec)
            );
        }
    }

    public static void onClientTick(Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null) {
            return;
        }
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            pendingRequeue = false;
            blockedReason = "";
        }
        if (!pendingRequeue) {
            return;
        }
        if (!ModConfig.INSTANCE.enableAutoRequeue || (!SkyblockDetector.isInDungeon && !SkyblockDetector.isInKuudra)) {
            pendingRequeue = false;
            return;
        }
        if (System.currentTimeMillis() >= requeueAtMs) {
            pendingRequeue = false;
            if (mc.player.connection != null) {
                mc.player.connection.sendCommand("instancerequeue");
            }
        }
    }

    public static void reset() {
        pendingRequeue = false;
        requeueAtMs = 0L;
        blockedReason = "";
        lastLevel = null;
    }
}
