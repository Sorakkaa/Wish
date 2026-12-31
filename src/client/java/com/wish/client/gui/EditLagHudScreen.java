package com.wish.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.wish.client.config.ModConfig;
import com.wish.client.features.HudStateContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class EditLagHudScreen extends Screen {

    private final Screen parent;
    private int draggingId = -1;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;
    private int snappedGuideX = -1;
    private int snappedGuideY = -1;
    private static final int SNAP_THRESHOLD = 6;
    private static final int SNAP_EDGE_MARGIN = 4;
    private static final String MOCK_TEXT = "1000ms";
    private static final String MOCK_REQUEUE_PREFIX = "Instance CD: ";
    private static final String MOCK_REQUEUE_VALUE = "29.5s";
    private static final String MOCK_REQUEUE_TEXT = MOCK_REQUEUE_PREFIX + MOCK_REQUEUE_VALUE;
    private static final String MOCK_MINING_ABILITY_PREFIX = "\u26CF Speed Boost: ";
    private static final String MOCK_MINING_ABILITY_STATUS = "84s Cooldown";
    private static final String MOCK_MINING_ABILITY_TEXT = MOCK_MINING_ABILITY_PREFIX + MOCK_MINING_ABILITY_STATUS;
    private static final String MOCK_BOSS_OWNER = "Player";
    private static final String[] MOCK_AUTO_LINES = {
        "Automaton Tracker",
        "Kills: 45 (180/h)",
        "Profit: 1.25M (5.00M/h)",
        "Timer: 15m 00s"
    };

    public EditLagHudScreen(Screen parent) {
        super(Component.literal("Edit HUDs"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        ModConfig cfg = ModConfig.INSTANCE;
        if (cfg.hudRefWidth > 0 && cfg.hudRefHeight > 0
                && (cfg.hudRefWidth != this.width || cfg.hudRefHeight != this.height)) {
            int rw = cfg.hudRefWidth;
            int rh = cfg.hudRefHeight;
            cfg.lagHudX = HudLayoutHelper.scaleCoordinate(cfg.lagHudX, this.width, rw);
            cfg.lagHudY = HudLayoutHelper.scaleCoordinate(cfg.lagHudY, this.height, rh);
            cfg.miningAbilityHudX = HudLayoutHelper.scaleCoordinate(cfg.miningAbilityHudX, this.width, rw);
            cfg.miningAbilityHudY = HudLayoutHelper.scaleCoordinate(cfg.miningAbilityHudY, this.height, rh);
            cfg.automatonHudX = HudLayoutHelper.scaleCoordinate(cfg.automatonHudX, this.width, rw);
            cfg.automatonHudY = HudLayoutHelper.scaleCoordinate(cfg.automatonHudY, this.height, rh);
            cfg.bossHudX = HudLayoutHelper.scaleCoordinate(cfg.bossHudX, this.width, rw);
            cfg.bossHudY = HudLayoutHelper.scaleCoordinate(cfg.bossHudY, this.height, rh);
            cfg.kuudraRadarHudX = HudLayoutHelper.scaleCoordinate(cfg.kuudraRadarHudX, this.width, rw);
            cfg.kuudraRadarHudY = HudLayoutHelper.scaleCoordinate(cfg.kuudraRadarHudY, this.height, rh);
            cfg.kuudraKeyHudX = HudLayoutHelper.scaleCoordinate(cfg.kuudraKeyHudX, this.width, rw);
            cfg.kuudraKeyHudY = HudLayoutHelper.scaleCoordinate(cfg.kuudraKeyHudY, this.height, rh);
            cfg.rendDebugHudX = HudLayoutHelper.scaleCoordinate(cfg.rendDebugHudX, this.width, rw);
            cfg.rendDebugHudY = HudLayoutHelper.scaleCoordinate(cfg.rendDebugHudY, this.height, rh);
            cfg.autoRequeueHudX = HudLayoutHelper.scaleCoordinate(cfg.autoRequeueHudX, this.width, rw);
            cfg.autoRequeueHudY = HudLayoutHelper.scaleCoordinate(cfg.autoRequeueHudY, this.height, rh);
            if (cfg.rendPullCueX >= 0) {
                cfg.rendPullCueX = HudLayoutHelper.scaleCoordinate(cfg.rendPullCueX, this.width, rw);
            }
            if (cfg.rendPullCueY >= 0) {
                cfg.rendPullCueY = HudLayoutHelper.scaleCoordinate(cfg.rendPullCueY, this.height, rh);
            }
            if (cfg.ragnarockHudX >= 0) {
                cfg.ragnarockHudX = HudLayoutHelper.scaleCoordinate(cfg.ragnarockHudX, this.width, rw);
            }
            if (cfg.ragnarockHudY >= 0) {
                cfg.ragnarockHudY = HudLayoutHelper.scaleCoordinate(cfg.ragnarockHudY, this.height, rh);
            }
            cfg.hudRefWidth = this.width;
            cfg.hudRefHeight = this.height;
            cfg.save();
        } else if (cfg.hudRefWidth <= 0 || cfg.hudRefHeight <= 0) {
            cfg.hudRefWidth = this.width;
            cfg.hudRefHeight = this.height;
        }
    }

    @Override
    public boolean isInGameUi() {
        return this.minecraft != null && this.minecraft.level != null;
    }

    @Override
    public void extractTransparentBackground(GuiGraphicsExtractor g) {
        g.fillGradient(0, 0, this.width, this.height, 0x340A0A12, 0x460A0A14);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
        super.extractRenderState(g, mx, my, pt);

        int colLine = 0x22FFFFFF;
        int colCenterLine = 0x44FFFFFF;

        int midX = this.width / 2;
        int midY = this.height / 2;
        g.fill(midX, 0, midX + 1, this.height, colCenterLine);
        g.fill(0, midY, this.width, midY + 1, colCenterLine);

        g.fill(midX / 2, 0, midX / 2 + 1, this.height, colLine);
        g.fill(midX + midX / 2, 0, midX + midX / 2 + 1, this.height, colLine);
        g.fill(0, midY / 2, this.width, midY / 2 + 1, colLine);
        g.fill(0, midY + midY / 2, this.width, midY + midY / 2 + 1, colLine);

        var font = Minecraft.getInstance().font;
        String hint = "Drag to move. Scroll to resize. Hold Shift to bypass snap. ESC to save.";
        int hintW = font.width(hint);
        g.text(font, hint, (this.width - hintW) / 2, 20, 0xFFFFFF);

        if (draggingId != -1) {
            if (snappedGuideX >= 0) {
                g.fill(snappedGuideX, 0, snappedGuideX + 1, this.height, 0xCCFFC6F9);
            }
            if (snappedGuideY >= 0) {
                g.fill(0, snappedGuideY, this.width, snappedGuideY + 1, 0xCCFFC6F9);
            }
        }

        renderHudBox(g, font, mx, my, ModConfig.INSTANCE.lagHudX, ModConfig.INSTANCE.lagHudY, ModConfig.INSTANCE.lagHudScale, MOCK_TEXT, 0);
        renderMiningHudBox(g, font, mx, my, ModConfig.INSTANCE.miningAbilityHudX, ModConfig.INSTANCE.miningAbilityHudY, ModConfig.INSTANCE.miningAbilityHudScale);
        renderAutoHudBox(g, font, mx, my, ModConfig.INSTANCE.automatonHudX, ModConfig.INSTANCE.automatonHudY, ModConfig.INSTANCE.automatonHudScale);
        renderBossHudBox(g, font, mx, my, ModConfig.INSTANCE.bossHudX, ModConfig.INSTANCE.bossHudY, ModConfig.INSTANCE.bossHudScale);
        renderKuudraRadarHudBox(g, font, mx, my, ModConfig.INSTANCE.kuudraRadarHudX, ModConfig.INSTANCE.kuudraRadarHudY, ModConfig.INSTANCE.kuudraRadarHudScale);
        renderKuudraKeyHudBox(g, font, mx, my, ModConfig.INSTANCE.kuudraKeyHudX, ModConfig.INSTANCE.kuudraKeyHudY, ModConfig.INSTANCE.kuudraKeyHudScale);
        renderRendDebugHudBox(g, font, mx, my, ModConfig.INSTANCE.rendDebugHudX, ModConfig.INSTANCE.rendDebugHudY, ModConfig.INSTANCE.rendDebugHudScale);
        renderRendPullCueHudBox(g, font, mx, my, ModConfig.INSTANCE.rendPullCueScale);
        renderRagnarockHudBox(g, font, mx, my, ModConfig.INSTANCE.ragnarockHudScale);
        renderRequeueCooldownHudBox(g, font, mx, my, ModConfig.INSTANCE.autoRequeueHudX, ModConfig.INSTANCE.autoRequeueHudY, ModConfig.INSTANCE.autoRequeueHudScale);
    }

    private void renderRequeueCooldownHudBox(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int x, int y, float scale) {
        if (scale <= 0.1f) scale = 1.0f;
        int padX = 4;
        int padY = 2;
        int cardW = font.width(MOCK_REQUEUE_TEXT) + padX * 2;
        int cardH = font.lineHeight + padY * 2;
        int boxW = Math.round(cardW * scale);
        int boxH = Math.round(cardH * scale);

        boolean hovering = mx >= x - 2 && mx <= x + boxW + 2 && my >= y - 2 && my <= y + boxH + 2;
        if (hovering || draggingId == 9) {
            int colHudGuide = 0x33AAAAAA;
            g.fill(x, 0, x + 1, g.guiHeight(), colHudGuide);
            g.fill(x + boxW, 0, x + boxW + 1, g.guiHeight(), colHudGuide);
            g.fill(0, y, g.guiWidth(), y + 1, colHudGuide);
            g.fill(0, y + boxH, g.guiWidth(), y + boxH + 1, colHudGuide);
            g.fill(x - 2, y - 2, x + boxW + 2, y + boxH + 2, 0x44FFFFFF);
        }

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, MOCK_REQUEUE_PREFIX, padX, padY, 0xFFFFFF55);
        g.text(font, MOCK_REQUEUE_VALUE, padX + font.width(MOCK_REQUEUE_PREFIX), padY, 0xFFFF5555);
        g.pose().popMatrix();

        if (hovering || draggingId == 9) {
            String scaleHint = String.format(java.util.Locale.US, "Auto Requeue CD Scale: %.1fx", scale);
            g.text(font, scaleHint, x, y + boxH + 4, 0xFFAAAAAA);
        }
    }

    private void renderRendPullCueHudBox(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, float scale) {
        if (scale <= 0.1f) scale = 1.8f;
        int rawW = com.wish.client.features.rend.RendDebugHudOverlay.computePullCuePreviewWidth(font);
        int rawH = com.wish.client.features.rend.RendDebugHudOverlay.computePullCuePreviewHeight(font);
        int x = com.wish.client.features.rend.RendDebugHudOverlay.resolvePullCueX(this.width, rawW, scale);
        int y = com.wish.client.features.rend.RendDebugHudOverlay.resolvePullCueY(this.height, rawH, scale);
        int boxW = (int) (rawW * scale);
        int boxH = (int) (rawH * scale);

        boolean hovering = mx >= x - 2 && mx <= x + boxW + 2 && my >= y - 2 && my <= y + boxH + 2;
        if (hovering || draggingId == 8) {
            int colHudGuide = 0x33AAAAAA;
            g.fill(x, 0, x + 1, g.guiHeight(), colHudGuide);
            g.fill(x + boxW, 0, x + boxW + 1, g.guiHeight(), colHudGuide);
            g.fill(0, y, g.guiWidth(), y + 1, colHudGuide);
            g.fill(0, y + boxH, g.guiWidth(), y + boxH + 1, colHudGuide);
            g.fill(x - 2, y - 2, x + boxW + 2, y + boxH + 2, 0x44FFFFFF);
        }

        com.wish.client.features.rend.RendDebugHudOverlay.renderPullCuePreview(g, font, x, y, scale);

        if (hovering || draggingId == 8) {
            String scaleHint = String.format(java.util.Locale.US, "Pull Timer Scale: %.1fx", scale);
            g.text(font, scaleHint, x, y + boxH + 4, 0xFFAAAAAA);
        }
    }

    private void renderRagnarockHudBox(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, float scale) {
        if (scale <= 0.1f) scale = 1.4f;
        int rawW = com.wish.client.features.rend.RendDebugHudOverlay.computeRagnarockHudPreviewWidth(font);
        int rawH = com.wish.client.features.rend.RendDebugHudOverlay.computeRagnarockHudPreviewHeight(font);
        int x = com.wish.client.features.rend.RendDebugHudOverlay.resolveRagnarockHudX(this.width, rawW, scale);
        int y = com.wish.client.features.rend.RendDebugHudOverlay.resolveRagnarockHudY(this.height, rawH, scale);
        int boxW = (int) (rawW * scale);
        int boxH = (int) (rawH * scale);

        boolean hovering = mx >= x - 2 && mx <= x + boxW + 2 && my >= y - 2 && my <= y + boxH + 2;
        if (hovering || draggingId == 11) {
            int colHudGuide = 0x33AAAAAA;
            g.fill(x, 0, x + 1, g.guiHeight(), colHudGuide);
            g.fill(x + boxW, 0, x + boxW + 1, g.guiHeight(), colHudGuide);
            g.fill(0, y, g.guiWidth(), y + 1, colHudGuide);
            g.fill(0, y + boxH, g.guiWidth(), y + boxH + 1, colHudGuide);
            g.fill(x - 2, y - 2, x + boxW + 2, y + boxH + 2, 0x44FFFFFF);
        }

        com.wish.client.features.rend.RendDebugHudOverlay.renderRagnarockHudPreview(g, font, x, y, scale);

        if (hovering || draggingId == 11) {
            String scaleHint = String.format(java.util.Locale.US, "Ragnarock HUD Scale: %.1fx", scale);
            g.text(font, scaleHint, x, y + boxH + 4, 0xFFAAAAAA);
        }
    }

    private void renderRendDebugHudBox(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int x, int y, float scale) {
        if (scale <= 0.1f) scale = 1.0f;
        int boxW = (int) (com.wish.client.features.rend.RendDebugHudOverlay.computePreviewWidth(font) * scale);
        int boxH = (int) (com.wish.client.features.rend.RendDebugHudOverlay.computePreviewHeight(font) * scale);

        boolean hovering = mx >= x - 2 && mx <= x + boxW + 2 && my >= y - 2 && my <= y + boxH + 2;
        if (hovering || draggingId == 7) {
            int colHudGuide = 0x33AAAAAA;
            g.fill(x, 0, x + 1, g.guiHeight(), colHudGuide);
            g.fill(x + boxW, 0, x + boxW + 1, g.guiHeight(), colHudGuide);
            g.fill(0, y, g.guiWidth(), y + 1, colHudGuide);
            g.fill(0, y + boxH, g.guiWidth(), y + boxH + 1, colHudGuide);
            g.fill(x - 2, y - 2, x + boxW + 2, y + boxH + 2, 0x44FFFFFF);
        }

        com.wish.client.features.rend.RendDebugHudOverlay.renderPreview(g, font, x, y, scale);

        if (hovering || draggingId == 7) {
            String scaleHint = String.format(java.util.Locale.US, "Rend Kuudra T5 Scale: %.1fx", scale);
            g.text(font, scaleHint, x, y + boxH + 4, 0xFFAAAAAA);
        }
    }

    private void renderKuudraRadarHudBox(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int x, int y, float scale) {
        if (scale <= 0.1f) scale = 1.0f;
        int boxW = (int) (com.wish.client.features.KuudraRadarOverlay.TOTAL_W * scale);
        int boxH = (int) (com.wish.client.features.KuudraRadarOverlay.TOTAL_H * scale);

        boolean hovering = mx >= x - 2 && mx <= x + boxW + 2 && my >= y - 2 && my <= y + boxH + 2;
        if (hovering || draggingId == 6) {
            int colHudGuide = 0x33AAAAAA;
            g.fill(x, 0, x + 1, g.guiHeight(), colHudGuide);
            g.fill(x + boxW, 0, x + boxW + 1, g.guiHeight(), colHudGuide);
            g.fill(0, y, g.guiWidth(), y + 1, colHudGuide);
            g.fill(0, y + boxH, g.guiWidth(), y + boxH + 1, colHudGuide);
            g.fill(x - 2, y - 2, x + boxW + 2, y + boxH + 2, 0x44FFFFFF);
        }

        com.wish.client.features.KuudraRadarOverlay.renderPreview(g, font, x, y, scale);

        if (hovering || draggingId == 6) {
            String scaleHint = String.format(java.util.Locale.US, "Scale: %.1fx", scale);
            g.text(font, scaleHint, x, y + boxH + 4, 0xFFAAAAAA);
        }
    }

    private void renderMiningHudBox(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int x, int y, float scale) {
        if (scale <= 0.1f) scale = 1.0f;
        int padX = 4;
        int padY = 3;
        int w1 = font.width(HudStateContainer.MINING_ABILITY_HEADER);
        int w2 = font.width(MOCK_MINING_ABILITY_TEXT);
        int cardW = Math.max(w1, w2) + padX * 2;
        int cardH = font.lineHeight * 2 + 2 + padY * 2;
        int boxW = (int) (cardW * scale);
        int boxH = (int) (cardH * scale);

        boolean hovering = mx >= x - 2 && mx <= x + boxW + 2 && my >= y - 2 && my <= y + boxH + 2;
        if (hovering || draggingId == 4) {
            int colHudGuide = 0x33AAAAAA;
            g.fill(x, 0, x + 1, g.guiHeight(), colHudGuide);
            g.fill(x + boxW, 0, x + boxW + 1, g.guiHeight(), colHudGuide);
            g.fill(0, y, g.guiWidth(), y + 1, colHudGuide);
            g.fill(0, y + boxH, g.guiWidth(), y + boxH + 1, colHudGuide);
            g.fill(x - 2, y - 2, x + boxW + 2, y + boxH + 2, 0x44FFFFFF);
        }

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        g.text(font, HudStateContainer.MINING_ABILITY_HEADER, padX, padY, 0xFFFFFFFF);
        int statusX = padX + font.width(MOCK_MINING_ABILITY_PREFIX);
        g.text(font, MOCK_MINING_ABILITY_PREFIX, padX, padY + font.lineHeight + 2, 0xFFFFFFFF);
        g.text(font, MOCK_MINING_ABILITY_STATUS, statusX, padY + font.lineHeight + 2, 0xFFFF5555);

        g.pose().popMatrix();

        if (hovering || draggingId == 4) {
            String scaleHint = String.format(java.util.Locale.US, "Scale: %.1fx", scale);
            g.text(font, scaleHint, x, y + boxH + 4, 0xFFAAAAAA);
        }
    }

    private void renderBossHudBox(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int x, int y, float scale) {
        if (scale <= 0.1f) scale = 1.0f;
        int w1 = font.width(HudStateContainer.BOSS_SPAWN_TITLE);
        int w2 = font.width(MOCK_BOSS_OWNER);
        int padX = 8;
        int padY = 5;
        int cardW = Math.max(w1, w2) + padX * 2;
        int cardH = font.lineHeight * 2 + 2 + padY * 2;
        int boxW = (int) (cardW * scale);
        int boxH = (int) (cardH * scale);

        boolean hovering = mx >= x - 2 && mx <= x + boxW + 2 && my >= y - 2 && my <= y + boxH + 2;
        if (hovering || draggingId == 3) {
            int colHudGuide = 0x33AAAAAA;
            g.fill(x, 0, x + 1, g.guiHeight(), colHudGuide);
            g.fill(x + boxW, 0, x + boxW + 1, g.guiHeight(), colHudGuide);
            g.fill(0, y, g.guiWidth(), y + 1, colHudGuide);
            g.fill(0, y + boxH, g.guiWidth(), y + boxH + 1, colHudGuide);
            g.fill(x - 2, y - 2, x + boxW + 2, y + boxH + 2, 0x44FFFFFF);
        }

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        g.text(font, HudStateContainer.BOSS_SPAWN_TITLE, (cardW - w1) / 2, padY, 0xFFFFFFFF);
        g.text(font, MOCK_BOSS_OWNER, (cardW - w2) / 2, padY + font.lineHeight + 2, 0xFF55FF55);

        g.pose().popMatrix();

        if (hovering || draggingId == 3) {
            String scaleHint = String.format(java.util.Locale.US, "Scale: %.1fx", scale);
            g.text(font, scaleHint, x, y + boxH + 4, 0xFFAAAAAA);
        }
    }

    private void renderKuudraKeyHudBox(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int x, int y, float scale) {
        if (scale <= 0.1f) scale = 1.0f;
        int boxW = Math.round(com.wish.client.features.KuudraKeyTracker.computePreviewWidth(font) * scale);
        int boxH = Math.round(com.wish.client.features.KuudraKeyTracker.computePreviewHeight(font) * scale);

        boolean hovering = mx >= x - 2 && mx <= x + boxW + 2 && my >= y - 2 && my <= y + boxH + 2;
        if (hovering || draggingId == 10) {
            int colHudGuide = 0x33AAAAAA;
            g.fill(x, 0, x + 1, g.guiHeight(), colHudGuide);
            g.fill(x + boxW, 0, x + boxW + 1, g.guiHeight(), colHudGuide);
            g.fill(0, y, g.guiWidth(), y + 1, colHudGuide);
            g.fill(0, y + boxH, g.guiWidth(), y + boxH + 1, colHudGuide);
            g.fill(x - 2, y - 2, x + boxW + 2, y + boxH + 2, 0x44FFFFFF);
        }

        com.wish.client.features.KuudraKeyTracker.renderPreview(g, font, x, y, scale);

        if (hovering || draggingId == 10) {
            String scaleHint = String.format(java.util.Locale.US, "Scale: %.1fx", scale);
            g.text(font, scaleHint, x, y + boxH + 4, 0xFFAAAAAA);
        }
    }

    private void renderHudBox(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int x, int y, float scale, String text, int id) {
        if (scale <= 0.1f) scale = 1.0f;

        int cardW = font.width(text);
        int cardH = font.lineHeight;

        int textW = (int) (cardW * scale);
        int textH = (int) (cardH * scale);

        boolean hovering = mx >= x - 2 && mx <= x + textW + 2 && my >= y - 2 && my <= y + textH + 2;

        if (hovering || draggingId == id) {
            int colHudGuide = 0x33AAAAAA;
            g.fill(x, 0, x + 1, g.guiHeight(), colHudGuide);
            g.fill(x + textW, 0, x + textW + 1, g.guiHeight(), colHudGuide);
            g.fill(0, y, g.guiWidth(), y + 1, colHudGuide);
            g.fill(0, y + textH, g.guiWidth(), y + textH + 1, colHudGuide);

            g.fill(x - 2, y - 2, x + textW + 2, y + textH + 2, 0x44FFFFFF);
        }

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        g.text(font, text, 0, 0, 0xFFFF5555);

        g.pose().popMatrix();

        if (hovering || draggingId == id) {
            String scaleHint = String.format(java.util.Locale.US, "Scale: %.1fx", scale);
            g.text(font, scaleHint, x, y + textH + 4, 0xFFAAAAAA);
        }
    }

    private void renderAutoHudBox(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int x, int y, float scale) {
        if (scale <= 0.1f) scale = 1.0f;
        int maxW = 0;
        for (String s : MOCK_AUTO_LINES) {
            maxW = Math.max(maxW, font.width(s));
        }
        int cardW = maxW + 4;
        int cardH = MOCK_AUTO_LINES.length * font.lineHeight + (MOCK_AUTO_LINES.length - 1);
        int textW = (int) (cardW * scale);
        int textH = (int) (cardH * scale);

        boolean hovering = mx >= x - 2 && mx <= x + textW + 2 && my >= y - 2 && my <= y + textH + 2;
        if (hovering || draggingId == 2) {
            int colHudGuide = 0x33AAAAAA;
            g.fill(x, 0, x + 1, g.guiHeight(), colHudGuide);
            g.fill(x + textW, 0, x + textW + 1, g.guiHeight(), colHudGuide);
            g.fill(0, y, g.guiWidth(), y + 1, colHudGuide);
            g.fill(0, y + textH, g.guiWidth(), y + textH + 1, colHudGuide);

            g.fill(x - 2, y - 2, x + textW + 2, y + textH + 2, 0x44FFFFFF);
        }

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        int curY = 0;
        g.text(font, MOCK_AUTO_LINES[0], 0, curY, 0xFFFFAA00);
        curY += font.lineHeight + 1;
        g.text(font, MOCK_AUTO_LINES[1], 0, curY, 0xFF55FF55);
        curY += font.lineHeight + 1;
        g.text(font, MOCK_AUTO_LINES[2], 0, curY, 0xFFFFAA00);
        curY += font.lineHeight + 1;
        g.text(font, MOCK_AUTO_LINES[3], 0, curY, 0xFF55FFFF);

        g.pose().popMatrix();

        if (hovering || draggingId == 2) {
            String scaleHint = String.format(java.util.Locale.US, "Scale: %.1fx", scale);
            g.text(font, scaleHint, x, y + textH + 4, 0xFFAAAAAA);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            var font = Minecraft.getInstance().font;
            int hoveredId = getHoveredId(mouseX, mouseY, font);

            if (hoveredId != -1) {
                float scale = 1.0f;
                if (hoveredId == 0) scale = ModConfig.INSTANCE.lagHudScale;
                else if (hoveredId == 2) scale = ModConfig.INSTANCE.automatonHudScale;
                else if (hoveredId == 3) scale = ModConfig.INSTANCE.bossHudScale;
                else if (hoveredId == 4) scale = ModConfig.INSTANCE.miningAbilityHudScale;
                else if (hoveredId == 6) scale = ModConfig.INSTANCE.kuudraRadarHudScale;
                else if (hoveredId == 7) scale = ModConfig.INSTANCE.rendDebugHudScale;
                else if (hoveredId == 8) scale = ModConfig.INSTANCE.rendPullCueScale;
                else if (hoveredId == 9) scale = ModConfig.INSTANCE.autoRequeueHudScale;
                else if (hoveredId == 10) scale = ModConfig.INSTANCE.kuudraKeyHudScale;
                else if (hoveredId == 11) scale = ModConfig.INSTANCE.ragnarockHudScale;

                if (scale <= 0.1f) scale = 1.0f;
                scale += (scrollY > 0) ? 0.1f : -0.1f;
                if (scale < 0.2f) scale = 0.2f;
                if (scale > 4.0f) scale = 4.0f;
                scale = Math.round(scale * 10.0f) / 10.0f;

                if (hoveredId == 0) ModConfig.INSTANCE.lagHudScale = scale;
                else if (hoveredId == 2) ModConfig.INSTANCE.automatonHudScale = scale;
                else if (hoveredId == 3) ModConfig.INSTANCE.bossHudScale = scale;
                else if (hoveredId == 4) ModConfig.INSTANCE.miningAbilityHudScale = scale;
                else if (hoveredId == 6) ModConfig.INSTANCE.kuudraRadarHudScale = scale;
                else if (hoveredId == 7) ModConfig.INSTANCE.rendDebugHudScale = scale;
                else if (hoveredId == 8) ModConfig.INSTANCE.rendPullCueScale = scale;
                else if (hoveredId == 9) ModConfig.INSTANCE.autoRequeueHudScale = scale;
                else if (hoveredId == 10) ModConfig.INSTANCE.kuudraKeyHudScale = scale;
                else if (hoveredId == 11) ModConfig.INSTANCE.ragnarockHudScale = scale;

                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private int getHoveredId(double mx, double my, net.minecraft.client.gui.Font font) {
        float s11 = ModConfig.INSTANCE.ragnarockHudScale; if (s11 <= 0.1f) s11 = 1.4f;
        int rawW11 = com.wish.client.features.rend.RendDebugHudOverlay.computeRagnarockHudPreviewWidth(font);
        int rawH11 = com.wish.client.features.rend.RendDebugHudOverlay.computeRagnarockHudPreviewHeight(font);
        int x11 = com.wish.client.features.rend.RendDebugHudOverlay.resolveRagnarockHudX(this.width, rawW11, s11);
        int y11 = com.wish.client.features.rend.RendDebugHudOverlay.resolveRagnarockHudY(this.height, rawH11, s11);
        int ragW = (int) (rawW11 * s11);
        int ragH = (int) (rawH11 * s11);
        if (mx >= x11 - 2 && mx <= x11 + ragW + 2 && my >= y11 - 2 && my <= y11 + ragH + 2) return 11;

        float s10 = ModConfig.INSTANCE.kuudraKeyHudScale; if (s10 <= 0.1f) s10 = 1.0f;
        int x10 = ModConfig.INSTANCE.kuudraKeyHudX; int y10 = ModConfig.INSTANCE.kuudraKeyHudY;
        int kkW = Math.round(com.wish.client.features.KuudraKeyTracker.computePreviewWidth(font) * s10);
        int kkH = Math.round(com.wish.client.features.KuudraKeyTracker.computePreviewHeight(font) * s10);
        if (mx >= x10 - 2 && mx <= x10 + kkW + 2 && my >= y10 - 2 && my <= y10 + kkH + 2) return 10;

        float s9 = ModConfig.INSTANCE.autoRequeueHudScale; if (s9 <= 0.1f) s9 = 1.0f;
        int x9 = ModConfig.INSTANCE.autoRequeueHudX; int y9 = ModConfig.INSTANCE.autoRequeueHudY;
        int rqW = Math.round((font.width(MOCK_REQUEUE_TEXT) + 8) * s9);
        int rqH = Math.round((font.lineHeight + 4) * s9);
        if (mx >= x9 - 2 && mx <= x9 + rqW + 2 && my >= y9 - 2 && my <= y9 + rqH + 2) return 9;

        float s8 = ModConfig.INSTANCE.rendPullCueScale; if (s8 <= 0.1f) s8 = 1.8f;
        int rawW8 = com.wish.client.features.rend.RendDebugHudOverlay.computePullCuePreviewWidth(font);
        int rawH8 = com.wish.client.features.rend.RendDebugHudOverlay.computePullCuePreviewHeight(font);
        int x8 = com.wish.client.features.rend.RendDebugHudOverlay.resolvePullCueX(this.width, rawW8, s8);
        int y8 = com.wish.client.features.rend.RendDebugHudOverlay.resolvePullCueY(this.height, rawH8, s8);
        int cueW = (int) (rawW8 * s8);
        int cueH = (int) (rawH8 * s8);
        if (mx >= x8 - 2 && mx <= x8 + cueW + 2 && my >= y8 - 2 && my <= y8 + cueH + 2) return 8;

        float s7 = ModConfig.INSTANCE.rendDebugHudScale; if (s7 <= 0.1f) s7 = 1.0f;
        int x7 = ModConfig.INSTANCE.rendDebugHudX; int y7 = ModConfig.INSTANCE.rendDebugHudY;
        int rendW = (int) (com.wish.client.features.rend.RendDebugHudOverlay.computePreviewWidth(font) * s7);
        int rendH = (int) (com.wish.client.features.rend.RendDebugHudOverlay.computePreviewHeight(font) * s7);
        if (mx >= x7 - 2 && mx <= x7 + rendW + 2 && my >= y7 - 2 && my <= y7 + rendH + 2) return 7;

        float s6 = ModConfig.INSTANCE.kuudraRadarHudScale; if (s6 <= 0.1f) s6 = 1.0f;
        int x6 = ModConfig.INSTANCE.kuudraRadarHudX; int y6 = ModConfig.INSTANCE.kuudraRadarHudY;
        int radarW = (int) (com.wish.client.features.KuudraRadarOverlay.TOTAL_W * s6);
        int radarH = (int) (com.wish.client.features.KuudraRadarOverlay.TOTAL_H * s6);
        if (mx >= x6 - 2 && mx <= x6 + radarW + 2 && my >= y6 - 2 && my <= y6 + radarH + 2) return 6;

        float s3 = ModConfig.INSTANCE.bossHudScale; if (s3 <= 0.1f) s3 = 1.0f;
        int x3 = ModConfig.INSTANCE.bossHudX; int y3 = ModConfig.INSTANCE.bossHudY;
        int bossW = (int)((Math.max(font.width(HudStateContainer.BOSS_SPAWN_TITLE), font.width(MOCK_BOSS_OWNER)) + 16) * s3);
        int bossH = (int)((font.lineHeight * 2 + 2 + 10) * s3);
        if (mx >= x3 - 2 && mx <= x3 + bossW + 2 && my >= y3 - 2 && my <= y3 + bossH + 2) return 3;

        float s2 = ModConfig.INSTANCE.automatonHudScale; if (s2 <= 0.1f) s2 = 1.0f;
        int x2 = ModConfig.INSTANCE.automatonHudX; int y2 = ModConfig.INSTANCE.automatonHudY;
        int maxW2 = 0;
        for (String s : MOCK_AUTO_LINES) maxW2 = Math.max(maxW2, font.width(s));
        int autoW = (int)((maxW2 + 4) * s2);
        int autoH = (int)((MOCK_AUTO_LINES.length * font.lineHeight + (MOCK_AUTO_LINES.length - 1)) * s2);
        if (mx >= x2 - 2 && mx <= x2 + autoW + 2 && my >= y2 - 2 && my <= y2 + autoH + 2) return 2;

        float s4 = ModConfig.INSTANCE.miningAbilityHudScale; if (s4 <= 0.1f) s4 = 1.0f;
        int x4 = ModConfig.INSTANCE.miningAbilityHudX; int y4 = ModConfig.INSTANCE.miningAbilityHudY;
        int miningW = (int) ((Math.max(font.width(HudStateContainer.MINING_ABILITY_HEADER), font.width(MOCK_MINING_ABILITY_TEXT)) + 8) * s4);
        int miningH = (int) ((font.lineHeight * 2 + 8) * s4);
        if (mx >= x4 - 2 && mx <= x4 + miningW + 2 && my >= y4 - 2 && my <= y4 + miningH + 2) return 4;

        float s0 = ModConfig.INSTANCE.lagHudScale; if (s0 <= 0.1f) s0 = 1.0f;
        int x0 = ModConfig.INSTANCE.lagHudX; int y0 = ModConfig.INSTANCE.lagHudY;
        int lagW = (int)(font.width(MOCK_TEXT) * s0);
        int lagH = (int)(font.lineHeight * s0);
        if (mx >= x0 - 2 && mx <= x0 + lagW + 2 && my >= y0 - 2 && my <= y0 + lagH + 2) return 0;

        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean focused) {
        if (event == null || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, focused);
        double mx = event.x();
        double my = event.y();

        var font = Minecraft.getInstance().font;
        int hoveredId = getHoveredId(mx, my, font);

        if (hoveredId != -1) {
            draggingId = hoveredId;
            setFocused(null);
            setDragging(true);
            int x = 0; int y = 0;
            if (hoveredId == 0) { x = ModConfig.INSTANCE.lagHudX; y = ModConfig.INSTANCE.lagHudY; }
            else if (hoveredId == 2) { x = ModConfig.INSTANCE.automatonHudX; y = ModConfig.INSTANCE.automatonHudY; }
            else if (hoveredId == 3) { x = ModConfig.INSTANCE.bossHudX; y = ModConfig.INSTANCE.bossHudY; }
            else if (hoveredId == 4) { x = ModConfig.INSTANCE.miningAbilityHudX; y = ModConfig.INSTANCE.miningAbilityHudY; }
            else if (hoveredId == 6) { x = ModConfig.INSTANCE.kuudraRadarHudX; y = ModConfig.INSTANCE.kuudraRadarHudY; }
            else if (hoveredId == 7) { x = ModConfig.INSTANCE.rendDebugHudX; y = ModConfig.INSTANCE.rendDebugHudY; }
            else if (hoveredId == 9) { x = ModConfig.INSTANCE.autoRequeueHudX; y = ModConfig.INSTANCE.autoRequeueHudY; }
            else if (hoveredId == 10) { x = ModConfig.INSTANCE.kuudraKeyHudX; y = ModConfig.INSTANCE.kuudraKeyHudY; }
            else if (hoveredId == 11) {
                float s11 = ModConfig.INSTANCE.ragnarockHudScale; if (s11 <= 0.1f) s11 = 1.4f;
                int rawW11 = com.wish.client.features.rend.RendDebugHudOverlay.computeRagnarockHudPreviewWidth(font);
                int rawH11 = com.wish.client.features.rend.RendDebugHudOverlay.computeRagnarockHudPreviewHeight(font);
                x = com.wish.client.features.rend.RendDebugHudOverlay.resolveRagnarockHudX(this.width, rawW11, s11);
                y = com.wish.client.features.rend.RendDebugHudOverlay.resolveRagnarockHudY(this.height, rawH11, s11);
            }
            else if (hoveredId == 8) {
                float s8 = ModConfig.INSTANCE.rendPullCueScale; if (s8 <= 0.1f) s8 = 1.8f;
                int rawW8 = com.wish.client.features.rend.RendDebugHudOverlay.computePullCuePreviewWidth(font);
                int rawH8 = com.wish.client.features.rend.RendDebugHudOverlay.computePullCuePreviewHeight(font);
                x = com.wish.client.features.rend.RendDebugHudOverlay.resolvePullCueX(this.width, rawW8, s8);
                y = com.wish.client.features.rend.RendDebugHudOverlay.resolvePullCueY(this.height, rawH8, s8);
            }
            dragOffsetX = (int) (mx - x);
            dragOffsetY = (int) (my - y);
            return true;
        }
        return super.mouseClicked(event, focused);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingId != -1 && event != null) {
            double mx = event.x();
            double my = event.y();
            int rawX = (int) (mx - dragOffsetX);
            int rawY = (int) (my - dragOffsetY);
            int[] size = computeBoxSize(draggingId, Minecraft.getInstance().font);
            int snappedX = snapAxis(rawX, size[0], this.width, true);
            int snappedY = snapAxis(rawY, size[1], this.height, false);

            if (draggingId == 0) {
                ModConfig.INSTANCE.lagHudX = snappedX;
                ModConfig.INSTANCE.lagHudY = snappedY;
            } else if (draggingId == 2) {
                ModConfig.INSTANCE.automatonHudX = snappedX;
                ModConfig.INSTANCE.automatonHudY = snappedY;
            } else if (draggingId == 3) {
                ModConfig.INSTANCE.bossHudX = snappedX;
                ModConfig.INSTANCE.bossHudY = snappedY;
            } else if (draggingId == 4) {
                ModConfig.INSTANCE.miningAbilityHudX = snappedX;
                ModConfig.INSTANCE.miningAbilityHudY = snappedY;
            } else if (draggingId == 6) {
                ModConfig.INSTANCE.kuudraRadarHudX = snappedX;
                ModConfig.INSTANCE.kuudraRadarHudY = snappedY;
            } else if (draggingId == 7) {
                ModConfig.INSTANCE.rendDebugHudX = snappedX;
                ModConfig.INSTANCE.rendDebugHudY = snappedY;
            } else if (draggingId == 8) {
                ModConfig.INSTANCE.rendPullCueX = Math.max(0, snappedX);
                ModConfig.INSTANCE.rendPullCueY = Math.max(0, snappedY);
            } else if (draggingId == 9) {
                ModConfig.INSTANCE.autoRequeueHudX = Math.max(0, snappedX);
                ModConfig.INSTANCE.autoRequeueHudY = Math.max(0, snappedY);
            } else if (draggingId == 10) {
                ModConfig.INSTANCE.kuudraKeyHudX = Math.max(0, snappedX);
                ModConfig.INSTANCE.kuudraKeyHudY = Math.max(0, snappedY);
            } else if (draggingId == 11) {
                ModConfig.INSTANCE.ragnarockHudX = Math.max(0, snappedX);
                ModConfig.INSTANCE.ragnarockHudY = Math.max(0, snappedY);
            }
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    private int[] computeBoxSize(int id, net.minecraft.client.gui.Font font) {
        return switch (id) {
            case 0 -> {
                float s = ModConfig.INSTANCE.lagHudScale; if (s <= 0.1f) s = 1.0f;
                yield new int[]{Math.round(font.width(MOCK_TEXT) * s), Math.round(font.lineHeight * s)};
            }
            case 2 -> {
                float s = ModConfig.INSTANCE.automatonHudScale; if (s <= 0.1f) s = 1.0f;
                int maxW = 0;
                for (String line : MOCK_AUTO_LINES) maxW = Math.max(maxW, font.width(line));
                yield new int[]{Math.round((maxW + 4) * s), Math.round((MOCK_AUTO_LINES.length * font.lineHeight + (MOCK_AUTO_LINES.length - 1)) * s)};
            }
            case 3 -> {
                float s = ModConfig.INSTANCE.bossHudScale; if (s <= 0.1f) s = 1.0f;
                int w = Math.max(font.width(HudStateContainer.BOSS_SPAWN_TITLE), font.width(MOCK_BOSS_OWNER)) + 16;
                yield new int[]{Math.round(w * s), Math.round((font.lineHeight * 2 + 12) * s)};
            }
            case 4 -> {
                float s = ModConfig.INSTANCE.miningAbilityHudScale; if (s <= 0.1f) s = 1.0f;
                int w = Math.max(font.width(HudStateContainer.MINING_ABILITY_HEADER), font.width(MOCK_MINING_ABILITY_TEXT)) + 8;
                yield new int[]{Math.round(w * s), Math.round((font.lineHeight * 2 + 8) * s)};
            }
            case 6 -> {
                float s = ModConfig.INSTANCE.kuudraRadarHudScale; if (s <= 0.1f) s = 1.0f;
                yield new int[]{Math.round(com.wish.client.features.KuudraRadarOverlay.TOTAL_W * s), Math.round(com.wish.client.features.KuudraRadarOverlay.TOTAL_H * s)};
            }
            case 7 -> {
                float s = ModConfig.INSTANCE.rendDebugHudScale; if (s <= 0.1f) s = 1.0f;
                yield new int[]{Math.round(com.wish.client.features.rend.RendDebugHudOverlay.computePreviewWidth(font) * s), Math.round(com.wish.client.features.rend.RendDebugHudOverlay.computePreviewHeight(font) * s)};
            }
            case 8 -> {
                float s = ModConfig.INSTANCE.rendPullCueScale; if (s <= 0.1f) s = 1.8f;
                yield new int[]{Math.round(com.wish.client.features.rend.RendDebugHudOverlay.computePullCuePreviewWidth(font) * s), Math.round(com.wish.client.features.rend.RendDebugHudOverlay.computePullCuePreviewHeight(font) * s)};
            }
            case 9 -> {
                float s = ModConfig.INSTANCE.autoRequeueHudScale; if (s <= 0.1f) s = 1.0f;
                yield new int[]{Math.round((font.width(MOCK_REQUEUE_TEXT) + 8) * s), Math.round((font.lineHeight + 4) * s)};
            }
            case 10 -> {
                float s = ModConfig.INSTANCE.kuudraKeyHudScale; if (s <= 0.1f) s = 1.0f;
                yield new int[]{Math.round(com.wish.client.features.KuudraKeyTracker.computePreviewWidth(font) * s), Math.round(com.wish.client.features.KuudraKeyTracker.computePreviewHeight(font) * s)};
            }
            case 11 -> {
                float s = ModConfig.INSTANCE.ragnarockHudScale; if (s <= 0.1f) s = 1.4f;
                yield new int[]{Math.round(com.wish.client.features.rend.RendDebugHudOverlay.computeRagnarockHudPreviewWidth(font) * s), Math.round(com.wish.client.features.rend.RendDebugHudOverlay.computeRagnarockHudPreviewHeight(font) * s)};
            }
            default -> new int[]{0, 0};
        };
    }

    private boolean isShiftDown() {
        return this.minecraft != null && this.minecraft.hasShiftDown();
    }

    private int snapAxis(int raw, int size, int screenMax, boolean horizontal) {
        if (isShiftDown()) {
            if (horizontal) snappedGuideX = -1;
            else snappedGuideY = -1;
            return raw;
        }
        int bestPos = raw;
        int bestGuide = -1;
        int bestDist = SNAP_THRESHOLD + 1;

        int edgeStart = SNAP_EDGE_MARGIN;
        int dStart = Math.abs(raw - edgeStart);
        if (dStart < bestDist) {
            bestDist = dStart;
            bestPos = edgeStart;
            bestGuide = edgeStart;
        }

        int edgeEnd = screenMax - SNAP_EDGE_MARGIN;
        int dEnd = Math.abs((raw + size) - edgeEnd);
        if (dEnd < bestDist) {
            bestDist = dEnd;
            bestPos = edgeEnd - size;
            bestGuide = edgeEnd;
        }

        int[] guides = {screenMax / 4, screenMax / 2, (screenMax * 3) / 4};
        for (int guide : guides) {
            int dCenter = Math.abs((raw + size / 2) - guide);
            if (dCenter < bestDist) {
                bestDist = dCenter;
                bestPos = guide - size / 2;
                bestGuide = guide;
            }
            int dLeft = Math.abs(raw - guide);
            if (dLeft < bestDist) {
                bestDist = dLeft;
                bestPos = guide;
                bestGuide = guide;
            }
            int dRight = Math.abs((raw + size) - guide);
            if (dRight < bestDist) {
                bestDist = dRight;
                bestPos = guide - size;
                bestGuide = guide;
            }
        }

        if (horizontal) snappedGuideX = bestGuide;
        else snappedGuideY = bestGuide;
        return bestPos;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingId != -1) {
            draggingId = -1;
            snappedGuideX = -1;
            snappedGuideY = -1;
            setDragging(false);
            ModConfig.INSTANCE.hudRefWidth = this.width;
            ModConfig.INSTANCE.hudRefHeight = this.height;
            ModConfig.INSTANCE.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        ModConfig.INSTANCE.hudRefWidth = this.width;
        ModConfig.INSTANCE.hudRefHeight = this.height;
        ModConfig.INSTANCE.save();
        Minecraft.getInstance().gui.setScreen(parent);
    }
}
