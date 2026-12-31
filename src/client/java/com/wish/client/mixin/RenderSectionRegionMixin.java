package com.wish.client.mixin;

import com.wish.client.features.GhostBlockManager;
import com.wish.client.features.KuudraManager;
import com.wish.client.features.SkyblockDetector;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.client.renderer.chunk.RenderSectionRegion.class)
public abstract class RenderSectionRegionMixin {

    @Shadow @Final private int minSectionX;
    @Shadow @Final private int minSectionY;
    @Shadow @Final private int minSectionZ;

    @Shadow
    private SectionCopy getSection(int sectionX, int sectionY, int sectionZ) {
        throw new AssertionError();
    }

    @Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true)
    private void wish$onGetBlockState(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        BlockState original = cir.getReturnValue();
        if (GhostBlockManager.isGhostBlocksEnabled && SkyblockDetector.isInF7OrM7) {
            BlockState resolved = GhostBlockManager.resolveVisualBlockState(original, pos.asLong());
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

    @Inject(method = "getFluidState", at = @At("RETURN"), cancellable = true)
    private void wish$onGetFluidState(BlockPos pos, CallbackInfoReturnable<FluidState> cir) {
        if (KuudraManager.isTranslucentLavaActive()) {
            FluidState waterFluid = KuudraManager.resolveVisualFluidState(cir.getReturnValue());
            if (waterFluid != null) {
                cir.setReturnValue(waterFluid);
            }
        }
    }

    @Inject(method = "getBlockTint", at = @At("HEAD"), cancellable = true)
    private void wish$onGetBlockTint(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
        if (resolver != BiomeColors.WATER_COLOR_RESOLVER || !KuudraManager.isTranslucentLavaActive()) {
            return;
        }
        int sx = SectionPos.blockToSectionCoord(pos.getX());
        int sy = SectionPos.blockToSectionCoord(pos.getY());
        int sz = SectionPos.blockToSectionCoord(pos.getZ());
        if (sx < this.minSectionX || sx >= this.minSectionX + 3
                || sy < this.minSectionY || sy >= this.minSectionY + 3
                || sz < this.minSectionZ || sz >= this.minSectionZ + 3) {
            return;
        }
        BlockState realState = this.getSection(sx, sy, sz).getBlockState(pos);
        if (KuudraManager.isLavaState(realState)) {
            cir.setReturnValue(KuudraManager.getTranslucentLavaArgb());
        }
    }
}
