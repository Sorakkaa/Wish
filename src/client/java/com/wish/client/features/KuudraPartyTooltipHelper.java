package com.wish.client.features;

import com.wish.client.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


public final class KuudraPartyTooltipHelper {

    private static final long HOVER_DEBOUNCE_MS = 150L;

    private static String lastHoverKey = "";
    private static long hoverStartMs = 0L;

    private KuudraPartyTooltipHelper() {}

    public static List<Component> enrichTooltip(ItemStack stack, List<Component> original) {
        boolean memberStatsEnabled = ModConfig.INSTANCE.enableKuudraPfChecker && ModConfig.INSTANCE.enableKuudraPfTooltip;
        boolean highlightEnabled = ModConfig.INSTANCE.enableKuudraPfHighlight;
        if (!memberStatsEnabled && !highlightEnabled) {
            return original;
        }
        if (stack == null || !stack.is(Items.PLAYER_HEAD) || original == null || original.size() < 4) {
            return original;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null || !(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
            return original;
        }
        String title = screen.getTitle() != null ? SkyblockDetector.stripColorCodes(screen.getTitle().getString()) : "";
        if (!title.toLowerCase(Locale.ROOT).contains("party finder")) {
            return original;
        }

        List<String> cleanLines = new ArrayList<>(original.size());
        for (int i = 0; i < original.size(); i++) {
            Component c = original.get(i);
            cleanLines.add(c != null ? SkyblockDetector.stripColorCodes(c.getString()) : "");
        }
        if (!KuudraPartyAnalyzer.isKuudraPartyTooltip(cleanLines)) {
            return original;
        }

        KuudraKeyTracker.KuudraTier tier = KuudraPartyAnalyzer.parseTooltipKuudraTier(cleanLines);
        if (tier == null) {
            tier = KuudraKeyTracker.KuudraTier.fromKey(ModConfig.INSTANCE.kuudraPfTier);
        }

        List<Component> updated = new ArrayList<>(original);
        List<String> missing = new ArrayList<>(4);
        boolean inMembers = false;
        boolean modified = false;
        boolean rateLimited = KuudraPartyChecker.isRateLimitedNow();

        if (memberStatsEnabled) {
            for (int i = 0; i < cleanLines.size(); i++) {
                String clean = cleanLines.get(i);
                String trimmed = clean.trim();
                if (!inMembers) {
                    if (trimmed.equalsIgnoreCase("Members:")) {
                        inMembers = true;
                    }
                    continue;
                }
                if (trimmed.isEmpty() || trimmed.toLowerCase(Locale.ROOT).contains("to join")) {
                    break;
                }
                String memberName = KuudraPartyAnalyzer.parseTooltipMemberName(clean);
                if (memberName.isEmpty()) {
                    continue;
                }
                KuudraPartyAnalyzer.KuudraPartyProfile cached = KuudraPartyChecker.getCachedProfile(memberName, tier);
                Component baseLine = stripCombatLevelComponent(updated.get(i));
                if (cached != null) {
                    String suffix = KuudraPartyAnalyzer.formatTooltipMemberSuffix(cached, tier);
                    updated.set(i, baseLine.copy().append(Component.literal(suffix)));
                    modified = true;
                } else {
                    missing.add(memberName);
                    String tag = rateLimited ? " \u00A78[\u00A7e429\u00A78]" : " \u00A78[\u00A77...\u00A78]";
                    updated.set(i, baseLine.copy().append(Component.literal(tag)));
                    modified = true;
                }
            }

            if (!missing.isEmpty() && !rateLimited) {
                String key = String.join(",", missing).toLowerCase(Locale.ROOT);
                long now = System.currentTimeMillis();
                if (!key.equals(lastHoverKey)) {
                    lastHoverKey = key;
                    hoverStartMs = now;
                } else if ((now - hoverStartMs) >= HOVER_DEBOUNCE_MS) {
                    KuudraPartyChecker.requestBatchAsync(missing);
                }
            }
        }

        if (highlightEnabled) {
            Component statusLine = KuudraPartyHighlightRenderer.formatTooltipStatusLine(cleanLines);
            if (statusLine != null) {
                updated.add(statusLine);
                modified = true;
            }
        }

        return modified ? updated : original;
    }

    private static Component stripCombatLevelComponent(Component line) {
        if (line == null) {
            return Component.empty();
        }
        List<Component> parts = new ArrayList<>();
        line.visit((style, str) -> {
            if (str != null && !str.isEmpty()) {
                parts.add(Component.literal(str).withStyle(style));
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        if (parts.isEmpty()) {
            return Component.literal(KuudraPartyAnalyzer.stripTooltipCombatLevel(line.getString()));
        }
        int lastIdx = parts.size() - 1;
        Component last = parts.get(lastIdx);
        String trimmedLast = KuudraPartyAnalyzer.stripTooltipCombatLevel(last.getString());
        if (trimmedLast.equals(last.getString())) {
            String full = line.getString();
            String strippedFull = KuudraPartyAnalyzer.stripTooltipCombatLevel(full);
            if (!strippedFull.equals(full)) {
                int keep = strippedFull.length();
                MutableComponent rebuilt = Component.empty();
                int written = 0;
                for (int i = 0; i < parts.size() && written < keep; i++) {
                    Component p = parts.get(i);
                    String s = p.getString();
                    int remaining = keep - written;
                    if (s.length() <= remaining) {
                        rebuilt.append(p);
                        written += s.length();
                    } else {
                        rebuilt.append(Component.literal(s.substring(0, remaining)).withStyle(p.getStyle()));
                        written += remaining;
                    }
                }
                return rebuilt;
            }
            return line;
        }
        MutableComponent rebuilt = Component.empty();
        for (int i = 0; i < lastIdx; i++) {
            rebuilt.append(parts.get(i));
        }
        if (!trimmedLast.isEmpty()) {
            rebuilt.append(Component.literal(trimmedLast).withStyle(last.getStyle()));
        }
        return rebuilt;
    }
}
