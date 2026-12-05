package de.ayont.lpc.update;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.ayont.lpc.Compat;
import de.ayont.lpc.LPC;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.minecraft.server.level.ServerPlayer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * Checks Modrinth asynchronously for a newer Fabric release and notifies permitted players on join.
 */
public final class UpdateChecker {

    private static final String PROJECT_SLUG = "lpc-chat-fabric";
    private static final String VERSIONS_URL =
            "https://api.modrinth.com/v2/project/" + PROJECT_SLUG + "/version?loaders=%5B%22fabric%22%5D";
    private static final String DOWNLOAD_URL = "https://modrinth.com/mod/" + PROJECT_SLUG;
    private static final String NOTIFY_PERMISSION = "lpc.update";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final String currentVersion;
    private volatile String latestVersion;
    private volatile boolean updateAvailable;

    public UpdateChecker() {
        this.currentVersion = FabricLoader.getInstance().getModContainer(LPC.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("0.0.0");
    }

    public void register(LPC mod) {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (!mod.getConfig().updateChecker() || !updateAvailable) {
                return;
            }
            ServerPlayer player = handler.getPlayer();
            if (!Compat.checkOp(player, NOTIFY_PERMISSION)) {
                return;
            }
            Component message = MiniMessage.miniMessage().deserialize(
                    "<gradient:#B754F4:#FC00FF>[LPC]</gradient> <yellow>A new version <white><version></white> "
                            + "is available! <click:open_url:'" + DOWNLOAD_URL + "'>"
                            + "<underlined>Download on Modrinth</underlined></click>",
                    Placeholder.unparsed("version", latestVersion));
            Compat.send(player, message);
        });
    }

    public void checkAsync() {
        CompletableFuture.runAsync(this::check);
    }

    private void check() {
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(VERSIONS_URL))
                    .header("User-Agent", "lpc-chat-fabric/" + currentVersion + " (Modrinth update check)")
                    .timeout(TIMEOUT)
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                LPC.LOGGER.debug("Update check skipped: HTTP {}", response.statusCode());
                return;
            }

            JsonArray versions = JsonParser.parseString(response.body()).getAsJsonArray();
            if (versions.isEmpty()) {
                return;
            }

            JsonObject newest = versions.get(0).getAsJsonObject();
            String candidate = newest.get("version_number").getAsString();
            this.latestVersion = candidate;

            if (Versions.isNewer(candidate, currentVersion)) {
                this.updateAvailable = true;
                LPC.LOGGER.info("A new version of LPC is available: {} (current: {}). Download: {}",
                        candidate, currentVersion, DOWNLOAD_URL);
            } else {
                LPC.LOGGER.info("LPC is up to date ({}).", currentVersion);
            }
        } catch (Exception exception) {
            LPC.LOGGER.debug("Update check failed: {}", exception.getMessage());
        }
    }
}
