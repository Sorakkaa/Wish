package com.wish.client.features.rend;

import com.wish.client.config.ModConfig;
import com.wish.client.features.SkyblockDetector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class RendDebugHudOverlay {

    private static final int LINE_GAP = 2;
    private static final int PULL_BAR_SEGMENTS = 20;
    private static final long RAGNAROCK_HUD_DURATION_MS = 2_000L;
    private static final Component RAG_PREVIEW_TEXT = Component.literal("\u00A7c+1,044 \u2741");

    public enum PullCueState {
        NONE,
        PROGRESS,
        PULL_NOW,
        WRONG_WEAPON
    }

    private static final Component[] PULL_BAR_COMPONENTS = buildPullBarComponents();
    private static final Component CUE_WRONG_WEAPON = Component.literal("\u00A7c\u00A7lDUPLEX IN HAND!");
    private static volatile String cachedPullTextRaw = "";
    private static volatile Component cachedPullTextComp = Component.literal("\u00A7a\u00A7lPULL NOW!");

    private static Component[] buildPullBarComponents() {
        Component[] arr = new Component[100];
        StringBuilder sb = new StringBuilder(64);
        for (int i = 0; i < 100; i++) {
            int filled = Math.round(i * (float) PULL_BAR_SEGMENTS / 100.0f);
            String fillColor = i > 85 ? "\u00A7a" : (i > 60 ? "\u00A76" : "\u00A7c");
            sb.setLength(0);
            sb.append("\u00A78[");
            for (int s = 0; s < PULL_BAR_SEGMENTS; s++) {
                if (s == 0 && filled > 0) {
                    sb.append(fillColor);
                } else if (s == filled) {
                    sb.append("\u00A7f");
                }
                sb.append('\u00A6');
            }
            sb.append("\u00A78] \u00A7b").append(i).append('%');
            arr[i] = Component.literal(sb.toString());
        }
        return arr;
    }

    private static Component getCustomPullComponent() {
        String raw = ModConfig.INSTANCE.rendPullCueText;
        String clean = (raw == null || raw.trim().isEmpty()) ? "PULL NOW!" : raw.trim();
        if (!clean.equals(cachedPullTextRaw)) {
            cachedPullTextRaw = clean;
            cachedPullTextComp = Component.literal("\u00A7a\u00A7l" + clean);
        }
        return cachedPullTextComp;
    }

    private static final List<Component> PREVIEW_COMPONENTS = List.of(
            Component.literal("\u00A7d\u00A7lRend Kuudra T5 \u00A78[LEFT] \u00A78| \u00A7a\u00A7l\u2714 Pull OK \u00A77(316.9M)"),
            Component.literal("\u00A77Reaper\u2192Tux: \u00A7a620ms \u00A7a(+260ms avant BB) \u00A78| \u00A77/wd: \u00A7f410ms \u00A78| \u00A77Pull: \u00A7a+180ms"),
            Component.literal("\u00A77Buffs: \u00A7aReaper \u00A78/ \u00A7aRag \u00A78/ \u00A7aSOTB \u00A78/ \u00A7aTox \u00A78| \u00A7aT3! \u00A78| \u00A7a3/4 Tux + Warden \u00A78| \u00A7b[Lvl 200] Golden Dragon"),
            Component.literal("\u00A77Stats: \u00A7c\u27412,450 \u00A78| \u00A79\u26201,850%"),
            Component.literal("\u00A7e\u2192 \u00A7fCam UP (+18\u00B0) & RIGHT (14\u00B0)"),
            Component.literal("\u00A7e\u2192 \u00A7fMove closer (7.8m -> 3-6m)")
    );

    public record LiveSnapshot(
            boolean visible,
            Component titleLine,
            Component distLine,
            Component handLine
    ) {
        public static final LiveSnapshot HIDDEN = new LiveSnapshot(
                false, Component.empty(), Component.empty(), Component.empty()
        );
    }

    public record ReportSnapshot(
            List<Component> lines,
            long expireAtMs
    ) {
        public static final ReportSnapshot EMPTY = new ReportSnapshot(List.of(), 0L);

        public boolean isActive(long nowMs) {
            return !lines.isEmpty() && nowMs < expireAtMs;
        }
    }

    private static volatile LiveSnapshot liveSnapshot = LiveSnapshot.HIDDEN;
    private static volatile ReportSnapshot reportSnapshot = ReportSnapshot.EMPTY;
    private static volatile PullCueState pullCueState = PullCueState.NONE;
    private static volatile int pullCuePercent = 0;
    private static float displayedPullProgress = 0.0f;
    private static long lastPullBarFrameNs = 0L;
    private static volatile Component ragHudText = Component.empty();
    private static volatile long ragHudExpireAtMs = 0L;

    private RendDebugHudOverlay() {
    }

    public static void clearSnapshot() {
        liveSnapshot = LiveSnapshot.HIDDEN;
        reportSnapshot = ReportSnapshot.EMPTY;
        pullCueState = PullCueState.NONE;
        pullCuePercent = 0;
        displayedPullProgress = 0.0f;
        lastPullBarFrameNs = 0L;
        ragHudText = Component.empty();
        ragHudExpireAtMs = 0L;
    }

    public static void showRagnarockHud(int strength) {
        String text = strength > 0
                ? String.format(Locale.US, "\u00A7c+%,d \u2741", strength)
                : "\u00A7cRagnarock \u2741";
        ragHudText = Component.literal(text);
        ragHudExpireAtMs = System.currentTimeMillis() + RAGNAROCK_HUD_DURATION_MS;
    }

    public static int computeRagnarockHudPreviewWidth(Font font) {
        return font != null ? font.width(RAG_PREVIEW_TEXT) : 48;
    }

    public static int computeRagnarockHudPreviewHeight(Font font) {
        return font != null ? font.lineHeight : 9;
    }

    public static int resolveRagnarockHudX(int screenW, int textW, float scale) {
        int boxW = Math.round(textW * Math.max(0.2f, scale));
        return com.wish.client.gui.HudLayoutHelper.resolveCenteredOrSavedX(
                ModConfig.INSTANCE.ragnarockHudX, boxW, screenW, ModConfig.INSTANCE.hudRefWidth);
    }

    public static int resolveRagnarockHudY(int screenH, int textH, float scale) {
        int boxH = Math.round(textH * Math.max(0.2f, scale));
        return com.wish.client.gui.HudLayoutHelper.resolveCenteredOrSavedY(
                ModConfig.INSTANCE.ragnarockHudY, boxH, screenH, ModConfig.INSTANCE.hudRefHeight, -42);
    }

    public static void renderRagnarockHudPreview(GuiGraphicsExtractor g, Font font, int x, int y, float scale) {
        if (font == null) {
            return;
        }
        float s = Math.max(0.2f, scale);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        g.text(font, RAG_PREVIEW_TEXT, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    public static void clearLiveSnapshot() {
        liveSnapshot = LiveSnapshot.HIDDEN;
    }

    public static void setPullCue(PullCueState state) {
        pullCueState = state != null ? state : PullCueState.NONE;
        if (pullCueState == PullCueState.NONE) {
            displayedPullProgress = 0.0f;
            lastPullBarFrameNs = 0L;
        }
    }

    public static void setPullProgress(int percent) {
        pullCuePercent = Math.max(0, Math.min(99, percent));
        pullCueState = PullCueState.PROGRESS;
    }

    public static void showDiagnosticReport(Font font, RendDiagnosticAnalyzer.RendReport report, long durationMs) {
        if (report == null || report.chatLines().isEmpty()) {
            reportSnapshot = ReportSnapshot.EMPTY;
            return;
        }
        List<String> rawLines = report.chatLines();
        List<Component> components = new ArrayList<>(rawLines.size());
        for (int i = 0; i < rawLines.size(); i++) {
            components.add(Component.literal(rawLines.get(i)));
        }
        reportSnapshot = new ReportSnapshot(
                Collections.unmodifiableList(components),
                System.currentTimeMillis() + Math.max(1000L, durationMs)
        );
    }

    public static void showStepByStepPreview(long durationMs) {
        reportSnapshot = new ReportSnapshot(
                PREVIEW_COMPONENTS,
                System.currentTimeMillis() + Math.max(1000L, durationMs)
        );
    }

    public static int computePreviewWidth(Font font) {
        if (font == null) {
            return 210;
        }
        int maxW = 0;
        for (int i = 0; i < PREVIEW_COMPONENTS.size(); i++) {
            maxW = Math.max(maxW, font.width(PREVIEW_COMPONENTS.get(i)));
        }
        return maxW;
    }

    public static int computePreviewHeight(Font font) {
        int lineH = font != null ? font.lineHeight : 9;
        int count = PREVIEW_COMPONENTS.size();
        return count * lineH + Math.max(0, count - 1) * LINE_GAP;
    }

    public static int computePullCuePreviewWidth(Font font) {
        return font != null ? font.width(getCustomPullComponent()) : 64;
    }

    public static int computePullCuePreviewHeight(Font font) {
        return font != null ? font.lineHeight : 9;
    }

    public static int resolvePullCueX(int screenW, int textW, float scale) {
        int boxW = Math.round(textW * Math.max(0.2f, scale));
        return com.wish.client.gui.HudLayoutHelper.resolveCenteredOrSavedX(
                ModConfig.INSTANCE.rendPullCueX, boxW, screenW, ModConfig.INSTANCE.hudRefWidth);
    }

    public static int resolvePullCueY(int screenH) {
        return resolvePullCueY(screenH, 9, ModConfig.INSTANCE.rendPullCueScale);
    }

    public static int resolvePullCueY(int screenH, int textH, float scale) {
        int boxH = Math.round(textH * Math.max(0.2f, scale));
        return com.wish.client.gui.HudLayoutHelper.resolveCenteredOrSavedY(
                ModConfig.INSTANCE.rendPullCueY, boxH, screenH, ModConfig.INSTANCE.hudRefHeight, 22);
    }

    public static void renderPullCuePreview(GuiGraphicsExtractor g, Font font, int x, int y, float scale) {
        if (font == null) {
            return;
        }
        float s = Math.max(0.2f, scale);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        g.text(font, getCustomPullComponent(), 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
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
        for (int i = 0; i < PREVIEW_COMPONENTS.size(); i++) {
            g.text(font, PREVIEW_COMPONENTS.get(i), 0, drawY, 0xFFFFFFFF);
            drawY += lineH + LINE_GAP;
        }
        g.pose().popMatrix();
    }

    public static void updateSnapshot(
            Font font,
            KuudraTracker.KuudraState kuudra,
            KuudraTracker.PositionMetrics pos,
            SkyBlockItemParser.ParsedItem handItem,
            boolean recording
    ) {
        if (font == null) {
            liveSnapshot = LiveSnapshot.HIDDEN;
            return;
        }

        String titleStr = recording
                ? "\u00A7d\u00A7lRend Kuudra T5 \u00A7c\u25CF REC"
                : "\u00A7d\u00A7lRend Kuudra T5";
        if (kuudra != null && kuudra.present() && !kuudra.spawnDirection().isEmpty()) {
            titleStr += " \u00A78[" + kuudra.spawnDirection() + "]";
        }

        String distStr;
        if (pos != null && pos.valid()) {
            String color = pos.isOutOfPullRange() ? "\u00A7c"
                    : (pos.isBorderlinePullRange() || pos.offCenterAngle() ? "\u00A7e" : "\u00A7a");
            String arrow = pos.formatShortCameraArrow();
            String arrowSuffix = (!arrow.isEmpty() && pos.lookAngleDeg() > RendDiagnosticAnalyzer.IDEAL_CAM_ANGLE_MAX_DEG)
                    ? " (" + arrow + ")"
                    : "";
            distStr = String.format(
                    Locale.ROOT,
                    "\u00A77Dist: %s%.1fm \u00A78| \u00A77dY: \u00A7f%+.1f \u00A78| \u00A77Angle: %s%.0f\u00B0%s",
                    color, pos.distanceToSurface(), pos.deltaY(), color, pos.lookAngleDeg(), arrowSuffix
            );
        } else {
            distStr = "\u00A77Boss P4: \u00A78Waiting...";
        }

        String handStr;
        if (handItem == null || handItem.isEmpty()) {
            handStr = "\u00A78Empty";
        } else if (handItem.hasUltimateRend()) {
            handStr = "\u00A7a" + handItem.formatSummary() + " \u2714";
        } else if (handItem.hasUltimateDuplex()) {
            handStr = "\u00A7c" + handItem.formatSummary() + " \u2716";
        } else {
            handStr = "\u00A7e" + handItem.formatSummary();
        }

        liveSnapshot = new LiveSnapshot(
                true,
                Component.literal(titleStr),
                Component.literal(distStr),
                Component.literal("\u00A77Hand: " + handStr)
        );
    }

    public static void render(GuiGraphicsExtractor g, Minecraft mc, int screenW, int screenH) {
        if (mc == null || mc.font == null) {
            return;
        }
        Font font = mc.font;
        int lineH = font.lineHeight;
        renderPullCue(g, font, screenW, screenH);
        renderRagnarockHud(g, font, screenW, screenH);
        float scale = Math.max(0.2f, ModConfig.INSTANCE.rendDebugHudScale);
        int boxW = Math.round(computePreviewWidth(font) * scale);
        int boxH = Math.round(computePreviewHeight(font) * scale);
        int x = com.wish.client.gui.HudLayoutHelper.resolveX(
                ModConfig.INSTANCE.rendDebugHudX, boxW, screenW, ModConfig.INSTANCE.hudRefWidth);
        int y = com.wish.client.gui.HudLayoutHelper.resolveY(
                ModConfig.INSTANCE.rendDebugHudY, boxH, screenH, ModConfig.INSTANCE.hudRefHeight);

        ReportSnapshot report = reportSnapshot;
        if (ModConfig.INSTANCE.enableRendDebugger && report.isActive(System.currentTimeMillis())) {
            List<Component> lines = report.lines();
            int totalH = (int) ((lines.size() * (lineH + LINE_GAP)) * scale);
            int drawYBase = Math.max(4, Math.min(y, screenH - totalH - 4));
            g.pose().pushMatrix();
            g.pose().translate(x, drawYBase);
            g.pose().scale(scale, scale);
            int drawY = 0;
            for (int i = 0; i < lines.size(); i++) {
                g.text(font, lines.get(i), 0, drawY, 0xFFFFFFFF);
                drawY += lineH + LINE_GAP;
            }
            g.pose().popMatrix();
            return;
        }

        if (!ModConfig.INSTANCE.enableRendDebugHud || (ModConfig.INSTANCE.rendOnlyInKuudra && !SkyblockDetector.isInKuudra)) {
            return;
        }
        LiveSnapshot snap = liveSnapshot;
        if (!snap.visible()) {
            return;
        }

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        int drawY = 0;
        g.text(font, snap.titleLine(), 0, drawY, 0xFFFFFFFF);
        drawY += lineH + LINE_GAP;
        g.text(font, snap.distLine(), 0, drawY, 0xFFFFFFFF);
        drawY += lineH + LINE_GAP;
        g.text(font, snap.handLine(), 0, drawY, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    public static void renderPullCueOverlay(GuiGraphicsExtractor g, Minecraft mc, int screenW, int screenH) {
        if (mc == null || mc.font == null) {
            return;
        }
        renderPullCue(g, mc.font, screenW, screenH);
    }

    private static void renderRagnarockHud(GuiGraphicsExtractor g, Font font, int screenW, int screenH) {
        if (!ModConfig.INSTANCE.enableRagnarockHud) {
            return;
        }
        if (System.currentTimeMillis() >= ragHudExpireAtMs) {
            return;
        }
        Component text = ragHudText;
        if (text == null || text.getString().isEmpty()) {
            return;
        }
        float scale = Math.max(0.2f, ModConfig.INSTANCE.ragnarockHudScale);
        int textW = font.width(text);
        int textH = font.lineHeight;
        int previewW = computeRagnarockHudPreviewWidth(font);
        int baseX = resolveRagnarockHudX(screenW, previewW, scale);
        int baseY = resolveRagnarockHudY(screenH, textH, scale);
        float centerX = baseX + (previewW * scale) * 0.5f;
        int scaledW = Math.round(textW * scale);
        int drawX = Math.max(2, Math.min(Math.max(2, screenW - scaledW - 2), Math.round(centerX - scaledW * 0.5f)));
        g.pose().pushMatrix();
        g.pose().translate(drawX, baseY);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    private static void renderPullCue(GuiGraphicsExtractor g, Font font, int screenW, int screenH) {
        if (!ModConfig.INSTANCE.enableRendDebugger || !ModConfig.INSTANCE.rendPullCue) {
            return;
        }
        PullCueState cue = pullCueState;
        if (cue == PullCueState.NONE) {
            return;
        }
        float baseScale = Math.max(0.2f, ModConfig.INSTANCE.rendPullCueScale);
        int previewW = computePullCuePreviewWidth(font);
        int previewH = font.lineHeight;
        int baseX = resolvePullCueX(screenW, previewW, baseScale);
        int baseY = resolvePullCueY(screenH, previewH, baseScale);
        float centerX = baseX + (previewW * baseScale) * 0.5f;
        float centerY = baseY + (previewH * baseScale) * 0.5f;

        if (cue == PullCueState.PROGRESS) {
            long nowNs = System.nanoTime();
            float dt = lastPullBarFrameNs == 0L ? 0.016f : Math.min(0.05f, Math.max(0.0f, (nowNs - lastPullBarFrameNs) / 1_000_000_000.0f));
            lastPullBarFrameNs = nowNs;
            float target = Math.max(0.0f, Math.min(1.0f, pullCuePercent / 100.0f));
            if (target < displayedPullProgress - 0.25f) {
                displayedPullProgress = target;
            } else {
                displayedPullProgress += (target - displayedPullProgress) * Math.min(1.0f, dt * 22.0f);
            }
            int shownPct = Math.max(0, Math.min(99, Math.round(displayedPullProgress * 100.0f)));
            Component barComp = PULL_BAR_COMPONENTS[shownPct];
            float barScale = Math.max(0.4f, baseScale * 0.85f);
            int scaledW = Math.round(font.width(barComp) * barScale);
            int scaledH = Math.round(previewH * barScale);
            int drawX = Math.max(2, Math.min(Math.max(2, screenW - scaledW - 2), Math.round(centerX - scaledW * 0.5f)));
            int drawY = Math.max(2, Math.min(Math.max(2, screenH - scaledH - 2), Math.round(centerY - scaledH * 0.5f)));

            g.pose().pushMatrix();
            g.pose().translate(drawX, drawY);
            g.pose().scale(barScale, barScale);
            g.text(font, barComp, 0, 0, 0xFFFFFFFF);
            g.pose().popMatrix();
            return;
        }

        Component text;
        float cueScale;
        switch (cue) {
            case PULL_NOW -> {
                text = getCustomPullComponent();
                cueScale = baseScale;
            }
            case WRONG_WEAPON -> {
                text = CUE_WRONG_WEAPON;
                cueScale = Math.max(0.2f, baseScale * 0.85f);
            }
            default -> {
                return;
            }
        }
        int textW = font.width(text);
        int scaledW = Math.round(textW * cueScale);
        int scaledH = Math.round(previewH * cueScale);
        int drawX = Math.max(2, Math.min(Math.max(2, screenW - scaledW - 2), Math.round(centerX - scaledW * 0.5f)));
        int drawY = Math.max(2, Math.min(Math.max(2, screenH - scaledH - 2), Math.round(centerY - scaledH * 0.5f)));
        g.pose().pushMatrix();
        g.pose().translate(drawX, drawY);
        g.pose().scale(cueScale, cueScale);
        g.text(font, text, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
    }
}
