package de.ayont.lpc.commands;

/**
 * Parses duration strings such as {@code 30s}, {@code 10m}, {@code 2h}, {@code 1d}, or plain
 * seconds into milliseconds.
 */
public final class DurationParser {

    private DurationParser() {
    }

    /**
     * Parses a duration string to milliseconds; returns {@code 0L} for blank, negative, or invalid input.
     */
    public static long parse(String input) {
        if (input == null || input.isBlank()) {
            return 0L;
        }
        String trimmed = input.trim();
        char unit = trimmed.charAt(trimmed.length() - 1);
        try {
            if (Character.isDigit(unit)) {
                long seconds = Long.parseLong(trimmed);
                return seconds > 0 ? seconds * 1000L : 0L;
            }
            long amount = Long.parseLong(trimmed.substring(0, trimmed.length() - 1).trim());
            if (amount <= 0) {
                return 0L;
            }
            return switch (Character.toLowerCase(unit)) {
                case 's' -> amount * 1000L;
                case 'm' -> amount * 60_000L;
                case 'h' -> amount * 3_600_000L;
                case 'd' -> amount * 86_400_000L;
                default -> 0L;
            };
        } catch (NumberFormatException invalid) {
            return 0L;
        }
    }
}
