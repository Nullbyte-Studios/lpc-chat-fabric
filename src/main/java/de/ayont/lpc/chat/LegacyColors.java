package de.ayont.lpc.chat;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Converts legacy Minecraft color/format codes ({@code &a}, {@code §a}) to MiniMessage tags.
 */
public final class LegacyColors {

    public static final Map<String, String> LEGACY_TO_MINIMESSAGE;

    private static final Pattern LEGACY_CODE = Pattern.compile("&([0-9A-Fa-fK-ORk-or])");

    static {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("&0", "<black>");
        map.put("&1", "<dark_blue>");
        map.put("&2", "<dark_green>");
        map.put("&3", "<dark_aqua>");
        map.put("&4", "<dark_red>");
        map.put("&5", "<dark_purple>");
        map.put("&6", "<gold>");
        map.put("&7", "<gray>");
        map.put("&8", "<dark_gray>");
        map.put("&9", "<blue>");
        map.put("&a", "<green>");
        map.put("&b", "<aqua>");
        map.put("&c", "<red>");
        map.put("&d", "<light_purple>");
        map.put("&e", "<yellow>");
        map.put("&f", "<white>");
        map.put("&l", "<bold>");
        map.put("&o", "<italic>");
        map.put("&n", "<underlined>");
        map.put("&m", "<strikethrough>");
        map.put("&k", "<obfuscated>");
        map.put("&r", "<reset>");
        LEGACY_TO_MINIMESSAGE = Map.copyOf(map);
    }

    private LegacyColors() {
    }

    /**
     * Converts legacy color/format codes ({@code &} or {@code §}, any case) to MiniMessage tags.
     */
    public static String toMiniMessage(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String out = input.replace('§', '&');
        out = LEGACY_CODE.matcher(out).replaceAll(match -> "&" + match.group(1).toLowerCase(Locale.ROOT));
        for (Map.Entry<String, String> entry : LEGACY_TO_MINIMESSAGE.entrySet()) {
            out = out.replace(entry.getKey(), entry.getValue());
        }
        return out;
    }
}
