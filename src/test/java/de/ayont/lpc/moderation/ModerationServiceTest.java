package de.ayont.lpc.moderation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.ayont.lpc.config.LpcConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModerationServiceTest {

    private static final Predicate<String> NO_PERMS = node -> false;

    @Test
    @DisplayName("mute blocks chat by permission node or active temp-mute and expires cleanly")
    void mute_permissionAndTempExpiry(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, """
                {
                  "mute": { "enabled": true, "permission-node": "lpc.muted", "message": "<red>Muted" }
                }
                """);
        LpcConfig cfg = LpcConfig.load(file);
        AtomicLong clock = new AtomicLong(1000L);
        MuteService muteService = new MuteService(cfg);
        ModerationService mod = new ModerationService(cfg, muteService, clock::get);

        UUID alice = UUID.randomUUID();
        assertTrue(mod.process(alice, "hi", Set.of("lpc.muted")::contains).isBlocked());
        assertFalse(mod.process(alice, "hi", NO_PERMS).isBlocked());

        muteService.mute(alice, clock.get(), 5000L);
        ModResult blocked = mod.process(alice, "hi", NO_PERMS);
        assertTrue(blocked.isBlocked());
        assertTrue(MiniMessage.miniMessage().serialize(blocked.notice()).contains("Muted"));

        clock.addAndGet(5000L);
        assertFalse(mod.process(alice, "hi", NO_PERMS).isBlocked(), "temp-mute should expire at exact end time");

        muteService.mute(alice, clock.get(), 0L);
        clock.addAndGet(999_999_999L);
        assertTrue(mod.process(alice, "hi", NO_PERMS).isBlocked(), "permanent mute must not expire");

        muteService.unmute(alice);
        assertFalse(mod.process(alice, "hi", NO_PERMS).isBlocked());
    }

    @Test
    @DisplayName("anti-spam blocks rapid messages, formats remaining seconds, and respects bypass")
    void antiSpam_cooldownAndBypass(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, """
                {
                  "moderation": { "enabled": true },
                  "anti-spam": { "enabled": true, "cooldown-millis": 2500, "message": "wait <seconds>s" },
                  "repeat-filter": { "enabled": false },
                  "caps-filter": { "enabled": false }
                }
                """);
        LpcConfig cfg = LpcConfig.load(file);
        AtomicLong clock = new AtomicLong(10_000L);
        ModerationService mod = new ModerationService(cfg, new MuteService(cfg), clock::get);
        UUID bob = UUID.randomUUID();

        assertEquals(ModResult.Action.ALLOW, mod.process(bob, "first", NO_PERMS).action());

        clock.addAndGet(500L);
        ModResult blocked = mod.process(bob, "second", NO_PERMS);
        assertTrue(blocked.isBlocked());
        assertTrue(MiniMessage.miniMessage().serialize(blocked.notice()).contains("wait 2s"));

        assertEquals(ModResult.Action.ALLOW, mod.process(bob, "second", Set.of("lpc.bypass.spam")::contains).action());

        clock.addAndGet(2000L);
        assertEquals(ModResult.Action.ALLOW, mod.process(bob, "third", NO_PERMS).action());
    }

    @Test
    @DisplayName("repeat filter blocks obfuscated repeats within expiry and respects bypass")
    void repeatFilter_blocksNormalizedRepeat(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, """
                {
                  "moderation": { "enabled": true },
                  "anti-spam": { "enabled": false },
                  "repeat-filter": { "enabled": true, "expiry-millis": 10000 },
                  "caps-filter": { "enabled": false }
                }
                """);
        LpcConfig cfg = LpcConfig.load(file);
        AtomicLong clock = new AtomicLong(1000L);
        ModerationService mod = new ModerationService(cfg, new MuteService(cfg), clock::get);
        UUID carol = UUID.randomUUID();

        assertEquals(ModResult.Action.ALLOW, mod.process(carol, "hello", NO_PERMS).action());
        assertTrue(mod.process(carol, "h3LL0!", NO_PERMS).isBlocked());
        assertEquals(ModResult.Action.ALLOW, mod.process(carol, "h3LL0!", Set.of("lpc.bypass.repeat")::contains).action());

        clock.addAndGet(10_000L);
        assertEquals(ModResult.Action.ALLOW, mod.process(carol, "hello", NO_PERMS).action());
    }

    @Test
    @DisplayName("caps, profanity, and anti-advert apply TRANSFORM and BLOCK modes with bypasses")
    void contentFilters_transformAndBlock(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lpc.json");
        Files.writeString(file, """
                {
                  "moderation": { "enabled": true },
                  "anti-spam": { "enabled": false },
                  "repeat-filter": { "enabled": false },
                  "caps-filter": { "enabled": true, "min-length": 6, "max-uppercase-ratio": 0.7, "action": "LOWERCASE" },
                  "profanity-filter": { "enabled": true, "action": "MASK", "words": ["badword"], "mask-char": "*" },
                  "anti-advert": { "enabled": true, "action": "REDACT", "detect-ip": true, "allowlist": ["ok.com"], "mask": "[redacted]" }
                }
                """);
        LpcConfig cfg = LpcConfig.load(file);
        AtomicLong clock = new AtomicLong(1000L);
        ModerationService mod = new ModerationService(cfg, new MuteService(cfg), clock::get);
        UUID dave = UUID.randomUUID();

        ModResult transformed = mod.process(dave, "STOP BADWORD AT EVIL.NET", NO_PERMS);
        assertEquals(ModResult.Action.TRANSFORM, transformed.action());
        assertEquals("stop ******* at [redacted]", transformed.text());

        ModResult bypassed = mod.process(dave, "STOP BADWORD AT EVIL.NET",
                Set.of("lpc.bypass.caps", "lpc.bypass.profanity", "lpc.bypass.advert")::contains);
        assertEquals(ModResult.Action.ALLOW, bypassed.action());

        Path blockFile = dir.resolve("block.json");
        Files.writeString(blockFile, """
                {
                  "moderation": { "enabled": true },
                  "anti-spam": { "enabled": false },
                  "repeat-filter": { "enabled": false },
                  "caps-filter": { "enabled": true, "min-length": 6, "max-uppercase-ratio": 0.7, "action": "BLOCK" },
                  "profanity-filter": { "enabled": true, "action": "BLOCK", "words": ["badword"] },
                  "anti-advert": { "enabled": true, "action": "BLOCK", "detect-ip": true }
                }
                """);
        LpcConfig blockCfg = LpcConfig.load(blockFile);
        ModerationService blockMod = new ModerationService(blockCfg, new MuteService(blockCfg), clock::get);
        assertTrue(blockMod.process(dave, "ALL CAPS HERE", NO_PERMS).isBlocked());
        assertTrue(blockMod.process(dave, "b4dw0rd", NO_PERMS).isBlocked());
        assertTrue(blockMod.process(dave, "join 1.2.3.4", NO_PERMS).isBlocked());
    }
}
