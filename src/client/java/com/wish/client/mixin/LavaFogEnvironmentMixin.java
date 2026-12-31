package com.wish.client.mixin;

import com.wish.client.features.KuudraManager;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LavaFogEnvironment.class)
public class LavaFogEnvironmentMixin {

    @Inject(method = "getBaseColor", at = @At("HEAD"), cancellable = true)
    private void wish$onGetBaseColor(
            ClientLevel level, Camera camera, int renderDistance, float partialTicks,
            CallbackInfoReturnable<Vector3fc> cir
    ) {
        if (KuudraManager.isTranslucentLavaActive()) {
            cir.setReturnValue(KuudraManager.getTranslucentLavaFogColor());
        }
    }

    @Inject(method = "setupFog", at = @At("HEAD"), cancellable = true)
    private void wish$onSetupFog(
            FogData fog, Camera camera, ClientLevel level, float renderDistance, DeltaTracker deltaTracker,
            CallbackInfo ci
    ) {
        if (KuudraManager.isTranslucentLavaActive()) {
            fog.environmentalStart = -8.0F;
            fog.environmentalEnd = Math.max(24.0F, renderDistance * 0.45F);
            fog.skyEnd = fog.environmentalEnd;
            fog.cloudEnd = fog.environmentalEnd;
            ci.cancel();
        }
    }
}
