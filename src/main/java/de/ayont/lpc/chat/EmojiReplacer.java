package de.ayont.lpc.chat;

import net.kyori.adventure.text.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Replaces admin-configured text shortcuts (e.g. {@code :heart:}) in an already-safe message
 * component with literal replacement glyphs.
 */
public final class EmojiReplacer {

    private volatile boolean enabled;
    private volatile boolean requirePermission;
    private volatile Map<String, String> replacements;

    public EmojiReplacer(boolean enabled, boolean requirePermission, Map<String, String> replacements) {
        update(enabled, requirePermission, replacements);
    }

    /** Updates the snapshotted configuration state. */
    public void update(boolean enabled, boolean requirePermission, Map<String, String> rawReplacements) {
        this.enabled = enabled;
        this.requirePermission = requirePermission;
        Map<String, String> map = new LinkedHashMap<>();
        if (rawReplacements != null) {
            for (Map.Entry<String, String> entry : rawReplacements.entrySet()) {
                if (entry.getKey() != null && !entry.getKey().isEmpty() && entry.getValue() != null) {
                    map.put(entry.getKey(), entry.getValue());
                }
            }
        }
        this.replacements = Map.copyOf(map);
    }

    public boolean isRequirePermission() {
        return requirePermission;
    }

    /** Applies emoji replacement to {@code message} if enabled and permitted. */
    public Component apply(Component message, boolean hasPermission) {
        if (!enabled || replacements.isEmpty()) {
            return message;
        }
        if (requirePermission && !hasPermission) {
            return message;
        }
        return replace(message, replacements);
    }

    /** Pure transform: replaces each shortcut literally within the component tree. */
    public static Component replace(Component message, Map<String, String> replacements) {
        Component out = message;
        for (Map.Entry<String, String> entry : replacements.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (key == null || key.isEmpty() || value == null) {
                continue;
            }
            out = out.replaceText(builder -> builder.matchLiteral(key).replacement(value));
        }
        return out;
    }
}
