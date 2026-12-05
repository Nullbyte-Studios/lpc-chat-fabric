package de.ayont.lpc.chat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Turns URLs in a player's already-safe message into clickable links ({@code openUrl} only,
 * scheme-allowlisted, length-capped) without widening the player parser.
 */
public final class UrlLinkifier {

    private static final Pattern URL = Pattern.compile("(?i)\\b(?:https?://)?(?:[a-z0-9-]+\\.)+[a-z]{2,}(?:/\\S*)?");

    private volatile boolean enabled;
    private volatile String style;
    private volatile String hoverText;
    private volatile List<String> allowedSchemes;
    private volatile int maxLength;

    public UrlLinkifier(boolean enabled, String style, String hoverText, List<String> allowedSchemes, int maxLength) {
        update(enabled, style, hoverText, allowedSchemes, maxLength);
    }

    /** Updates the snapshotted configuration state. */
    public void update(boolean enabled, String style, String hoverText, List<String> schemes, int maxLength) {
        this.enabled = enabled;
        this.style = style == null ? "<blue><underlined>" : style;
        this.hoverText = hoverText == null ? "<gray>Open link" : hoverText;
        this.allowedSchemes = (schemes == null || schemes.isEmpty())
                ? List.of("http", "https")
                : schemes.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
        this.maxLength = maxLength;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Linkifies URLs in {@code message} if enabled and permitted. */
    public Component apply(Component message, boolean hasPermission, boolean clickable) {
        if (!enabled || !hasPermission) {
            return message;
        }
        return linkify(message, clickable, style, hoverText, allowedSchemes, maxLength);
    }

    /** Pure transform: matches URLs and attaches an {@code openUrl} click (when clickable) + hover. */
    public static Component linkify(Component message, boolean clickable, String style, String hoverText,
                                    List<String> allowedSchemes, int maxLength) {
        MiniMessage cosmetic = PlayerMessages.colorParser(true);
        Component hover = cosmetic.deserialize(hoverText);
        return message.replaceText(config -> config.match(URL).replacement((matchResult, builder) -> {
            String matched = matchResult.group();
            String href = matched.contains("://") ? matched : "https://" + matched;
            String scheme = href.substring(0, href.indexOf("://")).toLowerCase(Locale.ROOT);

            if (matched.length() > maxLength || !allowedSchemes.contains(scheme) || !validUri(href)) {
                return builder;
            }

            Component link = cosmetic.deserialize(style + "<url>", Placeholder.unparsed("url", matched));
            if (clickable) {
                link = link.clickEvent(ClickEvent.openUrl(href))
                        .hoverEvent(HoverEvent.showText(hover));
            }
            return link;
        }));
    }

    /** Minecraft 1.21.5+ turns open_url into a URI; a malformed one would throw while sending the chat line. */
    private static boolean validUri(String href) {
        try {
            java.net.URI.create(href);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
