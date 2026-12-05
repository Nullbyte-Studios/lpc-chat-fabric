package de.ayont.lpc.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DurationParserTest {

    @Test
    @DisplayName("parses s/m/h/d suffixes case-insensitively and plain seconds")
    void parse_validDurations() {
        assertEquals(30_000L, DurationParser.parse("30s"));
        assertEquals(600_000L, DurationParser.parse("10m"));
        assertEquals(7_200_000L, DurationParser.parse("2H"));
        assertEquals(86_400_000L, DurationParser.parse("1d"));
        assertEquals(45_000L, DurationParser.parse("45"));
    }

    @Test
    @DisplayName("returns 0 for null, blank, negative, or invalid durations")
    void parse_invalidOrEmpty_returnsZero() {
        assertEquals(0L, DurationParser.parse(null));
        assertEquals(0L, DurationParser.parse("  "));
        assertEquals(-1L, DurationParser.parse("10w"));
        assertEquals(-1L, DurationParser.parse("abc"));
        assertEquals(-1L, DurationParser.parse("-5m"));
    }

    @Test
    void overflowAndZeroAreInvalidNotPermanent() {
        assertEquals(-1L, DurationParser.parse("999999999999999d"));
        assertEquals(-1L, DurationParser.parse("0m"));
        assertEquals(-1L, DurationParser.parse("0"));
    }
}
