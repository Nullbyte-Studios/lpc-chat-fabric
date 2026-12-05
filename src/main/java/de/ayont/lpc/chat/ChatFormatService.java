package de.ayont.lpc.chat;

import de.ayont.lpc.config.LpcConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Resolves and renders chat lines and server templates while isolating player messages from
 * MiniMessage tag and placeholder injection.
 */
public final class ChatFormatService {

    public static final String DEFAULT_FORMAT = "{prefix}{name}<dark_gray> »<reset> {message}";

    private static final String MESSAGE_TOKEN = "{message}";
    private static final String MESSAGE_TAG_PREFIX = "lpcmsg";
    private static final String STYLE_INNER_TAG = "lpcstyled";
    private static final Pattern GRADIENT_SPEC = Pattern.compile("[#a-zA-Z0-9:,_-]+");

    private final MiniMessage trustedMiniMessage = MiniMessage.miniMessage();

    private volatile String chatFormat;
    private volatile Map<String, String> groupFormats;
    private volatile Map<String, String> trackFormats;
    private volatile MiniMessage colorParser;
    private volatile boolean messageStylesEnabled;
    private volatile Map<String, String> groupMessageStyles;
    private volatile Map<String, String> trackMessageStyles;
    private volatile String defaultMessageStyle;
    private volatile boolean gradientNamesEnabled;
    private volatile String gradientMetaKey;
    private volatile Map<String, String> groupNameGradients;

    public ChatFormatService(LpcConfig config) {
        reload(config);
    }

    /** Re-reads and snapshots config-derived state. */
    public void reload(LpcConfig config) {
        this.chatFormat = config.chatFormat();
        this.groupFormats = config.groupFormats();
        this.trackFormats = config.trackFormats();
        this.colorParser = PlayerMessages.colorParser(config.allowGradientTags());
        this.messageStylesEnabled = config.messageStylesEnabled();
        this.groupMessageStyles = config.groupMessageStyles();
        this.trackMessageStyles = config.trackMessageStyles();
        this.defaultMessageStyle = config.defaultMessageStyle();
        this.gradientNamesEnabled = config.gradientNamesEnabled();
        this.gradientMetaKey = config.gradientDefaultMetaKey();
        this.groupNameGradients = config.groupNameGradients();
    }

    /** Builds a safe component for a player's raw message. */
    public Component messageComponent(String raw, boolean allowColor) {
        return PlayerMessages.render(colorParser, raw, allowColor);
    }

    /** Renders the full chat line as an Adventure component. */
    public Component render(String playerName, String worldName, Component displayName,
                            MetaSnapshot meta, Component message, UnaryOperator<String> placeholderExpander) {
        MetaSnapshot safeMeta = meta != null ? meta : MetaSnapshot.EMPTY;
        String group = safeMeta.effectiveGroup();
        Component safeDisplayName = displayName != null ? displayName : Component.text(playerName);
        Component styledMessage = applyMessageStyle(group, safeMeta, message);

        // Reserve the message slot FIRST on the trusted format with an unguessable tag so prefixes,
        // suffixes, or external placeholders can never collide with {message}.
        String messageTag = MESSAGE_TAG_PREFIX + UUID.randomUUID().toString().replace("-", "");
        String format = resolveFormat(group, safeMeta).replace(MESSAGE_TOKEN, "<" + messageTag + ">");
        format = applyMetaTokens(format, playerName, worldName, safeMeta, safeDisplayName);
        if (placeholderExpander != null) {
            format = placeholderExpander.apply(format);
        }

        return trustedMiniMessage.deserialize(format, Placeholder.component(messageTag, styledMessage));
    }

    /** Renders an operator-authored template (join/quit/death) with optional extra component tags. */
    public Component renderTemplate(String playerName, String worldName, Component displayName,
                                    MetaSnapshot meta, String template,
                                    UnaryOperator<String> placeholderExpander, TagResolver... extra) {
        MetaSnapshot safeMeta = meta != null ? meta : MetaSnapshot.EMPTY;
        Component safeDisplayName = displayName != null ? displayName : Component.text(playerName);
        String format = applyMetaTokens(template, playerName, worldName, safeMeta, safeDisplayName);
        if (placeholderExpander != null) {
            format = placeholderExpander.apply(format);
        }
        return trustedMiniMessage.deserialize(format, extra);
    }

    private Component applyMessageStyle(String group, MetaSnapshot meta, Component message) {
        if (!messageStylesEnabled) {
            return message;
        }
        String style = resolveByGroupOrTrack(group, meta, groupMessageStyles, trackMessageStyles, defaultMessageStyle);
        if (style == null || style.isEmpty()) {
            return message;
        }
        String wrapped = style.replace(MESSAGE_TOKEN, "<" + STYLE_INNER_TAG + ">");
        return trustedMiniMessage.deserialize(wrapped, Placeholder.component(STYLE_INNER_TAG, message));
    }

    private String resolveFormat(String group, MetaSnapshot meta) {
        String format = resolveByGroupOrTrack(group, meta, groupFormats, trackFormats, chatFormat);
        return format == null || format.isEmpty() ? DEFAULT_FORMAT : format;
    }

    private static String resolveByGroupOrTrack(String group, MetaSnapshot meta,
                                                Map<String, String> byGroup,
                                                Map<String, String> byTrack,
                                                String fallback) {
        String value = byGroup.get(group);
        if (value == null) {
            for (Map.Entry<String, String> entry : byTrack.entrySet()) {
                if (meta.tracks().contains(entry.getKey())) {
                    value = entry.getValue();
                    break;
                }
            }
        }
        return value != null ? value : fallback;
    }

    private String applyMetaTokens(String format, String playerName, String worldName,
                                   MetaSnapshot meta, Component displayName) {
        return format
                .replace("{prefix}", orEmpty(meta.prefix()))
                .replace("{suffix}", orEmpty(meta.suffix()))
                .replace("{prefixes}", orEmpty(meta.prefixes()))
                .replace("{suffixes}", orEmpty(meta.suffixes()))
                .replace("{world}", orEmpty(worldName))
                .replace("{gradient-name}", gradientName(playerName, meta))
                .replace("{name}", orEmpty(playerName))
                .replace("{displayname}", trustedMiniMessage.serialize(displayName))
                .replace("{username-color}", orEmpty(meta.metaValue("username-color")))
                .replace("{message-color}", orEmpty(meta.metaValue("message-color")));
    }

    private String gradientName(String playerName, MetaSnapshot meta) {
        if (!gradientNamesEnabled) {
            return playerName;
        }
        String spec = meta.metaValue(gradientMetaKey);
        if (spec == null || spec.isBlank()) {
            spec = groupNameGradients.get(meta.effectiveGroup());
        }
        if (spec == null || spec.isBlank() || !GRADIENT_SPEC.matcher(spec).matches()) {
            return playerName;
        }
        return "<gradient:" + spec + ">" + playerName + "</gradient>";
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }
}
