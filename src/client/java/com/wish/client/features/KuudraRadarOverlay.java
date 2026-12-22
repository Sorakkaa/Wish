package com.wish.client.features;

import com.wish.client.color.ColorUtils;
import com.wish.client.config.ModConfig;
import com.wish.client.gui.GuiAnchor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * Renders the static pre-made Kuudra Map texture with full frame-rate interpolation,
 * chest icons for crates, magma cube icon for Kuudra, and player skin heads/names.
 */
public final class KuudraRadarOverlay {

    public static final int TOTAL_W = 128;
    public static final int TOTAL_H = 128;
    private static final int CHEST_ICON_SIZE = 9;
    private static final int MAGMA_ICON_SIZE = 12;

    private static final KuudraRadarManager.RadarSnapshot MOCK_SNAPSHOT = new KuudraRadarManager.RadarSnapshot(
            true, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, "", null, List.of()
    );

    private KuudraRadarOverlay() {
    }

    public static void render(GuiGraphicsExtractor g, Minecraft mc, int screenW, int screenH, float partialTick) {
        if (!ModConfig.INSTANCE.enableKuudraRadar || mc == null || mc.font == null) {
            return;
        }
        KuudraRadarManager.RadarSnapshot snap = KuudraRadarManager.getSnapshot();
        if (!snap.visible()) {
            return;
        }
        float scale = Math.max(0.2f, ModConfig.INSTANCE.kuudraRadarHudScale);
        int x = GuiAnchor.TOP_LEFT.resolveX(ModConfig.INSTANCE.kuudraRadarHudX, (int) (TOTAL_W * scale), screenW);
        int y = GuiAnchor.TOP_LEFT.resolveY(ModConfig.INSTANCE.kuudraRadarHudY, (int) (TOTAL_H * scale), screenH);
        renderRadarAt(g, mc.font, x, y, scale, snap, partialTick, false);
    }

    public static void renderPreview(GuiGraphicsExtractor g, Font font, int x, int y, float scale) {
        renderRadarAt(g, font, x, y, Math.max(0.2f, scale), MOCK_SNAPSHOT, 1.0f, true);
    }

