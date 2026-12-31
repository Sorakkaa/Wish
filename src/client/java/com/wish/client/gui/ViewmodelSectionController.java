package com.wish.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.wish.client.config.ModConfig;
import com.wish.client.features.visual.ViewmodelManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Locale;

final class ViewmodelSectionController {

    private static final int ROW_H = 22;
    private static final int SLIDER_H = 26;
    private static final int ROW_GAP = 4;
    private static final int COL_TEXT = 0xFFFFFFFF;
    private static final int COL_TEXT_DIM = 0xFFD0D4E0;

    private static final String[] SLIDER_LABELS = {
            "Swing Speed",
            "Offset X", "Offset Y", "Offset Z",
            "Scale X", "Scale Y", "Scale Z",
            "Rotation X", "Rotation Y", "Rotation Z"
    };
    private static final float[] SLIDER_MINS = {
            0.05f,
            -1.5f, -1.5f, -1.5f,
            0.1f, 0.1f, 0.1f,
            -180.0f, -180.0f, -180.0f
    };
    private static final float[] SLIDER_MAXS = {
            2.5f,
            1.5f, 1.5f, 1.5f,
            2.5f, 2.5f, 2.5f,
            180.0f, 180.0f, 180.0f
    };

    private boolean sectionOpen = false;
    private boolean listeningForKey = false;
    private int draggingSliderIndex = -1;
    private String hoveredTitle = null;
    private String hoveredDesc = null;

    boolean isOpen() {
        return sectionOpen;
    }

    boolean isListeningForKey() {
        return listeningForKey;
    }

    boolean isDragging() {
        return draggingSliderIndex >= 0;
    }

    void resetTransientState() {
        listeningForKey = false;
        draggingSliderIndex = -1;
    }

    String getHoveredTitle() {
        return hoveredTitle;
    }

    String getHoveredDesc() {
        return hoveredDesc;
    }

    int computeBodyHeight() {
        if (!sectionOpen) {
            return 0;
        }

        return (ROW_H + ROW_GAP) * 2 + (SLIDER_H + ROW_GAP) * SLIDER_LABELS.length + (ROW_H + ROW_GAP);
    }

    int render(
            GuiGraphicsExtractor g,
            Font font,
            int cx,
            int cy,
            int cw,
            int hH,
            int clipTop,
            int clipBottom,
            int mx,
            int my,
            int colHover,
            int colAccent
    ) {
        hoveredTitle = null;
        hoveredDesc = null;

        int hY = cy;
        boolean hHover = mx >= cx && mx < cx + cw && my >= Math.max(hY, clipTop) && my < Math.min(hY + hH, clipBottom);
        RenderUtils.fillRoundedRect(g, cx, hY, cw, hH, 4, sectionOpen ? colHover : (hHover ? 0x44444455 : 0x2A2A2E55));
        RenderUtils.drawGradientOutline(g, cx, hY, cw, hH, 4, sectionOpen ? colAccent : 0x55888888, 0x22444444);
        g.text(font, (sectionOpen ? "▼ " : "▶ ") + "Viewmodel", cx + 8, hY + 7, COL_TEXT);
        RenderUtils.drawPillSwitch(g, cx, hY, cw, hH, ModConfig.INSTANCE.enableViewmodel, WishConfigScreen.isHeaderDotClicked(mx, my, cx, hY, cw), colAccent);
        if (hHover) {
            hoveredTitle = "Viewmodel";
            hoveredDesc = "Customize held item position, scale, rotation, swing speed, and inspect keybind.";
        }
        cy += hH + ROW_GAP;

        if (!sectionOpen) {
            return cy;
        }

        int sx = cx + 10;
        int sw = cw - 10;
        ModConfig cfg = ModConfig.INSTANCE;

        boolean keyHover = mx >= sx && mx < sx + sw && my >= Math.max(cy, clipTop) && my < Math.min(cy + ROW_H, clipBottom);
        RenderUtils.fillRoundedRect(g, sx, cy, sw, ROW_H, 7, keyHover ? 0x64222532 : 0x44181A24);
        RenderUtils.drawGradientOutline(g, sx, cy, sw, ROW_H, 7, listeningForKey ? colAccent : (keyHover ? 0x4CFFFFFF : 0x30FFFFFF), 0x12FFFFFF);
        g.text(font, "Inspect Item Key", sx + 8, cy + 7, COL_TEXT);
        String keyLabel = listeningForKey ? "Press a key..." : ViewmodelManager.getKeyDisplayName(cfg.viewmodelInspectKey);
        int keyBadgeW = Math.max(54, font.width(keyLabel) + 12);
        int keyBadgeX = sx + sw - keyBadgeW - 8;
        RenderUtils.fillRoundedRect(g, keyBadgeX, cy + 3, keyBadgeW, ROW_H - 6, 5, listeningForKey ? 0x66222532 : 0x5512141E);
        RenderUtils.drawGradientOutline(g, keyBadgeX, cy + 3, keyBadgeW, ROW_H - 6, 5, listeningForKey ? colAccent : 0x44FFFFFF, 0x18FFFFFF);
        g.text(font, keyLabel, keyBadgeX + (keyBadgeW - font.width(keyLabel)) / 2, cy + 7, listeningForKey ? colAccent : 0xFFFFFFFF);
        if (keyHover) {
            hoveredTitle = "Inspect Item Key";
            hoveredDesc = "Click and press any key to inspect your held weapon/item in-game. Press ESC to clear.";
        }
        cy += ROW_H + ROW_GAP;

        cy = renderToggleRow(g, font, sx, cy, sw, "No Equip Animation", cfg.viewmodelNoEquipAnim, mx, my, clipTop, clipBottom, colAccent,
                "No Equip Animation", "Prevents items from dipping down when switching slots or using them.");

        for (int i = 0; i < SLIDER_LABELS.length; i++) {
            float val = getSliderValue(i);
            String fmt = (i >= 7) ? String.format(Locale.US, "%.0f°", val) : String.format(Locale.US, "%.2f", val);
            cy = renderSliderRow(g, font, sx, cy, sw, SLIDER_LABELS[i] + ": " + fmt, val, SLIDER_MINS[i], SLIDER_MAXS[i], mx, my, clipTop, clipBottom, colAccent);
        }

        boolean resetHover = mx >= sx && mx < sx + sw && my >= Math.max(cy, clipTop) && my < Math.min(cy + ROW_H, clipBottom);
        RenderUtils.fillRoundedRect(g, sx, cy, sw, ROW_H, 7, resetHover ? 0x66EE3344 : 0x44181A24);
        RenderUtils.drawGradientOutline(g, sx, cy, sw, ROW_H, 7, resetHover ? 0xFFFF5566 : 0x30FFFFFF, 0x12FFFFFF);
        String resetText = "Reset Viewmodel";
        g.text(font, resetText, sx + (sw - font.width(resetText)) / 2, cy + 7, resetHover ? 0xFFFFFFFF : 0xFFFFAAAA);
        cy += ROW_H + ROW_GAP;

        return cy;
    }

