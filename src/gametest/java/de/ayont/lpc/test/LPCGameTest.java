package de.ayont.lpc.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.ayont.lpc.LPC;
import de.ayont.lpc.chat.MetaSnapshot;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class LPCGameTest {

    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("lpc.json");

    private static void runCmd(GameTestHelper helper, ServerPlayer player, String command, boolean op) {
        var source = player.createCommandSourceStack();
        if (op) {
            source = source.withPermission(LevelBasedPermissionSet.GAMEMASTER);
        }
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, command);
    }

    private static void sendChat(GameTestHelper helper, ServerPlayer player, String message) {
        helper.getLevel().getServer().getPlayerList().broadcastChatMessage(
                PlayerChatMessage.unsigned(player.getUUID(), message),
                player,
                ChatType.bind(ChatType.CHAT, player)
        );
    }

    private static void writeConfig(java.util.function.Consumer<JsonObject> mutator) {
        try {
            JsonObject json = new JsonObject();
            if (Files.exists(CONFIG)) {
                try {
                    json = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
                } catch (RuntimeException leftover) {
                    // a previous aborted run may have left the broken file from the failed-reload step
                }
            }
            mutator.accept(json);
            Files.writeString(CONFIG, json.toString());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static boolean hasClickOrHover(Component c) {
        if (c.getStyle().getClickEvent() != null || c.getStyle().getHoverEvent() != null) {
            return true;
        }
        for (Component child : c.getSiblings()) {
            if (hasClickOrHover(child)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasOpenUrl(Component c, String expectedUrl) {
        ClickEvent click = c.getStyle().getClickEvent();
        if (click instanceof ClickEvent.OpenUrl open && open.uri().toString().equals(expectedUrl)) {
            return true;
        }
        for (Component child : c.getSiblings()) {
            if (hasOpenUrl(child, expectedUrl)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasShowItemHover(Component c) {
        HoverEvent hover = c.getStyle().getHoverEvent();
        if (hover instanceof HoverEvent.ShowItem) {
            return true;
        }
        for (Component child : c.getSiblings()) {
            if (hasShowItemHover(child)) {
                return true;
            }
        }
        return false;
    }

    @GameTest(maxTicks = 400)
    public void lpcScenario(GameTestHelper helper) {
        ServerPlayer alice = helper.makeMockServerPlayerInLevel();
        LPC mod = LPC.getInstance();

        // 1. Reset config & verify /lpc help, version, reload
        writeConfig(j -> {
            j.addProperty("reload-message", "<green>Reloaded LPC configuration!");
            j.add("disabled-worlds", new JsonArray());
        });
        runCmd(helper, alice, "lpc reload", true);

        TestCapture.clear();
        runCmd(helper, alice, "lpc", false);
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("/lpc reload")),
                "help output missing: " + TestCapture.textsFor(alice));

        TestCapture.clear();
        runCmd(helper, alice, "lpc version", false);
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("LPC")),
                "version output missing: " + TestCapture.textsFor(alice));

        TestCapture.clear();
        runCmd(helper, alice, "lpc reload", false);
        helper.assertTrue(TestCapture.textsFor(alice).stream().noneMatch(s -> s.contains("Reloaded")),
                "non-op should not reload: " + TestCapture.textsFor(alice));

        writeConfig(j -> j.addProperty("reload-message", "<green>Custom reloaded!"));
        TestCapture.clear();
        runCmd(helper, alice, "lpc reload", true);
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("Custom reloaded!")),
                "reload message missing: " + TestCapture.textsFor(alice));

        // 2. Chat pipeline: MetaProvider + PlaceholderAPI + emoji + links + mention ping + [item] + caps lowercase
        mod.setMetaProvider(p -> new MetaSnapshot(
                "admin", "<red>[Admin] </red>", "", "", "", Map.of(), Set.of()));
        writeConfig(j -> {
            JsonObject groups = new JsonObject();
            groups.addProperty("admin", "{prefix}{name} %player:name%: {message}");
            j.add("group-formats", groups);
            j.addProperty("use-item-placeholder", true);

            JsonObject modSec = new JsonObject();
            modSec.addProperty("enabled", true);
            j.add("moderation", modSec);

            JsonObject spam = new JsonObject();
            spam.addProperty("enabled", false);
            j.add("anti-spam", spam);

            JsonObject repeat = new JsonObject();
            repeat.addProperty("enabled", false);
            j.add("repeat-filter", repeat);

            JsonObject caps = new JsonObject();
            caps.addProperty("enabled", true);
            caps.addProperty("min-length", 6);
            caps.addProperty("max-uppercase-ratio", 0.7);
            caps.addProperty("action", "LOWERCASE");
            j.add("caps-filter", caps);

            JsonObject mute = new JsonObject();
            mute.addProperty("enabled", true);
            mute.addProperty("enable-commands", true);
            j.add("mute", mute);
        });
        runCmd(helper, alice, "lpc reload", true);

        // Non-op without lpc.itemplaceholder gets a hint and cannot expand [item]
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Excalibur"));
        alice.setItemInHand(InteractionHand.MAIN_HAND, sword);

        TestCapture.clear();
        sendChat(helper, alice, "ALL CAPS SHOUTING HERE");
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("all caps shouting here")),
                "expected caps filter to lowercase shout, got: " + TestCapture.textsFor(alice));

        TestCapture.clear();
        sendChat(helper, alice, "hello :heart: example.com test-mock-player [item]");
        List<TestCapture.CapturedMessage> msgs = TestCapture.messagesFor(alice, false);
        helper.assertTrue(msgs.stream().anyMatch(m -> m.text().contains("lpc.itemplaceholder")),
                "expected [item] permission hint, got: " + TestCapture.textsFor(alice));
        helper.assertTrue(msgs.stream().anyMatch(m ->
                        m.text().contains("[Admin] test-mock-player test-mock-player:")
                        && m.text().contains("hello ❤")
                        && m.text().contains("@test-mock-player")
                        && m.text().contains("[item]")
                        && hasOpenUrl(m.component(), "https://example.com")),
                "expected formatted chat with emoji, PAPI, mention, and link, got: " + TestCapture.textsFor(alice));
        helper.assertTrue(TestCapture.actionBarsFor(alice).stream().anyMatch(s -> s.contains("mentioned by test-mock-player")),
                "expected mention actionbar, got: " + TestCapture.actionBarsFor(alice));
        helper.assertTrue(TestCapture.soundsFor(alice).stream().anyMatch(s -> s.contains("experience_orb.pickup")),
                "expected mention ping sound, got: " + TestCapture.soundsFor(alice));

        // Op with lpc.itemplaceholder expands [item] with ShowItem hover
        helper.getLevel().getServer().getPlayerList().op(
                alice.nameAndId(),
                java.util.Optional.of(LevelBasedPermissionSet.GAMEMASTER),
                java.util.Optional.empty());
        TestCapture.clear();
        sendChat(helper, alice, "look at [item]");
        helper.assertTrue(TestCapture.messagesFor(alice, false).stream().anyMatch(m ->
                        m.text().contains("Excalibur") && hasShowItemHover(m.component())),
                "expected [item] expansion with hover, got: " + TestCapture.textsFor(alice));
        helper.getLevel().getServer().getPlayerList().deop(alice.nameAndId());

        // 3. /lpc mute & unmute gate chat
        TestCapture.clear();
        runCmd(helper, alice, "lpc mute test-mock-player 10m", true);
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("Muted")),
                "expected mute confirmation: " + TestCapture.textsFor(alice));

        TestCapture.clear();
        sendChat(helper, alice, "should be blocked");
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("currently muted")),
                "expected muted notice: " + TestCapture.textsFor(alice));
        helper.assertTrue(TestCapture.textsFor(alice).stream().noneMatch(s -> s.contains("should be blocked")),
                "muted message must not broadcast: " + TestCapture.textsFor(alice));

        runCmd(helper, alice, "lpc unmute test-mock-player", true);
        TestCapture.clear();
        sendChat(helper, alice, "unmuted now");
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("unmuted now")),
                "expected unmuted chat to broadcast: " + TestCapture.textsFor(alice));

        // 3b. Invalid duration is rejected instead of muting permanently
        TestCapture.clear();
        runCmd(helper, alice, "lpc mute test-mock-player 5x", true);
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("Invalid duration")),
                "expected invalid duration error: " + TestCapture.textsFor(alice));
        TestCapture.clear();
        sendChat(helper, alice, "not muted by typo");
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("not muted by typo")),
                "invalid duration must not mute: " + TestCapture.textsFor(alice));

        // 3c. Players with chat set to Hidden / Commands only don't receive LPC chat
        ((de.ayont.lpc.test.mixin.ServerPlayerChatAccessor) alice)
                .lpcTest$setChatVisibility(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
        TestCapture.clear();
        sendChat(helper, alice, "nobody sees this");
        ((de.ayont.lpc.test.mixin.ServerPlayerChatAccessor) alice)
                .lpcTest$setChatVisibility(net.minecraft.world.entity.player.ChatVisiblity.FULL);
        helper.assertTrue(TestCapture.textsFor(alice).stream().noneMatch(s -> s.contains("nobody sees this")),
                "chat leaked to a player with chat hidden: " + TestCapture.textsFor(alice));

        // 3d. A broken file on reload keeps the previous config
        String goodConfig;
        try {
            goodConfig = Files.readString(CONFIG);
            Files.writeString(CONFIG, "{ broken");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        TestCapture.clear();
        runCmd(helper, alice, "lpc reload", true);
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("previous config is still active")),
                "expected failed-reload warning: " + TestCapture.textsFor(alice));
        TestCapture.clear();
        sendChat(helper, alice, "after broken reload");
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("[Admin]") && s.contains("after broken reload")),
                "group format lost after failed reload: " + TestCapture.textsFor(alice));
        try {
            Files.writeString(CONFIG, goodConfig);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        // 4. disabled-worlds leaves chat to vanilla (no [Admin] prefix)
        writeConfig(j -> {
            JsonArray disabled = new JsonArray();
            disabled.add("minecraft:overworld");
            j.add("disabled-worlds", disabled);
        });
        runCmd(helper, alice, "lpc reload", true);
        TestCapture.clear();
        sendChat(helper, alice, "vanilla passthrough");
        helper.assertTrue(TestCapture.textsFor(alice).stream().noneMatch(s -> s.contains("[Admin]")),
                "disabled world must not apply LPC format: " + TestCapture.textsFor(alice));

        // 5. Join, First-Join, Death, and Quit message replacement + suppression via Mixins
        writeConfig(j -> {
            j.add("disabled-worlds", new JsonArray());

            JsonObject join = new JsonObject();
            join.addProperty("enabled", true);
            join.addProperty("format", "<green>[+] {prefix}{name}");
            JsonObject firstJoin = new JsonObject();
            firstJoin.addProperty("enabled", true);
            firstJoin.addProperty("format", "<gold>Welcome {name}!");
            join.add("first-join", firstJoin);
            j.add("join-messages", join);

            JsonObject quit = new JsonObject();
            quit.addProperty("enabled", true);
            quit.addProperty("format", "<red>[-] {prefix}{name}");
            j.add("quit-messages", quit);

            JsonObject death = new JsonObject();
            death.addProperty("enabled", true);
            death.addProperty("format", "<gray>☠ <death-message>");
            death.addProperty("show-vanilla-cause", true);
            j.add("death-messages", death);
        });
        runCmd(helper, alice, "lpc reload", true);

        // First-join message (carol has never left the game before)
        TestCapture.clear();
        ServerPlayer carol = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("Welcome test-mock-player!")),
                "expected first-join message on observer, got: " + TestCapture.textsFor(alice));
        helper.assertTrue(TestCapture.textsFor(alice).stream().noneMatch(s -> s.contains("joined the game")),
                "vanilla join message should be replaced: " + TestCapture.textsFor(alice));

        // Death message with vanilla cause
        TestCapture.clear();
        carol.die(helper.getLevel().damageSources().fellOutOfWorld());
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("☠ ") && s.contains("test-mock-player")),
                "expected custom death message on observer, got: " + TestCapture.textsFor(alice));

        // Quit message
        TestCapture.clear();
        carol.connection.onDisconnect(new net.minecraft.network.DisconnectionDetails(Component.literal("test")));
        helper.assertTrue(TestCapture.textsFor(alice).stream().anyMatch(s -> s.contains("[-] [Admin] test-mock-player")),
                "expected custom quit message on observer, got: " + TestCapture.textsFor(alice));
        helper.assertTrue(TestCapture.textsFor(alice).stream().noneMatch(s -> s.contains("left the game")),
                "vanilla quit message should be replaced: " + TestCapture.textsFor(alice));

        // Empty format suppresses join/quit/death completely
        writeConfig(j -> {
            JsonObject join = j.getAsJsonObject("join-messages");
            join.addProperty("format", "");
            join.getAsJsonObject("first-join").addProperty("enabled", false);
            j.getAsJsonObject("quit-messages").addProperty("format", "");
            j.getAsJsonObject("death-messages").addProperty("format", "");
        });
        runCmd(helper, alice, "lpc reload", true);

        TestCapture.clear();
        ServerPlayer dave = helper.makeMockServerPlayerInLevel();
        dave.die(helper.getLevel().damageSources().fellOutOfWorld());
        dave.connection.onDisconnect(new net.minecraft.network.DisconnectionDetails(Component.literal("test")));
        helper.assertTrue(TestCapture.textsFor(alice).isEmpty(),
                "expected empty formats to suppress join/death/quit, got: " + TestCapture.textsFor(alice));

        mod.setMetaProvider(null);
        try {
            Files.deleteIfExists(CONFIG);
        } catch (Exception ignored) {
        }
        runCmd(helper, alice, "lpc reload", true);
        helper.succeed();
    }
}
