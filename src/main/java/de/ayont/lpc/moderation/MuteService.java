package de.ayont.lpc.moderation;

import de.ayont.lpc.config.LpcConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Tracks muted players via permission node or in-memory temporary/permanent mutes.
 */
public final class MuteService {

    private final Map<UUID, Long> tempMutes = new ConcurrentHashMap<>();

    private volatile boolean enabled;
    private volatile boolean commandsEnabled;
    private volatile String permissionNode;
    private volatile String message;

    public MuteService(LpcConfig config) {
        reload(config);
    }

    /** Refreshes mute settings from {@code config}. */
    public void reload(LpcConfig config) {
        this.enabled = config.muteEnabled();
        this.commandsEnabled = config.muteCommandsEnabled();
        this.permissionNode = config.mutePermissionNode();
        this.message = config.muteMessage();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean areCommandsEnabled() {
        return enabled && commandsEnabled;
    }

    /** Returns true if muted by permission node or active temp-mute at {@code now}. */
    public boolean isMuted(UUID playerId, Predicate<String> hasPermission, long now) {
        if (!enabled) {
            return false;
        }
        if (!permissionNode.isEmpty() && hasPermission.test(permissionNode)) {
            return true;
        }
        return isTempMuted(playerId, now);
    }

    /** Pure temp-mute check with lazy expiry. */
    public boolean isTempMuted(UUID id, long now) {
        Long until = tempMutes.get(id);
        if (until == null) {
            return false;
        }
        if (until != Long.MAX_VALUE && until <= now) {
            tempMutes.remove(id);
            return false;
        }
        return true;
    }

    /** Temp-mutes a player; a non-positive duration mutes permanently. */
    public void mute(UUID id, long now, long durationMillis) {
        tempMutes.put(id, durationMillis <= 0 || durationMillis > Long.MAX_VALUE - now ? Long.MAX_VALUE : now + durationMillis);
    }

    public void unmute(UUID id) {
        tempMutes.remove(id);
    }

    public Component notice() {
        return MiniMessage.miniMessage().deserialize(message);
    }
}
