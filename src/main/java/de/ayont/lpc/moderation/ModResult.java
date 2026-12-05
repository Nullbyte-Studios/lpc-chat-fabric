package de.ayont.lpc.moderation;

import net.kyori.adventure.text.Component;

/**
 * Outcome of moderating a single chat message.
 */
public final class ModResult {

    public enum Action { ALLOW, BLOCK, TRANSFORM }

    private static final ModResult ALLOW = new ModResult(Action.ALLOW, null, null);

    private final Action action;
    private final String text;
    private final Component notice;

    private ModResult(Action action, String text, Component notice) {
        this.action = action;
        this.text = text;
        this.notice = notice;
    }

    public static ModResult allow() {
        return ALLOW;
    }

    public static ModResult block(Component notice) {
        return new ModResult(Action.BLOCK, null, notice);
    }

    public static ModResult transform(String text) {
        return new ModResult(Action.TRANSFORM, text, null);
    }

    public Action action() {
        return action;
    }

    public boolean isBlocked() {
        return action == Action.BLOCK;
    }

    public String text() {
        return text;
    }

    public Component notice() {
        return notice;
    }
}
