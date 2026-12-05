package de.ayont.lpc.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import de.ayont.lpc.Compat;
import de.ayont.lpc.LPC;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

/**
 * Brigadier registration for {@code /lpc <reload|version|help|mute|unmute>}.
 */
public final class LPCCommand {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private LPCCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, LPC mod) {
        dispatcher.register(Commands.literal("lpc")
                .executes(ctx -> sendHelp(ctx.getSource(), mod))
                .then(Commands.literal("help")
                        .executes(ctx -> sendHelp(ctx.getSource(), mod)))
                .then(Commands.literal("version")
                        .executes(ctx -> handleVersion(ctx.getSource())))
                .then(Commands.literal("reload")
                        .requires(source -> Compat.checkOp(source, "lpc.reload"))
                        .executes(ctx -> handleReload(ctx.getSource(), mod)))
                .then(Commands.literal("mute")
                        .requires(source -> Compat.checkOp(source, "lpc.mute"))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> handleMute(ctx.getSource(), mod,
                                        EntityArgument.getPlayer(ctx, "player"), null))
                                .then(Commands.argument("duration", StringArgumentType.word())
                                        .executes(ctx -> handleMute(ctx.getSource(), mod,
                                                EntityArgument.getPlayer(ctx, "player"),
                                                StringArgumentType.getString(ctx, "duration"))))))
                .then(Commands.literal("unmute")
                        .requires(source -> Compat.checkOp(source, "lpc.mute"))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> handleUnmute(ctx.getSource(), mod,
                                        EntityArgument.getPlayer(ctx, "player"))))));
    }

    private static int sendHelp(CommandSourceStack source, LPC mod) {
        Compat.send(source, mini("<gradient:#B754F4:#FC00FF>LPC</gradient> <gray>commands:"));
        Compat.send(source, mini("<dark_gray>- <white>/lpc reload</white> <dark_gray>» <gray>Reload the configuration"));
        Compat.send(source, mini("<dark_gray>- <white>/lpc version</white> <dark_gray>» <gray>Show the mod version"));
        if (mod.getMuteService().areCommandsEnabled()) {
            Compat.send(source, mini("<dark_gray>- <white>/lpc mute <player> [duration]</white> <dark_gray>» <gray>Mute a player"));
            Compat.send(source, mini("<dark_gray>- <white>/lpc unmute <player></white> <dark_gray>» <gray>Unmute a player"));
        }
        return 1;
    }

    private static int handleReload(CommandSourceStack source, LPC mod) {
        if (!mod.reloadAll()) {
            Compat.send(source, mini("<red>config/lpc.json could not be read; the previous config is still active. Check the server log."));
            return 0;
        }
        Compat.send(source, mini(mod.getConfig().reloadMessage()));
        return 1;
    }

    private static int handleVersion(CommandSourceStack source) {
        String modVersion = FabricLoader.getInstance().getModContainer(LPC.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
        String mcVersion = source.getServer().getServerVersion();
        Compat.send(source, mini("<gradient:#B754F4:#FC00FF>LPC</gradient> <gray>v<white><version></white> "
                + "<dark_gray>— <gray>MiniMessage chat formatter.", "version", modVersion));
        Compat.send(source, mini("<dark_gray>Running on: <white>Fabric (Minecraft <mc>)</white> "
                + "<dark_gray>(Java <java>)", "mc", mcVersion, "java", System.getProperty("java.version")));
        return 1;
    }

    private static int handleMute(CommandSourceStack source, LPC mod, ServerPlayer target, String rawDuration) {
        if (!mod.getMuteService().areCommandsEnabled()) {
            Compat.send(source, mini("<red>Mute commands are disabled in the config."));
            return 0;
        }
        long duration = DurationParser.parse(rawDuration);
        if (duration < 0) {
            Compat.send(source, mini("<red>Invalid duration <white><d></white>. Use e.g. 30s, 10m, 2h, 1d.", "d", rawDuration));
            return 0;
        }
        mod.getMuteService().mute(target.getUUID(), System.currentTimeMillis(), duration);
        String suffix = duration > 0 ? " for " + rawDuration : " permanently";
        Compat.send(source, mini("<green>Muted <white><name></white>" + suffix + ".",
                "name", target.getScoreboardName()));
        return 1;
    }

    private static int handleUnmute(CommandSourceStack source, LPC mod, ServerPlayer target) {
        mod.getMuteService().unmute(target.getUUID());
        Compat.send(source, mini("<green>Unmuted <white><name></white>.", "name", target.getScoreboardName()));
        return 1;
    }

    private static Component mini(String raw) {
        return MM.deserialize(raw);
    }

    private static Component mini(String raw, String key, String value) {
        return MM.deserialize(raw, Placeholder.unparsed(key, value));
    }

    private static Component mini(String raw, String k1, String v1, String k2, String v2) {
        return MM.deserialize(raw, Placeholder.unparsed(k1, v1), Placeholder.unparsed(k2, v2));
    }
}
