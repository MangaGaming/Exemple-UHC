package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.ConfigUtil;
import fr.uhcroles.plugin.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;

/**
 * Gère les presets de configuration UHC.
 * Un preset est une config complète (taille bordure, périodes, roles, scénarios, meetup)
 * qui peut être chargée en un clic depuis le menu admin ou via /uhc preset load <nom>.
 */
public class PresetManager {

    private static final File PRESETS_DIR = new File(Main.getPlugin().getDataFolder(), "presets");

    /**
     * Initialise le dossier des presets et crée les presets par défaut s'ils n'existent pas.
     */
    public static void init() {
        if (!PRESETS_DIR.exists()) {
            PRESETS_DIR.mkdirs();
        }
        // Créer les presets par défaut si aucun preset n'existe
        if (PRESETS_DIR.listFiles((dir, name) -> name.endsWith(".yml")).length == 0) {
            createDefaultPresets();
        }
    }

    /**
     * Crée les 3 presets par défaut : classic, meetup, mafia-invasion.
     */
    private static void createDefaultPresets() {
        createPreset("classic", Arrays.asList(
            "# Preset: UHC Classic",
            "# Une partie UHC standard avec role, minage puis PvP.",
            "",
            "game:",
            "  min-players: 4",
            "  max-players: 40",
            "  episode-length-minutes: 20",
            "  grace-period-seconds: 1200",
            "  border:",
            "    initial-size: 2000",
            "    final-size: 100",
            "    shrink-start-episode: 4",
            "    shrink-speed: 50",
            "",
            "meetup:",
            "  enabled: false",
            "  role-reveal-delay-seconds: 30",
            "  radius: 50",
            "",
            "starting-kit:",
            "  enabled: true",
            "  items:",
            "    - \"STONE_SWORD:1:0\"",
            "    - \"STONE_PICKAXE:1:0\"",
            "    - \"STONE_AXE:1:0\"",
            "    - \"COOKED_BEEF:32:0\""
        ));

        createPreset("meetup", Arrays.asList(
            "# Preset: UHC Meetup",
            "# Partie rapide avec équipement direct et bordure serrée.",
            "",
            "game:",
            "  min-players: 2",
            "  max-players: 40",
            "  episode-length-minutes: 10",
            "  grace-period-seconds: 60",
            "  border:",
            "    initial-size: 300",
            "    final-size: 50",
            "    shrink-start-episode: 1",
            "    shrink-speed: 100",
            "",
            "meetup:",
            "  enabled: true",
            "  role-reveal-delay-seconds: 10",
            "  radius: 50",
            "",
            "starting-kit:",
            "  enabled: false",
            "  items: []"
        ));

        createPreset("mafia-invasion", Arrays.asList(
            "# Preset: Mafia Invasion",
            "# Les roles de la Mafia sont boostés, les villageois en sous-nombre.",
            "",
            "game:",
            "  min-players: 8",
            "  max-players: 30",
            "  episode-length-minutes: 15",
            "  grace-period-seconds: 600",
            "  border:",
            "    initial-size: 1500",
            "    final-size: 100",
            "    shrink-start-episode: 3",
            "    shrink-speed: 60",
            "",
            "meetup:",
            "  enabled: false",
            "  role-reveal-delay-seconds: 30",
            "  radius: 50",
            "  starting-gear:",
            "    - \"IRON_HELMET:1:0:prot2\"",
            "    - \"DIAMOND_CHESTPLATE:1:0:prot2\"",
            "",
            "camps:",
            "  mafia:",
            "    min-players: 4",
            "    max-players: 8",
            "    win-condition: majority",
            "  village:",
            "    min-players: 3",
            "    max-players: 20",
            "    win-condition: last-remaining",
            "",
            "starting-kit:",
            "  enabled: true",
            "  items:",
            "    - \"STONE_SWORD:1:0\"",
            "    - \"STONE_PICKAXE:1:0\"",
            "    - \"COOKED_BEEF:16:0\""
        ));
    }

    /**
     * Écrit un fichier preset depuis une liste de lignes.
     */
    private static void createPreset(String name, List<String> lines) {
        File file = new File(PRESETS_DIR, name + ".yml");
        if (file.exists()) return;
        try {
            file.createNewFile();
            java.io.FileWriter fw = new java.io.FileWriter(file);
            for (String line : lines) {
                fw.write(line + "\n");
            }
            fw.close();
            Main.getPlugin().getLogger().info("Preset créé: " + name + ".yml");
        } catch (IOException e) {
            Main.getPlugin().getLogger().log(Level.WARNING, "Impossible de créer le preset " + name, e);
        }
    }

