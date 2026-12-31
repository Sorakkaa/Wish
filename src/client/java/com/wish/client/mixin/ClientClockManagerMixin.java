package com.wish.client.mixin;

import com.wish.client.features.visual.TimeManager;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.ClientClockInstance.class)
public class ClientClockManagerMixin {

    @Inject(method = "totalTicks()J", at = @At("HEAD"), cancellable = true)
    private void wish$overrideTotalTicks(CallbackInfoReturnable<Long> cir) {
        if (TimeManager.isCustomTimeActive()) {
            cir.setReturnValue(TimeManager.getCustomTicks());
        }
    }
}
