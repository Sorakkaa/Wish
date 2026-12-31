package com.wish.client.mixin;

import com.wish.client.features.ServerPingTracker;
import com.wish.client.features.ServerTpsTracker;
import com.wish.client.features.rend.RendDebugger;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    @Inject(method = "handleSetTime", at = @At("HEAD"))
    private void wish$onHandleSetTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
        if (packet != null) {
            ServerTpsTracker.onTimePacket(packet.gameTime());
        }
    }

    @Inject(method = "handlePongResponse", at = @At("HEAD"))
    private void wish$onHandlePongResponse(ClientboundPongResponsePacket packet, CallbackInfo ci) {
        if (packet != null) {
            ServerPingTracker.onPongReceived(packet.time());
        }
    }

    @Inject(method = "handleSoundEvent", at = @At("HEAD"))
    private void wish$onHandleSoundEvent(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (packet != null) {
            RendDebugger.onSoundPacket(packet);
        }
    }
}
