package de.ayont.lpc.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LpcConfigTest {

    @Test
    @DisplayName("creates default config file when missing and populates upstream defaults")
    void load_missingFile_writesDefaults(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        LpcConfig cfg = LpcConfig.load(file);

        assertTrue(Files.exists(file), "config file should be created");
        assertEquals("{prefix}{name}<dark_gray> »<reset> {message}", cfg.chatFormat());
        assertTrue(cfg.useItemPlaceholder());
        assertTrue(cfg.allowGradientTags());
        assertTrue(cfg.updateChecker());
        assertEquals("❤", cfg.emojiReplacements().get(":heart:"));
        assertEquals(List.of("http", "https"), cfg.linkAllowedSchemes());
        assertEquals(1500L, cfg.antiSpamCooldownMillis());
        assertEquals("LOWERCASE", cfg.capsAction());
        assertEquals(3, cfg.configVersion());
    }

    @Test
    @DisplayName("preserves custom values and backfills missing keys without overwriting")
    void load_partialFile_preservesEditsAndBackfills(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, """
                {
                  "chat-format": "<aqua>{name}</aqua>: {message}",
                  "group-formats": {
                    "admin": "<red>[Admin]</red> {name}: {message}"
                  },
                  "mentions": {
                    "require-at-symbol": true
                  }
                }
                """);

        LpcConfig cfg = LpcConfig.load(file);
        assertEquals("<aqua>{name}</aqua>: {message}", cfg.chatFormat());
        assertEquals("<red>[Admin]</red> {name}: {message}", cfg.groupFormats().get("admin"));
        assertTrue(cfg.mentionsRequireAtSymbol());
        assertTrue(cfg.mentionsEnabled(), "missing nested field should default to true");

        JsonObject persisted = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        assertTrue(persisted.has("anti-spam"), "missing top-level section should be backfilled");
        assertEquals("<aqua>{name}</aqua>: {message}", persisted.get("chat-format").getAsString());
    }

    @Test
    @DisplayName("does not overwrite malformed config file and falls back to defaults")
    void load_malformedFile_keepsBrokenFileAndUsesDefaults(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        String broken = "{ not valid json";
        Files.writeString(file, broken);

        LpcConfig cfg = LpcConfig.load(file);
        assertEquals(broken, Files.readString(file), "malformed file must not be overwritten");
        assertEquals("{prefix}{name}<dark_gray> »<reset> {message}", cfg.chatFormat());
        assertFalse(cfg.loadedFromFile(), "reload must be able to tell defaults from a real file");
    }

    @Test
    @DisplayName("matches disabled worlds by full dimension id or path name case-insensitively")
    void isDisabledWorld_matchesIdOrPath(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, """
                {
                  "disabled-worlds": ["minecraft:the_nether", "the_end"]
                }
                """);

        LpcConfig cfg = LpcConfig.load(file);
        assertTrue(cfg.isDisabledWorld("minecraft:the_nether"));
        assertTrue(cfg.isDisabledWorld("THE_NETHER"));
        assertTrue(cfg.isDisabledWorld("minecraft:the_end"));
        assertFalse(cfg.isDisabledWorld("minecraft:overworld"));
        assertTrue(cfg.loadedFromFile());
    }
}
