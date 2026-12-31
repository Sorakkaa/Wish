package com.wish.client.mixin;

import com.wish.client.config.ModConfig;
import com.wish.client.features.visual.ViewmodelManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntitySwingMixin {

    @Inject(method = "getSwingAnimation", at = @At("HEAD"), cancellable = true)
    private void wish$onGetSwingAnimation(float partialTicks, CallbackInfoReturnable<Float> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && (Object) this == mc.player && ViewmodelManager.isInspecting(System.currentTimeMillis())) {
            cir.setReturnValue(0.0F);
        }
    }

    @Inject(method = "getModifiedSwingDuration", at = @At("RETURN"), cancellable = true)
    private void wish$onGetModifiedSwingDuration(SwingAnimation animation, CallbackInfoReturnable<Integer> cir) {
        if (!ModConfig.INSTANCE.enableViewmodel) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || (Object) this != mc.player || animation == null) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        boolean hasHaste = MobEffectUtil.hasDigSpeed(self);
        int hasteAmp = hasHaste ? MobEffectUtil.getDigSpeedAmplification(self) : 0;
        MobEffectInstance fatigue = self.getEffect(MobEffects.MINING_FATIGUE);
        boolean hasFatigue = fatigue != null;
        int fatigueAmp = hasFatigue ? fatigue.getAmplifier() : 0;

        int adjusted = ViewmodelManager.computeModifiedSwingDuration(
                animation.duration(),
                hasHaste,
                hasteAmp,
                hasFatigue,
                fatigueAmp,
                false,
                ModConfig.INSTANCE.viewmodelSwingSpeed
        );
        cir.setReturnValue(adjusted);
    }
}
