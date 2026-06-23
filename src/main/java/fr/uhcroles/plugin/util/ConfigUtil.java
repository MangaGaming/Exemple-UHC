package fr.uhcroles.plugin.util;

import fr.uhcroles.plugin.Main;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collections;
import java.util.List;

public final class ConfigUtil {

    private ConfigUtil() {}

    private static org.bukkit.configuration.file.FileConfiguration cfg() {
        return Main.getPlugin().getConfig();
    }

    public static String getString(String path) {
        return cfg().getString(path, "");
    }

    public static String getString(String path, String def) {
        return cfg().getString(path, def);
    }

    public static boolean getBoolean(String path) {
        return cfg().getBoolean(path, false);
    }

    public static boolean getBoolean(String path, boolean def) {
        return cfg().getBoolean(path, def);
    }

    public static int getInt(String path) {
        return cfg().getInt(path, 0);
    }

    public static int getInt(String path, int def) {
        return cfg().getInt(path, def);
    }

    public static double getDouble(String path) {
        return cfg().getDouble(path, 0.0);
    }

    public static double getDouble(String path, double def) {
        return cfg().getDouble(path, def);
    }

    public static long getLong(String path) {
        return cfg().getLong(path, 0L);
    }

    public static long getLong(String path, long def) {
        return cfg().getLong(path, def);
    }

    public static List<String> getStringList(String path) {
        return cfg().getStringList(path);
    }

    public static ConfigurationSection getSection(String path) {
        return cfg().getConfigurationSection(path);
    }

    public static void set(String path, Object value) {
        cfg().set(path, value);
        Main.getPlugin().saveConfig();
    }

    /**
     * Retourne le nom de la partie configuré dans {@code game.name}.
     */
    public static String getGameName() {
        return getString("game.name", "UHC Roles");
    }

    /**
     * Retourne le préfixe de chat avec le nom de la partie.
     */
    public static String getGamePrefix() {
        return "§8[§6" + getGameName() + "§8] §r";
    }
}
