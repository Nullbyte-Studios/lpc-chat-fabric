package de.ayont.lpc.test;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Records system messages, actionbars, and sound packets sent to players during GameTests.
 */
public final class TestCapture {

    public record CapturedMessage(UUID playerId, Component component, boolean overlay) {
        public String text() {
            return component.getString();
        }
    }

    public record CapturedSound(UUID playerId, String soundId) {
    }

    private static final List<CapturedMessage> MESSAGES = new CopyOnWriteArrayList<>();
    private static final List<CapturedSound> SOUNDS = new CopyOnWriteArrayList<>();

    private TestCapture() {
    }

    public static void clear() {
        MESSAGES.clear();
        SOUNDS.clear();
    }

    public static void recordMessage(ServerPlayer player, Component component, boolean overlay) {
        MESSAGES.add(new CapturedMessage(player.getUUID(), component, overlay));
    }

    public static void recordSound(ServerPlayer player, String soundId) {
        SOUNDS.add(new CapturedSound(player.getUUID(), soundId));
    }

    public static List<CapturedMessage> messagesFor(ServerPlayer player, boolean overlay) {
        return MESSAGES.stream()
                .filter(m -> m.playerId().equals(player.getUUID()) && m.overlay() == overlay)
                .toList();
    }

    public static List<String> textsFor(ServerPlayer player) {
        return messagesFor(player, false).stream().map(CapturedMessage::text).toList();
    }

    public static List<String> actionBarsFor(ServerPlayer player) {
        return messagesFor(player, true).stream().map(CapturedMessage::text).toList();
    }

    public static List<String> soundsFor(ServerPlayer player) {
        return SOUNDS.stream()
                .filter(s -> s.playerId().equals(player.getUUID()))
                .map(CapturedSound::soundId)
                .toList();
    }
}
