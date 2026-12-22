package com.wish.client.mixin;

import com.wish.client.features.GhostBlockManager;
import com.wish.client.features.KuudraManager;
import com.wish.client.features.SkyblockDetector;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public class SodiumLevelSliceMixin {

    @Inject(method = "getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("RETURN"), cancellable = true, require = 0)
    private void wish$onGetBlockState(int x, int y, int z, CallbackInfoReturnable<BlockState> cir) {
        BlockState original = cir.getReturnValue();
        if (GhostBlockManager.isGhostBlocksEnabled && SkyblockDetector.isInF7OrM7) {
            BlockState resolved = GhostBlockManager.resolveVisualBlockState(original, BlockPos.asLong(x, y, z));
            if (resolved != null) {
                cir.setReturnValue(resolved);
                return;
            }
        }
        if (KuudraManager.isTranslucentLavaActive()) {
            BlockState waterState = KuudraManager.resolveVisualBlockState(original);
            if (waterState != null) {
                cir.setReturnValue(waterState);
            }
        }
    }

    @Inject(method = "getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;", at = @At("RETURN"), cancellable = true, require = 0)
    private void wish$onGetFluidState(BlockPos pos, CallbackInfoReturnable<FluidState> cir) {
        if (KuudraManager.isTranslucentLavaActive()) {
            FluidState waterFluid = KuudraManager.resolveVisualFluidState(cir.getReturnValue());
            if (waterFluid != null) {
                cir.setReturnValue(waterFluid);
            }
        }
    }

    @Inject(method = "getBlockTint(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/ColorResolver;)I", at = @At("HEAD"), cancellable = true, require = 0)
    private void wish$onGetBlockTint(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
        if (resolver == BiomeColors.WATER_COLOR_RESOLVER && KuudraManager.isTranslucentLavaActive()) {
            cir.setReturnValue(KuudraManager.getTranslucentLavaArgb());
        }
    }
}
