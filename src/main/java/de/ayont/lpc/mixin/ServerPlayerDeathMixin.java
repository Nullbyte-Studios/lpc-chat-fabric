package de.ayont.lpc.mixin;

import de.ayont.lpc.listener.ConnectionMessages;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerDeathMixin {

    @Redirect(
            method = "die",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"
            )
    )
    private void lpc$replaceDeathMessage(PlayerList list, Component message, boolean bypassHiddenChat) {
        ConnectionMessages.handleDeathBroadcast(list, message, bypassHiddenChat, (ServerPlayer) (Object) this);
    }
}
