package com.wish.client.mixin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.wish.client.features.visual.WeatherManager;
import com.wish.client.features.visual.WeatherSimulationEngine;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;

@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherEffectRendererMixin {

    @Shadow @Final private float[] columnSizeX;
    @Shadow @Final private float[] columnSizeZ;
    @Shadow private GpuBuffer vertexBuffer;

    @Shadow
    protected abstract void uploadVertexBuffer(ByteBuffer buffer);

    @Unique private final WeatherSimulationEngine wish$engine = new WeatherSimulationEngine();
    @Unique private final WeatherSimulationEngine.VertexUploader wish$uploader = this::uploadVertexBuffer;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void wish$fixCenterColumnNaN(CallbackInfo ci) {
        wish$engine.resetCaches();
        int centerIndex = 16 * 32 + 16;
        if (columnSizeX != null && columnSizeX.length > centerIndex) {
            columnSizeX[centerIndex] = 1.0f;
        }
        if (columnSizeZ != null && columnSizeZ.length > centerIndex) {
            columnSizeZ[centerIndex] = 0.0f;
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void wish$extractSimulatedWeather(ClientLevel level, float partialTick, Vec3 cameraPos, WeatherRenderState state, CallbackInfo ci) {
        if (!WeatherManager.isCustomWeatherActive()) {
            wish$engine.onInactive();
            return;
        }
        ci.cancel();
        wish$engine.extract(level, cameraPos, state);
    }

    @Inject(method = "prepare", at = @At("HEAD"), cancellable = true)
    private void wish$prepareSimulatedWeather(Vec3 cameraPos, WeatherRenderState state, CallbackInfo ci) {
        if (!WeatherManager.isCustomWeatherActive()) {
            return;
        }
        ci.cancel();
        wish$engine.prepare(state, wish$uploader);
    }

    @Inject(
        method = "render(Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void wish$renderSimulatedWeather(WeatherRenderState state, RenderPass pass, RenderPipeline pipeline, CallbackInfo ci) {
        if (!WeatherManager.isCustomWeatherActive()) {
            return;
        }
        ci.cancel();
        wish$engine.render(state, pass, pipeline, this.vertexBuffer);
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void wish$onClose(CallbackInfo ci) {
        wish$engine.close();
    }
}
