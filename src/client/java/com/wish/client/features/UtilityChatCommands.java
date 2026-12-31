package com.wish.client.features;

import com.wish.client.WishClient;
import com.wish.client.config.ModConfig;
import com.wish.client.util.ChatUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class UtilityChatCommands {

    private static final long COMMAND_COOLDOWN_MS = 1000L;
    private static final long REPLY_DELAY_MS = 250L;
    private static final long REINVITE_DELAY_MS = 3000L;
    private static final long SELF_REINVITE_LEAVE_DELAY_MS = 250L;
    private static final long SELF_REINVITE_ACCEPT_DELAY_MS = 300L;
    private static final long SELF_REINVITE_WINDOW_MS = 15_000L;
    private static final long PENDING_DT_TTL_MS = 10 * 60 * 1000L;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static volatile long lastCommandTimeMs = 0L;
    private static volatile long pendingSelfReinviteUntilMs = 0L;
    private static volatile boolean pendingDt = false;
    private static volatile long pendingDtSetAtMs = 0L;
    private static volatile String pendingDtSender = "";
    private static volatile String pendingDtReason = "";

    private UtilityChatCommands() {
    }

    public static boolean hasPendingDt() {
        if (pendingDt && System.currentTimeMillis() - pendingDtSetAtMs > PENDING_DT_TTL_MS) {
            clearPendingDt();
            return false;
        }
        return pendingDt;
    }

    public static void clearPendingDt() {
        pendingDt = false;
        pendingDtSetAtMs = 0L;
        pendingDtSender = "";
        pendingDtReason = "";
    }

    public static void reset() {
        lastCommandTimeMs = 0L;
        pendingSelfReinviteUntilMs = 0L;
        pendingDt = false;
        pendingDtSetAtMs = 0L;
        pendingDtSender = "";
        pendingDtReason = "";
        PartyRosterTracker.reset();
    }

    public static void handleIncomingChat(String rawText) {
        if (rawText == null || rawText.isEmpty() || rawText.contains("[Wish]")) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        String myName = (mc != null && mc.player != null) ? mc.player.getScoreboardName() : "";
        String normalizedRaw = !myName.isEmpty() ? ChatUtils.replaceSpoofedName(rawText, myName) : rawText;
        String clean = SkyblockDetector.stripColorCodes(rawText).replace('\u00A0', ' ').trim();
        String cleanNormalized = SkyblockDetector.stripColorCodes(normalizedRaw).replace('\u00A0', ' ').trim();
        PartyRosterTracker.onChatMessage(cleanNormalized, myName);
        if (pendingSelfReinviteUntilMs > 0L) {
            if (System.currentTimeMillis() > pendingSelfReinviteUntilMs) {
                pendingSelfReinviteUntilMs = 0L;
            } else {
                String inviter = UtilityChatCommandsParser.extractPartyInviter(clean);
                if (inviter != null) {
                    pendingSelfReinviteUntilMs = 0L;
                    CompletableFuture.delayedExecutor(SELF_REINVITE_ACCEPT_DELAY_MS, TimeUnit.MILLISECONDS)
                            .execute(() -> sendServerCommand("p accept " + inviter));
                }
            }
        }
        if (pendingDt && UtilityChatCommandsParser.isRunEndLine(clean)) {
            triggerPendingDtReminder();
        }
        processChat(rawText, false);
    }

    public static void handleOutgoingChat(String rawMessage) {
        if (rawMessage == null || rawMessage.isEmpty()) {
            return;
        }
        processChat(rawMessage, true);
    }

    private static void processChat(String rawText, boolean outgoing) {
        Minecraft mc = Minecraft.getInstance();
        String myName = (mc != null && mc.player != null) ? mc.player.getScoreboardName() : "";
        String normalizedText = !myName.isEmpty() ? ChatUtils.replaceSpoofedName(rawText, myName) : rawText;

        UtilityChatCommandsParser.ParsedCommand parsed = UtilityChatCommandsParser.parseMessageBody(normalizedText);
        if (parsed == null) {
            return;
        }

        String prefix = ChatUtils.getChatPrefix(normalizedText);
        if (!isChannelEnabled(prefix)) {
            return;
        }

        String cmd = parsed.command();
        if (isInfoCommand(cmd)) {
            if (!tryAcquireCooldown()) {
                return;
            }
            handleInfoCommand(cmd, prefix);
            return;
        }

        if (!"/pc ".equals(prefix) || !UtilityChatCommandsParser.isStrictPartyChatMessage(normalizedText, outgoing)) {
            return;
        }

        String sender = resolveSender(normalizedText, outgoing, mc);
        handlePartyCommand(parsed, sender, mc);
    }

    private static boolean isInfoCommand(String cmd) {
        return switch (cmd) {
            case "!coords", "!co", "!ping", "!tps", "!fps", "!time" -> true;
            default -> false;
        };
    }

    private static void handleInfoCommand(String cmd, String prefix) {
        ModConfig cfg = ModConfig.INSTANCE;
        Minecraft mc = Minecraft.getInstance();
        String reply = null;

        switch (cmd) {
            case "!coords", "!co" -> {
                if (cfg.enableUtilCoords && mc != null && mc.player != null) {
                    reply = "x: " + mc.player.getBlockX()
                            + ", y: " + mc.player.getBlockY()
                            + ", z: " + mc.player.getBlockZ();
                }
            }
            case "!ping" -> {
                if (cfg.enableUtilPing) {
                    if (ServerPingTracker.getPingMs() < 0 && mc != null) {
                        mc.execute(() -> ServerPingTracker.requestProbe(mc));
                    }
                    CompletableFuture.delayedExecutor(350L, TimeUnit.MILLISECONDS)
                            .execute(() -> {
                                if (isChannelEnabled(prefix)) {
                                    int latency = resolveLocalPingMs(mc);
                                    WishClient.sendServerChatMessage(prefix, "Ping: " + latency + "ms");
                                }
                            });
                    return;
                }
            }
            case "!tps" -> {
                if (cfg.enableUtilTps) {
                    reply = String.format(Locale.ROOT, "TPS: %.1f", ServerTpsTracker.getTps());
                }
            }
            case "!fps" -> {
                if (cfg.enableUtilFps && mc != null) {
                    reply = "FPS: " + mc.getFps();
                }
            }
            case "!time" -> {
                if (cfg.enableUtilTime) {
                    reply = "Time: " + LocalTime.now().format(TIME_FORMATTER);
                }
            }
            default -> {
            }
        }

        if (reply != null && !reply.isEmpty()) {
            sendDelayedChat(prefix, reply);
        }
    }

    private static void handlePartyCommand(
            UtilityChatCommandsParser.ParsedCommand parsed,
            String sender,
            Minecraft mc
    ) {
        ModConfig cfg = ModConfig.INSTANCE;
        String cmd = parsed.command();

        String queueInstance = UtilityChatCommandsParser.resolveQueueInstance(cmd);
        if (queueInstance != null) {
            if (cfg.enableUtilQueue && tryAcquireCooldown()) {
                sendServerCommand("joininstance " + queueInstance);
            }
            return;
        }

        switch (cmd) {
            case "!warp", "!w" -> {
                if (cfg.enableUtilWarp && tryAcquireCooldown()) {
                    sendServerCommand("p warp");
                }
            }
            case "!allinvite", "!allinv", "!ai" -> {
                if (cfg.enableUtilAllinvite && tryAcquireCooldown()) {
                    sendServerCommand("p settings allinvite");
                }
            }
            case "!ko", "!kickoffline" -> {
                if (cfg.enableUtilKickOffline && tryAcquireCooldown()) {
                    sendServerCommand("p kickoffline");
                }
            }
            case "!kick", "!k" -> {
                if (!cfg.enableUtilKick) {
                    return;
                }
                String target = resolveAndValidateTarget(parsed.firstArg(), mc, true);
                String localName = (mc != null && mc.player != null) ? mc.player.getScoreboardName() : "";
                if (UtilityChatCommandsParser.isSamePlayer(target, localName)) {
                    return;
                }
                if (target != null && tryAcquireCooldown()) {
                    sendServerCommand("p kick " + target);
                }
            }
            case "!inv", "!invite" -> {
                if (!cfg.enableUtilInvite) {
                    return;
                }
                String target = resolveAndValidateTarget(parsed.firstArg(), mc, false);
                String localName = (mc != null && mc.player != null) ? mc.player.getScoreboardName() : "";
                if (UtilityChatCommandsParser.isSamePlayer(target, localName)) {
                    return;
                }
                if (target != null && tryAcquireCooldown()) {
                    sendServerCommand("p invite " + target);
                }
            }
            case "!pt", "!ptme", "!transfer" -> {
                if (!cfg.enableUtilPt) {
                    return;
                }
                String rawTarget = (!parsed.firstArg().isEmpty() && !"!".equals(parsed.firstArg()))
                        ? parsed.firstArg()
                        : sender;
                String target = resolveAndValidateTarget(rawTarget, mc, true);
                String localName = (mc != null && mc.player != null) ? mc.player.getScoreboardName() : "";
                if (UtilityChatCommandsParser.isSamePlayer(target, localName)) {
                    return;
                }
                if (target != null && tryAcquireCooldown()) {
                    sendServerCommand("p transfer " + target);
                }
            }
            case "!demote", "!d" -> {
                if (!cfg.enableUtilDemote) {
                    return;
                }
                String rawTarget = parsed.firstArg().isEmpty() ? sender : parsed.firstArg();
                String target = resolveAndValidateTarget(rawTarget, mc, true);
                String localName = (mc != null && mc.player != null) ? mc.player.getScoreboardName() : "";
                if (UtilityChatCommandsParser.isSamePlayer(target, localName)) {
                    return;
                }
                if (target != null && tryAcquireCooldown()) {
                    sendServerCommand("p demote " + target);
                }
            }
            case "!promote", "!p" -> {
                if (!cfg.enableUtilPromote) {
                    return;
                }
                String rawTarget = parsed.firstArg().isEmpty() ? sender : parsed.firstArg();
                String target = resolveAndValidateTarget(rawTarget, mc, true);
                String localName = (mc != null && mc.player != null) ? mc.player.getScoreboardName() : "";
                if (UtilityChatCommandsParser.isSamePlayer(target, localName)) {
                    return;
                }
                if (target != null && tryAcquireCooldown()) {
                    sendServerCommand("p promote " + target);
                }
            }
            case "!reinvite", "!reinv" -> {
                if (!cfg.enableUtilReinvite) {
                    return;
                }
                String rawTarget = parsed.firstArg().isEmpty() ? sender : parsed.firstArg();
                String target = resolveAndValidateTarget(rawTarget, mc, true);
                String localName = (mc != null && mc.player != null) ? mc.player.getScoreboardName() : "";
                if (UtilityChatCommandsParser.isSamePlayer(target, localName)) {
                    if (tryAcquireCooldown()) {
                        pendingSelfReinviteUntilMs = System.currentTimeMillis() + SELF_REINVITE_WINDOW_MS;
                        CompletableFuture.delayedExecutor(SELF_REINVITE_LEAVE_DELAY_MS, TimeUnit.MILLISECONDS)
                                .execute(() -> sendServerCommand("p leave"));
                    }
                    return;
                }
                if (target != null && tryAcquireCooldown()) {
                    sendServerCommand("p kick " + target);
                    CompletableFuture.delayedExecutor(REINVITE_DELAY_MS, TimeUnit.MILLISECONDS)
                            .execute(() -> sendServerCommand("p invite " + target));
                }
            }
            case "!dt" -> {
                if (!cfg.enableUtilDt || !tryAcquireCooldown()) {
                    return;
                }
                String cleanSender = (sender != null && !sender.isEmpty()) ? sender : "Someone";
                String cleanReason = ChatUtils.sanitizeForServerChat(parsed.restArgs());
                if (cleanReason.length() > 64) {
                    cleanReason = cleanReason.substring(0, 64);
                }
                pendingDt = true;
                pendingDtSetAtMs = System.currentTimeMillis();
                pendingDtSender = cleanSender;
                pendingDtReason = cleanReason;
                AutoRequeueManager.onDtRequested(cleanSender, cleanReason);
                String ack = cleanReason.isEmpty()
                        ? "DT noted for " + cleanSender + "."
                        : "DT noted for " + cleanSender + ": " + cleanReason;
                sendDelayedChat("/pc ", ack);
            }
            default -> {
            }
        }
    }

    private static void triggerPendingDtReminder() {
        String sender = pendingDtSender;
        String reason = pendingDtReason;
        pendingDt = false;
        pendingDtSetAtMs = 0L;
        pendingDtSender = "";
        pendingDtReason = "";

        String reminder = reason.isEmpty()
                ? "DT requested by " + sender + "!"
                : "DT requested by " + sender + ": " + reason;
        if (ModConfig.INSTANCE.enablePc) {
            sendDelayedChat("/pc ", reminder);
        }
    }

    private static synchronized boolean tryAcquireCooldown() {
        long now = System.currentTimeMillis();
        if (now - lastCommandTimeMs < COMMAND_COOLDOWN_MS) {
            return false;
        }
        lastCommandTimeMs = now;
        return true;
    }

    private static boolean isChannelEnabled(String prefix) {
        ModConfig cfg = ModConfig.INSTANCE;
        return ("/pc ".equals(prefix) && cfg.enablePc)
                || ("/gc ".equals(prefix) && cfg.enableGc)
                || ("/ac ".equals(prefix) && cfg.enableAc);
    }

    private static String resolveSender(String rawText, boolean outgoing, Minecraft mc) {
        if (outgoing && mc != null && mc.player != null) {
            return mc.player.getScoreboardName();
        }
        String extracted = ChatUtils.extractNameFromChat(rawText);
        if (extracted != null && !extracted.isEmpty()) {
            return extracted;
        }
        if (mc != null && mc.player != null) {
            return mc.player.getScoreboardName();
        }
        return "";
    }

    private static String resolveAndValidateTarget(String arg, Minecraft mc, boolean preferPartyMembers) {
        if (arg == null || arg.isEmpty()) {
            return null;
        }
        List<String> partyNames = preferPartyMembers ? PartyRosterTracker.getMembersSnapshot() : null;
        if (mc == null || mc.player == null) {
            return UtilityChatCommandsParser.resolveTargetUsername(arg, partyNames, null, null);
        }
        List<String> onlineNames = new ArrayList<>();
        List<String> rawTabDisplayNames = new ArrayList<>();
        String selfName = mc.player.getScoreboardName();
        if (selfName != null && !selfName.isEmpty()) {
            onlineNames.add(selfName);
        }
        if (mc.player.connection != null) {
            for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
                if (info == null) {
                    continue;
                }
                if (info.getProfile() != null && info.getProfile().name() != null) {
                    onlineNames.add(info.getProfile().name());
                }
                if (info.getTabListDisplayName() != null) {
                    rawTabDisplayNames.add(info.getTabListDisplayName().getString());
                }
            }
        }
        List<String> tabNames = UtilityChatCommandsParser.extractTabListUsernames(rawTabDisplayNames);
        if (preferPartyMembers) {
            return UtilityChatCommandsParser.resolveTargetUsername(arg, partyNames, onlineNames, tabNames);
        }
        return UtilityChatCommandsParser.resolveTargetUsername(arg, onlineNames, tabNames, null);
    }

    private static int resolveLocalPingMs(Minecraft mc) {
        int measured = ServerPingTracker.getPingMs();
        if (measured >= 0) {
            return measured;
        }
        if (mc == null || mc.player == null || mc.player.connection == null) {
            return 0;
        }
        PlayerInfo info = mc.player.connection.getPlayerInfo(mc.player.getUUID());
        return info != null ? Math.max(0, info.getLatency()) : 0;
    }

    private static void sendDelayedChat(String prefix, String message) {
        String cleanMsg = ChatUtils.sanitizeForServerChat(message);
        if (cleanMsg.isEmpty()) {
            return;
        }
        CompletableFuture.delayedExecutor(REPLY_DELAY_MS, TimeUnit.MILLISECONDS)
                .execute(() -> {
                    if (isChannelEnabled(prefix)) {
                        WishClient.sendServerChatMessage(prefix, cleanMsg);
                    }
                });
    }

    private static void sendServerCommand(String rawCommand) {
        String clean = ChatUtils.sanitizeForServerChat(rawCommand);
        if (clean.startsWith("/")) {
            clean = clean.substring(1).trim();
        }
        if (clean.isEmpty()) {
            return;
        }
        final String finalCmd = clean;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }
        mc.execute(() -> {
            if (mc.player != null && mc.player.connection != null) {
                mc.player.connection.sendCommand(finalCmd);
            }
        });
    }
}
