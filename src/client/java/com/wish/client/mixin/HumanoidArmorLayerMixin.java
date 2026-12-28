package com.wish.client.mixin;

import com.wish.client.features.CustomModelManager;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(HumanoidArmorLayer.class)
public class HumanoidArmorLayerMixin {

    @ModifyVariable(method = "renderArmorPiece", at = @At("HEAD"), argsOnly = true)
    private ItemStack wish$modifyArmorStack(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !CustomModelManager.hasActiveDyeOverrides()) {
            return stack;
        }
        return CustomModelManager.getArmorReplacement(stack);
    }
}