    boolean handleClick(double mx, double my, int cx, int cy, int cw, int hH, int clipTop, int clipBottom) {
        if (my < clipTop || my > clipBottom) {
            return false;
        }
        if (WishConfigScreen.isHeaderDotClicked(mx, my, cx, cy, cw) && my >= cy && my < cy + hH) {
            ModConfig.INSTANCE.enableViewmodel = !ModConfig.INSTANCE.enableViewmodel;
            ModConfig.INSTANCE.save();
            return true;
        }
        if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
            sectionOpen = !sectionOpen;
            if (!sectionOpen) {
                resetTransientState();
            }
            return true;
        }
        if (!sectionOpen) {
            return false;
        }

        int sx = cx + 10;
        int sw = cw - 10;
        int y = cy + hH + ROW_GAP;

        if (mx >= sx && mx < sx + sw && my >= y && my < y + ROW_H) {
            listeningForKey = !listeningForKey;
            return true;
        }
        y += ROW_H + ROW_GAP;

        if (WishConfigScreen.isToggleBtnClicked(mx, my, sx, y, sw) && my >= y && my < y + ROW_H) {
            ModConfig.INSTANCE.viewmodelNoEquipAnim = !ModConfig.INSTANCE.viewmodelNoEquipAnim;
            ModConfig.INSTANCE.save();
            return true;
        }
        y += ROW_H + ROW_GAP;

        for (int i = 0; i < SLIDER_LABELS.length; i++) {
            if (mx >= sx && mx < sx + sw && my >= y && my < y + SLIDER_H) {
                draggingSliderIndex = i;
                applySliderAt(i, mx, sx, sw);
                return true;
            }
            y += SLIDER_H + ROW_GAP;
        }

