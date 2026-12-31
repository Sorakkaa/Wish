package com.wish.client.features;

import com.mojang.blaze3d.platform.InputConstants;
import com.wish.client.WishClient;
import com.wish.client.config.ModConfig;
import com.wish.client.gui.HudLayoutHelper;
import com.wish.client.util.ChatUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public final class KuudraKeyTracker {

    public interface SignLineFiller {
        void wish$fillFirstLine(String value);
    }


    public static final class SignHudClickListener implements GuiEventListener, NarratableEntry {
        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return KuudraKeyTracker.isMouseOverHudButton(mouseX, mouseY);
        }

        @Override
        public boolean shouldTakeFocusAfterInteraction() {
            return false;
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            return event != null && KuudraKeyTracker.mouseClicked(event.x(), event.y(), event.button());
        }

        @Override
        public void setFocused(boolean focused) {
        }

        @Override
        public boolean isFocused() {
            return false;
        }

        @Override
        public NarrationPriority narrationPriority() {
            return NarrationPriority.NONE;
        }

        @Override
        public void updateNarration(NarrationElementOutput output) {
        }
    }

    public enum Faction {
        BARBARIAN("Barbarian", "Enchanted Red Sand", "Red Sand", "\u00A7c", "\u00A7a"),
        MAGE("Mage", "Enchanted Mycelium", "Mycelium", "\u00A7b", "\u00A7d");

        private final String displayName;
        private final String materialName;
        private final String shortMaterialName;
        private final String colorCode;
        private final String materialColor;

        Faction(String displayName, String materialName, String shortMaterialName, String colorCode, String materialColor) {
            this.displayName = displayName;
            this.materialName = materialName;
            this.shortMaterialName = shortMaterialName;
            this.colorCode = colorCode;
            this.materialColor = materialColor;
        }

        public String displayName() {
            return displayName;
        }

        public String materialName() {
            return materialName;
        }

        public String shortMaterialName() {
            return shortMaterialName;
        }

        public String colorCode() {
            return colorCode;
        }

        public String materialColor() {
            return materialColor;
        }

        public Faction next() {
            return this == BARBARIAN ? MAGE : BARBARIAN;
        }

        public static Faction fromKey(String key) {
            if (key != null && key.trim().equalsIgnoreCase("MAGE")) {
                return MAGE;
            }
            return BARBARIAN;
        }
    }

    public enum KuudraTier {
        BASIC("Basic", "T1", 2, 2, 155_200L),
        HOT("Hot", "T2", 2, 6, 310_400L),
        BURNING("Burning", "T3", 2, 20, 582_000L),
        FIERY("Fiery", "T4", 2, 40, 1_164_000L),
        INFERNAL("Infernal", "T5", 2, 80, 2_328_000L);

        private final String displayName;
        private final String shortLabel;
        private final int netherStarsPerKey;
        private final int factionMatPerKey;
        private final long coinsPerKey;

        KuudraTier(String displayName, String shortLabel, int netherStarsPerKey, int factionMatPerKey, long coinsPerKey) {
            this.displayName = displayName;
            this.shortLabel = shortLabel;
            this.netherStarsPerKey = netherStarsPerKey;
            this.factionMatPerKey = factionMatPerKey;
            this.coinsPerKey = coinsPerKey;
        }

        public String displayName() {
            return displayName;
        }

        public String shortLabel() {
            return shortLabel;
        }

        public int netherStarsPerKey() {
            return netherStarsPerKey;
        }

        public int factionMatPerKey() {
            return factionMatPerKey;
        }

        public long coinsPerKey() {
            return coinsPerKey;
        }

        public KuudraTier next() {
            KuudraTier[] values = values();
            return values[(ordinal() + 1) % values.length];
        }

        public static KuudraTier fromKey(String key) {
            if (key != null) {
                String upper = key.trim().toUpperCase(Locale.ROOT);
                for (KuudraTier tier : values()) {
                    if (tier.name().equals(upper) || tier.shortLabel.equals(upper)) {
                        return tier;
                    }
                }
            }
            return INFERNAL;
        }

        public static KuudraTier detectFromScoreboardLine(String lowerCleanLine) {
            if (lowerCleanLine == null || lowerCleanLine.isEmpty()) {
                return null;
            }
            if (lowerCleanLine.contains("(t5)") || lowerCleanLine.contains("infernal")) {
                return INFERNAL;
            }
            if (lowerCleanLine.contains("(t4)") || lowerCleanLine.contains("fiery")) {
                return FIERY;
            }
            if (lowerCleanLine.contains("(t3)") || lowerCleanLine.contains("burning")) {
                return BURNING;
            }
            if (lowerCleanLine.contains("(t2)") || lowerCleanLine.contains("hot")) {
                return HOT;
            }
            if (lowerCleanLine.contains("(t1)") || lowerCleanLine.contains("basic")) {
                return BASIC;
            }
            return null;
        }
    }

    public record KeyCostSummary(
            int runsWon,
            Faction faction,
            KuudraTier tier,
            int netherStars,
            int factionMaterialCount,
            String factionMaterialName,
            long totalCoins
    ) {}

    private static final int LINE_GAP = 2;
    private static final long WIN_COOLDOWN_MS = 15_000L;
    private static final Pattern KUUDRA_KEY_BOUGHT_PATTERN = Pattern.compile(
            "(?i)^you\\s+(?:bought|purchased)\\s+(?:(\\d+)x\\s+)?(?:(?:basic|hot|burning|fiery|infernal)\\s+)?kuudra\\s+key(?:\\s*x(\\d+))?"
    );
    private static final double EMISSARY_SCAN_RADIUS = 10.0;
    private static final double EMISSARY_SCAN_RADIUS_SQ = EMISSARY_SCAN_RADIUS * EMISSARY_SCAN_RADIUS;
    private static final int EMISSARY_SCAN_INTERVAL_TICKS = 5;
    private static final int TEST_SAMPLE_RUNS = 10;

    private static int scanTickCounter = 0;
    private static volatile boolean hasCountedWinThisInstance = false;
    private static volatile long lastWinMs = 0L;
    private static volatile boolean nearEmissary = false;

    private static volatile int cachedRuns = -1;
    private static volatile Faction cachedFaction = null;
    private static volatile KuudraTier cachedTier = null;
    private static volatile List<Component> cachedLines = List.of();
    private static volatile int cachedMaxWidth = 0;
    private static volatile Font cachedFont = null;

    private static float lastStarBtnX = 0f;
    private static float lastStarBtnY = 0f;
    private static float lastStarBtnW = 0f;
    private static float lastStarBtnH = 0f;
    private static boolean isStarHovered = false;

    private static float lastMatBtnX = 0f;
    private static float lastMatBtnY = 0f;
    private static float lastMatBtnW = 0f;
    private static float lastMatBtnH = 0f;
    private static boolean isMatHovered = false;

    private static final List<Component> PREVIEW_LINES = buildLines(
            computeSummary(TEST_SAMPLE_RUNS, Faction.BARBARIAN, KuudraTier.INFERNAL)
    );

    private KuudraKeyTracker() {}

    public static KeyCostSummary computeSummary(int runsWon, Faction faction, KuudraTier tier) {
        int safeRuns = Math.max(0, runsWon);
        Faction safeFaction = faction != null ? faction : Faction.BARBARIAN;
        KuudraTier safeTier = tier != null ? tier : KuudraTier.INFERNAL;
        return new KeyCostSummary(
                safeRuns,
                safeFaction,
                safeTier,
                safeRuns * safeTier.netherStarsPerKey(),
                safeRuns * safeTier.factionMatPerKey(),
                safeFaction.materialName(),
                safeRuns * safeTier.coinsPerKey()
        );
    }

    public static Faction detectEmissaryFaction(String cleanEntityName) {
        if (cleanEntityName == null || cleanEntityName.isEmpty()) {
            return null;
        }
        String lower = cleanEntityName.toLowerCase(Locale.ROOT);
        if (lower.contains("barbarian emissary")) {
            return Faction.BARBARIAN;
        }
        if (lower.contains("mage emissary")) {
            return Faction.MAGE;
        }
        return null;
    }

    public static boolean isKuudraWinMessage(String cleanLine) {
        return cleanLine != null && cleanLine.contains("KUUDRA DOWN!");
    }

    public static int parseKuudraKeysBought(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty()) {
            return 0;
        }
        Matcher m = KUUDRA_KEY_BOUGHT_PATTERN.matcher(cleanLine.trim());
        if (!m.find()) {
            return 0;
        }
        String countStr = m.group(1) != null ? m.group(1) : m.group(2);
        if (countStr == null) {
            return 1;
        }
        try {
            return Math.max(1, Integer.parseInt(countStr));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    public static String formatCoins(long coins) {
        long safe = Math.max(0L, coins);
        if (safe >= 1_000_000L) {
            return String.format(Locale.US, "%.1fM", safe / 1_000_000.0);
        }
        if (safe >= 1_000L) {
            return String.format(Locale.US, "%.0fk", safe / 1_000.0);
        }
        return String.valueOf(safe);
    }

    public static String formatWinChatSummary(KeyCostSummary s) {
        String runLabel = s.runsWon() > 1 ? "runs" : "run";
        return "\u00A76Kuudra Keys \u00A78\u00BB \u00A7a" + s.runsWon() + " " + runLabel
                + " \u00A77(" + s.tier().displayName() + ", " + s.faction().displayName() + ")"
                + " \u00A78\u2192 \u00A7f" + s.netherStars() + "x \u00A7eNether Star"
                + "\u00A77, \u00A7f" + s.factionMaterialCount() + "x " + s.faction().materialColor() + s.factionMaterialName()
                + "\u00A77, \u00A76" + formatCoins(s.totalCoins()) + " coins";
    }

    public static int getEffectiveRuns() {
        return Math.max(0, ModConfig.INSTANCE.kuudraKeyRunsWon);
    }

    public static boolean isHudVisibleNow() {
        return ModConfig.INSTANCE.enableKuudraKeyTracker && nearEmissary;
    }

    public static KeyCostSummary getCurrentSummary() {
        ModConfig cfg = ModConfig.INSTANCE;
        return computeSummary(
                getEffectiveRuns(),
                Faction.fromKey(cfg.kuudraKeyFaction),
                KuudraTier.fromKey(cfg.kuudraKeyTier)
        );
    }

    public static void onClientTick(Minecraft mc) {
        if (!ModConfig.INSTANCE.enableKuudraKeyTracker || mc == null || mc.level == null || mc.player == null) {
            nearEmissary = false;
            return;
        }
        scanTickCounter++;
        if (scanTickCounter < EMISSARY_SCAN_INTERVAL_TICKS) {
            return;
        }
        scanTickCounter = 0;

        Faction selectedFaction = Faction.fromKey(ModConfig.INSTANCE.kuudraKeyFaction);
        boolean foundMatching = false;
        var searchBox = mc.player.getBoundingBox().inflate(EMISSARY_SCAN_RADIUS);
        List<ArmorStand> stands = mc.level.getEntitiesOfClass(ArmorStand.class, searchBox);
        for (int i = 0; i < stands.size(); i++) {
            ArmorStand stand = stands.get(i);
            if (stand == null || !stand.hasCustomName() || stand.distanceToSqr(mc.player) > EMISSARY_SCAN_RADIUS_SQ) {
                continue;
            }
            String clean = SkyblockDetector.stripColorCodes(stand.getName().getString());
            if (detectEmissaryFaction(clean) == selectedFaction) {
                foundMatching = true;
                break;
            }
        }

        nearEmissary = foundMatching;
    }

    public static synchronized void onChatMessage(String rawText) {
        if (!ModConfig.INSTANCE.enableKuudraKeyTracker || rawText == null || rawText.isEmpty()) {
            return;
        }
        String clean = SkyblockDetector.stripColorCodes(rawText).trim();
        if (clean.isEmpty() || clean.contains("[Wish]")) {
            return;
        }
        int bought = parseKuudraKeysBought(clean);
        if (bought > 0 && ModConfig.INSTANCE.kuudraKeyRunsWon > 0) {
            ModConfig.INSTANCE.kuudraKeyRunsWon = Math.max(0, ModConfig.INSTANCE.kuudraKeyRunsWon - bought);
            ModConfig.INSTANCE.save();
            invalidateHudCache();
            return;
        }
        if (!isKuudraWinMessage(clean)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (hasCountedWinThisInstance || (now - lastWinMs) < WIN_COOLDOWN_MS) {
            return;
        }
        hasCountedWinThisInstance = true;
        lastWinMs = now;
        ModConfig.INSTANCE.kuudraKeyRunsWon = Math.max(0, ModConfig.INSTANCE.kuudraKeyRunsWon) + 1;
        ModConfig.INSTANCE.save();
        invalidateHudCache();
    }

    public static void onScoreboardLine(String lowerCleanLine) {
        if (!ModConfig.INSTANCE.enableKuudraKeyTracker) {
            return;
        }
        KuudraTier detected = KuudraTier.detectFromScoreboardLine(lowerCleanLine);
        if (detected != null && !detected.name().equalsIgnoreCase(ModConfig.INSTANCE.kuudraKeyTier)) {
            ModConfig.INSTANCE.kuudraKeyTier = detected.name();
            invalidateHudCache();
        }
    }

    public static void onLeaveKuudra() {
        hasCountedWinThisInstance = false;
    }

    public static void onDisconnect() {
        hasCountedWinThisInstance = false;
        nearEmissary = false;
        isStarHovered = false;
        isMatHovered = false;
    }

    public static void resetRuns() {
        ModConfig.INSTANCE.kuudraKeyRunsWon = 0;
        ModConfig.INSTANCE.save();
        invalidateHudCache();
    }

    public static void setFaction(Faction faction) {
        ModConfig.INSTANCE.kuudraKeyFaction = (faction != null ? faction : Faction.BARBARIAN).name();
        ModConfig.INSTANCE.save();
        invalidateHudCache();
    }

    public static void cycleFaction() {
        setFaction(Faction.fromKey(ModConfig.INSTANCE.kuudraKeyFaction).next());
    }

    public static void setTier(KuudraTier tier) {
        ModConfig.INSTANCE.kuudraKeyTier = (tier != null ? tier : KuudraTier.INFERNAL).name();
        ModConfig.INSTANCE.save();
        invalidateHudCache();
    }

    public static void cycleTier() {
        setTier(KuudraTier.fromKey(ModConfig.INSTANCE.kuudraKeyTier).next());
    }

    private static void invalidateHudCache() {
        cachedRuns = -1;
    }

    private static List<Component> buildLines(KeyCostSummary s) {
        return List.of(
                Component.literal("\u00A76\u00A7lKuudra Keys \u00A78(\u00A7e" + s.tier().displayName()
                        + " \u00A78\u2022 " + s.faction().colorCode() + s.faction().displayName()
                        + "\u00A78)"),
                Component.literal("\u00A77Runs: \u00A7a" + s.runsWon()
                        + " \u00A78| \u00A76" + formatCoins(s.totalCoins()) + " coins"),
                Component.literal("\u00A7f" + s.netherStars() + "x \u00A7eNether Star"),
                Component.literal("\u00A7f" + s.factionMaterialCount() + "x "
                        + s.faction().materialColor() + s.factionMaterialName())
        );
    }

    private static void ensureCache(Font font) {
        ModConfig cfg = ModConfig.INSTANCE;
        int runs = getEffectiveRuns();
        Faction faction = Faction.fromKey(cfg.kuudraKeyFaction);
        KuudraTier tier = KuudraTier.fromKey(cfg.kuudraKeyTier);
        if (cachedRuns == runs && cachedFaction == faction && cachedTier == tier && cachedFont == font) {
            return;
        }
        KeyCostSummary summary = computeSummary(runs, faction, tier);
        List<Component> lines = buildLines(summary);
        int maxW = 0;
        for (int i = 0; i < lines.size(); i++) {
            maxW = Math.max(maxW, font.width(lines.get(i)));
        }
        cachedLines = lines;
        cachedMaxWidth = maxW;
        cachedRuns = runs;
        cachedFaction = faction;
        cachedTier = tier;
        cachedFont = font;
    }

    public static int computePreviewWidth(Font font) {
        if (font == null) {
            return 170;
        }
        int maxW = 0;
        for (int i = 0; i < PREVIEW_LINES.size(); i++) {
            maxW = Math.max(maxW, font.width(PREVIEW_LINES.get(i)));
        }
        return maxW;
    }

    public static int computePreviewHeight(Font font) {
        int lineH = font != null ? font.lineHeight : 9;
        int count = PREVIEW_LINES.size();
        return count * lineH + Math.max(0, count - 1) * LINE_GAP;
    }

    public static void renderPreview(GuiGraphicsExtractor g, Font font, int x, int y, float scale) {
        if (font == null) {
            return;
        }
        float s = Math.max(0.2f, scale);
        int lineH = font.lineHeight;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        int drawY = 0;
        for (int i = 0; i < PREVIEW_LINES.size(); i++) {
            g.text(font, PREVIEW_LINES.get(i), 0, drawY, 0xFFFFFFFF);
            drawY += lineH + LINE_GAP;
        }
        g.pose().popMatrix();
    }

    public static void renderHud(
            GuiGraphicsExtractor g, Minecraft mc, int screenW, int screenH, int mx, int my, boolean inScreen
    ) {
        if (mc == null || mc.font == null || !isHudVisibleNow()) {
            isStarHovered = false;
            isMatHovered = false;
            return;
        }
        ModConfig cfg = ModConfig.INSTANCE;
        Font font = mc.font;
        ensureCache(font);
        List<Component> lines = cachedLines;
        int lineH = font.lineHeight;
        int rowStep = lineH + LINE_GAP;
        int rawH = lines.size() * lineH + Math.max(0, lines.size() - 1) * LINE_GAP;
        float scale = Math.max(0.2f, cfg.kuudraKeyHudScale);
        int boxW = Math.round(cachedMaxWidth * scale);
        int boxH = Math.round(rawH * scale);
        int x = HudLayoutHelper.resolveX(cfg.kuudraKeyHudX, boxW, screenW, cfg.hudRefWidth);
        int y = HudLayoutHelper.resolveY(cfg.kuudraKeyHudY, boxH, screenH, cfg.hudRefHeight);

        int starW = font.width(lines.get(2));
        lastStarBtnX = x;
        lastStarBtnY = y + (rowStep * 2) * scale;
        lastStarBtnW = starW * scale;
        lastStarBtnH = rowStep * scale;

        int matW = font.width(lines.get(3));
        lastMatBtnX = x;
        lastMatBtnY = y + (rowStep * 3) * scale;
        lastMatBtnW = matW * scale;
        lastMatBtnH = rowStep * scale;

        isStarHovered = inScreen && mx >= lastStarBtnX - 3 && mx <= lastStarBtnX + lastStarBtnW + 3
                && my >= lastStarBtnY - 1 && my <= lastStarBtnY + lastStarBtnH + 1;
        isMatHovered = inScreen && mx >= lastMatBtnX - 3 && mx <= lastMatBtnX + lastMatBtnW + 3
                && my >= lastMatBtnY - 1 && my <= lastMatBtnY + lastMatBtnH + 1;

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        int drawY = 0;
        for (int i = 0; i < lines.size(); i++) {
            g.text(font, lines.get(i), 0, drawY, 0xFFFFFFFF);
            drawY += rowStep;
        }
        g.pose().popMatrix();

        if (inScreen) {
            boolean inSign = mc.gui != null && mc.gui.screen() instanceof SignLineFiller;
            String tooltip = null;
            if (isStarHovered) {
                tooltip = inSign
                        ? "Click: Put " + getCurrentSummary().netherStars()
                        : "Click: /bz Nether Star";
            } else if (isMatHovered) {
                var summary = getCurrentSummary();
                tooltip = inSign
                        ? "Click: Put " + summary.factionMaterialCount()
                        : "Click: /bz " + summary.factionMaterialName();
            }
            if (tooltip != null) {
                int tw = font.width(tooltip);
                int tx = Math.min(mx + 8, Math.max(2, screenW - tw - 8));
                int ty = Math.max(2, my - 14);
                g.fill(tx - 3, ty - 2, tx + tw + 3, ty + lineH + 2, 0xCC111118);
                g.text(font, tooltip, tx, ty, 0xFFFFFFFF);
            }
        }
    }

    public static boolean isMouseOverHudButton(double mx, double my) {
        if (!isHudVisibleNow()) {
            return false;
        }
        boolean overStar = mx >= lastStarBtnX - 3 && mx <= lastStarBtnX + lastStarBtnW + 3
                && my >= lastStarBtnY - 1 && my <= lastStarBtnY + lastStarBtnH + 1;
        boolean overMat = mx >= lastMatBtnX - 3 && mx <= lastMatBtnX + lastMatBtnW + 3
                && my >= lastMatBtnY - 1 && my <= lastMatBtnY + lastMatBtnH + 1;
        return overStar || overMat;
    }

    public static boolean mouseClicked(double mx, double my, int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT || !isHudVisibleNow()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        SignLineFiller filler = (mc != null && mc.gui != null && mc.gui.screen() instanceof SignLineFiller f) ? f : null;
        if (mx >= lastStarBtnX - 3 && mx <= lastStarBtnX + lastStarBtnW + 3
                && my >= lastStarBtnY - 1 && my <= lastStarBtnY + lastStarBtnH + 1) {
            if (filler != null) {
                filler.wish$fillFirstLine(String.valueOf(getCurrentSummary().netherStars()));
                playClickSound(mc);
            } else {
                runBazaarCommand("Nether Star");
            }
            return true;
        }
        if (mx >= lastMatBtnX - 3 && mx <= lastMatBtnX + lastMatBtnW + 3
                && my >= lastMatBtnY - 1 && my <= lastMatBtnY + lastMatBtnH + 1) {
            if (filler != null) {
                filler.wish$fillFirstLine(String.valueOf(getCurrentSummary().factionMaterialCount()));
                playClickSound(mc);
            } else {
                runBazaarCommand(Faction.fromKey(ModConfig.INSTANCE.kuudraKeyFaction).materialName());
            }
            return true;
        }
        return false;
    }

    private static void runBazaarCommand(String itemName) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.player.connection == null) {
            return;
        }
        String safe = ChatUtils.sanitizeForServerChat(itemName);
        if (!safe.isEmpty()) {
            mc.player.connection.sendCommand("bz " + safe);
            playClickSound(mc);
        }
    }

    private static void playClickSound(Minecraft mc) {
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
