package com.wish.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class RenderUtils {

    private RenderUtils() {}

    public static void fillRoundedRect(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) {
            return;
        }
        if (r <= 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        r = Math.min(r, Math.min(w / 2, h / 2));
        if (r <= 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }

        int w2 = w * 2;
        int h2 = h * 2;
        int r2 = r * 2;

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.5f, 0.5f);

        if (h2 > 2 * r2) {
            g.fill(0, r2, w2, h2 - r2, color);
        }

        g.fill(r2, 0, w2 - r2, r2, color);
        g.fill(r2, h2 - r2, w2 - r2, h2, color);

        for (int i = 0; i < r2; i++) {
            double dy = r2 - i - 0.5;
            int dx = r2 - (int) Math.round(Math.sqrt(Math.max(0.0, r2 * r2 - dy * dy)));

            g.fill(dx, i, r2, i + 1, color);
            g.fill(w2 - r2, i, w2 - dx, i + 1, color);

            int bi = h2 - 1 - i;
            g.fill(dx, bi, r2, bi + 1, color);
            g.fill(w2 - r2, bi, w2 - dx, bi + 1, color);
        }

        g.pose().popMatrix();
    }

    public static void drawGradientOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int colorTop, int colorBottom) {
        if (w <= 0 || h <= 0 || ((colorTop >>> 24) == 0 && (colorBottom >>> 24) == 0)) return;

        if (r <= 0) {
            g.fill(x, y, x + w, y + 1, colorTop);
            g.fill(x, y + h - 1, x + w, y + h, colorBottom);
            if (h > 2) {
                if (colorTop == colorBottom) {
                    g.fill(x, y + 1, x + 1, y + h - 1, colorTop);
                    g.fill(x + w - 1, y + 1, x + w, y + h - 1, colorTop);
                } else {
                    g.fillGradient(x, y + 1, x + 1, y + h - 1, colorTop, colorBottom);
                    g.fillGradient(x + w - 1, y + 1, x + w, y + h - 1, colorTop, colorBottom);
                }
            }
            return;
        }

        r = Math.min(r, Math.min(w / 2, h / 2));

        int w2 = w * 2;
        int h2 = h * 2;
        int r2 = r * 2;
        boolean sameColor = (colorTop == colorBottom);

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.5f, 0.5f);

        g.fill(r2, 0, w2 - r2, 1, colorTop);
        g.fill(r2, h2 - 1, w2 - r2, h2, colorBottom);

        if (h2 > 2 * r2) {
            if (sameColor) {
                g.fill(0, r2, 1, h2 - r2, colorTop);
                g.fill(w2 - 1, r2, w2, h2 - r2, colorTop);
            } else {
                int topMid = mixColors(colorTop, colorBottom, (float) r2 / h2);
                int botMid = mixColors(colorTop, colorBottom, (float) (h2 - r2) / h2);
                g.fillGradient(0, r2, 1, h2 - r2, topMid, botMid);
                g.fillGradient(w2 - 1, r2, w2, h2 - r2, topMid, botMid);
            }
        }

        for (int i = 0; i < r2; i++) {
            double dy = r2 - i - 0.5;
            int dx = r2 - (int) Math.round(Math.sqrt(Math.max(0.0, r2 * r2 - dy * dy)));
            int colTop = sameColor ? colorTop : mixColors(colorTop, colorBottom, (float) i / h2);
            int colBot = sameColor ? colorBottom : mixColors(colorTop, colorBottom, (float) (h2 - 1 - i) / h2);

            g.fill(dx, i, dx + 1, i + 1, colTop);
            g.fill(w2 - 1 - dx, i, w2 - dx, i + 1, colTop);

            int bi = h2 - 1 - i;
            g.fill(dx, bi, dx + 1, bi + 1, colBot);
            g.fill(w2 - 1 - dx, bi, w2 - dx, bi + 1, colBot);
        }

        g.pose().popMatrix();
    }

    public static void drawGlassPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, int bgColor, int borderColor) {
        fillRoundedRect(g, x, y, w, h, 4, bgColor);
        drawGradientOutline(g, x, y, w, h, 4, borderColor, borderColor);
    }

    public static void drawLiquidGlassPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int accentColor) {

        fillRoundedRect(g, x - 2, y - 1, w + 4, h + 4, r + 2, 0x24000000);

        fillRoundedRect(g, x, y, w, h, r, 0x5814161F);

        int rimTop = mixColors(0x52FFFFFF, (accentColor & 0x00FFFFFF) | 0x52000000, 0.2f);
        int rimBot = 0x1AFFFFFF;
        drawGradientOutline(g, x, y, w, h, r, rimTop, rimBot);
    }

    public static final int PILL_W = 22;
    public static final int PILL_H = 12;

    public static void drawPillSwitch(
            GuiGraphicsExtractor g,
            int rowX,
            int rowY,
            int rowW,
            int rowH,
            boolean state,
            boolean hover,
            int accentColor
    ) {
        int pillX = rowX + rowW - PILL_W - 8;
        int pillY = rowY + (rowH - PILL_H) / 2;
        drawCompactPillSwitch(g, pillX, pillY, PILL_W, PILL_H, state, hover, accentColor);
    }

    public static void drawCompactPillSwitch(
            GuiGraphicsExtractor g,
            int pillX,
            int pillY,
            int pillW,
            int pillH,
            boolean state,
            boolean hover,
            int accentColor
    ) {
        int r = Math.max(2, pillH / 2);
        int ar = (accentColor >> 16) & 0xFF;
        int ag = (accentColor >> 8) & 0xFF;
        int ab = accentColor & 0xFF;
        int lum = (ar * 299 + ag * 587 + ab * 114) / 1000;
        int onTrack = lum > 185 ? (hover ? 0xFF45D86A : 0xFF34C759)
                : (hover ? mixColors(accentColor, 0xFFFFFFFF, 0.2f) : accentColor);
        int offTrack = hover ? 0x66242736 : 0x5512141E;
        int trackCol = state ? onTrack : offTrack;

        fillRoundedRect(g, pillX, pillY, pillW, pillH, r, trackCol);
        drawGradientOutline(g, pillX, pillY, pillW, pillH, r, hover ? 0x88FFFFFF : 0x44FFFFFF, 0x1AFFFFFF);

        int knobSize = Math.max(4, pillH - 4);
        int knobX = state ? (pillX + pillW - knobSize - 2) : (pillX + 2);
        int knobY = pillY + 2;
        int kr = Math.max(2, knobSize / 2);
        fillRoundedRect(g, knobX, knobY + 1, knobSize, knobSize, kr, 0x33000000);
        fillRoundedRect(g, knobX, knobY, knobSize, knobSize, kr, state ? 0xFFFFFFFF : 0xFFD0D4E0);
    }

    public static int mixColors(int color1, int color2, float ratio) {
        ratio = Math.max(0.0f, Math.min(1.0f, ratio));
        int a1 = (color1 >>> 24) & 0xFF;
        int r1 = (color1 >> 16) & 0xFF;
        int g1 = (color1 >> 8) & 0xFF;
        int b1 = color1 & 0xFF;

        int a2 = (color2 >>> 24) & 0xFF;
        int r2 = (color2 >> 16) & 0xFF;
        int g2 = (color2 >> 8) & 0xFF;
        int b2 = color2 & 0xFF;

        int a = (int)(a1 * (1 - ratio) + a2 * ratio);
        int r = (int)(r1 * (1 - ratio) + r2 * ratio);
        int g = (int)(g1 * (1 - ratio) + g2 * ratio);
        int b = (int)(b1 * (1 - ratio) + b2 * ratio);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
