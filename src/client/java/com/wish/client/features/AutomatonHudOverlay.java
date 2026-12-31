package com.wish.client.features;

import com.mojang.blaze3d.platform.InputConstants;
import com.wish.client.config.ModConfig;
import com.wish.client.gui.GuiAnchor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

public final class AutomatonHudOverlay {

    private static float lastModeBtnX = 0;
    private static float lastModeBtnY = 0;
    private static float lastModeBtnW = 0;
    private static float lastModeBtnH = 0;
    private static boolean isModeHovered = false;

    private static float lastResetBtnX = 0;
    private static float lastResetBtnY = 0;
    private static float lastResetBtnW = 0;
    private static float lastResetBtnH = 0;
    private static boolean isResetHovered = false;

    private static float lastSellBtnX = 0;
    private static float lastSellBtnY = 0;
    private static float lastSellBtnW = 0;
    private static float lastSellBtnH = 0;
    private static boolean isSellHovered = false;

    private AutomatonHudOverlay() {}

    public static void render(GuiGraphicsExtractor g, Minecraft mc, int screenW, int screenH, int mx, int my, boolean inScreen) {
        if (!ModConfig.INSTANCE.enableMiningAutomaton || !ModConfig.INSTANCE.enableAutomatonTracker) {
            isModeHovered = false;
            isResetHovered = false;
            isSellHovered = false;
            return;
        }

        var auto = HudStateContainer.getAutomatonSnapshot();
        if (!auto.isVisible()) {
            isModeHovered = false;
            isResetHovered = false;
            isSellHovered = false;
            return;
        }

        int cardW = auto.maxWidth();
        int cardH = auto.totalHeight();
        float scale = Math.max(0.2f, ModConfig.INSTANCE.automatonHudScale);
        int boxW = Math.round(cardW * scale);
        int boxH = Math.round(cardH * scale);

        int x = com.wish.client.gui.HudLayoutHelper.resolveX(
                ModConfig.INSTANCE.automatonHudX, boxW, screenW, ModConfig.INSTANCE.hudRefWidth);
        int y = com.wish.client.gui.HudLayoutHelper.resolveY(
                ModConfig.INSTANCE.automatonHudY, boxH, screenH, ModConfig.INSTANCE.hudRefHeight);

        int modeLineY = 0;
        String modePrefix = "Automaton Tracker ";
        int modePrefixW = mc.font.width(modePrefix);
        String modeBadge = "[" + (ModConfig.INSTANCE.automatonShowTotalStats ? "Total" : "Session") + "]";
        int modeBadgeW = mc.font.width(modeBadge);

        float modeBtnX = x + modePrefixW * scale;
        float modeBtnY = y + modeLineY * scale;
        float modeBtnW = modeBadgeW * scale;
        float modeBtnH = (mc.font.lineHeight + 1) * scale;

        lastModeBtnX = modeBtnX;
        lastModeBtnY = modeBtnY;
        lastModeBtnW = modeBtnW;
        lastModeBtnH = modeBtnH;

        int spaceW = mc.font.width(" ");
        String resetBadge = "[Reset]";
        int resetBadgeW = mc.font.width(resetBadge);
        float resetBtnX = x + (modePrefixW + modeBadgeW + spaceW) * scale;
        float resetBtnY = y + modeLineY * scale;
        float resetBtnW = resetBadgeW * scale;
        float resetBtnH = (mc.font.lineHeight + 1) * scale;

        lastResetBtnX = resetBtnX;
        lastResetBtnY = resetBtnY;
        lastResetBtnW = resetBtnW;
        lastResetBtnH = resetBtnH;

        int dropLineIndex = Math.max(0, auto.mainLines().size() - 1);
        int dropsLineY = dropLineIndex * (mc.font.lineHeight + 1);
        String sellPrefix = "Drops ";
        int sellPrefixW = mc.font.width(sellPrefix);
        String sellBadge = "[" + (ModConfig.INSTANCE.automatonUseInstaSell ? "Instasell" : "Sell Offer") + "]";
        int sellBadgeW = mc.font.width(sellBadge);

        float sellBtnX = x + sellPrefixW * scale;
        float sellBtnY = y + dropsLineY * scale;
        float sellBtnW = sellBadgeW * scale;
        float sellBtnH = (mc.font.lineHeight + 1) * scale;

        lastSellBtnX = sellBtnX;
        lastSellBtnY = sellBtnY;
        lastSellBtnW = sellBtnW;
        lastSellBtnH = sellBtnH;

        isModeHovered = inScreen && (mx >= modeBtnX - 4 && mx <= modeBtnX + modeBtnW + 4 && my >= modeBtnY - 3 && my <= modeBtnY + modeBtnH + 3);
        isResetHovered = inScreen && (mx >= resetBtnX - 4 && mx <= resetBtnX + resetBtnW + 4 && my >= resetBtnY - 3 && my <= resetBtnY + resetBtnH + 3);
        isSellHovered = inScreen && (mx >= sellBtnX - 4 && mx <= sellBtnX + sellBtnW + 4 && my >= sellBtnY - 3 && my <= sellBtnY + sellBtnH + 3);

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        int lineY = 0;
        for (var line : auto.mainLines()) {
            g.text(mc.font, line, 0, lineY, 0xFFFFFFFF);
            lineY += mc.font.lineHeight + 1;
        }

        if (!auto.dropLines().isEmpty()) {
            float dropScale = 0.75f;
            g.pose().pushMatrix();
            g.pose().translate(3, lineY);
            g.pose().scale(dropScale, dropScale);

            int dropY = 0;
            for (var dropLine : auto.dropLines()) {
                g.text(mc.font, dropLine, 0, dropY, 0xFFFFFFFF);
                dropY += mc.font.lineHeight + 1;
            }

            g.pose().popMatrix();
        }

        g.pose().popMatrix();

        if (inScreen) {
            if (isModeHovered) {
                String tooltip = ModConfig.INSTANCE.automatonShowTotalStats
                        ? "Click to switch to Session stats"
                        : "Click to switch to Total lifetime stats";
                int ttW = mc.font.width(tooltip);
                int ttX = Math.min(screenW - ttW - 4, mx + 10);
                int ttY = Math.min(screenH - mc.font.lineHeight - 4, my + 10);
                g.text(mc.font, tooltip, ttX, ttY, 0xFFFF55FF);
            } else if (isResetHovered) {
                String tooltip = ModConfig.INSTANCE.automatonShowTotalStats
                        ? "Click to reset Total stats"
                        : "Click to reset Session stats";
                int ttW = mc.font.width(tooltip);
                int ttX = Math.min(screenW - ttW - 4, mx + 10);
                int ttY = Math.min(screenH - mc.font.lineHeight - 4, my + 10);
                g.text(mc.font, tooltip, ttX, ttY, 0xFFFF5555);
            } else if (isSellHovered) {
                String tooltip = ModConfig.INSTANCE.automatonUseInstaSell
                        ? "Click to switch to Sell Offer"
                        : "Click to switch to Instasell";
                int ttW = mc.font.width(tooltip);
                int ttX = Math.min(screenW - ttW - 4, mx + 10);
                int ttY = Math.min(screenH - mc.font.lineHeight - 4, my + 10);
                g.text(mc.font, tooltip, ttX, ttY, 0xFFFFAA00);
            }
        }
    }

