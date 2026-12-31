package com.wish.client.mixin;

import com.wish.client.features.KuudraPartyHighlightRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class KuudraPartySlotMixin {

    @Inject(method = "extractSlot", at = @At("HEAD"))
    private void wish$onExtractSlot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        KuudraPartyHighlightRenderer.renderSlotBackground((AbstractContainerScreen<?>) (Object) this, graphics, slot);
    }
}
