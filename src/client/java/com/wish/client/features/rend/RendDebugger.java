package com.wish.client.features.rend;

import com.wish.client.WishClient;
import com.wish.client.config.ModConfig;
import com.wish.client.features.ServerPingTracker;
import com.wish.client.features.SkyblockDetector;
import com.wish.client.util.ChatUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public final class RendDebugger {

    static final int BACKBONE_BASE_TICKS = 22;
    static final int DEFAULT_ADVANCE_TICKS = 2;
    static final long DEFAULT_PING_DELAY_MS = 100L;
    private static final long MAX_RECORDING_MS = 4000L;
    private static final long POST_PULL_CLOSE_MS = 2000L;
    private static final long POST_PULL_HP_WINDOW_MS = 1000L;
    private static final long REPORT_HUD_DISPLAY_MS = 12_000L;
    private static final long REPORT_HUD_SUCCESS_DISPLAY_MS = 18_000L;
    private static long estimatedBackboneMs = 800L;
    private static final long THROW_RIGHT_CLICK_DEBOUNCE_MS = 120L;
    private static final long RAGNAROCK_DURATION_MS = 12_000L;
    private static final long RAG_MIN_COMPLETE_MS = 2_700L;
    private static final long RAG_CAST_END_GRACE_MS = 350L;
    private static final long RAG_ANNOUNCE_COOLDOWN_MS = 5_000L;
    private static final long SOTB_DURATION_MS = 12_000L;
    private static final long REAPER_DURATION_MS = 12_000L;
    private static final long TOXIC_POISON_TTL_MS = 90_000L;
    private static final long TERROR_STACK_TTL_MS = 8_000L;
    private static final int TAB_SCAN_INTERVAL_TICKS = 5;

    private static final KuudraTracker KUUDRA_TRACKER = new KuudraTracker();

    private static int tabScanTickCounter = 0;
    private static double cachedStrength = -1.0;
    private static double cachedCritDamage = -1.0;
    private static double bestStrength = -1.0;
    private static double bestCritDamage = -1.0;
    private static String cachedPet = "";
    private static long lastChatPetUpdateMs = 0L;
    private static boolean loadoutSwapUsed = false;
    private static boolean petChangedAfterSwap = false;
    private static long lastRagnarockMs = 0L;
    private static int lastRagnarockStrength = 0;
    private static boolean ragCastingActive = false;
    private static long ragCastStartMs = 0L;
    private static long ragLastCastingSeenMs = 0L;
    private static int ragEstimatedStrength = 0;
    private static boolean ragAnnouncedForCurrentCast = false;
    private static volatile long lastRagAnnounceMs = 0L;
    private static long lastSotbMs = 0L;
    private static int lastSotbStrength = 0;
    private static long lastReaperMs = 0L;
    private static long lastToxicPoisonMs = 0L;
    private static String lastTerrorStacks = "";
    private static long lastTerrorStacksMs = 0L;
    private static int preBoneArrowsFired = 0;
    private static long lastCommandCooldownMs = 0L;
    private static boolean wardrobeCurrentlyOpen = false;
    private static long wardrobeOpenMs = -1L;
    private static long wardrobeDurationMs = -1L;
    private static boolean startedInReaper = false;
    private static String lastArmorFingerprint = "";
    private static float lastPlayerMaxHealth = -1f;
    private static final boolean[] prevHotbarBoneState = new boolean[9];

    private static volatile boolean recording = false;
    private static final AtomicInteger serverTicksSinceThrow = new AtomicInteger(0);
    private static long attemptStartMs = 0L;
    private static int trackedBoneSlot = -1;
    private static boolean boneInFlight = false;
    private static boolean boneSeenAsGhastTear = false;
    private static long boneReturnMs = -1L;
    private static long armorSwapMs = -1L;
    private static double preSwapStrength = -1.0;
    private static double preSwapCritDamage = -1.0;
    private static String preSwapPet = "";
    private static boolean statsRefreshedAfterSwap = false;
    private static String pullArmorFingerprint = "";
    private static String petAtPull = "";
    private static String equippedSetName = "";
    private static boolean wardrobeOpenAtBackbone = false;
    private static int parasiticRightClicks = 0;
    private static long pullClickMs = -1L;
    private static boolean pullClickIsWeapon = false;
    private static double strengthAtPull = -1.0;
    private static double critDamageAtPull = -1.0;
    private static long pullDamageDealt = -1L;
    private static final Set<Integer> prePullHologramIds = new HashSet<>(32);
    private static final Set<Integer> preThrowBoneStandIds = new HashSet<>(16);
    private static int trackedBoneEntityId = -1;
    private static double boneThrowOriginX = 0.0;
    private static double boneThrowOriginY = 0.0;
    private static double boneThrowOriginZ = 0.0;
    private static double bonePrevX = 0.0;
    private static double bonePrevY = 0.0;
    private static double bonePrevZ = 0.0;
    private static boolean hasBonePrevPos = false;
    private static double boneMaxDistFromOrigin = 0.0;
    private static boolean boneEntityReturning = false;
    private static boolean boneHitFromEntity = false;
    private static String activePetAtBackbone = "";
    private static boolean mysticalForceError = false;
    private static boolean commandCooldownError = false;
    private static SkyBlockItemParser.ParsedItem throwWeapon = SkyBlockItemParser.ParsedItem.EMPTY;
    private static SkyBlockItemParser.ParsedItem pullWeapon = SkyBlockItemParser.ParsedItem.EMPTY;
    private static SkyBlockItemParser.ParsedItem backboneWeapon = SkyBlockItemParser.ParsedItem.EMPTY;
    private static KuudraTracker.PositionMetrics throwPosition = KuudraTracker.PositionMetrics.INVALID;
    private static KuudraTracker.PositionMetrics pullPosition = KuudraTracker.PositionMetrics.INVALID;
    private static float kuudraHpAtPull = -1f;
    private static float kuudraMaxHpAtPull = -1f;
    private static float kuudraMinHpAfterPull = -1f;
    private static boolean rendDamageChatSeen = false;
    private static String rendDamageChatSnippet = "";
    private static boolean kuudraDefeated = false;
    private static boolean hologramLogged = false;
    private static boolean pullNowSoundPlayed = false;
    private static final List<RendTimelineEvent> activeTimeline = new ArrayList<>(24);

    private static volatile RendDiagnosticAnalyzer.RendReport lastReport = null;

    private RendDebugger() {
    }

    public static boolean isRecording() {
        return recording;
    }

    public static void onServerPingTick() {
        if (recording) {
            serverTicksSinceThrow.incrementAndGet();
        }
    }

    private static boolean isContextAllowed() {
        return !ModConfig.INSTANCE.rendOnlyInKuudra || SkyblockDetector.isInKuudra;
    }

    public static KuudraTracker.KuudraState getKuudraState() {
        return KUUDRA_TRACKER.getState();
    }

    public static void reset() {
        KUUDRA_TRACKER.reset();
        tabScanTickCounter = 0;
        cachedStrength = -1.0;
        cachedCritDamage = -1.0;
        bestStrength = -1.0;
        bestCritDamage = -1.0;
        cachedPet = "";
        lastChatPetUpdateMs = 0L;
        loadoutSwapUsed = false;
        petChangedAfterSwap = false;
        lastRagnarockMs = 0L;
        lastRagnarockStrength = 0;
        ragCastingActive = false;
        ragCastStartMs = 0L;
        ragLastCastingSeenMs = 0L;
        ragEstimatedStrength = 0;
        ragAnnouncedForCurrentCast = false;
        lastRagAnnounceMs = 0L;
        lastSotbMs = 0L;
        lastSotbStrength = 0;
        lastReaperMs = 0L;
        lastToxicPoisonMs = 0L;
        lastTerrorStacks = "";
        lastTerrorStacksMs = 0L;
        preBoneArrowsFired = 0;
        lastCommandCooldownMs = 0L;
        wardrobeCurrentlyOpen = false;
        lastArmorFingerprint = "";
        lastPlayerMaxHealth = -1f;
        for (int i = 0; i < prevHotbarBoneState.length; i++) {
            prevHotbarBoneState[i] = false;
        }
        clearActiveAttempt();
        RendDebugHudOverlay.clearSnapshot();
    }

    public static void replayLastReport() {
        RendDiagnosticAnalyzer.RendReport report = lastReport;
        if (report == null || report.chatLines().isEmpty()) {
            WishClient.sendLocalChatMessage("\u00A7e[Wish] Aucun bilan Kuudra Rend enregistre pour cette session.");
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        RendDebugHudOverlay.showDiagnosticReport(mc != null ? mc.font : null, report, REPORT_HUD_DISPLAY_MS);
    }

    public static void onClientTick(Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null) {
            if (recording) {
                finishAttempt("Deconnexion / changement de monde");
            }
            RendDebugHudOverlay.clearSnapshot();
            return;
        }

        boolean debugEnabled = ModConfig.INSTANCE.enableRendDebugger;
        boolean hudEnabled = ModConfig.INSTANCE.enableRendDebugHud;
        boolean aimSpotEnabled = ModConfig.INSTANCE.enableRendBoneAimSpot;
        boolean ragEnabled = isRagnarockFeatureEnabled();
        long now = System.currentTimeMillis();
        if (ragEnabled) {
            tickRagnarockTracking(mc, now);
        }
        if (!debugEnabled && !hudEnabled && !aimSpotEnabled) {
            if (recording) {
                clearActiveAttempt();
            }
            RendDebugHudOverlay.clearSnapshot();
            return;
        }

        if (!isContextAllowed()) {
            if (recording) {
                finishAttempt("Sortie de Kuudra's Hollow");
            }
            preBoneArrowsFired = 0;
            KUUDRA_TRACKER.reset();
            RendDebugHudOverlay.clearLiveSnapshot();
            RendDebugHudOverlay.setPullCue(RendDebugHudOverlay.PullCueState.NONE);
            return;
        }

        KuudraTracker.KuudraState kuudra = KUUDRA_TRACKER.tick(mc);

        if (!debugEnabled && !hudEnabled) {
            if (recording) {
                clearActiveAttempt();
            }
            RendDebugHudOverlay.clearSnapshot();
            return;
        }

        tabScanTickCounter++;
        if (tabScanTickCounter >= TAB_SCAN_INTERVAL_TICKS || recording) {
            tabScanTickCounter = 0;
            refreshTabStats(mc);
        }

        updateScreenTracking(mc, now);
        updateArmorTracking(mc, now);
        updateHotbarBonemerangTracking(mc, kuudra, now);

        if (recording) {
            tickActiveRecording(mc, kuudra, now);
        }

        if (hudEnabled) {
            updateHudSnapshot(mc, kuudra);
        } else {
            RendDebugHudOverlay.clearLiveSnapshot();
        }
    }

    public static void onLeftClick(Minecraft mc) {
        if (!ModConfig.INSTANCE.enableRendDebugger || mc == null || mc.player == null || mc.level == null) {
            return;
        }
        if (!recording) {
            return;
        }
        Screen screen = mc.gui != null ? mc.gui.screen() : null;
        if (screen != null) {
            return;
        }

        SkyBlockItemParser.ParsedItem hand = SkyBlockItemParser.parse(mc.player.getMainHandItem());
        boolean isPullCandidate = hand.hasUltimateRend() || hand.hasUltimateDuplex() || hand.isBowLike() || hand.isBonemerang();
        if (pullClickMs >= 0L && (pullClickIsWeapon || !isPullCandidate)) {
            return;
        }

        long now = System.currentTimeMillis();
        long offset = now - attemptStartMs;
        pullClickMs = offset;
        pullClickIsWeapon = isPullCandidate;
        if (pullClickIsWeapon) {
            RendDebugHudOverlay.setPullCue(RendDebugHudOverlay.PullCueState.NONE);
        }
        refreshTabStats(mc);
        strengthAtPull = cachedStrength;
        critDamageAtPull = cachedCritDamage;
        pullArmorFingerprint = buildArmorFingerprint(mc);
        petAtPull = cachedPet;
        pullDamageDealt = -1L;
        KUUDRA_TRACKER.snapshotPrePullHologramIds(mc, prePullHologramIds);
        pullWeapon = hand;
        pullPosition = KUUDRA_TRACKER.measurePlayer(mc);

        KuudraTracker.KuudraState kuudra = KUUDRA_TRACKER.getState();
        if (kuudra.present()) {
            kuudraHpAtPull = kuudra.health();
            kuudraMaxHpAtPull = kuudra.maxHealth();
            kuudraMinHpAfterPull = kuudra.health();
        }

        RendTimelineEvent.Severity sev = pullWeapon.hasUltimateRend()
                ? RendTimelineEvent.Severity.OK
                : RendTimelineEvent.Severity.ERROR;
        String detail = pullWeapon.formatSummary();
        if (pullPosition.valid()) {
            detail += String.format(Locale.ROOT, " | %.1fm | %.0f\u00B0",
                    pullPosition.distanceToSurface(), pullPosition.lookAngleDeg());
        }
        addEvent(offset, sev, RendTimelineEvent.Category.PULL_CLICK, "Pull", detail);
    }

    public static void onRightClick(Minecraft mc) {
        if (!ModConfig.INSTANCE.enableRendDebugger || mc == null || mc.player == null || mc.level == null) {
            return;
        }
        if (!isContextAllowed()) {
            return;
        }
        Screen screen = mc.gui != null ? mc.gui.screen() : null;
        if (screen != null) {
            return;
        }

        ItemStack held = mc.player.getMainHandItem();
        SkyBlockItemParser.ParsedItem parsed = SkyBlockItemParser.parse(held);
        KuudraTracker.KuudraState kuudra = KUUDRA_TRACKER.getState();
        long now = System.currentTimeMillis();

        if (!recording) {
            boolean bossReady = !ModConfig.INSTANCE.rendOnlyInKuudra || kuudra.present();
            if (bossReady && parsed.isBonemerang() && held.getItem() == Items.BONE) {
                startAttempt(mc, parsed, mc.player.getInventory().getSelectedSlot(), now, false);
                return;
            }
            if (bossReady && parsed.isBowLike()) {
                preBoneArrowsFired++;
            }
            return;
        }

        long offset = now - attemptStartMs;
        if (pullClickMs < 0L && offset >= THROW_RIGHT_CLICK_DEBOUNCE_MS) {
            if (parsed.isIceSpray()) {
                addEvent(
                        offset,
                        RendTimelineEvent.Severity.INFO,
                        RendTimelineEvent.Category.RIGHT_CLICK,
                        "Ice Spray",
                        ""
                );
            } else if (parsed.isBowLike() || parsed.isBonemerang()) {
                parasiticRightClicks++;
                addEvent(
                        offset,
                        RendTimelineEvent.Severity.WARN,
                        RendTimelineEvent.Category.RIGHT_CLICK,
                        "Extra Right-Click",
                        parsed.formatSummary()
                );
            }
        }
    }

    public static void onChatMessage(String rawText) {
        if (rawText == null || rawText.isEmpty()) {
            return;
        }
        boolean ragEnabled = isRagnarockFeatureEnabled();
        boolean rendEnabled = ModConfig.INSTANCE.enableRendDebugger || ModConfig.INSTANCE.enableRendDebugHud;
        if (!ragEnabled && !rendEnabled) {
            return;
        }

        String clean = SkyblockDetector.stripColorCodes(rawText).trim();
        if (clean.isEmpty() || clean.contains("[Wish]")) {
            return;
        }

        long now = System.currentTimeMillis();

        if (RendDiagnosticAnalyzer.isRagnarockCancelledChat(clean)) {
            boolean wasCasting = ragCastingActive;
            ragCastingActive = false;
            lastRagnarockMs = 0L;
            lastRagnarockStrength = 0;
            if (ragEnabled && wasCasting) {
                announceRagnarockOnce("\u00A7cRagnarock ANNULE!", false, 0, now);
            }
        }

        int ragStr = RendDiagnosticAnalyzer.parseRagnarockStrength(clean);
        if (ragStr > 0) {
            lastRagnarockMs = now;
            lastRagnarockStrength = ragStr;
            ragCastingActive = false;
            if (ragEnabled) {
                announceRagnarockOnce(formatRagnarockChatMessage(ragStr), true, ragStr, now);
            }
            if (recording) {
                addEvent(now - attemptStartMs, RendTimelineEvent.Severity.OK,
                        RendTimelineEvent.Category.PET_BUFF, "Ragnarock", "+" + ragStr + " Str");
            }
        }

        if (!rendEnabled || !isContextAllowed()) {
            return;
        }

        String spawnDir = RendDiagnosticAnalyzer.parseSpawnDirection(clean);
        if (!spawnDir.isEmpty()) {
            KUUDRA_TRACKER.setAnnouncedDirection(spawnDir);
        }

        int sotbStr = RendDiagnosticAnalyzer.parseSotbStrength(clean);
        if (sotbStr > 0) {
            lastSotbMs = now;
            lastSotbStrength = sotbStr;
        }

        if (RendDiagnosticAnalyzer.isToxicArrowPoisonChat(clean)) {
            lastToxicPoisonMs = now;
        }

        String newPet = RendDiagnosticAnalyzer.parsePetChangeChat(clean);
        if (!newPet.isEmpty()) {
            cachedPet = newPet;
            lastChatPetUpdateMs = now;
            if (recording) {
                if (armorSwapMs >= 0L) {
                    petChangedAfterSwap = true;
                }
                addEvent(now - attemptStartMs, RendTimelineEvent.Severity.INFO,
                        RendTimelineEvent.Category.PET_BUFF, "Pet equipe", newPet);
            }
        }

        String equipped = RendDiagnosticAnalyzer.parseEquippedSet(clean);
        if (!equipped.isEmpty()) {
            if (RendDiagnosticAnalyzer.isReaperSetName(equipped)) {
                lastReaperMs = now;
            } else if (recording) {
                loadoutSwapUsed = true;
            }
            if (recording) {
                recordArmorSwap(now, equipped);
            }
        }

        if (RendDiagnosticAnalyzer.isCommandCooldownError(clean)) {
            lastCommandCooldownMs = now;
            if (recording) {
                commandCooldownError = true;
                addEvent(now - attemptStartMs, RendTimelineEvent.Severity.ERROR,
                        RendTimelineEvent.Category.CHAT_ERROR, "Command Cooldown", "/wd blocked");
            }
        }

        if (recording) {
            if (RendDiagnosticAnalyzer.isMysticalForceError(clean)) {
                mysticalForceError = true;
                addEvent(now - attemptStartMs, RendTimelineEvent.Severity.ERROR,
                        RendTimelineEvent.Category.CHAT_ERROR, "Ability Blocked", "mystical force");
            }
            if (pullClickMs >= 0L) {
                Minecraft mc = Minecraft.getInstance();
                String playerName = (mc != null && mc.player != null) ? mc.player.getName().getString() : "";
                if (playerName.isEmpty() && mc != null && mc.getUser() != null) {
                    playerName = mc.getUser().getName();
                }
                String displayName = (mc != null && mc.player != null)
                        ? SkyblockDetector.stripColorCodes(mc.player.getDisplayName().getString())
                        : "";
                if (RendDiagnosticAnalyzer.isRendDamageChatForPlayer(clean, playerName, displayName)) {
                    rendDamageChatSeen = true;
                    rendDamageChatSnippet = clean.length() > 48 ? clean.substring(0, 48) : clean;
                    addEvent(now - attemptStartMs, RendTimelineEvent.Severity.OK,
                            RendTimelineEvent.Category.RESULT, "Rend Damage", rendDamageChatSnippet);
                }
            }
            if (RendDiagnosticAnalyzer.isKuudraDefeatedChat(clean)) {
                kuudraDefeated = true;
                addEvent(now - attemptStartMs, RendTimelineEvent.Severity.OK,
                        RendTimelineEvent.Category.RESULT, "Kuudra Defeated", "");
                finishAttempt("Kuudra defeated");
            }
        }
    }

    public static void onActionBarMessage(Component component) {
        if (component == null) {
            return;
        }
        boolean ragEnabled = isRagnarockFeatureEnabled();
        boolean rendEnabled = ModConfig.INSTANCE.enableRendDebugger || ModConfig.INSTANCE.enableRendDebugHud;
        if (!ragEnabled && !rendEnabled) {
            return;
        }
        String raw = component.getString();
        if (raw == null || raw.isEmpty()) {
            return;
        }
        if (RendDiagnosticAnalyzer.isRagnarockCastingActionBar(raw)) {
            long now = System.currentTimeMillis();
            if (shouldStartRagnarockCast(ragCastingActive, now, lastRagAnnounceMs)) {
                ragCastingActive = true;
                ragCastStartMs = now;
                ragAnnouncedForCurrentCast = false;
                ragEstimatedStrength = 0;
            }
            if (ragCastingActive) {
                ragLastCastingSeenMs = now;
                if (ragEstimatedStrength <= 0) {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc != null && mc.player != null) {
                        ItemStack hand = mc.player.getMainHandItem();
                        if (SkyBlockItemParser.parse(hand).isRagnarockAxe()) {
                            ragEstimatedStrength = SkyBlockItemParser.parseRagnarockBuffStrength(hand);
                        }
                    }
                }
            }
        }
        if (!rendEnabled || !isContextAllowed()) {
            return;
        }
        String stacks = RendDiagnosticAnalyzer.parseTerrorStacks(raw);
        if (!stacks.isEmpty()) {
            lastTerrorStacks = stacks;
            lastTerrorStacksMs = System.currentTimeMillis();
        }
    }

    static boolean isRagnarockCompleteSound(String soundPath, float pitch) {
        if (soundPath == null || soundPath.isEmpty()) {
            return false;
        }
        if (Math.abs(pitch - 1.4920635f) >= 0.001f) {
            return false;
        }
        String lower = soundPath.toLowerCase(Locale.ROOT);
        return lower.contains("wolf") && lower.contains("death");
    }

    public static void onSoundPacket(ClientboundSoundPacket packet) {
        if (packet == null) {
            return;
        }
        boolean ragEnabled = isRagnarockFeatureEnabled();
        boolean rendEnabled = ModConfig.INSTANCE.enableRendDebugger || ModConfig.INSTANCE.enableRendDebugHud;
        if (!ragEnabled && !rendEnabled) {
            return;
        }
        if (packet.getSound() == null || packet.getSound().value() == null) {
            return;
        }
        String soundPath = packet.getSound().value().location().getPath();
        if (!isRagnarockCompleteSound(soundPath, packet.getPitch())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }
        mc.execute(() -> {
            if (mc.player == null) {
                return;
            }
            long now = System.currentTimeMillis();
            ItemStack hand = mc.player.getMainHandItem();
            boolean holdingRag = SkyBlockItemParser.parse(hand).isRagnarockAxe();
            if (!holdingRag && !(ragCastingActive && (now - ragCastStartMs) >= 2_000L)) {
                return;
            }
            int strength = holdingRag ? SkyBlockItemParser.parseRagnarockBuffStrength(hand) : 0;
            if (strength <= 0 && ragEstimatedStrength > 0) {
                strength = ragEstimatedStrength;
            }
            lastRagnarockMs = now;
            lastRagnarockStrength = strength;
            ragCastingActive = false;
            if (ragEnabled) {
                announceRagnarockOnce(formatRagnarockChatMessage(strength), true, strength, now);
            }
            if (recording) {
                addEvent(now - attemptStartMs, RendTimelineEvent.Severity.OK,
                        RendTimelineEvent.Category.PET_BUFF, "Ragnarock", strength > 0 ? "+" + strength + " Str" : "Active");
            }
        });
    }

    private static boolean isRagnarockFeatureEnabled() {
        return ModConfig.INSTANCE.enableRagnarockChat || ModConfig.INSTANCE.enableRagnarockHud;
    }

    static boolean shouldStartRagnarockCast(boolean currentlyCasting, long now, long lastAnnounceMs) {
        return !currentlyCasting && (now - lastAnnounceMs) >= RAG_ANNOUNCE_COOLDOWN_MS;
    }

    private static synchronized void announceRagnarockOnce(String localMessage, boolean sendParty, int strength, long now) {
        if (ragAnnouncedForCurrentCast || (now - lastRagAnnounceMs) < RAG_ANNOUNCE_COOLDOWN_MS) {
            return;
        }
        ragAnnouncedForCurrentCast = true;
        lastRagAnnounceMs = now;
        if (ModConfig.INSTANCE.enableRagnarockChat) {
            WishClient.sendLocalChatMessage(localMessage);
        }
        if (ModConfig.INSTANCE.enableRagnarockHud) {
            RendDebugHudOverlay.showRagnarockHud(strength);
        }
        if (sendParty && ModConfig.INSTANCE.enableRagnarockPartyChat) {
            sendRagnarockPartyMessage(strength);
        }
    }

    static String formatRagnarockPartyMessage(int strength) {
        if (strength > 0) {
            return "Ragnarock \u00BB +" + strength + "\u2741 Strength";
        }
        return "Ragnarock \u00BB Active";
    }

    private static void sendRagnarockPartyMessage(int strength) {
        if (!ModConfig.INSTANCE.enableRagnarockPartyChat) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.player.connection == null) {
            return;
        }
        String safe = ChatUtils.sanitizeForServerChat(formatRagnarockPartyMessage(strength));
        if (!safe.isEmpty()) {
            mc.player.connection.sendCommand("pc " + safe);
        }
    }

    static String formatRagnarockChatMessage(int strength) {
        if (strength > 0) {
            return "\u00A7fRagnarock \u00A78\u00BB \u00A7c+" + strength + "\u2741 Strength";
        }
        return "\u00A7fRagnarock \u00A78\u00BB \u00A7aActive";
    }

    private static void tickRagnarockTracking(Minecraft mc, long now) {
        if (!ragCastingActive || mc == null || mc.player == null) {
            return;
        }
        ItemStack hand = mc.player.getMainHandItem();
        boolean holdingRag = SkyBlockItemParser.parse(hand).isRagnarockAxe();
        if (holdingRag && ragEstimatedStrength <= 0) {
            ragEstimatedStrength = SkyBlockItemParser.parseRagnarockBuffStrength(hand);
        }
        long castElapsed = now - ragCastStartMs;
        if (!holdingRag && castElapsed < RAG_MIN_COMPLETE_MS) {
            ragCastingActive = false;
            lastRagnarockMs = 0L;
            lastRagnarockStrength = 0;
            announceRagnarockOnce("\u00A7cRagnarock ANNULE! \u00A77(switch trop tot: " + castElapsed + "ms)", false, 0, now);
        } else if (castElapsed >= 2_900L && (now - ragLastCastingSeenMs) >= 400L) {
            ragCastingActive = false;
            lastRagnarockMs = now;
            lastRagnarockStrength = ragEstimatedStrength;
            announceRagnarockOnce(formatRagnarockChatMessage(ragEstimatedStrength), true, ragEstimatedStrength, now);
        } else if (castElapsed > 4_500L) {
            ragCastingActive = false;
        }
    }

    private static void startAttempt(Minecraft mc, SkyBlockItemParser.ParsedItem weapon, int slot, long now, boolean alreadyGhastTear) {
        clearActiveAttempt();
        recording = true;
        attemptStartMs = now;
        serverTicksSinceThrow.set(0);
        trackedBoneSlot = slot;
        boneInFlight = true;
        boneSeenAsGhastTear = alreadyGhastTear;
        throwWeapon = weapon;
        if (mc.player != null) {
            Vec3 eye = mc.player.getEyePosition();
            boneThrowOriginX = eye.x;
            boneThrowOriginY = eye.y;
            boneThrowOriginZ = eye.z;
        }
        preThrowBoneStandIds.clear();
        if (mc.level != null) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof ArmorStand stand && isBoneHoldingArmorStand(stand)) {
                    preThrowBoneStandIds.add(stand.getId());
                }
            }
        }
        if (lastCommandCooldownMs > 0L && (now - lastCommandCooldownMs) <= 2000L) {
            commandCooldownError = true;
        }
        refreshTabStats(mc);
        throwPosition = KUUDRA_TRACKER.measurePlayer(mc);
        lastArmorFingerprint = buildArmorFingerprint(mc);
        String startFpUpper = lastArmorFingerprint.toUpperCase(Locale.ROOT);
        startedInReaper = startFpUpper.contains("REAPER_CHESTPLATE")
                || startFpUpper.contains("REAPER_LEGGINGS")
                || startFpUpper.contains("REAPER_BOOTS");
        wardrobeOpenMs = wardrobeCurrentlyOpen ? now : -1L;
        wardrobeDurationMs = -1L;
        lastPlayerMaxHealth = mc.player != null ? mc.player.getMaxHealth() : -1f;

        RendTimelineEvent.Severity sev = weapon.hasUltimateRend()
                ? RendTimelineEvent.Severity.OK
                : RendTimelineEvent.Severity.WARN;
        String detail = weapon.formatSummary();
        if (throwPosition.valid() && throwPosition.aboveRoof()) {
            sev = RendTimelineEvent.Severity.WARN;
            detail += " | Roof!";
        }
        addEvent(0L, sev, RendTimelineEvent.Category.BONE_THROW, "Bonemerang", detail);
    }

    private static void tickActiveRecording(Minecraft mc, KuudraTracker.KuudraState kuudra, long now) {
        long elapsed = now - attemptStartMs;

        if (mc.player.isDeadOrDying() || mc.player.getHealth() <= 0f) {
            addEvent(elapsed, RendTimelineEvent.Severity.ERROR, RendTimelineEvent.Category.RESULT, "Mort du joueur", "");
            finishAttempt("Mort du joueur");
            return;
        }

        if (!hologramLogged && kuudra.present()) {
            String holo = KUUDRA_TRACKER.findRecentDamageHologram(mc);
            if (!holo.isEmpty()) {
                hologramLogged = true;
                addEvent(elapsed, RendTimelineEvent.Severity.INFO,
                        RendTimelineEvent.Category.BONE_RETURN, "Hologramme degats Kuudra", holo);
            }
        }

        if (boneInFlight && boneReturnMs < 0L) {
            updateBonemerangEntityTracking(mc, kuudra, now);
            int targetTicks = resolveTargetBackboneTicks(getEffectivePullPingMs());
            if (boneInFlight && boneReturnMs < 0L && serverTicksSinceThrow.get() >= targetTicks) {
                onBoneReturned(mc, now, false);
            }
        }

        if (pullClickMs >= 0L) {
            if (pullClickIsWeapon) {
                RendDebugHudOverlay.setPullCue(RendDebugHudOverlay.PullCueState.NONE);
            } else {
                updatePullCue(mc, elapsed);
            }
            if (pullArmorFingerprint.isEmpty() || pullArmorFingerprint.equals(buildArmorFingerprint(mc))) {
                strengthAtPull = cachedStrength;
                critDamageAtPull = cachedCritDamage;
                petAtPull = cachedPet;
                if (!statsRefreshedAfterSwap && armorSwapMs >= 0L) {
                    boolean strChanged = preSwapStrength >= 0.0 && cachedStrength >= 0.0
                            && Math.abs(cachedStrength - preSwapStrength) >= 5.0;
                    boolean cdChanged = preSwapCritDamage >= 0.0 && cachedCritDamage >= 0.0
                            && Math.abs(cachedCritDamage - preSwapCritDamage) >= 5.0;
                    boolean petChanged = !preSwapPet.isEmpty() && !cachedPet.isEmpty()
                            && !cachedPet.equals(preSwapPet);
                    if (strChanged || cdChanged || petChanged) {
                        statsRefreshedAfterSwap = true;
                    }
                    if (petChanged) {
                        petChangedAfterSwap = true;
                    }
                }
            }
            long sincePull = elapsed - pullClickMs;
            if (sincePull <= POST_PULL_HP_WINDOW_MS) {
                if (kuudra.present()) {
                    if (kuudraMinHpAfterPull < 0f || kuudra.health() < kuudraMinHpAfterPull) {
                        kuudraMinHpAfterPull = kuudra.health();
                    }
                }
                long newDmg = KUUDRA_TRACKER.findMaxNewDamageHologram(mc, prePullHologramIds);
                if (newDmg > pullDamageDealt) {
                    pullDamageDealt = newDmg;
                }
            }
            if (sincePull >= POST_PULL_CLOSE_MS) {
                finishAttempt("Fenetre post-pull terminee");
                return;
            }
        } else {
            updatePullCue(mc, elapsed);
        }

        if (elapsed >= MAX_RECORDING_MS) {
            finishAttempt("Timeout 4.0s");
        }
    }

    private static void updateHotbarBonemerangTracking(Minecraft mc, KuudraTracker.KuudraState kuudra, long now) {
        Inventory inv = mc.player.getInventory();
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = inv.getItem(slot);
            boolean isBone = stack.getItem() == Items.BONE;
            boolean isGhastTear = stack.getItem() == Items.GHAST_TEAR;

            boolean bossReady = !ModConfig.INSTANCE.rendOnlyInKuudra || kuudra.present();
            if (!recording && ModConfig.INSTANCE.enableRendDebugger && bossReady
                    && prevHotbarBoneState[slot] && isGhastTear) {
                SkyBlockItemParser.ParsedItem parsed = SkyBlockItemParser.parse(stack);
                if (parsed.isBonemerang()) {
                    startAttempt(mc, parsed, slot, now, true);
                }
            } else if (recording && boneInFlight && boneReturnMs < 0L) {
                boolean matchesTracked = (slot == trackedBoneSlot) || (trackedBoneSlot < 0);
                if (matchesTracked && isGhastTear) {
                    boneSeenAsGhastTear = true;
                }
                if (matchesTracked && isBone && !prevHotbarBoneState[slot]
                        && (boneSeenAsGhastTear || (now - attemptStartMs) >= 250L)) {
                    SkyBlockItemParser.ParsedItem parsed = SkyBlockItemParser.parse(stack);
                    if (parsed.isBonemerang() || slot == trackedBoneSlot) {
                        onBoneReturned(mc, now, false);
                    }
                }
            }

            prevHotbarBoneState[slot] = isBone;
        }
    }

    private static boolean isBoneHoldingArmorStand(ArmorStand stand) {
        return stand.getMainHandItem().getItem() == Items.BONE
                || stand.getOffhandItem().getItem() == Items.BONE
                || stand.getItemBySlot(EquipmentSlot.HEAD).getItem() == Items.BONE;
    }

    private static void updateBonemerangEntityTracking(Minecraft mc, KuudraTracker.KuudraState kuudra, long now) {
        if (mc.level == null) {
            return;
        }
        long elapsed = now - attemptStartMs;
        if (trackedBoneEntityId < 0) {
            if (elapsed > 450L) {
                return;
            }
            int bestId = -1;
            double bestDistSq = 144.0;
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof ArmorStand stand) || !stand.isAlive()) {
                    continue;
                }
                if (preThrowBoneStandIds.contains(stand.getId()) || !isBoneHoldingArmorStand(stand)) {
                    continue;
                }
                double dx = stand.getX() - boneThrowOriginX;
                double dy = stand.getY() - boneThrowOriginY;
                double dz = stand.getZ() - boneThrowOriginZ;
                double distSq = dx * dx + dy * dy + dz * dz;
                if (distSq <= bestDistSq) {
                    bestDistSq = distSq;
                    bestId = stand.getId();
                }
            }
            if (bestId >= 0) {
                trackedBoneEntityId = bestId;
            } else {
                return;
            }
        }

        Entity entity = mc.level.getEntity(trackedBoneEntityId);
        if (entity instanceof ArmorStand stand && stand.isAlive()) {
            double sx = stand.getX();
            double sy = stand.getY();
            double sz = stand.getZ();
            double dx = sx - boneThrowOriginX;
            double dy = sy - boneThrowOriginY;
            double dz = sz - boneThrowOriginZ;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist > boneMaxDistFromOrigin) {
                boneMaxDistFromOrigin = dist;
            }
            if (!boneEntityReturning && boneMaxDistFromOrigin >= 1.5 && dist < boneMaxDistFromOrigin - 0.35) {
                boneEntityReturning = true;
            }
            if (boneEntityReturning && kuudra.present()) {
                double x0 = hasBonePrevPos ? bonePrevX : sx;
                double y0 = hasBonePrevPos ? bonePrevY : sy;
                double z0 = hasBonePrevPos ? bonePrevZ : sz;
                if (KUUDRA_TRACKER.boneSegmentHitsKuudra(x0, y0, z0, sx, sy, sz, 1.5)) {
                    onBoneReturned(mc, now, true);
                    return;
                }
            }
            if (elapsed >= 200L && detectEarlyBackHit(mc, stand)) {
                onBoneReturned(mc, now, true);
                return;
            }
            bonePrevX = sx;
            bonePrevY = sy;
            bonePrevZ = sz;
            hasBonePrevPos = true;
        } else if (boneEntityReturning) {
            onBoneReturned(mc, now, false);
        }
    }

    static boolean isPointBehindTarget(
            double targetX, double targetZ, double lookX, double lookZ, double boneX, double boneZ
    ) {
        double toX = boneX - targetX;
        double toZ = boneZ - targetZ;
        double toLenSq = toX * toX + toZ * toZ;
        if (toLenSq <= 1.0E-4) {
            return false;
        }
        double lookLenSq = lookX * lookX + lookZ * lookZ;
        if (lookLenSq <= 1.0E-4) {
            return false;
        }
        double dot = (lookX * toX + lookZ * toZ) / Math.sqrt(lookLenSq * toLenSq);
        return dot < -0.35;
    }

    private static boolean detectEarlyBackHit(Minecraft mc, ArmorStand boneStand) {
        if (mc.level == null || mc.player == null) {
            return false;
        }
        double sx = boneStand.getX();
        double sy = boneStand.getY();
        double sz = boneStand.getZ();
        int playerId = mc.player.getId();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity target) || !target.isAlive()
                    || target.getId() == playerId || target instanceof ArmorStand) {
                continue;
            }
            double radius = 0.6 + (target.getBbWidth() * 0.5);
            if (target.distanceToSqr(sx, sy, sz) > radius * radius) {
                continue;
            }
            Vec3 look = target.getViewVector(1.0f);
            if (isPointBehindTarget(target.getX(), target.getZ(), look.x, look.z, sx, sz)) {
                return true;
            }
        }
        return false;
    }

    private static void onBoneReturned(Minecraft mc, long now, boolean fromEntity) {
        boneInFlight = false;
        boneHitFromEntity = fromEntity;
        boneReturnMs = now - attemptStartMs;
        if (boneReturnMs >= 350L && boneReturnMs <= 2000L && fromEntity) {
            estimatedBackboneMs = (estimatedBackboneMs * 2L + boneReturnMs) / 3L;
        } else if (boneReturnMs >= 350L && boneReturnMs <= 2000L && estimatedBackboneMs <= 0L) {
            estimatedBackboneMs = boneReturnMs;
        }
        refreshTabStats(mc);
        activePetAtBackbone = cachedPet;
        wardrobeOpenAtBackbone = wardrobeCurrentlyOpen;

        SkyBlockItemParser.ParsedItem bbHand = mc != null && mc.player != null
                ? SkyBlockItemParser.parse(mc.player.getMainHandItem())
                : SkyBlockItemParser.ParsedItem.EMPTY;
        backboneWeapon = bbHand;

        RendTimelineEvent.Severity sev = RendTimelineEvent.Severity.OK;
        StringBuilder detail = new StringBuilder();
        if (wardrobeOpenAtBackbone) {
            sev = RendTimelineEvent.Severity.ERROR;
            detail.append("/wd open! ");
        }
        if (armorSwapMs < 0L) {
            sev = RendTimelineEvent.Severity.WARN;
            detail.append("no swap yet");
        } else {
            detail.append("+").append(boneReturnMs - armorSwapMs).append("ms");
        }
        if (bbHand.isBackboneHoldWeapon()) {
            detail.append(" | ").append(bbHand.formatSummary());
        } else {
            if (sev == RendTimelineEvent.Severity.OK) {
                sev = RendTimelineEvent.Severity.WARN;
            }
            detail.append(" | Hand: ").append(bbHand.formatSummary());
        }

        addEvent(boneReturnMs, sev, RendTimelineEvent.Category.BONE_RETURN, "Backbone", detail.toString().trim());
    }

    private static void updateScreenTracking(Minecraft mc, long now) {
        Screen screen = mc.gui != null ? mc.gui.screen() : null;
        boolean nowWardrobe = false;
        String title = "";
        if (screen instanceof AbstractContainerScreen<?> container) {
            title = SkyblockDetector.stripColorCodes(container.getTitle().getString()).trim();
            nowWardrobe = RendDiagnosticAnalyzer.isWardrobeOrLoadoutTitle(title);
        }

        if (nowWardrobe && !wardrobeCurrentlyOpen) {
            wardrobeCurrentlyOpen = true;
            if (recording) {
                if (wardrobeOpenMs < 0L) {
                    wardrobeOpenMs = now;
                }
                addEvent(now - attemptStartMs, RendTimelineEvent.Severity.INFO,
                        RendTimelineEvent.Category.WARDROBE, "Open /wd", "");
            }
        } else if (!nowWardrobe && wardrobeCurrentlyOpen) {
            wardrobeCurrentlyOpen = false;
            if (recording) {
                if (wardrobeOpenMs >= 0L && wardrobeDurationMs < 0L) {
                    wardrobeDurationMs = Math.max(0L, now - wardrobeOpenMs);
                }
                addEvent(now - attemptStartMs, RendTimelineEvent.Severity.INFO,
                        RendTimelineEvent.Category.WARDROBE, "Close /wd", "");
            }
        }
    }

    private static void updateArmorTracking(Minecraft mc, long now) {
        String fp = buildArmorFingerprint(mc);
        float maxHp = mc.player.getMaxHealth();

        String fpUpper = fp.toUpperCase(Locale.ROOT);
        if (fpUpper.contains("REAPER_CHESTPLATE")
                || fpUpper.contains("REAPER_LEGGINGS")
                || fpUpper.contains("REAPER_BOOTS")) {
            lastReaperMs = now;
        }

        boolean changed = !lastArmorFingerprint.isEmpty() && !fp.equals(lastArmorFingerprint);

        if (changed && recording && armorSwapMs < 0L) {
            String detail = String.format(Locale.ROOT, "MaxHP %.0f -> %.0f", lastPlayerMaxHealth, maxHp);
            recordArmorSwap(now, detail);
        }

        lastArmorFingerprint = fp;
        lastPlayerMaxHealth = maxHp;
    }

    private static void recordArmorSwap(long now, String label) {
        if (armorSwapMs >= 0L) {
            if (equippedSetName.isEmpty() && label != null && !label.isEmpty()) {
                equippedSetName = label;
            }
            return;
        }
        armorSwapMs = now - attemptStartMs;
        if (wardrobeOpenMs >= 0L && wardrobeDurationMs < 0L) {
            wardrobeDurationMs = Math.max(0L, now - wardrobeOpenMs);
        }
        preSwapStrength = cachedStrength;
        preSwapCritDamage = cachedCritDamage;
        preSwapPet = cachedPet;
        statsRefreshedAfterSwap = false;
        equippedSetName = label != null ? label : "";
        boolean afterBackbone = boneReturnMs >= 0L && armorSwapMs > boneReturnMs;
        RendTimelineEvent.Severity sev = afterBackbone
                ? RendTimelineEvent.Severity.ERROR
                : RendTimelineEvent.Severity.OK;
        String text = afterBackbone ? "Armor Swap LATE" : "Armor Swap";
        addEvent(armorSwapMs, sev, RendTimelineEvent.Category.ARMOR_SWAP, text, equippedSetName);
    }

    private static void finishAttempt(String reason) {
        if (!recording) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean ragActive = lastRagnarockMs > 0L && (now - lastRagnarockMs) <= RAGNAROCK_DURATION_MS;
        boolean sotbActive = lastSotbMs > 0L && (now - lastSotbMs) <= SOTB_DURATION_MS;
        boolean reaperActive = lastReaperMs > 0L && (now - lastReaperMs) <= REAPER_DURATION_MS;
        boolean toxicPoisonActive = lastToxicPoisonMs > 0L && (now - lastToxicPoisonMs) <= TOXIC_POISON_TTL_MS;
        String terrorStacks = (lastTerrorStacksMs > 0L && (now - lastTerrorStacksMs) <= TERROR_STACK_TTL_MS)
                ? lastTerrorStacks
                : "";
        String pet = !activePetAtBackbone.isEmpty() ? activePetAtBackbone : (!petAtPull.isEmpty() ? petAtPull : cachedPet);

        double finalStr = strengthAtPull >= 0.0 ? strengthAtPull : cachedStrength;
        double finalCd = critDamageAtPull >= 0.0 ? critDamageAtPull : cachedCritDamage;
        String fpForSet = !pullArmorFingerprint.isEmpty() ? pullArmorFingerprint : lastArmorFingerprint;
        String pullSetSummary = RendDiagnosticAnalyzer.summarizeEquippedArmorFingerprint(fpForSet);
        boolean petUnverifiedAfterLoadout = loadoutSwapUsed && !petChangedAfterSwap;

        RendDiagnosticAnalyzer.RendAttemptData data = new RendDiagnosticAnalyzer.RendAttemptData(
                KUUDRA_TRACKER.getState().spawnDirection(),
                throwWeapon,
                pullWeapon,
                backboneWeapon,
                boneReturnMs,
                armorSwapMs,
                wardrobeDurationMs,
                startedInReaper,
                pullSetSummary,
                petUnverifiedAfterLoadout,
                equippedSetName,
                wardrobeOpenAtBackbone,
                parasiticRightClicks,
                pullClickMs,
                ragActive,
                ragActive ? lastRagnarockStrength : 0,
                sotbActive,
                sotbActive ? lastSotbStrength : 0,
                reaperActive,
                toxicPoisonActive,
                pet,
                terrorStacks,
                preBoneArrowsFired,
                mysticalForceError,
                commandCooldownError,
                throwPosition,
                pullPosition,
                kuudraHpAtPull,
                kuudraMaxHpAtPull,
                kuudraMinHpAfterPull,
                rendDamageChatSeen,
                rendDamageChatSnippet,
                pullDamageDealt,
                finalStr,
                finalCd,
                bestStrength,
                bestCritDamage,
                kuudraDefeated,
                reason,
                ModConfig.INSTANCE.rendShowSetupBuffs,
                ModConfig.INSTANCE.rendShowImproveTips,
                List.copyOf(activeTimeline)
        );

        RendDiagnosticAnalyzer.RendReport report = RendDiagnosticAnalyzer.analyze(data);
        boolean validGdragSwap = RendDiagnosticAnalyzer.isGoldenDragonPet(pet)
                && armorSwapMs >= 0L
                && (boneReturnMs < 0L || armorSwapMs <= boneReturnMs)
                && statsRefreshedAfterSwap;
        if (validGdragSwap) {
            if (finalStr > bestStrength) {
                bestStrength = finalStr;
            }
            if (finalCd > bestCritDamage) {
                bestCritDamage = finalCd;
            }
        }
        lastReport = report;
        Minecraft mc = Minecraft.getInstance();
        long displayMs = report.pullSucceeded() ? REPORT_HUD_SUCCESS_DISPLAY_MS : REPORT_HUD_DISPLAY_MS;
        RendDebugHudOverlay.showDiagnosticReport(mc != null ? mc.font : null, report, displayMs);

        clearActiveAttempt();
    }

    private static void clearActiveAttempt() {
        recording = false;
        attemptStartMs = 0L;
        serverTicksSinceThrow.set(0);
        trackedBoneSlot = -1;
        boneInFlight = false;
        boneSeenAsGhastTear = false;
        boneReturnMs = -1L;
        armorSwapMs = -1L;
        wardrobeOpenMs = -1L;
        wardrobeDurationMs = -1L;
        startedInReaper = false;
        loadoutSwapUsed = false;
        petChangedAfterSwap = false;
        preSwapStrength = -1.0;
        preSwapCritDamage = -1.0;
        preSwapPet = "";
        statsRefreshedAfterSwap = false;
        pullArmorFingerprint = "";
        petAtPull = "";
        equippedSetName = "";
        wardrobeOpenAtBackbone = false;
        parasiticRightClicks = 0;
        pullClickMs = -1L;
        pullClickIsWeapon = false;
        strengthAtPull = -1.0;
        critDamageAtPull = -1.0;
        pullDamageDealt = -1L;
        prePullHologramIds.clear();
        preThrowBoneStandIds.clear();
        trackedBoneEntityId = -1;
        boneThrowOriginX = 0.0;
        boneThrowOriginY = 0.0;
        boneThrowOriginZ = 0.0;
        bonePrevX = 0.0;
        bonePrevY = 0.0;
        bonePrevZ = 0.0;
        hasBonePrevPos = false;
        boneMaxDistFromOrigin = 0.0;
        boneEntityReturning = false;
        boneHitFromEntity = false;
        activePetAtBackbone = "";
        mysticalForceError = false;
        commandCooldownError = false;
        throwWeapon = SkyBlockItemParser.ParsedItem.EMPTY;
        pullWeapon = SkyBlockItemParser.ParsedItem.EMPTY;
        backboneWeapon = SkyBlockItemParser.ParsedItem.EMPTY;
        throwPosition = KuudraTracker.PositionMetrics.INVALID;
        pullPosition = KuudraTracker.PositionMetrics.INVALID;
        kuudraHpAtPull = -1f;
        kuudraMaxHpAtPull = -1f;
        kuudraMinHpAfterPull = -1f;
        rendDamageChatSeen = false;
        rendDamageChatSnippet = "";
        kuudraDefeated = false;
        hologramLogged = false;
        pullNowSoundPlayed = false;
        RendDebugHudOverlay.setPullCue(RendDebugHudOverlay.PullCueState.NONE);
        activeTimeline.clear();
    }

    record PullCueComputation(RendDebugHudOverlay.PullCueState state, int progressPercent) {
    }

    static long resolveEffectivePingMs(boolean autoPing, int livePingMs, int manualPingMs) {
        int chosen = (autoPing && livePingMs >= 0) ? livePingMs : manualPingMs;
        return Math.max(0L, Math.min(300L, chosen));
    }

    private static long getEffectivePullPingMs() {
        return resolveEffectivePingMs(
                ModConfig.INSTANCE.rendPullAutoPing,
                ServerPingTracker.getPingMs(),
                ModConfig.INSTANCE.rendPullPingMs
        );
    }

    static int resolveTargetBackboneTicks(long pingOffsetMs) {
        long clampedPing = Math.max(0L, Math.min(300L, pingOffsetMs));
        int offsetTicks = Math.round((clampedPing - DEFAULT_PING_DELAY_MS) / 50.0f);
        return Math.max(10, Math.min(28, (BACKBONE_BASE_TICKS - DEFAULT_ADVANCE_TICKS) + offsetTicks));
    }

    static PullCueComputation computePullCueState(
            long elapsedMs,
            int serverTicks,
            long boneReturnMsValue,
            boolean hitFromEntity,
            long pingOffsetMs,
            boolean holdingDuplex
    ) {
        int targetTicks = resolveTargetBackboneTicks(pingOffsetMs);
        if (boneReturnMsValue >= 0L) {
            return new PullCueComputation(
                    holdingDuplex ? RendDebugHudOverlay.PullCueState.WRONG_WEAPON : RendDebugHudOverlay.PullCueState.PULL_NOW,
                    100
            );
        }
        if (serverTicks > 0) {
            if (serverTicks >= targetTicks) {
                return new PullCueComputation(
                        holdingDuplex ? RendDebugHudOverlay.PullCueState.WRONG_WEAPON : RendDebugHudOverlay.PullCueState.PULL_NOW,
                        100
                );
            }
            int pct = Math.max(0, Math.min(99, (serverTicks * 99) / targetTicks));
            return new PullCueComputation(RendDebugHudOverlay.PullCueState.PROGRESS, pct);
        }
        long targetMs = targetTicks * 50L;
        if (elapsedMs >= targetMs) {
            return new PullCueComputation(
                    holdingDuplex ? RendDebugHudOverlay.PullCueState.WRONG_WEAPON : RendDebugHudOverlay.PullCueState.PULL_NOW,
                    100
            );
        }
        int pct = Math.max(0, Math.min(99, (int) ((elapsedMs * 99L) / targetMs)));
        return new PullCueComputation(RendDebugHudOverlay.PullCueState.PROGRESS, pct);
    }

    private static void updatePullCue(Minecraft mc, long elapsed) {
        if (!ModConfig.INSTANCE.rendPullCue || mc == null || mc.player == null) {
            RendDebugHudOverlay.setPullCue(RendDebugHudOverlay.PullCueState.NONE);
            return;
        }
        SkyBlockItemParser.ParsedItem hand = SkyBlockItemParser.parse(mc.player.getMainHandItem());
        PullCueComputation result = computePullCueState(
                elapsed,
                serverTicksSinceThrow.get(),
                boneReturnMs,
                boneHitFromEntity,
                getEffectivePullPingMs(),
                hand.hasUltimateDuplex()
        );
        if (result.state() == RendDebugHudOverlay.PullCueState.PROGRESS) {
            RendDebugHudOverlay.setPullProgress(result.progressPercent());
        } else {
            RendDebugHudOverlay.setPullCue(result.state());
            if (result.state() == RendDebugHudOverlay.PullCueState.PULL_NOW && !pullNowSoundPlayed) {
                pullNowSoundPlayed = true;
                mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.35f);
            }
        }
    }

    private static void addEvent(
            long offsetMs,
            RendTimelineEvent.Severity severity,
            RendTimelineEvent.Category category,
            String label,
            String detail
    ) {
        if (activeTimeline.size() < 32) {
            activeTimeline.add(new RendTimelineEvent(offsetMs, severity, category, label, detail));
        }
    }

    private static void refreshTabStats(Minecraft mc) {
        if (mc.player == null || mc.player.connection == null) {
            return;
        }
        try {
            for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
                if (info == null || info.getTabListDisplayName() == null) {
                    continue;
                }
                String text = info.getTabListDisplayName().getString();
                double str = RendDiagnosticAnalyzer.parseStrengthFromTabLine(text);
                if (str >= 0.0) {
                    cachedStrength = str;
                }
                double cd = RendDiagnosticAnalyzer.parseCritDamageFromTabLine(text);
                if (cd >= 0.0) {
                    cachedCritDamage = cd;
                }
                String pet = RendDiagnosticAnalyzer.parsePetFromTabLine(text);
                if (!pet.isEmpty() && (System.currentTimeMillis() - lastChatPetUpdateMs) >= 3500L) {
                    cachedPet = pet;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static String buildArmorFingerprint(Minecraft mc) {
        if (mc.player == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(64);
        appendArmorSlot(sb, mc.player.getItemBySlot(EquipmentSlot.HEAD));
        appendArmorSlot(sb, mc.player.getItemBySlot(EquipmentSlot.CHEST));
        appendArmorSlot(sb, mc.player.getItemBySlot(EquipmentSlot.LEGS));
        appendArmorSlot(sb, mc.player.getItemBySlot(EquipmentSlot.FEET));
        return sb.toString();
    }

    private static void appendArmorSlot(StringBuilder sb, ItemStack stack) {
        SkyBlockItemParser.ParsedItem item = SkyBlockItemParser.parse(stack);
        sb.append(item.skyblockId().isEmpty() ? item.vanillaItemId() : item.skyblockId()).append('|');
    }

    private static void updateHudSnapshot(Minecraft mc, KuudraTracker.KuudraState kuudra) {
        if (mc.font == null || mc.player == null) {
            RendDebugHudOverlay.clearSnapshot();
            return;
        }
        KuudraTracker.PositionMetrics pos = KUUDRA_TRACKER.measurePlayer(mc);
        SkyBlockItemParser.ParsedItem hand = SkyBlockItemParser.parse(mc.player.getMainHandItem());
        RendDebugHudOverlay.updateSnapshot(mc.font, kuudra, pos, hand, recording);
    }
}
