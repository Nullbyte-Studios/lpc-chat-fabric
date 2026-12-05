package de.ayont.lpc.chat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Highlights mentioned online player names in a message and stores ping parameters.
 */
public final class MentionService {

    /** Result of a highlight pass: the decorated component plus the set of matched canonical names. */
    public record Result(Component message, Set<String> mentioned) {
    }

    private static final int MAX_NAME_LENGTH = 16;

    private volatile boolean enabled;
    private volatile boolean requireAt;
    private volatile String highlightFormat;
    private volatile int maxMentions;
    private volatile String actionBar;
    private volatile String soundName;
    private volatile float volume;
    private volatile float pitch;

    public MentionService(boolean enabled, boolean requireAt, String highlightFormat, int maxMentions,
                          String actionBar, String soundName, float volume, float pitch) {
        update(enabled, requireAt, highlightFormat, maxMentions, actionBar, soundName, volume, pitch);
    }

    /** Updates the snapshotted configuration state. */
    public void update(boolean enabled, boolean requireAt, String highlightFormat, int maxMentions,
                       String actionBar, String soundName, float volume, float pitch) {
        this.enabled = enabled;
        this.requireAt = requireAt;
        this.highlightFormat = highlightFormat == null ? "<gold>@<name></gold>" : highlightFormat;
        this.maxMentions = maxMentions;
        this.actionBar = actionBar == null ? "<gold>You were mentioned by <white><sender></white>" : actionBar;
        this.soundName = soundName == null ? "entity.experience_orb.pickup" : soundName;
        this.volume = volume;
        this.pitch = pitch;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String actionBar() {
        return actionBar;
    }

    public String soundName() {
        return soundName;
    }

    public float volume() {
        return volume;
    }

    public float pitch() {
        return pitch;
    }

    /** Highlights names from {@code names} in the message; returns the decorated message + matches. */
    public Result highlight(Component message, Set<String> names) {
        if (!enabled || names == null || names.isEmpty()) {
            return new Result(message, Set.of());
        }
        return highlight(message, names, requireAt, highlightFormat, maxMentions);
    }

    /** Pure transform used by {@link #highlight(Component, Set)} and unit tests. */
    public static Result highlight(Component message, Set<String> names, boolean requireAt,
                                   String highlightFormat, int maxMentions) {
        if (names == null || names.isEmpty() || maxMentions <= 0) {
            return new Result(message, Set.of());
        }
        List<String> valid = names.stream()
                .filter(n -> n != null && !n.isEmpty() && n.length() <= MAX_NAME_LENGTH)
                .sorted(Comparator.comparingInt(String::length).reversed())
                .toList();
        if (valid.isEmpty()) {
            return new Result(message, Set.of());
        }

        StringBuilder alternation = new StringBuilder();
        for (int i = 0; i < valid.size(); i++) {
            if (i > 0) {
                alternation.append('|');
            }
            alternation.append(Pattern.quote(valid.get(i)));
        }

        String prefix = requireAt ? "@" : "";
        Pattern pattern = Pattern.compile("(?i)" + prefix + "\\b(" + alternation + ")\\b");
        Set<String> mentioned = new LinkedHashSet<>();
        int[] count = {0};
        MiniMessage mm = MiniMessage.miniMessage();

        Component out = message.replaceText(config -> config.match(pattern).replacement((matchResult, builder) -> {
            if (count[0] >= maxMentions) {
                return builder;
            }
            String matchedName = matchResult.group(1);
            String canonical = canonical(valid, matchedName);
            mentioned.add(canonical);
            count[0]++;
            return mm.deserialize(highlightFormat, Placeholder.unparsed("name", canonical));
        }));

        return new Result(out, Set.copyOf(mentioned));
    }

    private static String canonical(List<String> names, String matched) {
        for (String name : names) {
            if (name.equalsIgnoreCase(matched)) {
                return name;
            }
        }
        return matched;
    }
}
