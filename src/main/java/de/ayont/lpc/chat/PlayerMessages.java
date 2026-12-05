package de.ayont.lpc.chat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;

/**
 * Builds safe {@link Component}s from raw player chat input using a cosmetic-only MiniMessage
 * parser plus {@link ComponentSanitizer#stripInteractive(Component)}.
 */
public final class PlayerMessages {

    private PlayerMessages() {
    }

    /**
     * Creates a restricted MiniMessage parser permitting only cosmetic tags.
     */
    public static MiniMessage colorParser(boolean allowGradients) {
        //? if >=1.21.11 {
        TagResolver resolver = allowGradients
                ? TagResolver.resolver(
                        StandardTags.color(),
                        StandardTags.shadowColor(),
                        StandardTags.decorations(),
                        StandardTags.gradient(),
                        StandardTags.transition(),
                        StandardTags.rainbow(),
                        StandardTags.pride(),
                        StandardTags.reset())
                : TagResolver.resolver(
                        StandardTags.color(),
                        StandardTags.shadowColor(),
                        StandardTags.decorations(),
                        StandardTags.reset());
        //?} else {
        /*TagResolver resolver = allowGradients
                ? TagResolver.resolver(
                        StandardTags.color(),
                        StandardTags.decorations(),
                        StandardTags.gradient(),
                        StandardTags.transition(),
                        StandardTags.rainbow(),
                        StandardTags.reset())
                : TagResolver.resolver(
                        StandardTags.color(),
                        StandardTags.decorations(),
                        StandardTags.reset());
        *///?}
        return MiniMessage.builder().tags(resolver).build();
    }

    /**
     * Renders raw player chat input into a safe component.
     */
    public static Component render(MiniMessage colorParser, String raw, boolean allowColor) {
        String text = raw == null ? "" : raw;
        if (!allowColor) {
            return Component.text(text);
        }
        return ComponentSanitizer.stripInteractive(colorParser.deserialize(LegacyColors.toMiniMessage(text)));
    }
}
