package de.ayont.lpc.commands;

/**
 * Parses duration strings such as {@code 30s}, {@code 10m}, {@code 2h}, {@code 1d}, or plain
 * seconds into milliseconds.
 */
public final class DurationParser {

    private DurationParser() {
    }

    /**
     * Parses a duration string to milliseconds; returns {@code 0L} (permanent) for blank input and
     * {@code -1L} for invalid, non-positive, or overflowing input.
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
                return seconds > 0 ? Math.multiplyExact(seconds, 1000L) : -1L;
            }
            long amount = Long.parseLong(trimmed.substring(0, trimmed.length() - 1).trim());
            if (amount <= 0) {
                return -1L;
            }
            return switch (Character.toLowerCase(unit)) {
                case 's' -> Math.multiplyExact(amount, 1000L);
                case 'm' -> Math.multiplyExact(amount, 60_000L);
                case 'h' -> Math.multiplyExact(amount, 3_600_000L);
                case 'd' -> Math.multiplyExact(amount, 86_400_000L);
                default -> -1L;
            };
        } catch (NumberFormatException | ArithmeticException invalid) {
            return -1L;
        }
    }
}
