package de.ayont.lpc.mixin;

import de.ayont.lpc.listener.ConnectionMessages;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin(PlayerList.class)
public abstract class PlayerListMixin {

    @WrapOperation(
            method = "placeNewPlayer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"
            )
    )
    private void lpc$replaceJoinMessage(PlayerList list, Component message, boolean bypassHiddenChat,
                                        Operation<Void> original,
                                        Connection connection, ServerPlayer player, CommonListenerCookie cookie) {
        ConnectionMessages.handleJoinBroadcast(list, message, bypassHiddenChat, original, player);
    }
}
