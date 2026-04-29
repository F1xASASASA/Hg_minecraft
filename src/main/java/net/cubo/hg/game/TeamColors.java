package net.cubo.hg.game;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.ChatColor;

public final class TeamColors {

    private static final String[] NAMES = {
            "—",
            "Красные",
            "Оранжевые",
            "Жёлтые",
            "Зелёные",
            "Бирюзовые",
            "Синие",
            "Фиолетовые",
            "Розовые"
    };

    private static final String[] KEYS = {
            "—",
            "red",
            "orange",
            "yellow",
            "green",
            "aqua",
            "blue",
            "purple",
            "pink"
    };

    private static final NamedTextColor[] COLORS = {
            NamedTextColor.GRAY,
            NamedTextColor.RED,
            NamedTextColor.GOLD,
            NamedTextColor.YELLOW,
            NamedTextColor.GREEN,
            NamedTextColor.AQUA,
            NamedTextColor.BLUE,
            NamedTextColor.DARK_PURPLE,
            NamedTextColor.LIGHT_PURPLE
    };

    private static final ChatColor[] CHAT = {
            ChatColor.GRAY,
            ChatColor.RED,
            ChatColor.GOLD,
            ChatColor.YELLOW,
            ChatColor.GREEN,
            ChatColor.AQUA,
            ChatColor.BLUE,
            ChatColor.DARK_PURPLE,
            ChatColor.LIGHT_PURPLE
    };

    public static String name(int team) {
        if (team < 0 || team >= NAMES.length) return "?";
        return NAMES[team];
    }

    public static NamedTextColor color(int team) {
        if (team < 0 || team >= COLORS.length) return NamedTextColor.WHITE;
        return COLORS[team];
    }

    public static ChatColor chat(int team) {
        if (team < 0 || team >= CHAT.length) return ChatColor.WHITE;
        return CHAT[team];
    }

    public static String key(int team) {
        if (team < 1 || team >= KEYS.length) return "?";
        return KEYS[team];
    }

    public static int parse(String input) {
        if (input == null) return 0;
        String s = input.toLowerCase().trim();

        try {
            int n = Integer.parseInt(s);
            if (n >= 1 && n <= 8) return n;
        } catch (NumberFormatException ignored) {}

        for (int i = 1; i < KEYS.length; i++) {
            if (KEYS[i].equals(s)) return i;
        }
        return 0;
    }

    public static String[] allKeys() {
        return new String[]{"red", "orange", "yellow", "green", "aqua", "blue", "purple", "pink"};
    }

    private TeamColors() {}
}
