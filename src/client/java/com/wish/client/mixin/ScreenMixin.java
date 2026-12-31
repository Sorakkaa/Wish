package com.wish.client.mixin;

import com.wish.client.features.AutomatonHudOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("TAIL"))
    private void wish$onExtractRenderStateWithTooltipAndSubtitles(GuiGraphicsExtractor g, int mx, int my, float pt, CallbackInfo ci) {
        boolean isContainer = (Object) this instanceof AbstractContainerScreen<?>;
        boolean isChat = (Object) this instanceof net.minecraft.client.gui.screens.ChatScreen;
        boolean isSign = (Object) this instanceof net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
        if (isContainer || isChat || isSign) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getWindow() != null) {
                int screenW = mc.getWindow().getGuiScaledWidth();
                int screenH = mc.getWindow().getGuiScaledHeight();
                if (isContainer || isChat) {
                    AutomatonHudOverlay.render(g, mc, screenW, screenH, mx, my, true);
                }
                com.wish.client.features.KuudraKeyTracker.renderHud(g, mc, screenW, screenH, mx, my, true);
                if (isContainer) {
                    com.wish.client.features.rend.RendDebugHudOverlay.renderPullCueOverlay(g, mc, screenW, screenH);
                }
            }
        }
    }
}
