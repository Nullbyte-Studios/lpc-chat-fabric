package de.ayont.lpc.listener;

import de.ayont.lpc.Compat;
import de.ayont.lpc.LPC;
import de.ayont.lpc.chat.ItemPlaceholder;
import de.ayont.lpc.chat.MentionService;
import de.ayont.lpc.chat.MetaSnapshot;
import de.ayont.lpc.config.LpcConfig;
import de.ayont.lpc.moderation.ModResult;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.ChatVisiblity;

import java.util.HashSet;
import java.util.Set;

/**
 * Intercepts player chat via {@link ServerMessageEvents#ALLOW_CHAT_MESSAGE}, runs moderation,
 * cosmetic formatting, emoji/URL/mention/item decoration, and broadcasts the rendered component.
 */
public final class ChatListener {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private ChatListener() {
    }

    public static void register(LPC mod) {
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) ->
                onChat(mod, message, sender, params));
    }

    private static boolean onChat(LPC mod, PlayerChatMessage message, ServerPlayer sender, ChatType.Bound params) {
        try {
            return format(mod, message, sender);
        } catch (RuntimeException e) {
            // Drop the message rather than let vanilla send it unmoderated or disconnect the sender.
            LPC.LOGGER.error("Failed to format chat message from {}", sender.getScoreboardName(), e);
            Compat.send(sender, MM.deserialize("<red>Your message could not be sent. Please tell an admin."));
            return false;
        }
    }

    private static boolean format(LPC mod, PlayerChatMessage message, ServerPlayer sender) {
        LpcConfig config = mod.getConfig();
        String worldId = Compat.dimensionId(Compat.level(sender));
        if (config.isDisabledWorld(worldId)) {
            return true;
        }

        String raw = message.signedContent();
        ModResult moderation = mod.getModerationService().process(
                sender.getUUID(),
                raw,
                node -> node.equals(config.mutePermissionNode())
                        ? Compat.check(sender, node, false)
                        : Compat.checkOp(sender, node));
        if (moderation.isBlocked()) {
            if (moderation.notice() != null) {
                Compat.send(sender, moderation.notice());
            }
            return false;
        }

        String effectiveRaw = moderation.action() == ModResult.Action.TRANSFORM ? moderation.text() : raw;
        maybeItemPlaceholderHint(config, sender, effectiveRaw);

        boolean allowColor = Compat.check(sender, "lpc.chatcolor", false);
        Component base = mod.getChatFormatService().messageComponent(effectiveRaw, allowColor);
        base = mod.getEmojiReplacer().apply(base, Compat.check(sender, "lpc.emoji", true));
        base = mod.getUrlLinkifier().apply(base, Compat.check(sender, "lpc.chatlinks", true), true);

        MinecraftServer server = Compat.serverOf(sender);
        MentionService mentionService = mod.getMentionService();
        MentionService.Result mention = mentionService.highlight(base, onlineNames(server));
        pingAll(server, mentionService, mention.mentioned(), sender.getScoreboardName());

        MetaSnapshot meta = mod.getMetaProvider().metaOf(sender);
        Component displayName = Compat.toAdventure(server, sender.getDisplayName());
        Component rendered = mod.getChatFormatService().render(
                sender.getScoreboardName(),
                worldId,
                displayName,
                meta,
                mention.message(),
                s -> Compat.expandPlaceholders(sender, s));
        rendered = ItemPlaceholder.apply(config, sender, rendered);

        // Sent as a system message, so honour the "Chat: Shown / Commands only / Hidden" client option ourselves.
        net.minecraft.network.chat.Component line = Compat.toNative(server, rendered);
        server.sendSystemMessage(line);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.getChatVisibility() == ChatVisiblity.FULL) {
                player.sendSystemMessage(line);
            }
        }
        return false;
    }

    private static void maybeItemPlaceholderHint(LpcConfig config, ServerPlayer player, String message) {
        if (!config.useItemPlaceholder()
                || Compat.checkOp(player, "lpc.itemplaceholder")
                || !ItemPlaceholder.containsToken(message)) {
            return;
        }
        Compat.send(player, MM.deserialize(
                "<dark_gray>[<gradient:#B754F4:#FC00FF>LPC</gradient>] <yellow>Ask an admin for the "
                        + "<white>lpc.itemplaceholder</white> permission to use <white>[item]</white> in chat."));
    }

    private static Set<String> onlineNames(MinecraftServer server) {
        Set<String> names = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String name = player.getScoreboardName();
            if (!name.isEmpty() && name.length() <= 16) {
                names.add(name);
            }
        }
        return names;
    }

    private static void pingAll(MinecraftServer server, MentionService mentionService,
                                Set<String> mentioned, String senderName) {
        if (!mentionService.isEnabled() || mentioned.isEmpty()) {
            return;
        }
        for (String name : mentioned) {
            ServerPlayer target = server.getPlayerList().getPlayerByName(name);
            if (target == null || Compat.check(target, "lpc.mention.exempt", false)) {
                continue;
            }
            Compat.playSound(target, mentionService.soundName(), mentionService.volume(), mentionService.pitch());
            String barTemplate = mentionService.actionBar();
            if (barTemplate != null && !barTemplate.isEmpty()) {
                Compat.sendActionBar(target, MM.deserialize(barTemplate, Placeholder.unparsed("sender", senderName)));
            }
        }
    }
}
