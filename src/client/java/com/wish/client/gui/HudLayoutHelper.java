package com.wish.client.gui;

public final class HudLayoutHelper {

    private static final int EDGE_MARGIN = 2;

    private HudLayoutHelper() {
    }

    public static int scaleCoordinate(int saved, int targetDim, int refDim) {
        if (refDim <= 0 || targetDim <= 0 || refDim == targetDim) {
            return saved;
        }
        return Math.round(saved * (targetDim / (float) refDim));
    }

    public static int resolveX(int savedX, int boxW, int screenW, int refW) {
        int scaled = scaleCoordinate(savedX, screenW, refW);
        int maxX = Math.max(EDGE_MARGIN, screenW - Math.max(1, boxW) - EDGE_MARGIN);
        return Math.max(EDGE_MARGIN, Math.min(maxX, scaled));
    }

    public static int resolveY(int savedY, int boxH, int screenH, int refH) {
        int scaled = scaleCoordinate(savedY, screenH, refH);
        int maxY = Math.max(EDGE_MARGIN, screenH - Math.max(1, boxH) - EDGE_MARGIN);
        return Math.max(EDGE_MARGIN, Math.min(maxY, scaled));
    }

    public static int resolveCenteredOrSavedX(int savedX, int boxW, int screenW, int refW) {
        if (savedX < 0) {
            int maxX = Math.max(EDGE_MARGIN, screenW - Math.max(1, boxW) - EDGE_MARGIN);
            return Math.max(EDGE_MARGIN, Math.min(maxX, Math.round((screenW - boxW) * 0.5f)));
        }
        return resolveX(savedX, boxW, screenW, refW);
    }

    public static int resolveCenteredOrSavedY(int savedY, int boxH, int screenH, int refH, int defaultCenterOffsetY) {
        if (savedY < 0) {
            int maxY = Math.max(EDGE_MARGIN, screenH - Math.max(1, boxH) - EDGE_MARGIN);
            return Math.max(EDGE_MARGIN, Math.min(maxY, Math.round(screenH * 0.5f + defaultCenterOffsetY)));
        }
        return resolveY(savedY, boxH, screenH, refH);
    }
}
