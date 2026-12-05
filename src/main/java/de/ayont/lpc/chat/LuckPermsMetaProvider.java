package de.ayont.lpc.chat;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.track.Track;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * {@link MetaProvider} backed by the LuckPerms API. Loaded only when LuckPerms is present.
 */
public final class LuckPermsMetaProvider implements MetaProvider {

    private final LuckPerms luckPerms;

    public LuckPermsMetaProvider() {
        this.luckPerms = LuckPermsProvider.get();
    }

    @Override
    public MetaSnapshot metaOf(ServerPlayer player) {
        CachedMetaData meta = luckPerms.getPlayerAdapter(ServerPlayer.class).getMetaData(player);
        String primaryGroup = meta.getPrimaryGroup();
        String effectiveGroup = primaryGroup == null ? "default" : primaryGroup;

        Map<String, String> metaValues = new HashMap<>();
        putIfPresent(metaValues, "username-color", meta.getMetaValue("username-color"));
        putIfPresent(metaValues, "message-color", meta.getMetaValue("message-color"));
        for (Map.Entry<String, java.util.List<String>> entry : meta.getMeta().entrySet()) {
            if (!entry.getValue().isEmpty()) {
                metaValues.putIfAbsent(entry.getKey(), entry.getValue().get(0));
            }
        }

        Set<String> tracks = new HashSet<>();
        for (Track track : luckPerms.getTrackManager().getLoadedTracks()) {
            if (track.containsGroup(effectiveGroup)) {
                tracks.add(track.getName());
            }
        }

        return new MetaSnapshot(
                effectiveGroup,
                orEmpty(meta.getPrefix()),
                orEmpty(meta.getSuffix()),
                String.join(" ", meta.getPrefixes().values()),
                String.join(" ", meta.getSuffixes().values()),
                Map.copyOf(metaValues),
                Set.copyOf(tracks)
        );
    }

    private static void putIfPresent(Map<String, String> target, String key, String value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }
}
