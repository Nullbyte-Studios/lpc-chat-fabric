package de.ayont.lpc;

import eu.pb4.placeholders.api.PlaceholderResult;
import eu.pb4.placeholders.api.Placeholders;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Centralizes all Minecraft, Adventure-Platform-Fabric, Text Placeholder API, and Permissions API
 * differences across Stonecutter target versions (1.21.1, 1.21.11, 26.3).
 */
public final class Compat {

    private static final Pattern PLACEHOLDER_TOKEN = Pattern.compile("%([a-z0-9_.-]+:[a-z0-9_./-]+)(?: ([^%]+))?%");

    private Compat() {
    }

    /** Converts an Adventure component into a native Minecraft component. */
    public static net.minecraft.network.chat.Component toNative(MinecraftServer server, Component adventure) {
        //? if >=1.21.11 {
        return net.kyori.adventure.platform.modcommon.MinecraftServerAudiences.of(server).asNative(adventure);
        //?} else
        /*return net.kyori.adventure.platform.fabric.FabricServerAudiences.of(server).toNative(adventure);*/
    }

    /** Converts a native Minecraft component into an Adventure component. */
    public static Component toAdventure(MinecraftServer server, net.minecraft.network.chat.Component nativeComponent) {
        //? if >=1.21.11 {
        return net.kyori.adventure.platform.modcommon.MinecraftServerAudiences.of(server).asAdventure(nativeComponent);
        //?} else
        /*return net.kyori.adventure.platform.fabric.FabricServerAudiences.of(server).toAdventure(nativeComponent);*/
    }

    /** Sends an Adventure component to a command source (player or console). */
    public static void send(CommandSourceStack source, Component component) {
        //? if >=1.21.11 {
        net.kyori.adventure.platform.modcommon.MinecraftServerAudiences.of(source.getServer())
                .audience(source)
                .sendMessage(component);
        //?} else
        /*net.kyori.adventure.platform.fabric.FabricServerAudiences.of(source.getServer())
                .audience(source)
                .sendMessage(component);*/
    }

    /** Sends an Adventure component to a player. */
    public static void send(ServerPlayer player, Component component) {
        send(player.createCommandSourceStack(), component);
    }

    /** Sends an Adventure action bar message to a player. */
    public static void sendActionBar(ServerPlayer player, Component component) {
        //? if >=1.21.11 {
        net.kyori.adventure.platform.modcommon.MinecraftServerAudiences.of(serverOf(player))
                .audience(player)
                .sendActionBar(component);
        //?} else
        /*net.kyori.adventure.platform.fabric.FabricServerAudiences.of(serverOf(player))
                .audience(player.createCommandSourceStack())
                .sendActionBar(component);*/
    }

    /** Plays a namespaced sound to a player if the key is valid. */
    public static void playSound(ServerPlayer player, String soundName, float volume, float pitch) {
        if (soundName == null || soundName.isEmpty() || !Key.parseable(soundName)) {
            return;
        }
        Sound sound = Sound.sound(Key.key(soundName), Sound.Source.PLAYER, volume, pitch);
        //? if >=1.21.11 {
        net.kyori.adventure.platform.modcommon.MinecraftServerAudiences.of(serverOf(player))
                .audience(player)
                .playSound(sound);
        //?} else
        /*net.kyori.adventure.platform.fabric.FabricServerAudiences.of(serverOf(player))
                .audience(player.createCommandSourceStack())
                .playSound(sound);*/
    }

    /** Returns the player's {@link MinecraftServer}. */
    public static MinecraftServer serverOf(ServerPlayer player) {
        return level(player).getServer();
    }

    /** Returns the player's current {@link ServerLevel}. */
    public static ServerLevel level(ServerPlayer player) {
        //? if >=1.21.2 {
        return player.level();
        //?} else
        /*return player.serverLevel();*/
    }

    /** Returns the string dimension id (e.g. {@code minecraft:overworld}) for a level. */
    public static String dimensionId(ServerLevel level) {
        //? if >=1.21.11 {
        return level.dimension().identifier().toString();
        //?} else
        /*return level.dimension().location().toString();*/
    }

    /** Checks a permission node on a command source with op level 2 (gamemaster) fallback. */
    public static boolean checkOp(CommandSourceStack source, String node) {
        //? if >=1.21.11 {
        return Permissions.check(source, node, net.minecraft.server.permissions.PermissionLevel.GAMEMASTERS);
        //?} else
        /*return Permissions.check(source, node, 2);*/
    }

    /** Checks a permission node on a player with op level 2 (gamemaster) fallback. */
    public static boolean checkOp(ServerPlayer player, String node) {
        //? if >=1.21.11 {
        return Permissions.check(player, node, net.minecraft.server.permissions.PermissionLevel.GAMEMASTERS);
        //?} else
        /*return Permissions.check(player, node, 2);*/
    }

    /** Checks a permission node on a player with a boolean default fallback. */
    public static boolean check(ServerPlayer player, String node, boolean defaultValue) {
        return Permissions.check(player, node, defaultValue);
    }

    /** Builds a {@link HoverEvent.ShowItem} for an {@link ItemStack}. */
    @SuppressWarnings("unchecked")
    public static HoverEvent<HoverEvent.ShowItem> itemHoverEvent(ItemStack stack) {
        //? if >=1.21.11 {
        return net.kyori.adventure.platform.modcommon.MinecraftAudiences.asHoverEvent(stack);
        //?} else
        /*return ((net.kyori.adventure.text.event.HoverEventSource<HoverEvent.ShowItem>) (Object) stack).asHoverEvent();*/
    }

    /**
     * Expands Patbox Text Placeholder API {@code %namespace:key%} tokens inside a trusted format
     * string, serializing resolved components back to MiniMessage so styling is preserved.
     */
    public static String expandPlaceholders(ServerPlayer player, String format) {
        if (format == null || format.indexOf('%') < 0) {
            return format;
        }
        MinecraftServer server = serverOf(player);
        Matcher matcher = PLACEHOLDER_TOKEN.matcher(format);
        StringBuilder sb = new StringBuilder();
        boolean any = false;
        while (matcher.find()) {
            String idRaw = matcher.group(1);
            String arg = matcher.group(2);
            //? if >=1.21.11 {
            net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(idRaw);
            //?} else
            /*net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(idRaw);*/
            if (id == null) {
                continue;
            }
            //? if >=26.1 {
            PlaceholderResult result = Placeholders.parseServerPlaceholder(
                    id, arg, eu.pb4.placeholders.api.ServerPlaceholderContext.of(player));
            //?} else
            /*PlaceholderResult result = Placeholders.parsePlaceholder(id, arg, eu.pb4.placeholders.api.PlaceholderContext.of(player));*/
            if (result.isValid()) {
                //? if >=26.1 {
                net.minecraft.network.chat.Component nativeComp = result.component();
                //?} else
                /*net.minecraft.network.chat.Component nativeComp = result.text();*/
                String mm = MiniMessage.miniMessage().serialize(toAdventure(server, nativeComp));
                matcher.appendReplacement(sb, Matcher.quoteReplacement(mm));
                any = true;
            }
        }
        if (!any) {
            return format;
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /** Returns true if the player has previously joined this server. */
    public static boolean hasPlayedBefore(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM.get(Stats.LEAVE_GAME)) > 0;
    }
}
