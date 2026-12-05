package de.ayont.lpc.chat;

import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Defence-in-depth helper that recursively strips interactive styling ({@code clickEvent},
 * {@code hoverEvent}, {@code insertion}) from a component tree while preserving cosmetic styling.
 */
public final class ComponentSanitizer {

    private ComponentSanitizer() {
    }

    /**
     * Returns a copy of {@code component} with every click, hover, and insertion event removed.
     */
    public static Component stripInteractive(Component component) {
        if (component == null) {
            return Component.empty();
        }
        Component stripped = component.clickEvent(null).hoverEvent(null).insertion(null);
        List<Component> children = stripped.children();
        if (children.isEmpty()) {
            return stripped;
        }
        List<Component> sanitized = new ArrayList<>(children.size());
        for (Component child : children) {
            sanitized.add(stripInteractive(child));
        }
        return stripped.children(sanitized);
    }
}
