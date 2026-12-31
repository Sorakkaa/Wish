package com.wish.client.mixin;

import com.wish.client.features.KuudraKeyTracker;
import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSignEditScreen.class)
public abstract class AbstractSignEditScreenMixin extends Screen implements KuudraKeyTracker.SignLineFiller {

    @Shadow
    private int line;

    @Shadow
    private TextFieldHelper signField;

    @Shadow
    private void setMessage(String message) {
        throw new AssertionError();
    }

    protected AbstractSignEditScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void wish$onInit(CallbackInfo ci) {
        this.addWidget(new KuudraKeyTracker.SignHudClickListener());
    }

    @Override
    public void wish$fillFirstLine(String value) {
        this.line = 0;
        this.setMessage(value);
        if (this.signField != null) {
            this.signField.setCursorToEnd();
        }
    }
}