    private static void renderRadarAt(
            GuiGraphicsExtractor g,
            Font font,
            int x,
            int y,
            float scale,
            KuudraRadarManager.RadarSnapshot snap,
            float partialTick,
            boolean isPreview
    ) {
        ModConfig cfg = ModConfig.INSTANCE;
        int headBorderCol = 0xFF000000;
        int vanillaMarkerCol = 0xFF00FF00;
        float headScale = 0.80f;
        float nameScale = 0.55f;
        boolean animateHeads = cfg.kuudraRadarAnimateHeads && !isPreview;
        boolean vanillaMarker = cfg.kuudraRadarVanillaMarker;
        boolean showNames = cfg.kuudraRadarShowNames;
        float pt = Math.max(0.0f, Math.min(1.0f, partialTick));

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        g.blit(
                RenderPipelines.GUI_TEXTURED,
                KuudraRadarManager.MAP_TEXTURE_ID,
                0, 0,
                0.0F, 0.0F,
                TOTAL_W, TOTAL_H,
                KuudraRadarManager.MAP_TEX_SIZE, KuudraRadarManager.MAP_TEX_SIZE,
                KuudraRadarManager.MAP_TEX_SIZE, KuudraRadarManager.MAP_TEX_SIZE
        );

        if (isPreview) {
            g.pose().popMatrix();
            return;
        }

        List<KuudraRadarManager.RadarPoint> pts = snap.points();

        // Draw crates (chest icons) and Kuudra (magma cube icon) beneath player heads
        for (int i = 0; i < pts.size(); i++) {
            KuudraRadarManager.RadarPoint ptItem = pts.get(i);
            if (ptItem.kind() == KuudraRadarManager.KIND_CRATE) {
                int ix = Math.round((ptItem.normX() * 0.5f + 0.5f) * TOTAL_W);
                int iz = Math.round((ptItem.normZ() * 0.5f + 0.5f) * TOTAL_H);
                int half = CHEST_ICON_SIZE / 2;
                g.blit(
                        RenderPipelines.GUI_TEXTURED,
                        KuudraRadarManager.CHEST_ICON_ID,
                        ix - half, iz - half,
                        0.0F, 0.0F,
                        CHEST_ICON_SIZE, CHEST_ICON_SIZE,
                        16, 16,
                        16, 16
                );
            } else if (ptItem.kind() == KuudraRadarManager.KIND_KUUDRA) {
                float kx = ptItem.interpX(pt);
                float kz = ptItem.interpZ(pt);
                int ix = Math.round((kx * 0.5f + 0.5f) * TOTAL_W);
                int iz = Math.round((kz * 0.5f + 0.5f) * TOTAL_H);
                int half = MAGMA_ICON_SIZE / 2;
                g.fill(ix - half - 1, iz - half - 1, ix + half + 1, iz + half + 1, 0xFF000000);
                g.blit(
                        RenderPipelines.GUI_TEXTURED,
                        KuudraRadarManager.MAGMA_ICON_ID,
                        ix - half, iz - half,
                        0.0F, 0.0F,
                        MAGMA_ICON_SIZE, MAGMA_ICON_SIZE,
                        16, 16,
                        16, 16
                );
            }
        }

        // Draw teammates at full frame-rate interpolation
        for (int i = 0; i < pts.size(); i++) {
            KuudraRadarManager.RadarPoint ptItem = pts.get(i);
            if (ptItem.kind() != KuudraRadarManager.KIND_TEAMMATE) {
                continue;
            }
            float nx = animateHeads ? ptItem.interpX(pt) : ptItem.normX();
            float nz = animateHeads ? ptItem.interpZ(pt) : ptItem.normZ();
            float yaw = animateHeads ? ptItem.interpYaw(pt) : ptItem.yawDeg();
            float px = (nx * 0.5f + 0.5f) * TOTAL_W;
            float pz = (nz * 0.5f + 0.5f) * TOTAL_H;

            renderPlayerMarker(
                    g, font, px, pz, yaw, ptItem.skinTexture(), ptItem.label(),
                    headScale, nameScale, animateHeads, headBorderCol, vanillaMarker, vanillaMarkerCol,
                    showNames, false
            );
        }

        // Draw local player at full frame-rate interpolation
        float selfNx = animateHeads ? Mth.lerp(pt, snap.prevPlayerNormX(), snap.playerNormX()) : snap.playerNormX();
        float selfNz = animateHeads ? Mth.lerp(pt, snap.prevPlayerNormZ(), snap.playerNormZ()) : snap.playerNormZ();
        float selfYaw = animateHeads ? Mth.rotLerp(pt, snap.prevPlayerYawDeg(), snap.playerYawDeg()) : snap.playerYawDeg();
        float selfPx = (selfNx * 0.5f + 0.5f) * TOTAL_W;
        float selfPz = (selfNz * 0.5f + 0.5f) * TOTAL_H;
        renderPlayerMarker(
                g, font, selfPx, selfPz, selfYaw, snap.playerSkinTexture(), snap.playerName(),
                headScale, nameScale, animateHeads, headBorderCol, vanillaMarker, vanillaMarkerCol,
                false, true
        );

        g.pose().popMatrix();
    }

    private static void renderPlayerMarker(
            GuiGraphicsExtractor g,
            Font font,
            float px,
            float pz,
            float yawDeg,
            Identifier skinTexture,
            String label,
            float headScale,
            float nameScale,
            boolean animateHeads,
            int headBorderCol,
            boolean vanillaMarker,
            int vanillaMarkerCol,
            boolean showName,
            boolean isSelf
    ) {
        int headSize = Math.max(4, Math.round(10.0f * headScale));
        int half = headSize / 2;

        g.pose().pushMatrix();
        g.pose().translate(px, pz);
        if (animateHeads || vanillaMarker) {
            float rad = (float) Math.toRadians(yawDeg + 180.0f);
            g.pose().rotate(rad);
        }

        if (vanillaMarker || skinTexture == null) {
            int markerCol = vanillaMarker ? vanillaMarkerCol : (isSelf ? 0xFFFFFFFF : 0xFF38E8FF);
            g.fill(-half - 1, -half - 1, half + 1, half + 1, headBorderCol);
            g.fill(-half, -half, half, half, markerCol);
            g.fill(-1, -half - 2, 1, -half, isSelf ? 0xFFFFFFFF : markerCol);
        } else {
            g.fill(-half - 1, -half - 1, headSize - half + 1, headSize - half + 1, headBorderCol);
            PlayerFaceExtractor.extractRenderState(g, skinTexture, -half, -half, headSize, true, false, 0xFFFFFFFF);
        }

        g.pose().popMatrix();

        if (showName && label != null && !label.isEmpty()) {
            int lw = font.width(label);
            g.pose().pushMatrix();
            g.pose().translate(px - (lw * nameScale) * 0.5f, pz + half + 2.0f);
            g.pose().scale(nameScale, nameScale);
            g.text(font, label, 0, 0, 0xFFFFFFFF);
            g.pose().popMatrix();
        }
    }
}
