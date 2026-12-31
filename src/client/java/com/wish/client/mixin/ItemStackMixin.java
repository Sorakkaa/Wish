package com.wish.client.mixin;

import com.wish.client.config.ModConfig;
import com.wish.client.features.CustomItemTooltipHelper;
import com.wish.client.features.CustomModelManager;
import com.wish.client.features.KuudraPartyTooltipHelper;
import com.wish.client.gui.WishModelScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(ItemStack.class)
public class ItemStackMixin {

    @Unique
    private Component wish$resolveCustomHoverName() {
        if (!CustomModelManager.hasActiveNameOverrides()) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null && mc.gui.screen() instanceof WishModelScreen) {
            return null;
        }
        ItemStack self = (ItemStack) (Object) this;
        return CustomModelManager.getCustomNameComponent(self);
    }

    @Inject(method = "getHoverName", at = @At("HEAD"), cancellable = true)
    private void wish$onGetHoverName(CallbackInfoReturnable<Component> cir) {
        Component customName = wish$resolveCustomHoverName();
        if (customName != null) {
            cir.setReturnValue(customName);
        }
    }

    @Inject(method = "getStyledHoverName", at = @At("HEAD"), cancellable = true)
    private void wish$onGetStyledHoverName(CallbackInfoReturnable<Component> cir) {
        Component customName = wish$resolveCustomHoverName();
        if (customName != null) {
            cir.setReturnValue(customName);
        }
    }

    @Inject(method = "getTooltipLines", at = @At("RETURN"), cancellable = true)
    private void wish$onGetTooltipLines(
            Item.TooltipContext context,
            Player player,
            TooltipFlag flag,
            CallbackInfoReturnable<List<Component>> cir
    ) {
        boolean customCosmetics = CustomModelManager.hasActiveTooltipOverrides();
        boolean pfTooltip = ModConfig.INSTANCE.enableKuudraPfChecker && ModConfig.INSTANCE.enableKuudraPfTooltip;
        if (!customCosmetics && !pfTooltip) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null && mc.gui.screen() instanceof WishModelScreen) {
            return;
        }
        ItemStack self = (ItemStack) (Object) this;
        List<Component> original = cir.getReturnValue();
        List<Component> updated = original;
        if (customCosmetics) {
            updated = CustomItemTooltipHelper.appendCustomCosmeticTooltip(self, updated);
        }
        if (pfTooltip) {
            updated = KuudraPartyTooltipHelper.enrichTooltip(self, updated);
        }
        if (updated != original) {
            cir.setReturnValue(updated);
        }
    }
}
