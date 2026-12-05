package de.ayont.lpc.test.mixin;

import de.ayont.lpc.test.TestCapture;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerPacketCaptureMixin {

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
    private void lpcTest$captureSound(Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof ClientboundSoundPacket sound
                && (Object) this instanceof ServerGamePacketListenerImpl game) {
            TestCapture.recordSound(game.player, sound.getSound().getRegisteredName());
        }
    }
}