    public static boolean mouseClicked(double mx, double my, int button) {
        if (!ModConfig.INSTANCE.enableMiningAutomaton || !ModConfig.INSTANCE.enableAutomatonTracker) {
            return false;
        }
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;

        var auto = HudStateContainer.getAutomatonSnapshot();
        if (!auto.isVisible()) return false;

        if (mx >= lastModeBtnX - 4 && mx <= lastModeBtnX + lastModeBtnW + 4
                && my >= lastModeBtnY - 3 && my <= lastModeBtnY + lastModeBtnH + 3) {
            ModConfig.INSTANCE.automatonShowTotalStats = !ModConfig.INSTANCE.automatonShowTotalStats;
            ModConfig.INSTANCE.save();
            AutomatonManager.refreshHudState();

            Minecraft mc = Minecraft.getInstance();
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            }
            return true;
        }

        if (mx >= lastResetBtnX - 4 && mx <= lastResetBtnX + lastResetBtnW + 4
                && my >= lastResetBtnY - 3 && my <= lastResetBtnY + lastResetBtnH + 3) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            }
            if (ModConfig.INSTANCE.automatonShowTotalStats) {
                AutomatonManager.resetTotalStats();
                com.wish.client.WishClient.sendLocalChatMessage("§cAutomaton total lifetime stats have been reset!");
            } else {
                AutomatonManager.resetSessionStats();
                com.wish.client.WishClient.sendLocalChatMessage("§aAutomaton session tracker stats have been reset!");
            }
            return true;
        }

        if (mx >= lastSellBtnX - 4 && mx <= lastSellBtnX + lastSellBtnW + 4
                && my >= lastSellBtnY - 3 && my <= lastSellBtnY + lastSellBtnH + 3) {
            ModConfig.INSTANCE.automatonUseInstaSell = !ModConfig.INSTANCE.automatonUseInstaSell;
            ModConfig.INSTANCE.save();
            AutomatonManager.refreshHudState();
            AutomatonManager.fetchBazaarPricesAsync(true);

            Minecraft mc = Minecraft.getInstance();
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            }
            return true;
        }
        return false;
    }
}
