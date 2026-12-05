package de.ayont.lpc.chat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UrlLinkifierTest {

    private static final List<String> SCHEMES = List.of("http", "https");

    private static ClickEvent firstClick(Component component) {
        ClickEvent click = component.clickEvent();
        if (click != null) {
            return click;
        }
        for (Component child : component.children()) {
            ClickEvent found = firstClick(child);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static HoverEvent<?> firstHover(Component component) {
        HoverEvent<?> hover = component.hoverEvent();
        if (hover != null) {
            return hover;
        }
        for (Component child : component.children()) {
            HoverEvent<?> found = firstHover(child);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Test
    @DisplayName("attaches an openUrl click and hover to detected links when clickable")
    void linkify_clickable_attachesOpenUrl() {
        Component out = UrlLinkifier.linkify(Component.text("visit https://example.com now"),
                true, "<blue>", "<gray>Open", SCHEMES, 200);
        assertNotNull(firstClick(out), "expected a click event on the linkified URL");
        assertNotNull(firstHover(out), "expected a hover event on the linkified URL");
        String serialized = MiniMessage.miniMessage().serialize(out);
        assertTrue(serialized.contains("click:open_url:'https://example.com'"),
                "expected open_url target, got: " + serialized);
    }

    @Test
    @DisplayName("prepends https:// for bare domain links")
    void linkify_bareDomain_prependsHttps() {
        Component out = UrlLinkifier.linkify(Component.text("check example.org"),
                true, "<blue>", "<gray>Open", SCHEMES, 200);
        String serialized = MiniMessage.miniMessage().serialize(out);
        assertTrue(serialized.contains("https://example.org"), "got: " + serialized);
    }

    @Test
    @DisplayName("rejects URLs exceeding maxLength or disallowed schemes")
    void linkify_limitsAndSchemeAllowlist() {
        Component tooLong = UrlLinkifier.linkify(Component.text("https://example.com/abcdef"),
                true, "<blue>", "<gray>Open", SCHEMES, 10);
        assertNull(firstClick(tooLong));

        Component disallowedScheme = UrlLinkifier.linkify(Component.text("http://example.com"),
                true, "<blue>", "<gray>Open", List.of("https"), 200);
        assertNull(firstClick(disallowedScheme));
    }

    @Test
    @DisplayName("does not attach a click when clickable is false")
    void linkify_nonClickable_noClick() {
        Component out = UrlLinkifier.linkify(Component.text("visit https://example.com now"),
                false, "<blue>", "<gray>Open", SCHEMES, 200);
        assertNull(firstClick(out));
    }

    @Test
    @DisplayName("gates linkification on enabled flag and permission")
    void apply_gatesOnEnabledAndPermission() {
        UrlLinkifier linkifier = new UrlLinkifier(true, "<blue>", "<gray>Open", SCHEMES, 200);
        assertNull(firstClick(linkifier.apply(Component.text("https://example.com"), false, true)));
        assertNotNull(firstClick(linkifier.apply(Component.text("https://example.com"), true, true)));

        UrlLinkifier disabled = new UrlLinkifier(false, "<blue>", "<gray>Open", SCHEMES, 200);
        assertNull(firstClick(disabled.apply(Component.text("https://example.com"), true, true)));
        assertFalse(disabled.isEnabled());
    }
}
