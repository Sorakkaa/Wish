package com.wish.client.mixin;

import com.wish.client.features.AutomatonHudOverlay;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({AbstractContainerScreen.class, net.minecraft.client.gui.screens.ChatScreen.class})
public abstract class AbstractContainerScreenMixin {

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void wish$onMouseClicked(MouseButtonEvent event, boolean focused, CallbackInfoReturnable<Boolean> cir) {
        if (event != null) {
            if (AutomatonHudOverlay.mouseClicked(event.x(), event.y(), event.button())) {
                cir.setReturnValue(true);
                return;
            }
            if (com.wish.client.features.KuudraKeyTracker.mouseClicked(event.x(), event.y(), event.button())) {
                cir.setReturnValue(true);
                return;
            }
        }
    }
}
