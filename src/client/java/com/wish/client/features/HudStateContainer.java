package com.wish.client.features;

import net.minecraft.network.chat.Component;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class HudStateContainer {

    public record LagSnapshot(boolean isLagging, Component formattedText, long ms, int textWidth) {}
    public record AutomatonSnapshot(boolean isVisible, List<Component> mainLines, List<Component> dropLines, int maxWidth, int totalHeight) {}
    public record BossSnapshot(boolean isVisible, Component title, int titleWidth, String owner, int ownerWidth) {}
    public record MiningAbilitySnapshot(boolean isVisible, Component header, int headerWidth, Component detailText, int detailWidth) {}
    public record RequeueCooldownSnapshot(boolean visible, Component formattedText, int textWidth) {}

    public static final Component BOSS_SPAWN_TITLE = Component.literal("Boss Spawn")
            .withStyle(s -> s.withColor(0xFFFF55FF).withBold(true));
    public static final Component MINING_ABILITY_HEADER = Component.literal("Pickaxe Ability")
            .withStyle(s -> s.withColor(0xFF55FFFF).withBold(true));
    private static final BossSnapshot EMPTY_BOSS = new BossSnapshot(false, BOSS_SPAWN_TITLE, 0, "", 0);
    private static final MiningAbilitySnapshot EMPTY_MINING_ABILITY = new MiningAbilitySnapshot(false, MINING_ABILITY_HEADER, 0, Component.empty(), 0);
    private static final RequeueCooldownSnapshot EMPTY_REQUEUE_COOLDOWN = new RequeueCooldownSnapshot(false, Component.empty(), 0);

    private static volatile LagSnapshot currentLag = new LagSnapshot(false, Component.empty(), 0, 0);
    private static volatile AutomatonSnapshot currentAutomaton = new AutomatonSnapshot(false, Collections.emptyList(), Collections.emptyList(), 0, 0);
    private static volatile BossSnapshot currentBoss = EMPTY_BOSS;
    private static volatile MiningAbilitySnapshot currentMiningAbility = EMPTY_MINING_ABILITY;
    private static volatile RequeueCooldownSnapshot currentRequeueCooldown = EMPTY_REQUEUE_COOLDOWN;
    private static volatile int lastRequeueDeciseconds = Integer.MIN_VALUE;
    private static volatile boolean lastRequeueReadyFlash = false;
    private static volatile String lastMiningAbilityCacheKey = "";
    private static volatile int cachedBossTitleWidth = -1;
    private static volatile int cachedMiningHeaderWidth = -1;

    private static final Component AUTOMATON_TITLE = Component.literal("Automaton Tracker")
            .withStyle(style -> style.withColor(0xFFFFAA00));

    public static LagSnapshot getLagSnapshot() {
        return currentLag;
    }

    public static AutomatonSnapshot getAutomatonSnapshot() {
        return currentAutomaton;
    }

    public static BossSnapshot getBossSnapshot() {
        return currentBoss;
    }

    public static MiningAbilitySnapshot getMiningAbilitySnapshot() {
        return currentMiningAbility;
    }

    public static RequeueCooldownSnapshot getRequeueCooldownSnapshot() {
        return currentRequeueCooldown;
    }

    public static void updateRequeueCooldownState(
            boolean visible,
            int deciseconds,
            boolean readyFlash,
            net.minecraft.client.gui.Font font
    ) {
        if (!visible || (!readyFlash && deciseconds <= 0)) {
            if (currentRequeueCooldown.visible()) {
                currentRequeueCooldown = EMPTY_REQUEUE_COOLDOWN;
                lastRequeueDeciseconds = Integer.MIN_VALUE;
                lastRequeueReadyFlash = false;
            }
            return;
        }
        if (currentRequeueCooldown.visible()
                && lastRequeueReadyFlash == readyFlash
                && (readyFlash || lastRequeueDeciseconds == deciseconds)) {
            return;
        }
        Component comp;
        if (readyFlash) {
            comp = Component.literal("Instance CD: ")
                    .withStyle(s -> s.withColor(0xFFFFFF55))
                    .append(Component.literal("Ready!").withStyle(s -> s.withColor(0xFF55FF55).withBold(true)));
        } else {
            int color = deciseconds > 100 ? 0xFFFF5555 : (deciseconds > 30 ? 0xFFFFFF55 : 0xFF55FF55);
            String timeStr = String.format(Locale.ROOT, "%.1fs", deciseconds / 10.0f);
            comp = Component.literal("Instance CD: ")
                    .withStyle(s -> s.withColor(0xFFFFFF55))
                    .append(Component.literal(timeStr).withStyle(s -> s.withColor(color)));
        }
        int width = font != null ? font.width(comp) : 96;
        lastRequeueDeciseconds = deciseconds;
        lastRequeueReadyFlash = readyFlash;
        currentRequeueCooldown = new RequeueCooldownSnapshot(true, comp, width);
    }

    public static void updateMiningAbilityState(
            boolean visible,
            String prefix,
            String statusText,
            int statusColor,
            net.minecraft.client.gui.Font font
    ) {
        if (!visible || prefix == null || statusText == null) {
            if (currentMiningAbility.isVisible()) {
                currentMiningAbility = EMPTY_MINING_ABILITY;
                lastMiningAbilityCacheKey = "";
            }
            return;
        }
        String cacheKey = prefix + "|" + statusText + "|" + statusColor;
        if (currentMiningAbility.isVisible() && cacheKey.equals(lastMiningAbilityCacheKey)) {
            return;
        }
        int headerW = cachedMiningHeaderWidth;
        if (font != null) {
            if (headerW <= 0) {
                headerW = font.width(MINING_ABILITY_HEADER);
                cachedMiningHeaderWidth = headerW;
            }
        } else if (headerW <= 0) {
            headerW = 84;
        }
        Component detail = Component.literal(prefix + ": ")
                .withStyle(s -> s.withColor(0xFFFFFFFF))
                .append(Component.literal(statusText).withStyle(s -> s.withColor(statusColor)));
        int detailW = font != null ? font.width(detail) : Math.max(80, (prefix.length() + statusText.length() + 2) * 6);
        lastMiningAbilityCacheKey = cacheKey;
        currentMiningAbility = new MiningAbilitySnapshot(true, MINING_ABILITY_HEADER, headerW, detail, detailW);
    }

    public static void updateBossState(boolean visible, String owner, net.minecraft.client.gui.Font font) {
        if (!visible || owner == null || owner.isEmpty()) {
            if (currentBoss.isVisible()) {
                currentBoss = EMPTY_BOSS;
            }
            return;
        }
        if (currentBoss.isVisible() && owner.equals(currentBoss.owner()) && (font == null || currentBoss.titleWidth() > 0)) {
            return;
        }
        int titleW = cachedBossTitleWidth;
        if (font != null) {
            if (titleW <= 0) {
                titleW = font.width(BOSS_SPAWN_TITLE);
                cachedBossTitleWidth = titleW;
            }
        } else if (titleW <= 0) {
            titleW = 60;
        }
        int ownerW = font != null ? font.width(owner) : Math.max(40, owner.length() * 6);
        currentBoss = new BossSnapshot(true, BOSS_SPAWN_TITLE, titleW, owner, ownerW);
    }

    public static void updateLagState(boolean lagging, long lagMs, net.minecraft.client.gui.Font font) {
        if (!lagging) {
            if (currentLag.isLagging()) {
                currentLag = new LagSnapshot(false, Component.empty(), 0, 0);
            }
            return;
        }

        Component comp = Component.literal(lagMs + "ms")
                .withStyle(style -> style.withColor(0xFFFF5555));
        int width = font != null ? font.width(comp) : 40;
        currentLag = new LagSnapshot(true, comp, lagMs, width);
    }

    public static void updateAutomatonState(
            boolean visible,
            int kills,
            double kph,
            double profit,
            double pph,
            long elapsedSec,
            net.minecraft.client.gui.Font font
    ) {
        if (!visible || font == null) {
            if (currentAutomaton.isVisible()) {
                currentAutomaton = new AutomatonSnapshot(false, Collections.emptyList(), Collections.emptyList(), 0, 0);
            }
            return;
        }

        boolean isTotal = com.wish.client.config.ModConfig.INSTANCE.automatonShowTotalStats;

        List<Component> mainLines = new java.util.ArrayList<>();

        String statModeStr = isTotal ? "Total" : "Session";
        int statModeColor = isTotal ? 0xFFFF55FF : 0xFF55FFFF;

        Component titleLine = AUTOMATON_TITLE.copy()
                .append(Component.literal(" [").withStyle(s -> s.withColor(0xFF888888)))
                .append(Component.literal(statModeStr).withStyle(s -> s.withColor(statModeColor)))
                .append(Component.literal("]").withStyle(s -> s.withColor(0xFF888888)))
                .append(Component.literal(" [").withStyle(s -> s.withColor(0xFF888888)))
                .append(Component.literal("Reset").withStyle(s -> s.withColor(0xFFFF5555)))
                .append(Component.literal("]").withStyle(s -> s.withColor(0xFF888888)));
        mainLines.add(titleLine);

        int displayKills = isTotal ? AutomatonManager.getTotalLifetimeKills() : kills;
        double displayKph = isTotal ? AutomatonManager.getTotalLifetimeKillsPerHour() : kph;
        String kphStr = String.format(Locale.US, "%.0f", displayKph);
        net.minecraft.network.chat.MutableComponent killLine = Component.literal("Kills: ")
                .withStyle(s -> s.withColor(0xFFCCCCCC))
                .append(Component.literal(String.valueOf(displayKills)).withStyle(s -> s.withColor(0xFF55FF55)))
                .append(Component.literal(" (").withStyle(s -> s.withColor(0xFF888888)))
                .append(Component.literal(kphStr + "/h").withStyle(s -> s.withColor(0xFFFFFF55)))
                .append(Component.literal(")").withStyle(s -> s.withColor(0xFF888888)));
        mainLines.add(killLine);

        double displayProfit = isTotal ? AutomatonManager.getTotalLifetimeProfit() : profit;
        double displayPph = isTotal ? AutomatonManager.getTotalLifetimeProfitPerHour() : pph;

        Component profLine = Component.literal("Profit: ")
                .withStyle(s -> s.withColor(0xFFCCCCCC))
                .append(Component.literal(AutomatonManager.formatCoins(displayProfit)).withStyle(s -> s.withColor(0xFFFFAA00)))
                .append(Component.literal(" (").withStyle(s -> s.withColor(0xFF888888)))
                .append(Component.literal(AutomatonManager.formatCoins(displayPph) + "/h").withStyle(s -> s.withColor(0xFFFFFF55)))
                .append(Component.literal(")").withStyle(s -> s.withColor(0xFF888888)));
        mainLines.add(profLine);

        long displaySec = isTotal ? AutomatonManager.getTotalLifetimeActiveSeconds() : elapsedSec;
        var timeLine = Component.literal("Timer: ")
                .withStyle(s -> s.withColor(0xFFCCCCCC))
                .append(Component.literal(AutomatonManager.formatTime(displaySec)).withStyle(s -> s.withColor(0xFF55FFFF)));
        if (!isTotal && AutomatonManager.isPaused()) {
            timeLine.append(Component.literal(" (Paused)").withStyle(s -> s.withColor(0xFFFF5555).withBold(true)));
        }
        mainLines.add(timeLine);

        boolean instaMode = com.wish.client.config.ModConfig.INSTANCE.automatonUseInstaSell;
        String sellModeStr = instaMode ? "Instasell" : "Sell Offer";
        int modeColor = instaMode ? 0xFFFFAA00 : 0xFF55FFFF;

        Component dropHeader = Component.literal("Drops")
                .withStyle(s -> s.withColor(0xFFCCCCCC))
                .append(Component.literal(" [").withStyle(s -> s.withColor(0xFF888888)))
                .append(Component.literal(sellModeStr).withStyle(s -> s.withColor(modeColor)))
                .append(Component.literal("]").withStyle(s -> s.withColor(0xFF888888)));
        mainLines.add(dropHeader);

        Map<String, Integer> drops = isTotal ? AutomatonManager.getTotalLifetimeDrops() : AutomatonManager.getAllDropCounts();
        List<Component> dropLines = new java.util.ArrayList<>();
        for (String part : AutomatonManager.ALL_TRACKED_ITEMS) {
            int count = drops.getOrDefault(part, 0);
            if (count > 0) {
                double unitPrice = AutomatonManager.getPrice(part);
                double total = unitPrice * count;
                String displayName = AutomatonManager.getDisplayName(part);
                int itemColor = AutomatonManager.getItemColor(part);
                String priceInfo = " (" + AutomatonManager.formatCoins(total) + ")";

                Component dropLine = Component.literal("• " + displayName + ": ")
                        .withStyle(s -> s.withColor(itemColor))
                        .append(Component.literal(String.valueOf(count)).withStyle(s -> s.withColor(0xFFFFFFFF).withBold(true)))
                        .append(Component.literal(priceInfo).withStyle(s -> s.withColor(0xFFFFAA00)));
                dropLines.add(dropLine);
            }
        }

        int maxMainW = 0;
        for (Component c : mainLines) {
            maxMainW = Math.max(maxMainW, font.width(c));
        }

        int maxDropW = 0;
        for (Component c : dropLines) {
            maxDropW = Math.max(maxDropW, font.width(c));
        }

        float dropScale = 0.75f;
        int scaledDropW = (int) (maxDropW * dropScale) + 3;
        int maxW = Math.max(maxMainW, scaledDropW);

        int totalH = mainLines.size() * (font.lineHeight + 1);
        if (!dropLines.isEmpty()) {
            totalH += (int) (dropLines.size() * (font.lineHeight + 1) * dropScale);
        }

        currentAutomaton = new AutomatonSnapshot(true, mainLines, dropLines, maxW, totalH);
    }
}
