package de.ayont.lpc.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MentionServiceTest {

    private static final String FORMAT = "<gold>@<name></gold>";

    @Test
    @DisplayName("highlights a mentioned online name case-insensitively and reports canonical match")
    void highlight_matchesAndStyles() {
        MentionService.Result result = MentionService.highlight(
                Component.text("hey notch how are you"), Set.of("Notch"), false, FORMAT, 5);
        assertEquals(Set.of("Notch"), result.mentioned());
        String serialized = MiniMessage.miniMessage().serialize(result.message());
        assertTrue(serialized.contains("<gold>@Notch</gold>"), "got: " + serialized);
    }

    @Test
    @DisplayName("does not match names that are not online")
    void highlight_unknownName_noMatch() {
        MentionService.Result result = MentionService.highlight(
                Component.text("hey Steve"), Set.of("Notch"), false, FORMAT, 5);
        assertTrue(result.mentioned().isEmpty());
    }

    @Test
    @DisplayName("respects the require-@ setting")
    void highlight_requireAt() {
        MentionService.Result without = MentionService.highlight(
                Component.text("hey Notch"), Set.of("Notch"), true, FORMAT, 5);
        assertTrue(without.mentioned().isEmpty(), "plain name should not match when @ required");

        MentionService.Result with = MentionService.highlight(
                Component.text("hey @Notch"), Set.of("Notch"), true, FORMAT, 5);
        assertEquals(Set.of("Notch"), with.mentioned());
    }

    @Test
    @DisplayName("caps the number of highlighted mentions")
    void highlight_maxMentions() {
        MentionService.Result result = MentionService.highlight(
                Component.text("Notch Alex Steve"), Set.of("Notch", "Alex", "Steve"), false, FORMAT, 1);
        assertEquals(1, result.mentioned().size());
    }

    @Test
    @DisplayName("does not highlight when disabled")
    void highlight_disabled_noMatch() {
        MentionService service = new MentionService(false, false, FORMAT, 5, "", "", 1.0f, 1.0f);
        MentionService.Result result = service.highlight(Component.text("hey Notch"), Set.of("Notch"));
        assertTrue(result.mentioned().isEmpty());
    }
}
