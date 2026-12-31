package com.wish.client.mixin;

import com.wish.client.color.NameColorManager;
import com.wish.client.config.ModConfig;
import com.wish.client.features.CustomModelManager;
import com.wish.client.features.HudStateContainer;
import com.wish.client.gui.GuiAnchor;
import com.wish.client.gui.WishModelScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class GuiMixin {

    @Shadow
    private ItemStack lastToolHighlight;

    @Inject(
        method = "extractRenderState",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Hud;extractScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
            shift = At.Shift.BEFORE
        )
    )
    private void wish$beforeExtractScoreboardSidebar(GuiGraphicsExtractor guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        NameColorManager.isRenderingScoreboard = true;
    }

    @Inject(
        method = "extractRenderState",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Hud;extractScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
            shift = At.Shift.AFTER
        )
    )
    private void wish$afterExtractScoreboardSidebar(GuiGraphicsExtractor guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        NameColorManager.isRenderingScoreboard = false;
    }

    @ModifyArg(
        method = "displayScoreboardSidebar",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I"
        ),
        index = 0
    )
    private FormattedText wish$measureScoreboardText(FormattedText text) {
        if (text instanceof Component comp) {
            Component colored = NameColorManager.colorizeText(
                comp,
                false,
                NameColorManager.isTabOverlayActive(),
                true
            );
            if (colored != null) {
                return colored;
            }
        }
        return text;
    }

    @Unique
    private Component wish$resolveCustomSelectedItemName() {
        if (this.lastToolHighlight == null || this.lastToolHighlight.isEmpty()) {
            return null;
        }
        return CustomModelManager.getCustomNameComponent(this.lastToolHighlight);
    }

    @Inject(method = "setOverlayMessage", at = @At("HEAD"))
    private void wish$onSetOverlayMessage(Component message, boolean animateColor, CallbackInfo ci) {
        com.wish.client.features.rend.RendDebugger.onActionBarMessage(message);
    }

    @Inject(method = "tick()V", at = @At("HEAD"))
    private void wish$onHudTick(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if ((mc.gui == null || !(mc.gui.screen() instanceof WishModelScreen))
                && CustomModelManager.consumeToolHighlightRefresh()) {
            this.lastToolHighlight = ItemStack.EMPTY;
        }
    }

    @ModifyArg(
        method = "extractSelectedItemName",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I"
        ),
        index = 0
    )
    private FormattedText wish$measureSelectedItemName(FormattedText text) {
        Component custom = wish$resolveCustomSelectedItemName();
        return custom != null ? custom : text;
    }

    @ModifyArg(
        method = "extractSelectedItemName",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)V"
        ),
        index = 1
    )
    private Component wish$renderSelectedItemName(Component text) {
        Component custom = wish$resolveCustomSelectedItemName();
        return custom != null ? custom : text;
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void wish$onExtractRenderState(GuiGraphicsExtractor guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        NameColorManager.isRenderingScoreboard = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.font == null) return;

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        if (ModConfig.INSTANCE.enableLagTimeLost || ModConfig.INSTANCE.enableKuudraLagTracker) {
            var lag = HudStateContainer.getLagSnapshot();
            if (lag.isLagging()) {
                int padX = 6;
                int padY = 4;
                int cardW = lag.textWidth() + padX * 2;
                int cardH = mc.font.lineHeight + padY * 2;
                float scale = Math.max(0.2f, ModConfig.INSTANCE.lagHudScale);
                int boxW = Math.round(cardW * scale);
                int boxH = Math.round(cardH * scale);

                int x = com.wish.client.gui.HudLayoutHelper.resolveX(
                        ModConfig.INSTANCE.lagHudX, boxW, screenW, ModConfig.INSTANCE.hudRefWidth);
                int y = com.wish.client.gui.HudLayoutHelper.resolveY(
                        ModConfig.INSTANCE.lagHudY, boxH, screenH, ModConfig.INSTANCE.hudRefHeight);

                guiGraphics.pose().pushMatrix();
                guiGraphics.pose().translate(x, y);
                guiGraphics.pose().scale(scale, scale);

                guiGraphics.text(mc.font, lag.formattedText(), padX, padY, 0xFFFFFFFF);

                guiGraphics.pose().popMatrix();
            }
        }

        var currentScreen = mc.gui != null ? mc.gui.screen() : null;
        if (currentScreen == null) {
            com.wish.client.features.KuudraKeyTracker.renderHud(guiGraphics, mc, screenW, screenH, 0, 0, false);
        }
        if (currentScreen == null || currentScreen instanceof net.minecraft.client.gui.screens.ChatScreen) {
            com.wish.client.features.AutomatonHudOverlay.render(guiGraphics, mc, screenW, screenH, 0, 0, false);
            com.wish.client.features.KuudraRadarOverlay.render(guiGraphics, mc, screenW, screenH, deltaTracker.getGameTimeDeltaPartialTick(true));
            com.wish.client.features.rend.RendDebugHudOverlay.render(guiGraphics, mc, screenW, screenH);
        }

        if (ModConfig.INSTANCE.enableMiningAutomaton && ModConfig.INSTANCE.enablePrecursorCityScanner) {
            com.wish.client.features.PrecursorCityLocator.renderWaypoint(guiGraphics, mc, screenW, screenH);
        }

        if (ModConfig.INSTANCE.enableAutoRequeue && ModConfig.INSTANCE.enableAutoRequeueHud) {
            var rq = HudStateContainer.getRequeueCooldownSnapshot();
            if (rq.visible()) {
                int padX = 4;
                int padY = 2;
                int cardW = rq.textWidth() + padX * 2;
                int cardH = mc.font.lineHeight + padY * 2;
                float scale = Math.max(0.2f, ModConfig.INSTANCE.autoRequeueHudScale);
                int boxW = Math.round(cardW * scale);
                int boxH = Math.round(cardH * scale);
                int rx = com.wish.client.gui.HudLayoutHelper.resolveX(
                        ModConfig.INSTANCE.autoRequeueHudX, boxW, screenW, ModConfig.INSTANCE.hudRefWidth);
                int ry = com.wish.client.gui.HudLayoutHelper.resolveY(
                        ModConfig.INSTANCE.autoRequeueHudY, boxH, screenH, ModConfig.INSTANCE.hudRefHeight);

                guiGraphics.pose().pushMatrix();
                guiGraphics.pose().translate(rx, ry);
                guiGraphics.pose().scale(scale, scale);

                guiGraphics.text(mc.font, rq.formattedText(), padX, padY, 0xFFFFFFFF);

                guiGraphics.pose().popMatrix();
            }
        }

        if (ModConfig.INSTANCE.enableMiningAbilityHud) {
            var mining = HudStateContainer.getMiningAbilitySnapshot();
            if (mining.isVisible()) {
                int padX = 4;
                int padY = 3;
                int cardW = Math.max(mining.headerWidth(), mining.detailWidth()) + padX * 2;
                int cardH = mc.font.lineHeight * 2 + 2 + padY * 2;
                float scale = Math.max(0.2f, ModConfig.INSTANCE.miningAbilityHudScale);
                int boxW = Math.round(cardW * scale);
                int boxH = Math.round(cardH * scale);
                int mx = com.wish.client.gui.HudLayoutHelper.resolveX(
                        ModConfig.INSTANCE.miningAbilityHudX, boxW, screenW, ModConfig.INSTANCE.hudRefWidth);
                int my = com.wish.client.gui.HudLayoutHelper.resolveY(
                        ModConfig.INSTANCE.miningAbilityHudY, boxH, screenH, ModConfig.INSTANCE.hudRefHeight);

                guiGraphics.pose().pushMatrix();
                guiGraphics.pose().translate(mx, my);
                guiGraphics.pose().scale(scale, scale);

                guiGraphics.text(mc.font, mining.header(), padX, padY, 0xFFFFFFFF);
                guiGraphics.text(mc.font, mining.detailText(), padX, padY + mc.font.lineHeight + 2, 0xFFFFFFFF);

                guiGraphics.pose().popMatrix();
            }
        }

        if (ModConfig.INSTANCE.enableSlayerCarry && ModConfig.INSTANCE.enableBossSpawnHud) {
            var boss = HudStateContainer.getBossSnapshot();
            if (boss.isVisible()) {
                int padX = 8;
                int padY = 5;
                int cardW = Math.max(boss.titleWidth(), boss.ownerWidth()) + padX * 2;
                int cardH = mc.font.lineHeight * 2 + 2 + padY * 2;
                float scale = Math.max(0.2f, ModConfig.INSTANCE.bossHudScale);
                int boxW = Math.round(cardW * scale);
                int boxH = Math.round(cardH * scale);
                int bx = com.wish.client.gui.HudLayoutHelper.resolveX(
                        ModConfig.INSTANCE.bossHudX, boxW, screenW, ModConfig.INSTANCE.hudRefWidth);
                int by = com.wish.client.gui.HudLayoutHelper.resolveY(
                        ModConfig.INSTANCE.bossHudY, boxH, screenH, ModConfig.INSTANCE.hudRefHeight);

                guiGraphics.pose().pushMatrix();
                guiGraphics.pose().translate(bx, by);
                guiGraphics.pose().scale(scale, scale);

                guiGraphics.text(mc.font, boss.title(), (cardW - boss.titleWidth()) / 2, padY, 0xFFFFFFFF);
                guiGraphics.text(mc.font, boss.owner(), (cardW - boss.ownerWidth()) / 2, padY + mc.font.lineHeight + 2, 0xFF55FF55);

                guiGraphics.pose().popMatrix();
            }
        }
    }
}
