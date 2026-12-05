package de.ayont.lpc.chat;

import net.minecraft.server.level.ServerPlayer;

/**
 * Resolves permission/metadata snapshots for a player (backed by LuckPerms when present).
 */
@FunctionalInterface
public interface MetaProvider {
    MetaSnapshot metaOf(ServerPlayer player);
}
