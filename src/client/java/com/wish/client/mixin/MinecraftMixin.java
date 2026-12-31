package com.wish.client.mixin;

import com.wish.client.features.rend.RendDebugger;
import com.wish.client.features.visual.ViewmodelManager;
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
        ViewmodelManager.cancelInspect();
        RendDebugger.onLeftClick((Minecraft) (Object) this);
    }

    @Inject(method = "startUseItem", at = @At("HEAD"))
    private void wish$onStartUseItem(CallbackInfo ci) {
        ViewmodelManager.cancelInspect();
        RendDebugger.onRightClick((Minecraft) (Object) this);
    }
}
