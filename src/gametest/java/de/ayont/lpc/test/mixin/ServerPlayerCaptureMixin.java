package de.ayont.lpc.test.mixin;

import de.ayont.lpc.test.TestCapture;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerCaptureMixin {

    @Inject(method = "sendSystemMessage(Lnet/minecraft/network/chat/Component;Z)V", at = @At("HEAD"))
    private void lpcTest$captureSystemMessage(Component message, boolean overlay, CallbackInfo ci) {
        TestCapture.recordMessage((ServerPlayer) (Object) this, message, overlay);
    }
}
