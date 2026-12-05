package de.ayont.lpc.listener;

import de.ayont.lpc.Compat;
import de.ayont.lpc.LPC;
import de.ayont.lpc.chat.MetaSnapshot;
import de.ayont.lpc.config.LpcConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

/**
 * Replaces or suppresses vanilla join, first-join, quit, and death broadcasts using
 * operator-authored MiniMessage templates.
 */
public final class ConnectionMessages {

    private ConnectionMessages() {
    }

    public static void handleJoinBroadcast(PlayerList list, net.minecraft.network.chat.Component vanilla,
                                           boolean bypassHiddenChat,
                                           Operation<Void> original, ServerPlayer player) {
        LPC mod = LPC.getInstance();
        if (mod == null || !mod.getConfig().joinMessagesEnabled()) {
            original.call(list, vanilla, bypassHiddenChat);
            return;
        }
        LpcConfig config = mod.getConfig();
        boolean firstJoin = !Compat.hasPlayedBefore(player) && config.firstJoinEnabled();
        String template = firstJoin ? config.firstJoinFormat() : config.joinMessageFormat();
        broadcastTemplate(mod, list, player, template);
    }

    public static void handleQuitBroadcast(PlayerList list, net.minecraft.network.chat.Component vanilla,
                                           boolean bypassHiddenChat,
                                           Operation<Void> original, ServerPlayer player) {
        LPC mod = LPC.getInstance();
        if (mod == null || !mod.getConfig().quitMessagesEnabled()) {
            original.call(list, vanilla, bypassHiddenChat);
            return;
        }
        broadcastTemplate(mod, list, player, mod.getConfig().quitMessageFormat());
    }

    public static void handleDeathBroadcast(PlayerList list, net.minecraft.network.chat.Component vanilla,
                                            boolean bypassHiddenChat,
                                           Operation<Void> original, ServerPlayer player) {
        LPC mod = LPC.getInstance();
        if (mod == null || !mod.getConfig().deathMessagesEnabled()) {
            original.call(list, vanilla, bypassHiddenChat);
            return;
        }
        LpcConfig config = mod.getConfig();
        MinecraftServer server = Compat.serverOf(player);
        Component cause = config.deathShowVanillaCause()
                ? Compat.toAdventure(server, vanilla)
                : Component.empty();
        broadcastTemplate(mod, list, player, config.deathMessageFormat(),
                Placeholder.component("death-message", cause));
    }

    private static void broadcastTemplate(LPC mod, PlayerList list, ServerPlayer player,
                                          String template, TagResolver... extra) {
        if (template == null || template.isEmpty()) {
            return;
        }
        MinecraftServer server = Compat.serverOf(player);
        MetaSnapshot meta = mod.getMetaProvider().metaOf(player);
        Component displayName = Compat.toAdventure(server, player.getDisplayName());
        String worldId = Compat.dimensionId(Compat.level(player));
        Component rendered = mod.getChatFormatService().renderTemplate(
                player.getScoreboardName(),
                worldId,
                displayName,
                meta,
                template,
                s -> Compat.expandPlaceholders(player, s),
                extra);
        list.broadcastSystemMessage(Compat.toNative(server, rendered), false);
    }
}
