package de.ayont.lpc.chat;

import java.util.Map;
import java.util.Set;

/**
 * Pure snapshot of a player's permission group, prefixes/suffixes, meta values, and matching tracks.
 */
public record MetaSnapshot(
        String primaryGroup,
        String prefix,
        String suffix,
        String prefixes,
        String suffixes,
        Map<String, String> metaValues,
        Set<String> tracks
) {
    public static final MetaSnapshot EMPTY = new MetaSnapshot(
            "default", "", "", "", "", Map.of(), Set.of()
    );

    public String effectiveGroup() {
        return primaryGroup == null || primaryGroup.isEmpty() ? "default" : primaryGroup;
    }

    public String metaValue(String key) {
        return metaValues == null ? "" : metaValues.getOrDefault(key, "");
    }
}
