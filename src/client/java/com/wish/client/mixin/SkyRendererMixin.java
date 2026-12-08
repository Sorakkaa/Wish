package com.wish.client.mixin;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.wish.client.config.ModConfig;
import com.wish.client.features.visual.CustomSkyManager;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SkyRenderer.class, priority = 500)
public abstract class SkyRendererMixin {

    @Unique
    private static final Vector4fc WISH$ZERO_SUNRISE_COLOR = new Vector4f(0.0f, 0.0f, 0.0f, 0.0f);

    @Inject(
        method = "extractRenderState(Lnet/minecraft/client/multiplayer/ClientLevel;FLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V",
        at = @At("RETURN")
    )
    private void wish$applyCustomSky(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
        ModConfig cfg = ModConfig.INSTANCE;
        if (cfg == null || !cfg.enableCustomSky) {
            return;
        }
        if (state.skybox == DimensionType.Skybox.NONE || state.skybox == DimensionType.Skybox.END) {
            state.skybox = DimensionType.Skybox.OVERWORLD;
        }
        state.skyColor = CustomSkyManager.getSkyColorVec();
        state.sunriseAndSunsetColor = WISH$ZERO_SUNRISE_COLOR;
        state.shouldRenderDarkDisc = false;

        if (cfg.customSkyShowStars) {
            state.starBrightness = Math.max(state.starBrightness, 0.85f);
        } else {
            state.starBrightness = 0.0f;
        }

        if (cfg.customSkyShowSunMoon) {
            state.rainBrightness = Math.max(0.8f, state.rainBrightness);
        } else {
            state.rainBrightness = 0.0f;
        }
    }

    @Inject(
        method = "render(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V",
        at = @At("HEAD")
    )
    private void wish$prepareCustomSky(GpuBufferSlice fogBuffer, SkyRenderState state, CallbackInfo ci) {
        CustomSkyManager.prepareCustomSky();
    }

    @Inject(
        method = "renderSkyDisc(Lcom/mojang/renderpearl/api/commands/RenderPass;Lorg/joml/Vector3fc;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void wish$onRenderSkyDisc(RenderPass pass, Vector3fc skyColor, CallbackInfo ci) {
        ModConfig cfg = ModConfig.INSTANCE;
        if (cfg == null || !cfg.enableCustomSky || cfg.customSkyMode <= 0 || cfg.customSkyMode >= CustomSkyManager.MODE_NAMES.length) {
            return;
        }
        if (CustomSkyManager.renderCustomSky(pass)) {
            ci.cancel();
        }
    }
}
