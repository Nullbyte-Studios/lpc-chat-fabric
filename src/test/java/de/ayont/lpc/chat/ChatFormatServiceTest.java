package de.ayont.lpc.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.ayont.lpc.config.LpcConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatFormatServiceTest {

    private static final UnaryOperator<String> NO_PAPI = UnaryOperator.identity();

    @Test
    @DisplayName("prioritizes group-formats over track-formats over chat-format")
    void render_formatPriority(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, """
                {
                  "chat-format": "GLOBAL {name}: {message}",
                  "group-formats": { "admin": "ADMIN {name}: {message}" },
                  "track-formats": { "staff": "TRACK {name}: {message}" }
                }
                """);
        ChatFormatService service = new ChatFormatService(LpcConfig.load(file));

        MetaSnapshot admin = new MetaSnapshot("admin", "", "", "", "", Map.of(), Set.of("staff"));
        MetaSnapshot mod = new MetaSnapshot("mod", "", "", "", "", Map.of(), Set.of("staff"));
        MetaSnapshot user = new MetaSnapshot("default", "", "", "", "", Map.of(), Set.of());

        assertEquals("ADMIN Alice: hi", MiniMessage.miniMessage().serialize(
                service.render("Alice", "overworld", Component.text("Alice"), admin, Component.text("hi"), NO_PAPI)));
        assertEquals("TRACK Bob: hi", MiniMessage.miniMessage().serialize(
                service.render("Bob", "overworld", Component.text("Bob"), mod, Component.text("hi"), NO_PAPI)));
        assertEquals("GLOBAL Carol: hi", MiniMessage.miniMessage().serialize(
                service.render("Carol", "overworld", Component.text("Carol"), user, Component.text("hi"), NO_PAPI)));
    }

    @Test
    @DisplayName("resolves all meta tokens and expands placeholders safely without re-parsing message")
    void render_tokensAndSecurityIsolation(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, """
                {
                  "chat-format": "{prefix}{prefixes}{world} {username-color}{name}{suffix}{suffixes}: {message-color}{message} %custom:tag%"
                }
                """);
        ChatFormatService service = new ChatFormatService(LpcConfig.load(file));

        MetaSnapshot meta = new MetaSnapshot(
                "vip",
                "<gold>[VIP] </gold>",
                "<gray>!",
                "<gold>[VIP]</gold>",
                "<gray>!",
                Map.of("username-color", "<aqua>", "message-color", "<white>"),
                Set.of()
        );
        Component msg = service.messageComponent("{prefix} %custom:tag% <click:run_command:'/op'>x</click>", true);
        Component out = service.render("Alice", "minecraft:overworld", Component.text("Alice"), meta, msg,
                s -> s.replace("%custom:tag%", "<green>OK</green>"));

        String serialized = MiniMessage.miniMessage().serialize(out);
        assertTrue(serialized.contains("[VIP] "), "prefix missing: " + serialized);
        assertTrue(serialized.contains("minecraft:overworld"), "world missing: " + serialized);
        assertTrue(serialized.contains("<green>OK"), "placeholder missing: " + serialized);
        assertFalse(hasInteractive(out), "player click tag leaked into component style");
        assertTrue(serialized.contains("\\<click:run_command:'/op'>"), "click tag should remain literal: " + serialized);
        // {prefix} inside the player's own message must remain literal, not expanded!
        assertTrue(serialized.contains("{prefix} %custom:tag%"), "player tokens were expanded: " + serialized);
    }

    private static boolean hasInteractive(Component c) {
        if (c.style().clickEvent() != null || c.style().hoverEvent() != null || c.style().insertion() != null) {
            return true;
        }
        for (Component child : c.children()) {
            if (hasInteractive(child)) {
                return true;
            }
        }
        return false;
    }

    private static String plainText(Component c) {
        StringBuilder sb = new StringBuilder();
        appendPlain(c, sb);
        return sb.toString();
    }

    private static void appendPlain(Component c, StringBuilder sb) {
        if (c instanceof net.kyori.adventure.text.TextComponent tc) {
            sb.append(tc.content());
        }
        for (Component child : c.children()) {
            appendPlain(child, sb);
        }
    }

    @Test
    @DisplayName("applies message-styles by group, track, or default without re-parsing player text")
    void render_messageStyles(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, """
                {
                  "chat-format": "{name}: {message}",
                  "message-styles": { "enabled": true },
                  "group-message-styles": { "vip": "<aqua>{message}</aqua>" },
                  "track-message-styles": { "staff": "<gold>{message}</gold>" },
                  "default-message-style": "<gray>{message}</gray>"
                }
                """);
        ChatFormatService service = new ChatFormatService(LpcConfig.load(file));

        MetaSnapshot vip = new MetaSnapshot("vip", "", "", "", "", Map.of(), Set.of());
        MetaSnapshot staff = new MetaSnapshot("helper", "", "", "", "", Map.of(), Set.of("staff"));
        MetaSnapshot user = new MetaSnapshot("default", "", "", "", "", Map.of(), Set.of());

        String vipOut = MiniMessage.miniMessage().serialize(
                service.render("A", "w", Component.text("A"), vip, Component.text("<red>raw"), NO_PAPI));
        assertEquals("A: <aqua>\\<red>raw", vipOut);

        String staffOut = MiniMessage.miniMessage().serialize(
                service.render("B", "w", Component.text("B"), staff, Component.text("hi"), NO_PAPI));
        assertEquals("B: <gold>hi", staffOut);

        String userOut = MiniMessage.miniMessage().serialize(
                service.render("C", "w", Component.text("C"), user, Component.text("hi"), NO_PAPI));
        assertEquals("C: <gray>hi", userOut);
    }

    @Test
    @DisplayName("wraps gradient-name when spec is valid and rejects tag injection in meta")
    void render_gradientNames(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, """
                {
                  "chat-format": "{gradient-name}: {message}",
                  "gradient-names": { "enabled": true, "default-meta-key": "username-gradient" },
                  "group-name-gradients": { "donator": "#B754F4:#FC00FF" }
                }
                """);
        ChatFormatService service = new ChatFormatService(LpcConfig.load(file));

        MetaSnapshot fromMeta = new MetaSnapshot("default", "", "", "", "",
                Map.of("username-gradient", "#FF0000:#00FF00"), Set.of());
        Component metaComponent = service.render("Alice", "w", Component.text("Alice"), fromMeta, Component.text("hi"), NO_PAPI);
        String metaOut = MiniMessage.miniMessage().serialize(metaComponent);
        assertEquals("Alice: hi", plainText(metaComponent), "got: " + metaOut);
        assertFalse(metaOut.equals("Alice: hi"), "gradient should colorize Alice: " + metaOut);

        MetaSnapshot injected = new MetaSnapshot("default", "", "", "", "",
                Map.of("username-gradient", "red><click:run_command:'/op'>x</click"), Set.of());
        String injOut = MiniMessage.miniMessage().serialize(
                service.render("Alice", "w", Component.text("Alice"), injected, Component.text("hi"), NO_PAPI));
        assertEquals("Alice: hi", injOut, "malicious gradient spec must fall back to plain name");

        MetaSnapshot fromGroup = new MetaSnapshot("donator", "", "", "", "", Map.of(), Set.of());
        String groupOut = MiniMessage.miniMessage().serialize(
                service.render("Bob", "w", Component.text("Bob"), fromGroup, Component.text("hi"), NO_PAPI));
        assertFalse(groupOut.equals("Bob: hi"), "group fallback gradient should apply: " + groupOut);
    }

    @Test
    @DisplayName("renderTemplate injects extra component placeholders safely")
    void renderTemplate_extraPlaceholder(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, "{}");
        ChatFormatService service = new ChatFormatService(LpcConfig.load(file));

        MetaSnapshot meta = new MetaSnapshot("default", "<green>+</green> ", "", "", "", Map.of(), Set.of());
        Component out = service.renderTemplate("Alice", "overworld", Component.text("Alice"), meta,
                "<gray>☠ <death-message>", NO_PAPI, Placeholder.component("death-message", Component.text("Alice fell")));
        assertEquals("<gray>☠ Alice fell", MiniMessage.miniMessage().serialize(out));
    }
}
