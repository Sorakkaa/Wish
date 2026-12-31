package com.wish.client.mixin;

import com.wish.client.config.ModConfig;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItems.class)
public class FirstPersonHandsAndItemsMixin {

    @Shadow
    private ItemStack mainHandItem;
    @Shadow
    private ItemStack offHandItem;
    @Shadow
    private float mainHandHeight;
    @Shadow
    private float oMainHandHeight;
    @Shadow
    private float offHandHeight;
    @Shadow
    private float oOffHandHeight;

    @Inject(method = "tick", at = @At("RETURN"))
    private void wish$onTick(LocalPlayer player, CallbackInfo ci) {
        if (ModConfig.INSTANCE.enableViewmodel && ModConfig.INSTANCE.viewmodelNoEquipAnim) {
            this.mainHandItem = player.getMainHandItem();
            this.offHandItem = player.getOffhandItem();
            this.mainHandHeight = 1.0F;
            this.oMainHandHeight = 1.0F;
            this.offHandHeight = 1.0F;
            this.oOffHandHeight = 1.0F;
        }
    }

    @Inject(method = "itemUsed", at = @At("RETURN"))
    private void wish$onItemUsed(InteractionHand hand, CallbackInfo ci) {
        if (ModConfig.INSTANCE.enableViewmodel && ModConfig.INSTANCE.viewmodelNoEquipAnim) {
            this.mainHandHeight = 1.0F;
            this.oMainHandHeight = 1.0F;
            this.offHandHeight = 1.0F;
            this.oOffHandHeight = 1.0F;
        }
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void wish$onExtractRenderState(LocalPlayer player, float partialTicks, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        if (ModConfig.INSTANCE.enableViewmodel && ModConfig.INSTANCE.viewmodelNoEquipAnim && state != null) {
            state.mainHandHeight = 1.0F;
            state.oldMainHandHeight = 1.0F;
            state.offHandHeight = 1.0F;
            state.oldOffHandHeight = 1.0F;
            state.mainHandSwapScale = 0.0F;
            state.offHandSwapScale = 0.0F;
        }
    }
}