        if (mx >= sx && mx < sx + sw && my >= y && my < y + ROW_H) {
            ViewmodelManager.resetDefaults();
            return true;
        }
        return false;
    }

    boolean handleDrag(double mx, int cx, int cw) {
        if (draggingSliderIndex < 0) {
            return false;
        }
        applySliderAt(draggingSliderIndex, mx, cx + 10, cw - 10);
        return true;
    }

    boolean handleRelease() {
        if (draggingSliderIndex >= 0) {
            draggingSliderIndex = -1;
            ModConfig.INSTANCE.save();
            return true;
        }
        return false;
    }

    boolean handleKeyPressed(int keyCode) {
        if (!listeningForKey) {
            return false;
        }
        if (keyCode == InputConstants.KEY_ESCAPE) {
            ModConfig.INSTANCE.viewmodelInspectKey = -1;
        } else {
            ModConfig.INSTANCE.viewmodelInspectKey = keyCode;
        }
        listeningForKey = false;
        ModConfig.INSTANCE.save();
        return true;
    }

    private void applySliderAt(int idx, double mx, int sx, int sw) {
        float pct = (float) ((mx - (sx + 8)) / Math.max(1.0, sw - 16));
        pct = Math.max(0.0f, Math.min(1.0f, pct));
        float min = SLIDER_MINS[idx];
        float max = SLIDER_MAXS[idx];
        float val = min + pct * (max - min);
        if (idx >= 7) {
            val = Math.round(val * 2.0f) / 2.0f;
        } else {
            val = Math.round(val * 100.0f) / 100.0f;
        }
        setSliderValue(idx, val);
    }

    private static float getSliderValue(int idx) {
        ModConfig cfg = ModConfig.INSTANCE;
        return switch (idx) {
            case 0 -> cfg.viewmodelSwingSpeed;
            case 1 -> cfg.viewmodelOffsetX;
            case 2 -> cfg.viewmodelOffsetY;
            case 3 -> cfg.viewmodelOffsetZ;
            case 4 -> cfg.viewmodelScaleX;
            case 5 -> cfg.viewmodelScaleY;
            case 6 -> cfg.viewmodelScaleZ;
            case 7 -> cfg.viewmodelRotX;
            case 8 -> cfg.viewmodelRotY;
            case 9 -> cfg.viewmodelRotZ;
            default -> 0.0f;
        };
    }

    private static void setSliderValue(int idx, float val) {
        ModConfig cfg = ModConfig.INSTANCE;
        switch (idx) {
            case 0 -> cfg.viewmodelSwingSpeed = val;
            case 1 -> cfg.viewmodelOffsetX = val;
            case 2 -> cfg.viewmodelOffsetY = val;
            case 3 -> cfg.viewmodelOffsetZ = val;
            case 4 -> cfg.viewmodelScaleX = val;
            case 5 -> cfg.viewmodelScaleY = val;
            case 6 -> cfg.viewmodelScaleZ = val;
            case 7 -> cfg.viewmodelRotX = val;
            case 8 -> cfg.viewmodelRotY = val;
            case 9 -> cfg.viewmodelRotZ = val;
            default -> { }
        }
    }

    private int renderToggleRow(
            GuiGraphicsExtractor g, Font font, int x, int y, int w,
            String label, boolean state, int mx, int my, int clipTop, int clipBottom,
            int colAccent, String tipTitle, String tipDesc
    ) {
        boolean hover = mx >= x && mx < x + w && my >= Math.max(y, clipTop) && my < Math.min(y + ROW_H, clipBottom);
        RenderUtils.fillRoundedRect(g, x, y, w, ROW_H, 7, hover ? 0x64222532 : 0x44181A24);
        RenderUtils.drawGradientOutline(g, x, y, w, ROW_H, 7, hover ? 0x4CFFFFFF : 0x30FFFFFF, 0x12FFFFFF);
        g.text(font, label, x + 8, y + 7, state ? COL_TEXT : COL_TEXT_DIM);
        RenderUtils.drawPillSwitch(g, x, y, w, ROW_H, state, WishConfigScreen.isToggleBtnClicked(mx, my, x, y, w), colAccent);
        if (hover) {
            hoveredTitle = tipTitle;
            hoveredDesc = tipDesc;
        }
        return y + ROW_H + ROW_GAP;
    }

    private int renderSliderRow(
            GuiGraphicsExtractor g, Font font, int x, int y, int w,
            String text, float val, float min, float max, int mx, int my,
            int clipTop, int clipBottom, int colAccent
    ) {
        boolean hover = mx >= x && mx < x + w && my >= Math.max(y, clipTop) && my < Math.min(y + SLIDER_H, clipBottom);
        RenderUtils.fillRoundedRect(g, x, y, w, SLIDER_H, 7, hover ? 0x64222532 : 0x44181A24);
        RenderUtils.drawGradientOutline(g, x, y, w, SLIDER_H, 7, hover ? 0x4CFFFFFF : 0x30FFFFFF, 0x12FFFFFF);
        g.text(font, text, x + 8, y + 4, COL_TEXT);

        int trackX = x + 8;
        int trackY = y + 14;
        int trackW = w - 16;
        int trackH = 9;
        RenderUtils.fillRoundedRect(g, trackX, trackY, trackW, trackH, 4, 0x66222430);

        float pct = Math.max(0.0f, Math.min(1.0f, (val - min) / (max - min)));
        int fillW = Math.max(10, Math.round(trackW * pct));
        RenderUtils.fillRoundedRect(g, trackX, trackY, fillW, trackH, 4, colAccent);
        int barX = Math.max(trackX + 3, trackX + fillW - 5);
        RenderUtils.fillRoundedRect(g, barX, trackY + 2, 2, trackH - 4, 1, 0xFFFFFFFF);
        return y + SLIDER_H + ROW_GAP;
    }
}
