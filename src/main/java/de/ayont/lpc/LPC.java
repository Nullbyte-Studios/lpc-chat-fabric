package de.ayont.lpc;

import de.ayont.lpc.chat.ChatFormatService;
import de.ayont.lpc.chat.EmojiReplacer;
import de.ayont.lpc.chat.LuckPermsMetaProvider;
import de.ayont.lpc.chat.MentionService;
import de.ayont.lpc.chat.MetaProvider;
import de.ayont.lpc.chat.MetaSnapshot;
import de.ayont.lpc.chat.UrlLinkifier;
import de.ayont.lpc.commands.LPCCommand;
import de.ayont.lpc.config.LpcConfig;
import de.ayont.lpc.listener.ChatListener;
import de.ayont.lpc.moderation.ModerationService;
import de.ayont.lpc.moderation.MuteService;
import de.ayont.lpc.update.UpdateChecker;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Main Fabric entrypoint for LPC (LuckPerms Chat Formatter).
 */
public final class LPC implements ModInitializer {

    public static final String MOD_ID = "lpc";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static LPC instance;

    private Path configFile;
    private volatile LpcConfig config;
    private ChatFormatService chatFormatService;
    private MuteService muteService;
    private ModerationService moderationService;
    private EmojiReplacer emojiReplacer;
    private UrlLinkifier urlLinkifier;
    private MentionService mentionService;
    private MetaProvider metaProvider = player -> MetaSnapshot.EMPTY;

    public static LPC getInstance() {
        return instance;
    }

    @Override
    public void onInitialize() {
        instance = this;
        this.configFile = FabricLoader.getInstance().getConfigDir().resolve("lpc.json");
        this.config = LpcConfig.load(configFile);
        this.chatFormatService = new ChatFormatService(config);
        this.muteService = new MuteService(config);
        this.moderationService = new ModerationService(config, muteService);
        this.emojiReplacer = new EmojiReplacer(
                config.emojiEnabled(), config.emojiRequirePermission(), config.emojiReplacements());
        this.urlLinkifier = new UrlLinkifier(
                config.linkUrlsEnabled(), config.linkStyle(), config.linkHoverText(),
                config.linkAllowedSchemes(), config.linkMaxLength());
        this.mentionService = new MentionService(
                config.mentionsEnabled(), config.mentionsRequireAtSymbol(), config.mentionsHighlightFormat(),
                config.mentionsMaxPerMessage(), config.mentionsActionBarText(), config.mentionsPingSound(),
                config.mentionsPingVolume(), config.mentionsPingPitch());

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                LPCCommand.register(dispatcher, this));
        ChatListener.register(this);

        UpdateChecker updateChecker = new UpdateChecker();
        updateChecker.register(this);

        ServerLifecycleEvents.SERVER_STARTED.register(server -> onServerStarted(server, updateChecker));
    }

    private void onServerStarted(MinecraftServer server, UpdateChecker updateChecker) {
        if (config.updateChecker()) {
            updateChecker.checkAsync();
        }
        if (FabricLoader.getInstance().isModLoaded("luckperms")) {
            try {
                this.metaProvider = new LuckPermsMetaProvider();
                LOGGER.info("LuckPerms detected — group, track, prefix/suffix, and meta formatting enabled.");
            } catch (Throwable ex) {
                LOGGER.warn("LuckPerms mod is loaded but API is unavailable: {}", ex.getMessage());
            }
        } else {
            LOGGER.warn("LuckPerms not found — using default group and empty prefix/suffix metadata.");
        }
        LOGGER.info("LPC Fabric initialized on Minecraft {} (Java {}).",
                server.getServerVersion(), System.getProperty("java.version"));
    }

    /**
     * Re-reads {@code config/lpc.json} and updates all services.
     * @return false if the file could not be parsed; the previous config then stays active.
     */
    public synchronized boolean reloadAll() {
        LpcConfig fresh = LpcConfig.load(configFile);
        if (!fresh.loadedFromFile()) {
            return false;
        }
        this.config = fresh;
        chatFormatService.reload(fresh);
        muteService.reload(fresh);
        moderationService.reload(fresh);
        emojiReplacer.update(fresh.emojiEnabled(), fresh.emojiRequirePermission(), fresh.emojiReplacements());
        urlLinkifier.update(fresh.linkUrlsEnabled(), fresh.linkStyle(), fresh.linkHoverText(),
                fresh.linkAllowedSchemes(), fresh.linkMaxLength());
        mentionService.update(fresh.mentionsEnabled(), fresh.mentionsRequireAtSymbol(), fresh.mentionsHighlightFormat(),
                fresh.mentionsMaxPerMessage(), fresh.mentionsActionBarText(), fresh.mentionsPingSound(),
                fresh.mentionsPingVolume(), fresh.mentionsPingPitch());
        return true;
    }

    public LpcConfig getConfig() {
        return config;
    }

    public ChatFormatService getChatFormatService() {
        return chatFormatService;
    }

    public MuteService getMuteService() {
        return muteService;
    }

    public ModerationService getModerationService() {
        return moderationService;
    }

    public EmojiReplacer getEmojiReplacer() {
        return emojiReplacer;
    }

    public UrlLinkifier getUrlLinkifier() {
        return urlLinkifier;
    }

    public MentionService getMentionService() {
        return mentionService;
    }

    public MetaProvider getMetaProvider() {
        return metaProvider;
    }

    public void setMetaProvider(MetaProvider metaProvider) {
        this.metaProvider = metaProvider == null ? player -> MetaSnapshot.EMPTY : metaProvider;
    }
}