    /**
     * Liste tous les presets disponibles (sans l'extension .yml).
     */
    public static String[] listPresets() {
        File[] files = PRESETS_DIR.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) return new String[0];
        String[] names = new String[files.length];
        for (int i = 0; i < files.length; i++) {
            String name = files[i].getName();
            names[i] = name.substring(0, name.length() - 4);
        }
        return names;
    }

    /**
     * Charge un preset et applique TOUTES ses valeurs à la config en mémoire.
     * Les valeurs du preset écrasent celles du config.yml.
     * @param presetName Nom du preset (sans extension)
     * @return true si le chargement a réussi
     */
    public static boolean loadPreset(String presetName) {
        File file = new File(PRESETS_DIR, presetName + ".yml");
        if (!file.exists()) return false;

        YamlConfiguration presetConfig = YamlConfiguration.loadConfiguration(file);

        // Copier toutes les valeurs du preset dans la config principale
        for (String key : presetConfig.getKeys(true)) {
            if (!presetConfig.isConfigurationSection(key)) {
                Main.getPlugin().getConfig().set(key, presetConfig.get(key));
            }
        }

        Main.getPlugin().saveConfig();
        Main.getPlugin().reloadConfig();

        // Recharger les roles, camps et modérateurs depuis la config mise à jour
        fr.uhcroles.plugin.role.Camp.loadFromConfig(ConfigUtil.getSection("camps"));
        fr.uhcroles.plugin.role.Role.clearOverrides();
        fr.uhcroles.plugin.role.Role.loadFromConfig(ConfigUtil.getSection("roles"));

        // Recharger la liste des modérateurs
        Main.getPlugin().getModeratorManager().loadFromConfig();

        Main.getPlugin().getLogger().info("Preset '" + presetName + "' chargé avec succès !");
        return true;
    }

    /**
     * Sauvegarde la configuration actuelle comme un nouveau preset.
     */
    public static boolean savePreset(String presetName) {
        File file = new File(PRESETS_DIR, presetName + ".yml");
        try {
            // Extraire uniquement les sections pertinentes
            YamlConfiguration preset = new YamlConfiguration();

            // Game settings
            preset.set("game.min-players", ConfigUtil.getInt("game.min-players"));
            preset.set("game.max-players", ConfigUtil.getInt("game.max-players"));
            preset.set("game.episode-length-minutes", ConfigUtil.getInt("game.episode-length-minutes"));
            preset.set("game.grace-period-seconds", ConfigUtil.getInt("game.grace-period-seconds"));
            preset.set("game.border.initial-size", ConfigUtil.getDouble("game.border.initial-size"));
            preset.set("game.border.final-size", ConfigUtil.getDouble("game.border.final-size"));
            preset.set("game.border.shrink-start-episode", ConfigUtil.getInt("game.border.shrink-start-episode"));
            preset.set("game.border.shrink-speed", ConfigUtil.getDouble("game.border.shrink-speed"));
            preset.set("meetup.enabled", ConfigUtil.getBoolean("meetup.enabled"));
            preset.set("meetup.role-reveal-delay-seconds", ConfigUtil.getInt("meetup.role-reveal-delay-seconds"));
            preset.set("meetup.radius", ConfigUtil.getInt("meetup.radius"));

            // Starting kit
            preset.set("starting-kit.enabled", ConfigUtil.getBoolean("starting-kit.enabled"));
            preset.set("starting-kit.items", ConfigUtil.getStringList("starting-kit.items"));

            preset.save(file);
            return true;
        } catch (IOException e) {
            Main.getPlugin().getLogger().log(Level.WARNING, "Impossible de sauvegarder le preset " + presetName, e);
            return false;
        }
    }

    /**
     * Affiche la liste des presets à un joueur dans le chat.
     */
    public static void sendPresetList(Player player) {
        String[] presets = listPresets();
        if (presets.length == 0) {
            player.sendMessage("§cAucun preset disponible.");
            return;
        }
        player.sendMessage("§6§lPresets disponibles:");
        for (String p : presets) {
            player.sendMessage(" §7- §e" + p + " §7(/uhc preset load " + p + ")");
        }
    }
}
