package fr.uhcroles.plugin.role;

import org.bukkit.ChatColor;
import org.bukkit.configuration.ConfigurationSection;

import java.util.*;

public class Camp {

    private final String key;
    private final String displayName;
    private final ChatColor color;
    private final boolean hasAllies;
    private final int minPlayers;
    private final int maxPlayers;
    private final String winCondition;

    private static final Map<String, Camp> registry = new LinkedHashMap<>();

    public Camp(String key, String displayName, ChatColor color, boolean hasAllies,
                int minPlayers, int maxPlayers, String winCondition) {
        this.key = key;
        this.displayName = displayName;
        this.color = color;
        this.hasAllies = hasAllies;
        this.minPlayers = minPlayers;
        this.maxPlayers = maxPlayers;
        this.winCondition = winCondition;
    }

    public static void loadFromConfig(ConfigurationSection section) {
        registry.clear();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection cs = section.getConfigurationSection(key);
                if (cs == null) continue;
                String name = cs.getString("display-name", key);
                ChatColor color = parseColor(cs.getString("color", "WHITE"));
                boolean allies = cs.getBoolean("has-allies", true);
                int min = cs.getInt("min-players", 1);
                int max = cs.getInt("max-players", 99);
                String win = cs.getString("win-condition", "last-remaining");
                registry.put(key, new Camp(key, name, color, allies, min, max, win));
            }
        }
        // Fallback aux 3 camps par défaut si la config est vide ou absente
        if (registry.isEmpty()) {
            loadDefaultCamps();
        }
    }

    /**
     * Charge les 3 camps par défaut (village, mafia, independant) avec leurs
     * valeurs fixes — la config ne permet plus de les modifier car ce sont
     * des piliers du jeu UHC Roles.
     */
    public static void loadDefaultCamps() {
        registry.clear();
        registry.put("village", new Camp("village", "§aVillageois", ChatColor.GREEN,
                true, 3, 99, "last-remaining"));
        registry.put("mafia", new Camp("mafia", "§cMafia", ChatColor.DARK_RED,
                true, 2, 4, "majority"));
        registry.put("independant", new Camp("independant", "§5Indépendant", ChatColor.DARK_PURPLE,
                false, 1, 1, "last-alive"));
    }

    private static ChatColor parseColor(String name) {
        try {
            return ChatColor.valueOf(name.toUpperCase());
        } catch (Exception e) {
            return ChatColor.WHITE;
        }
    }

    public static Camp get(String key) { return registry.get(key); }
    public static Map<String, Camp> getAll() { return Collections.unmodifiableMap(registry); }

    // Getters
    public String getKey() { return key; }
    public String getDisplayName() { return displayName; }
    public ChatColor getColor() { return color; }
    public boolean hasAllies() { return hasAllies; }
    public int getMinPlayers() { return minPlayers; }
    public int getMaxPlayers() { return maxPlayers; }
    public String getWinCondition() { return winCondition; }
}
