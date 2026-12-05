package de.ayont.lpc.test.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.ChatVisiblity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerPlayer.class)
public interface ServerPlayerChatAccessor {
    @Accessor("chatVisibility")
    void lpcTest$setChatVisibility(ChatVisiblity visibility);
}
