package de.ayont.lpc.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Gson-backed configuration model preserving all upstream {@code config.yml} keys and defaults.
 */
public final class LpcConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger("lpc");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final Set<String> USER_MAP_KEYS = Set.of(
            "group-formats", "track-formats", "group-message-styles",
            "track-message-styles", "group-name-gradients", "replacements"
    );

    private final JsonObject root;
    private boolean loadedFromFile = true;

    private LpcConfig(JsonObject root) {
        this.root = root;
    }

    private static LpcConfig fallback(JsonObject defaults) {
        LpcConfig config = new LpcConfig(defaults);
        config.loadedFromFile = false;
        return config;
    }

    /** False when the file existed but could not be parsed and built-in defaults were used instead. */
    public boolean loadedFromFile() {
        return loadedFromFile;
    }

    /**
     * Loads config from {@code file}, creating defaults if missing and backfilling missing schema
     * keys on valid files. Malformed JSON logs a warning and returns in-memory defaults without
     * modifying the broken file on disk.
     */
    public static LpcConfig load(Path file) {
        JsonObject defaults = defaultJson();
        if (!Files.exists(file)) {
            save(file, defaults);
            return new LpcConfig(defaults);
        }

        JsonObject loaded;
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonElement parsed = JsonParser.parseString(raw);
            if (!parsed.isJsonObject()) {
                LOGGER.warn("Config {} is not a JSON object; using defaults without overwriting.", file);
                return fallback(defaults);
            }
            loaded = parsed.getAsJsonObject();
        } catch (IOException | JsonParseException ex) {
            LOGGER.warn("Could not read {}: {}; using defaults without overwriting.", file, ex.getMessage());
            return fallback(defaults);
        }

        boolean changed = mergeDefaults(loaded, defaults);
        if (changed) {
            save(file, loaded);
        }
        return new LpcConfig(loaded);
    }

    private static boolean mergeDefaults(JsonObject target, JsonObject defaults) {
        boolean changed = false;
        for (Map.Entry<String, JsonElement> entry : defaults.entrySet()) {
            String key = entry.getKey();
            JsonElement defVal = entry.getValue();
            if (!target.has(key) || target.get(key).isJsonNull()) {
                target.add(key, defVal.deepCopy());
                changed = true;
            } else if (!USER_MAP_KEYS.contains(key) && defVal.isJsonObject() && target.get(key).isJsonObject()) {
                if (mergeDefaults(target.getAsJsonObject(key), defVal.getAsJsonObject())) {
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static void save(Path file, JsonObject json) {
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(json) + System.lineSeparator(), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException fallback) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            LOGGER.warn("Could not save {}: {}", file, ex.getMessage());
        }
    }

    private static JsonObject defaultJson() {
        JsonObject root = new JsonObject();
        root.addProperty("chat-format", "{prefix}{name}<dark_gray> »<reset> {message}");
        root.add("group-formats", new JsonObject());
        root.add("track-formats", new JsonObject());
        root.addProperty("use-item-placeholder", true);
        root.addProperty("allow-gradient-tags", true);
        root.add("disabled-worlds", new JsonArray());
        root.addProperty("update-checker", true);
        root.addProperty("reload-message", "<green>Reloaded LPC configuration!");

        JsonObject mentions = new JsonObject();
        mentions.addProperty("enabled", true);
        mentions.addProperty("require-at-symbol", false);
        mentions.addProperty("highlight-format", "<gold>@<name></gold>");
        mentions.addProperty("max-mentions-per-message", 5);
        mentions.addProperty("actionbar-text", "<gold>You were mentioned by <white><sender></white>");
        mentions.addProperty("ping-sound", "entity.experience_orb.pickup");
        mentions.addProperty("ping-volume", 1.0);
        mentions.addProperty("ping-pitch", 1.0);
        root.add("mentions", mentions);

        JsonObject emoji = new JsonObject();
        emoji.addProperty("enabled", true);
        emoji.addProperty("require-permission", false);
        JsonObject replacements = new JsonObject();
        replacements.addProperty(":heart:", "❤");
        replacements.addProperty(":star:", "★");
        replacements.addProperty(":check:", "✔");
        replacements.addProperty(":cross:", "✖");
        replacements.addProperty(":arrow:", "➜");
        replacements.addProperty(":note:", "♪");
        emoji.add("replacements", replacements);
        root.add("emoji", emoji);

        JsonObject linkUrls = new JsonObject();
        linkUrls.addProperty("enabled", true);
        linkUrls.addProperty("style", "<blue><underlined>");
        linkUrls.addProperty("hover-text", "<gray>Open link");
        JsonArray schemes = new JsonArray();
        schemes.add("http");
        schemes.add("https");
        linkUrls.add("allowed-schemes", schemes);
        linkUrls.addProperty("max-length", 200);
        root.add("link-urls", linkUrls);

        JsonObject messageStyles = new JsonObject();
        messageStyles.addProperty("enabled", false);
        root.add("message-styles", messageStyles);
        root.add("group-message-styles", new JsonObject());
        root.add("track-message-styles", new JsonObject());
        root.addProperty("default-message-style", "");

        JsonObject gradientNames = new JsonObject();
        gradientNames.addProperty("enabled", false);
        gradientNames.addProperty("default-meta-key", "username-gradient");
        root.add("gradient-names", gradientNames);
        root.add("group-name-gradients", new JsonObject());

        JsonObject join = new JsonObject();
        join.addProperty("enabled", false);
        join.addProperty("format", "<dark_gray>[<green>+</green>] {prefix}{name}");
        JsonObject firstJoin = new JsonObject();
        firstJoin.addProperty("enabled", false);
        firstJoin.addProperty("format", "<gradient:#B754F4:#FC00FF>Welcome {name} to the server!</gradient>");
        join.add("first-join", firstJoin);
        root.add("join-messages", join);

        JsonObject quit = new JsonObject();
        quit.addProperty("enabled", false);
        quit.addProperty("format", "<dark_gray>[<red>-</red>] {prefix}{name}");
        root.add("quit-messages", quit);

        JsonObject death = new JsonObject();
        death.addProperty("enabled", false);
        death.addProperty("format", "<gray>☠ <death-message>");
        death.addProperty("show-vanilla-cause", true);
        root.add("death-messages", death);

        JsonObject moderation = new JsonObject();
        moderation.addProperty("enabled", false);
        root.add("moderation", moderation);

        JsonObject antiSpam = new JsonObject();
        antiSpam.addProperty("enabled", true);
        antiSpam.addProperty("cooldown-millis", 1500L);
        antiSpam.addProperty("message", "<red>Please wait <yellow><seconds>s</yellow> before chatting again.");
        root.add("anti-spam", antiSpam);

        JsonObject repeat = new JsonObject();
        repeat.addProperty("enabled", true);
        repeat.addProperty("expiry-millis", 30_000L);
        repeat.addProperty("message", "<red>Please don't repeat the same message.");
        root.add("repeat-filter", repeat);

        JsonObject caps = new JsonObject();
        caps.addProperty("enabled", true);
        caps.addProperty("min-length", 8);
        caps.addProperty("max-uppercase-ratio", 0.7);
        caps.addProperty("action", "LOWERCASE");
        caps.addProperty("message", "<red>Please don't shout.");
        root.add("caps-filter", caps);

        JsonObject profanity = new JsonObject();
        profanity.addProperty("enabled", false);
        profanity.addProperty("action", "MASK");
        profanity.add("words", new JsonArray());
        profanity.addProperty("mask-char", "*");
        profanity.addProperty("message", "<red>Watch your language.");
        root.add("profanity-filter", profanity);

        JsonObject advert = new JsonObject();
        advert.addProperty("enabled", false);
        advert.addProperty("action", "REDACT");
        advert.addProperty("detect-ip", true);
        advert.add("allowlist", new JsonArray());
        advert.addProperty("mask", "[link removed]");
        advert.addProperty("message", "<red>Advertising is not allowed.");
        root.add("anti-advert", advert);

        JsonObject mute = new JsonObject();
        mute.addProperty("enabled", false);
        mute.addProperty("enable-commands", true);
        mute.addProperty("permission-node", "lpc.muted");
        mute.addProperty("message", "<red>You are currently muted.");
        root.add("mute", mute);

        root.addProperty("config-version", 3);
        return root;
    }

    public String chatFormat() {
        return getString(root, "chat-format", "{prefix}{name}<dark_gray> »<reset> {message}");
    }

    public Map<String, String> groupFormats() {
        return getStringMap(root, "group-formats");
    }

    public Map<String, String> trackFormats() {
        return getStringMap(root, "track-formats");
    }

    public boolean useItemPlaceholder() {
        return getBoolean(root, "use-item-placeholder", true);
    }

    public boolean allowGradientTags() {
        return getBoolean(root, "allow-gradient-tags", true);
    }

    public List<String> disabledWorlds() {
        return getStringList(root, "disabled-worlds");
    }

    public boolean isDisabledWorld(String dimensionId) {
        if (dimensionId == null || dimensionId.isEmpty()) {
            return false;
        }
        int inputColon = dimensionId.indexOf(':');
        String inputPath = inputColon >= 0 ? dimensionId.substring(inputColon + 1) : dimensionId;
        for (String world : disabledWorlds()) {
            int worldColon = world.indexOf(':');
            String worldPath = worldColon >= 0 ? world.substring(worldColon + 1) : world;
            if (world.equalsIgnoreCase(dimensionId)) {
                return true;
            }
            if ((worldColon < 0 || inputColon < 0) && worldPath.equalsIgnoreCase(inputPath)) {
                return true;
            }
        }
        return false;
    }

    public boolean updateChecker() {
        return getBoolean(root, "update-checker", true);
    }

    public String reloadMessage() {
        return getString(root, "reload-message", "<green>Reloaded LPC configuration!");
    }

    public boolean mentionsEnabled() {
        return getBoolean(section("mentions"), "enabled", true);
    }

    public boolean mentionsRequireAtSymbol() {
        return getBoolean(section("mentions"), "require-at-symbol", false);
    }

    public String mentionsHighlightFormat() {
        return getString(section("mentions"), "highlight-format", "<gold>@<name></gold>");
    }

    public int mentionsMaxPerMessage() {
        return getInt(section("mentions"), "max-mentions-per-message", 5);
    }

    public String mentionsActionBarText() {
        return getString(section("mentions"), "actionbar-text", "<gold>You were mentioned by <white><sender></white>");
    }

    public String mentionsPingSound() {
        return getString(section("mentions"), "ping-sound", "entity.experience_orb.pickup");
    }

    public float mentionsPingVolume() {
        return (float) getDouble(section("mentions"), "ping-volume", 1.0);
    }

    public float mentionsPingPitch() {
        return (float) getDouble(section("mentions"), "ping-pitch", 1.0);
    }

    public boolean emojiEnabled() {
        return getBoolean(section("emoji"), "enabled", true);
    }

    public boolean emojiRequirePermission() {
        return getBoolean(section("emoji"), "require-permission", false);
    }

    public Map<String, String> emojiReplacements() {
        return getStringMap(section("emoji"), "replacements");
    }

    public boolean linkUrlsEnabled() {
        return getBoolean(section("link-urls"), "enabled", true);
    }

    public String linkStyle() {
        return getString(section("link-urls"), "style", "<blue><underlined>");
    }

    public String linkHoverText() {
        return getString(section("link-urls"), "hover-text", "<gray>Open link");
    }

    public List<String> linkAllowedSchemes() {
        List<String> list = getStringList(section("link-urls"), "allowed-schemes");
        return list.isEmpty() ? List.of("http", "https") : list;
    }

    public int linkMaxLength() {
        return getInt(section("link-urls"), "max-length", 200);
    }

    public boolean messageStylesEnabled() {
        return getBoolean(section("message-styles"), "enabled", false);
    }

    public Map<String, String> groupMessageStyles() {
        return getStringMap(root, "group-message-styles");
    }

    public Map<String, String> trackMessageStyles() {
        return getStringMap(root, "track-message-styles");
    }

    public String defaultMessageStyle() {
        return getString(root, "default-message-style", "");
    }

    public boolean gradientNamesEnabled() {
        return getBoolean(section("gradient-names"), "enabled", false);
    }

    public String gradientDefaultMetaKey() {
        return getString(section("gradient-names"), "default-meta-key", "username-gradient");
    }

    public Map<String, String> groupNameGradients() {
        return getStringMap(root, "group-name-gradients");
    }

    public boolean joinMessagesEnabled() {
        return getBoolean(section("join-messages"), "enabled", false);
    }

    public String joinMessageFormat() {
        return getString(section("join-messages"), "format", "<dark_gray>[<green>+</green>] {prefix}{name}");
    }

    public boolean firstJoinEnabled() {
        return getBoolean(section(section("join-messages"), "first-join"), "enabled", false);
    }

    public String firstJoinFormat() {
        return getString(section(section("join-messages"), "first-join"), "format",
                "<gradient:#B754F4:#FC00FF>Welcome {name} to the server!</gradient>");
    }

    public boolean quitMessagesEnabled() {
        return getBoolean(section("quit-messages"), "enabled", false);
    }

    public String quitMessageFormat() {
        return getString(section("quit-messages"), "format", "<dark_gray>[<red>-</red>] {prefix}{name}");
    }

    public boolean deathMessagesEnabled() {
        return getBoolean(section("death-messages"), "enabled", false);
    }

    public String deathMessageFormat() {
        return getString(section("death-messages"), "format", "<gray>☠ <death-message>");
    }

    public boolean deathShowVanillaCause() {
        return getBoolean(section("death-messages"), "show-vanilla-cause", true);
    }

    public boolean moderationEnabled() {
        return getBoolean(section("moderation"), "enabled", false);
    }

    public boolean antiSpamEnabled() {
        return getBoolean(section("anti-spam"), "enabled", true);
    }

    public long antiSpamCooldownMillis() {
        return getLong(section("anti-spam"), "cooldown-millis", 1500L);
    }

    public String antiSpamMessage() {
        return getString(section("anti-spam"), "message",
                "<red>Please wait <yellow><seconds>s</yellow> before chatting again.");
    }

    public boolean repeatFilterEnabled() {
        return getBoolean(section("repeat-filter"), "enabled", true);
    }

    public long repeatExpiryMillis() {
        return getLong(section("repeat-filter"), "expiry-millis", 30_000L);
    }

    public String repeatMessage() {
        return getString(section("repeat-filter"), "message", "<red>Please don't repeat the same message.");
    }

    public boolean capsEnabled() {
        return getBoolean(section("caps-filter"), "enabled", true);
    }

    public int capsMinLength() {
        return getInt(section("caps-filter"), "min-length", 8);
    }

    public double capsMaxUppercaseRatio() {
        return getDouble(section("caps-filter"), "max-uppercase-ratio", 0.7);
    }

    public String capsAction() {
        return getString(section("caps-filter"), "action", "LOWERCASE");
    }

    public String capsMessage() {
        return getString(section("caps-filter"), "message", "<red>Please don't shout.");
    }

    public boolean profanityEnabled() {
        return getBoolean(section("profanity-filter"), "enabled", false);
    }

    public String profanityAction() {
        return getString(section("profanity-filter"), "action", "MASK");
    }

    public List<String> profanityWords() {
        return getStringList(section("profanity-filter"), "words");
    }

    public String profanityMaskChar() {
        return getString(section("profanity-filter"), "mask-char", "*");
    }

    public String profanityMessage() {
        return getString(section("profanity-filter"), "message", "<red>Watch your language.");
    }

    public boolean antiAdvertEnabled() {
        return getBoolean(section("anti-advert"), "enabled", false);
    }

    public String antiAdvertAction() {
        return getString(section("anti-advert"), "action", "REDACT");
    }

    public boolean antiAdvertDetectIp() {
        return getBoolean(section("anti-advert"), "detect-ip", true);
    }

    public List<String> antiAdvertAllowlist() {
        return getStringList(section("anti-advert"), "allowlist");
    }

    public String antiAdvertMask() {
        return getString(section("anti-advert"), "mask", "[link removed]");
    }

    public String antiAdvertMessage() {
        return getString(section("anti-advert"), "message", "<red>Advertising is not allowed.");
    }

    public boolean muteEnabled() {
        return getBoolean(section("mute"), "enabled", false);
    }

    public boolean muteCommandsEnabled() {
        return getBoolean(section("mute"), "enable-commands", true);
    }

    public String mutePermissionNode() {
        return getString(section("mute"), "permission-node", "lpc.muted");
    }

    public String muteMessage() {
        return getString(section("mute"), "message", "<red>You are currently muted.");
    }

    public int configVersion() {
        return getInt(root, "config-version", 3);
    }

    private JsonObject section(String key) {
        return section(root, key);
    }

    private static JsonObject section(JsonObject parent, String key) {
        if (parent == null) {
            return null;
        }
        JsonElement el = parent.get(key);
        return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
    }

    private static String getString(JsonObject obj, String key, String def) {
        if (obj == null) {
            return def;
        }
        JsonElement el = obj.get(key);
        return el != null && el.isJsonPrimitive() ? el.getAsString() : def;
    }

    private static boolean getBoolean(JsonObject obj, String key, boolean def) {
        if (obj == null) {
            return def;
        }
        JsonElement el = obj.get(key);
        return el != null && el.isJsonPrimitive() ? el.getAsBoolean() : def;
    }

    private static int getInt(JsonObject obj, String key, int def) {
        if (obj == null) {
            return def;
        }
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonPrimitive()) {
            return def;
        }
        try {
            return el.getAsInt();
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    private static long getLong(JsonObject obj, String key, long def) {
        if (obj == null) {
            return def;
        }
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonPrimitive()) {
            return def;
        }
        try {
            return el.getAsLong();
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    private static double getDouble(JsonObject obj, String key, double def) {
        if (obj == null) {
            return def;
        }
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonPrimitive()) {
            return def;
        }
        try {
            return el.getAsDouble();
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    private static List<String> getStringList(JsonObject obj, String key) {
        if (obj == null) {
            return List.of();
        }
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonArray()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (JsonElement item : el.getAsJsonArray()) {
            if (item != null && item.isJsonPrimitive()) {
                out.add(item.getAsString());
            }
        }
        return List.copyOf(out);
    }

    private static Map<String, String> getStringMap(JsonObject obj, String key) {
        JsonObject sec = section(obj, key);
        if (sec == null) {
            return Map.of();
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : sec.entrySet()) {
            if (entry.getValue() != null && entry.getValue().isJsonPrimitive()) {
                out.put(entry.getKey(), entry.getValue().getAsString());
            }
        }
        return java.util.Collections.unmodifiableMap(out); // keep file order (first matching format wins)
    }
}
