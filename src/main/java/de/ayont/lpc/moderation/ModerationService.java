package de.ayont.lpc.moderation;

import de.ayont.lpc.config.LpcConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Evaluates mute, anti-spam cooldown, repeat, caps, profanity, and anti-advert filters on raw
 * plaintext chat messages.
 */
public final class ModerationService {

    private record Recent(String normalized, long time) {
    }

    private final MuteService muteService;
    private final LongSupplier clock;
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Recent> lastMessages = new ConcurrentHashMap<>();

    private volatile boolean enabled;
    private volatile boolean spamEnabled;
    private volatile long cooldownMillis;
    private volatile String spamMessage;
    private volatile boolean repeatEnabled;
    private volatile long repeatExpiryMillis;
    private volatile String repeatMessage;
    private volatile boolean capsEnabled;
    private volatile int capsMinLength;
    private volatile double capsMaxRatio;
    private volatile boolean capsBlock;
    private volatile String capsMessage;
    private volatile boolean profanityEnabled;
    private volatile boolean profanityBlock;
    private volatile List<String> profanityWords;
    private volatile List<String> profanityNormalized;
    private volatile char profanityMaskChar;
    private volatile String profanityMessage;
    private volatile boolean advertEnabled;
    private volatile boolean advertBlock;
    private volatile boolean advertDetectIp;
    private volatile List<String> advertAllowlist;
    private volatile String advertMask;
    private volatile String advertMessage;

    public ModerationService(LpcConfig config, MuteService muteService) {
        this(config, muteService, System::currentTimeMillis);
    }

    public ModerationService(LpcConfig config, MuteService muteService, LongSupplier clock) {
        this.muteService = muteService;
        this.clock = clock;
        reload(config);
    }

    /** Refreshes moderation settings from {@code config}. */
    public void reload(LpcConfig config) {
        this.enabled = config.moderationEnabled();

        this.spamEnabled = config.antiSpamEnabled();
        this.cooldownMillis = config.antiSpamCooldownMillis();
        this.spamMessage = config.antiSpamMessage();

        this.repeatEnabled = config.repeatFilterEnabled();
        this.repeatExpiryMillis = config.repeatExpiryMillis();
        this.repeatMessage = config.repeatMessage();

        this.capsEnabled = config.capsEnabled();
        this.capsMinLength = config.capsMinLength();
        this.capsMaxRatio = config.capsMaxUppercaseRatio();
        this.capsBlock = "BLOCK".equalsIgnoreCase(config.capsAction());
        this.capsMessage = config.capsMessage();

        this.profanityEnabled = config.profanityEnabled();
        this.profanityBlock = "BLOCK".equalsIgnoreCase(config.profanityAction());
        this.profanityWords = config.profanityWords();
        this.profanityNormalized = this.profanityWords.stream().map(TextChecks::normalize).toList();
        String maskChar = config.profanityMaskChar();
        this.profanityMaskChar = maskChar.isEmpty() ? '*' : maskChar.charAt(0);
        this.profanityMessage = config.profanityMessage();

        this.advertEnabled = config.antiAdvertEnabled();
        this.advertBlock = "BLOCK".equalsIgnoreCase(config.antiAdvertAction());
        this.advertDetectIp = config.antiAdvertDetectIp();
        this.advertAllowlist = config.antiAdvertAllowlist();
        this.advertMask = config.antiAdvertMask();
        this.advertMessage = config.antiAdvertMessage();
    }

    /** Evaluates all filters against {@code raw} for {@code playerId}. */
    public ModResult process(UUID playerId, String raw, Predicate<String> hasPermission) {
        long now = clock.getAsLong();

        if (muteService.isMuted(playerId, hasPermission, now)) {
            return ModResult.block(muteService.notice());
        }

        if (!enabled) {
            return ModResult.allow();
        }

        if (spamEnabled && !hasPermission.test("lpc.bypass.spam")) {
            Long last = cooldowns.get(playerId);
            if (last != null && now - last < cooldownMillis) {
                long secondsLeft = Math.max(1, (cooldownMillis - (now - last) + 999) / 1000);
                return ModResult.block(notice(spamMessage, "seconds", Long.toString(secondsLeft)));
            }
            cooldowns.put(playerId, now);
        }

        String normalized = TextChecks.normalize(raw);
        if (repeatEnabled && !hasPermission.test("lpc.bypass.repeat")) {
            Recent recent = lastMessages.get(playerId);
            if (recent != null && now - recent.time() < repeatExpiryMillis && recent.normalized().equals(normalized)) {
                return ModResult.block(notice(repeatMessage));
            }
            lastMessages.put(playerId, new Recent(normalized, now));
        }

        String text = raw;

        if (capsEnabled && !hasPermission.test("lpc.bypass.caps")
                && TextChecks.isShout(text, capsMinLength, capsMaxRatio)) {
            if (capsBlock) {
                return ModResult.block(notice(capsMessage));
            }
            text = text.toLowerCase(Locale.ROOT);
        }

        if (profanityEnabled && !hasPermission.test("lpc.bypass.profanity")
                && TextChecks.containsAny(TextChecks.normalize(text), profanityNormalized)) {
            if (profanityBlock) {
                return ModResult.block(notice(profanityMessage));
            }
            text = TextChecks.maskWords(text, profanityWords, profanityMaskChar);
        }

        if (advertEnabled && !hasPermission.test("lpc.bypass.advert")
                && TextChecks.containsAdvert(text, advertDetectIp, advertAllowlist)) {
            if (advertBlock) {
                return ModResult.block(notice(advertMessage));
            }
            text = TextChecks.maskAdvert(text, advertDetectIp, advertAllowlist, advertMask);
        }

        return text.equals(raw) ? ModResult.allow() : ModResult.transform(text);
    }

    private static Component notice(String raw) {
        return MiniMessage.miniMessage().deserialize(raw);
    }

    private static Component notice(String raw, String key, String value) {
        return MiniMessage.miniMessage().deserialize(raw, Placeholder.unparsed(key, value));
    }
}
