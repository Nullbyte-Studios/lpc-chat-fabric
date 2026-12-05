package de.ayont.lpc.chat;

import de.ayont.lpc.Compat;
import de.ayont.lpc.config.LpcConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.regex.Pattern;

/**
 * Replaces {@code [item]} in a rendered chat line with the player's held item and hover tooltip.
 */
public final class ItemPlaceholder {

    private static final Pattern ITEM_PATTERN = Pattern.compile("\\[item]", Pattern.CASE_INSENSITIVE);

    private ItemPlaceholder() {
    }

    /** Returns true if {@code text} contains {@code [item]} (case-insensitive). */
    public static boolean containsToken(String text) {
        return text != null && ITEM_PATTERN.matcher(text).find();
    }

    /** Replaces {@code [item]} with the held item name + {@code ShowItem} hover when enabled and permitted. */
    public static Component apply(LpcConfig config, ServerPlayer player, Component rendered) {
        if (!config.useItemPlaceholder() || !Compat.checkOp(player, "lpc.itemplaceholder")) {
            return rendered;
        }
        ItemStack item = player.getMainHandItem();
        if (item.isEmpty()) {
            return rendered;
        }

        MinecraftServer server = Compat.serverOf(player);
        // Strip interactive events from custom anvil item names so crafted names cannot inject click/hover.
        Component display = ComponentSanitizer.stripInteractive(Compat.toAdventure(server, item.getHoverName()))
                .hoverEvent(Compat.itemHoverEvent(item));

        return rendered.replaceText(TextReplacementConfig.builder()
                .match(ITEM_PATTERN)
                .replacement(display)
                .build());
    }
}
