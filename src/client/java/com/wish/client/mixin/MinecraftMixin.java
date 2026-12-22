package com.wish.client.mixin;

import com.wish.client.features.rend.RendDebugger;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void wish$onStartAttack(CallbackInfoReturnable<Boolean> cir) {
        RendDebugger.onLeftClick((Minecraft) (Object) this);
    }

    @Inject(method = "startUseItem", at = @At("HEAD"))
    private void wish$onStartUseItem(CallbackInfo ci) {
        RendDebugger.onRightClick((Minecraft) (Object) this);
    }
}
