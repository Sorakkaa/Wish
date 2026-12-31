package com.wish.client.features;

import com.wish.client.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;


public final class KuudraPartyHighlightRenderer {

    private static final int MAX_CACHE_ENTRIES = 128;
    private static final long SELF_FETCH_COOLDOWN_MS = 5000L;

    private static AbstractContainerScreen<?> lastScreen = null;
    private static boolean lastScreenIsPf = false;
    private static int lastFingerprint = 0;
    private static long lastSelfFetchMs = 0L;

    private static final Map<ItemLore, KuudraPartyHighlightEvaluator.EvaluationResult> LORE_CACHE =
            new IdentityHashMap<>();

    private KuudraPartyHighlightRenderer() {}

    public static void renderSlotBackground(
            AbstractContainerScreen<?> screen,
            GuiGraphicsExtractor g,
            Slot slot
    ) {
        ModConfig cfg = ModConfig.INSTANCE;
        if (!cfg.enableKuudraPfHighlight || screen == null || g == null || slot == null) {
            return;
        }
        if (!isPartyFinderScreen(screen)) {
            return;
        }
        ItemStack stack = slot.getItem();
        if (stack.isEmpty() || !stack.is(Items.PLAYER_HEAD)) {
            return;
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null || lore.lines().isEmpty()) {
            return;
        }

        int fingerprint = computeFingerprint(cfg);
        if (fingerprint != lastFingerprint || LORE_CACHE.size() > MAX_CACHE_ENTRIES) {
            LORE_CACHE.clear();
            lastFingerprint = fingerprint;
        }

        KuudraPartyHighlightEvaluator.EvaluationResult result = LORE_CACHE.get(lore);
        if (result == null) {
            result = evaluateLore(lore.lines(), cfg);
            LORE_CACHE.put(lore, result);
        }

        if (result.status() == KuudraPartyHighlightEvaluator.PartyJoinStatus.NONE) {
            return;
        }

        int argb = resolveStatusArgb(result.status());
        g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, argb);
    }

    public static Component formatTooltipStatusLine(List<String> cleanLines) {
        ModConfig cfg = ModConfig.INSTANCE;
        if (!cfg.enableKuudraPfHighlight || cleanLines == null || cleanLines.isEmpty()) {
            return null;
        }
        KuudraPartyHighlightEvaluator.ParsedPartyLore lore = KuudraPartyHighlightEvaluator.parsePartyLore(cleanLines);
        KuudraKeyTracker.KuudraTier tier = lore.tier() != null
                ? lore.tier()
                : KuudraKeyTracker.KuudraTier.fromKey(cfg.kuudraPfTier);
        KuudraPartyHighlightEvaluator.PlayerSelfProfile self = resolveSelfProfile(tier);
        KuudraPartyHighlightEvaluator.HighlightConfig hlCfg = buildHighlightConfig(cfg);
        KuudraPartyHighlightEvaluator.EvaluationResult result = evaluateWithSmartFetch(cleanLines, lore, tier, self, hlCfg);
        return switch (result.status()) {
            case NONE -> null;
            case OWN_PARTY -> Component.literal("\u00A7b\u2605 PF: Your Party");
            case JOINABLE -> Component.literal("\u00A7a\u2714 PF: Can Join");
            case WARNING -> Component.literal("\u00A7e\u26A0 PF: " + String.join(", ", result.reasons()));
            case UNJOINABLE -> Component.literal("\u00A7c\u2716 PF: " + String.join(", ", result.reasons()));
        };
    }

    public static void clearCache() {
        LORE_CACHE.clear();
        lastScreen = null;
        lastScreenIsPf = false;
        lastFingerprint = 0;
        lastSelfFetchMs = 0L;
    }

    private static boolean isPartyFinderScreen(AbstractContainerScreen<?> screen) {
        if (screen == lastScreen) {
            return lastScreenIsPf;
        }
        lastScreen = screen;
        LORE_CACHE.clear();
        String title = screen.getTitle() != null
                ? SkyblockDetector.stripColorCodes(screen.getTitle().getString())
                : "";
        lastScreenIsPf = title.toLowerCase(Locale.ROOT).contains("party finder");
        return lastScreenIsPf;
    }

    private static KuudraPartyHighlightEvaluator.EvaluationResult evaluateLore(
            List<Component> rawLines,
            ModConfig cfg
    ) {
        List<String> cleanLines = new ArrayList<>(rawLines.size());
        for (int i = 0; i < rawLines.size(); i++) {
            Component c = rawLines.get(i);
            cleanLines.add(c != null ? SkyblockDetector.stripColorCodes(c.getString()) : "");
        }
        KuudraPartyHighlightEvaluator.ParsedPartyLore lore = KuudraPartyHighlightEvaluator.parsePartyLore(cleanLines);
        KuudraKeyTracker.KuudraTier tier = lore.tier() != null
                ? lore.tier()
                : KuudraKeyTracker.KuudraTier.fromKey(cfg.kuudraPfTier);
        KuudraPartyHighlightEvaluator.PlayerSelfProfile self = resolveSelfProfile(tier);
        KuudraPartyHighlightEvaluator.HighlightConfig hlCfg = buildHighlightConfig(cfg);
        return evaluateWithSmartFetch(cleanLines, lore, tier, self, hlCfg);
    }

    private static KuudraPartyHighlightEvaluator.EvaluationResult evaluateWithSmartFetch(
            List<String> cleanLines,
            KuudraPartyHighlightEvaluator.ParsedPartyLore lore,
            KuudraKeyTracker.KuudraTier tier,
            KuudraPartyHighlightEvaluator.PlayerSelfProfile self,
            KuudraPartyHighlightEvaluator.HighlightConfig hlCfg
    ) {
        KuudraPartyHighlightEvaluator.EvaluationResult prelim =
                KuudraPartyHighlightEvaluator.evaluate(cleanLines, self, hlCfg, null);
        if (prelim.status() == KuudraPartyHighlightEvaluator.PartyJoinStatus.NONE
                || prelim.status() == KuudraPartyHighlightEvaluator.PartyJoinStatus.OWN_PARTY
                || prelim.status() == KuudraPartyHighlightEvaluator.PartyJoinStatus.UNJOINABLE) {
            return prelim;
        }
        if (!KuudraPartyHighlightEvaluator.shouldCheckMembersRend(lore, hlCfg)) {
            return prelim;
        }
        Map<String, KuudraPartyAnalyzer.KuudraPartyProfile> memberProfiles = resolveMemberProfiles(lore, tier);
        return KuudraPartyHighlightEvaluator.evaluate(cleanLines, self, hlCfg, memberProfiles);
    }

    private static Map<String, KuudraPartyAnalyzer.KuudraPartyProfile> resolveMemberProfiles(
            KuudraPartyHighlightEvaluator.ParsedPartyLore lore,
            KuudraKeyTracker.KuudraTier tier
    ) {
        if (!lore.isKuudraParty() || lore.memberNames().isEmpty()) {
            return Map.of();
        }
        Map<String, KuudraPartyAnalyzer.KuudraPartyProfile> profiles = new HashMap<>(lore.memberNames().size());
        List<String> missing = null;
        for (int i = 0; i < lore.memberNames().size(); i++) {
            String name = lore.memberNames().get(i);
            KuudraPartyAnalyzer.KuudraPartyProfile cached = KuudraPartyChecker.getCachedProfile(name, tier);
            if (cached != null) {
                profiles.put(name.toLowerCase(Locale.ROOT), cached);
            } else {
                if (missing == null) {
                    missing = new ArrayList<>(4);
                }
                missing.add(name);
            }
        }
        if (missing != null && !KuudraPartyChecker.isRateLimitedNow()) {
            KuudraPartyChecker.enqueueBatchNames(missing);
        }
        return profiles;
    }

    private static KuudraPartyHighlightEvaluator.PlayerSelfProfile resolveSelfProfile(
            KuudraKeyTracker.KuudraTier tier
    ) {
        Minecraft mc = Minecraft.getInstance();
        String selfName = (mc != null && mc.player != null) ? mc.player.getName().getString() : "";
        if (!selfName.isEmpty()) {
            KuudraPartyAnalyzer.KuudraPartyProfile cached = KuudraPartyChecker.getCachedProfile(selfName, tier);
            if (cached != null) {
                return new KuudraPartyHighlightEvaluator.PlayerSelfProfile(
                        60,
                        cached.tierCompletions(),
                        cached.magicalPower(),
                        cached.hasRendTerm() && cached.hasRendBone(),
                        cached.canStun(),
                        cached.inventoryApiOn(),
                        selfName
                );
            }
            long now = System.currentTimeMillis();
            if (!KuudraPartyChecker.isRateLimitedNow() && (now - lastSelfFetchMs) >= SELF_FETCH_COOLDOWN_MS) {
                lastSelfFetchMs = now;
                KuudraPartyChecker.enqueueBatchNames(List.of(selfName));
            }
        }

        return new KuudraPartyHighlightEvaluator.PlayerSelfProfile(
                60,
                -1,
                -1,
                false,
                false,
                false,
                selfName
        );
    }

    private static KuudraPartyHighlightEvaluator.HighlightConfig buildHighlightConfig(ModConfig cfg) {
        return new KuudraPartyHighlightEvaluator.HighlightConfig(
                "ANY",
                cfg.kuudraPfHighlightMode,
                false,
                cfg.kuudraPfBlockCarry,
                cfg.kuudraPfWarnVc,
                cfg.kuudraPfWarnStun,
                cfg.kuudraPfBlockedKeywords,
                cfg.kuudraPfRequiredKeywords
        );
    }

    private static int computeFingerprint(ModConfig cfg) {
        int h = (cfg.kuudraPfHighlightMode != null ? cfg.kuudraPfHighlightMode.hashCode() : 0);
        h = 31 * h + Boolean.hashCode(cfg.kuudraPfBlockCarry);
        h = 31 * h + Boolean.hashCode(cfg.kuudraPfWarnVc);
        h = 31 * h + Boolean.hashCode(cfg.kuudraPfWarnStun);
        h = 31 * h + (cfg.kuudraPfBlockedKeywords != null ? cfg.kuudraPfBlockedKeywords.hashCode() : 0);
        h = 31 * h + (cfg.kuudraPfRequiredKeywords != null ? cfg.kuudraPfRequiredKeywords.hashCode() : 0);
        h = 31 * h + Long.hashCode(KuudraPartyChecker.getCacheVersion());
        return h;
    }

    private static int resolveStatusArgb(KuudraPartyHighlightEvaluator.PartyJoinStatus status) {
        return switch (status) {
            case OWN_PARTY -> 0xE6000000 | KuudraPartyHighlightEvaluator.DEFAULT_OWN_PARTY_RGB;
            case JOINABLE -> 0xE6000000 | KuudraPartyHighlightEvaluator.DEFAULT_JOINABLE_RGB;
            case WARNING -> 0xE6000000 | KuudraPartyHighlightEvaluator.DEFAULT_WARNING_RGB;
            case UNJOINABLE -> 0xE6000000 | KuudraPartyHighlightEvaluator.DEFAULT_UNJOINABLE_RGB;
            case NONE -> 0;
        };
    }
}
