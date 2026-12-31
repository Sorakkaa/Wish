package com.wish.client.mixin;

import com.wish.client.features.KuudraManager;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(FluidStateModelSet.class)
public class FluidStateModelSetMixin {

    @Unique
    private static final Identifier WISH_SMOOTH_WATER_TEX = Identifier.fromNamespaceAndPath("wish", "block/kuudra_smooth_water");

    @Unique
    private static final FluidModel.Unbaked WISH_SMOOTH_WATER_UNBAKED = new FluidModel.Unbaked(
            new Material(WISH_SMOOTH_WATER_TEX),
            new Material(WISH_SMOOTH_WATER_TEX),
            new Material(WISH_SMOOTH_WATER_TEX),
            BlockTintSources.water()
    );

    @Unique
    private static volatile FluidModel wish$smoothWaterModel;

    @Inject(method = "bake", at = @At("RETURN"))
    private static void wish$onBake(MaterialBaker materials, CallbackInfoReturnable<Map<Fluid, FluidModel>> cir) {
        wish$smoothWaterModel = WISH_SMOOTH_WATER_UNBAKED.bake(materials, () -> "WishSmoothWater");
    }

    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private void wish$onGet(FluidState state, CallbackInfoReturnable<FluidModel> cir) {
        if (wish$smoothWaterModel == null || !KuudraManager.isTranslucentLavaActive() || state == null) {
            return;
        }
        Fluid type = state.getType();
        if (type == Fluids.WATER || type == Fluids.FLOWING_WATER) {
            cir.setReturnValue(wish$smoothWaterModel);
        }
    }
}
