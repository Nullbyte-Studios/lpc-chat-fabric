package de.ayont.lpc.update;

/**
 * Pure version comparison helpers, supporting both dotted semver and {@code <semver>-fabric.<n>+<mc>}.
 */
public final class Versions {

    private Versions() {
    }

    /**
     * Returns {@code true} if {@code latest} is strictly newer than {@code current}.
     * Build metadata after {@code +} (e.g. {@code +26.3}) is ignored when comparing.
     */
    public static boolean isNewer(String latest, String current) {
        int[] a = parse(latest);
        int[] b = parse(current);
        int length = Math.max(a.length, b.length);
        for (int i = 0; i < length; i++) {
            int x = i < a.length ? a[i] : 0;
            int y = i < b.length ? b[i] : 0;
            if (x != y) {
                return x > y;
            }
        }
        return false;
    }

    private static int[] parse(String version) {
        if (version == null || version.isBlank()) {
            return new int[0];
        }
        int plus = version.indexOf('+');
        String core = plus >= 0 ? version.substring(0, plus) : version;
        String[] parts = core.split("[^0-9]+");
        int[] numbers = new int[parts.length];
        int count = 0;
        for (String part : parts) {
            if (!part.isEmpty()) {
                numbers[count++] = Integer.parseInt(part);
            }
        }
        int[] trimmed = new int[count];
        System.arraycopy(numbers, 0, trimmed, 0, count);
        return trimmed;
    }
}
