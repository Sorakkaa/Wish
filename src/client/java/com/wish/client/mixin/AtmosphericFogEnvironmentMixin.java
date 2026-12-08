package com.wish.client.mixin;

import com.wish.client.config.ModConfig;
import com.wish.client.features.visual.CustomSkyManager;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AtmosphericFogEnvironment.class)
public class AtmosphericFogEnvironmentMixin {

    @Inject(
        method = "getBaseColor(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/Camera;IF)Lorg/joml/Vector3fc;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void wish$overrideFogBaseColor(ClientLevel level, Camera camera, int renderDistance, float partialTick, CallbackInfoReturnable<Vector3fc> cir) {
        if (ModConfig.INSTANCE.enableCustomSky) {
            cir.setReturnValue(CustomSkyManager.getSkyColorVec());
        }
    }
}
