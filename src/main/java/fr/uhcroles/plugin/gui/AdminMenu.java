package fr.uhcroles.plugin.gui;

import fr.uhcroles.plugin.util.ConfigUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/**
 * Menus d'administration du plugin UHC Roles.
 * Menu principal épuré : 6 items de navigation au lieu de 9.
 * Sous-menus fusionnés : Paramètres (Bordure+Settings), Staff (Mod+Host).
 */
public final class AdminMenu {

    // ── Titres des inventaires ──
    public static final String MAIN_TITLE       = "§aConfiguration";
    public static final String SETTINGS_TITLE   = "§aParamètres";
    public static final String SCENARIOS_TITLE  = "§aGérer les Scénarios";
    public static final String ROLES_TITLE      = "§aConfigurer les Roles";
    public static final String STAFF_TITLE      = "§9Gérer le Staff";

    private AdminMenu() {}

    /**
     * Ordre d'affichage des scénarios dans le menu GUI.
     */
    public static final Map<String, Material> SCENARIO_ICONS = new LinkedHashMap<>();
    static {
        SCENARIO_ICONS.put("cutclean", Material.IRON_INGOT);
        SCENARIO_ICONS.put("timber", Material.LOG);
        SCENARIO_ICONS.put("hasteyboys", Material.DIAMOND_PICKAXE);
        SCENARIO_ICONS.put("tripleores", Material.DIAMOND_ORE);
        SCENARIO_ICONS.put("nightvision", Material.EYE_OF_ENDER);
        SCENARIO_ICONS.put("bowless", Material.BOW);
        SCENARIO_ICONS.put("xpboost", Material.EXP_BOTTLE);
    }

    // ================================================================
    //  MAIN MENU (54 slots — épuré)
    // ================================================================

    public static void openMainMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, MAIN_TITLE);

        // ── Décoration ──
        // Ligne 1
        inv.setItem(0, AdminItemUtils.getBlueGlassItem());
        inv.setItem(1, AdminItemUtils.getBlueGlassItem());
        inv.setItem(7, AdminItemUtils.getBlueGlassItem());
        inv.setItem(8, AdminItemUtils.getBlueGlassItem());
        // Ligne 2
        inv.setItem(9, AdminItemUtils.getBlueGlassItem());
        inv.setItem(17, AdminItemUtils.getBlueGlassItem());
        // Ligne 5
        inv.setItem(36, AdminItemUtils.getBlueGlassItem());
        inv.setItem(44, AdminItemUtils.getBlueGlassItem());
        // Ligne 6
        inv.setItem(45, AdminItemUtils.getBlueGlassItem());
        inv.setItem(46, AdminItemUtils.getBlueGlassItem());
        inv.setItem(52, AdminItemUtils.getBlueGlassItem());
        inv.setItem(53, AdminItemUtils.getBlueGlassItem());

        // Aqua glass autour du titre et du bouton meetup
        inv.setItem(3, AdminItemUtils.getAquaGlassItem());
        inv.setItem(5, AdminItemUtils.getAquaGlassItem());
        inv.setItem(48, AdminItemUtils.getAquaGlassItem());
        inv.setItem(50, AdminItemUtils.getAquaGlassItem());

        // ── Items de navigation (6 items au lieu de 9) ──
        inv.setItem(4, AdminItemUtils.getUhcHead());                          // Titre UHC
        inv.setItem(13, AdminItemUtils.getSettingsItem());                    // Paramètres (Bordure+Settings)
        inv.setItem(22, AdminItemUtils.getStartItem());                       // Lancer
        inv.setItem(31, AdminItemUtils.getMdjItem());                         // Mode de jeu (roles)
        inv.setItem(40, AdminItemUtils.getScenarioItem());                    // Scénario
        inv.setItem(41, AdminItemUtils.getStaffItem());                       // Staff (Mod+Host)
        inv.setItem(49, AdminItemUtils.getMeetupItem());                      // Meetup

        player.openInventory(inv);
    }

    // ================================================================
    //  SETTINGS FUSIONNÉ (27 slots — Bordure + Paramètres + Map Gen)
    // ================================================================

    public static void openSettingsMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, SETTINGS_TITLE);

        // Ligne 1 : Bordure
        inv.setItem(4, AdminItemUtils.createLabelItem(Material.STAINED_GLASS_PANE, "§9§l── Bordure ──", (short) 11));
        inv.setItem(10, numberItem(Material.DIAMOND, "§eTaille Initiale", "game.border.initial-size", "Taille de départ de la bordure en blocs"));
        inv.setItem(11, numberItem(Material.REDSTONE, "§eTaille Finale", "game.border.final-size", "Taille finale après rétrécissement"));
        inv.setItem(12, numberItem(Material.COMPASS, "§eTimer (épisode)", "game.border.shrink-start-episode", "Épisode où la bordure commence à rétrécir"));
        inv.setItem(14, numberItem(Material.FEATHER, "§eVitesse Bordure", "game.border.shrink-speed", "Vitesse de rétrécissement (blocs/seconde)"));

        // Ligne 2 : Partie
        inv.setItem(22, AdminItemUtils.createLabelItem(Material.STAINED_GLASS_PANE, "§e§l── Partie ──", (short) 5));
        inv.setItem(27, numberItem(Material.IRON_INGOT, "§eJoueurs Minimum", "game.min-players", "Nombre minimum de joueurs pour lancer"));
        inv.setItem(28, numberItem(Material.GOLD_NUGGET, "§eJoueurs Maximum", "game.max-players", "Nombre maximum de joueurs"));
        inv.setItem(29, numberItem(Material.GOLDEN_APPLE, "§eInvincibilité (secondes)", "game.invincibility-seconds", "Durée de l'invincibilité au début (pas de dégâts)"));
        inv.setItem(30, numberItem(Material.WATCH, "§ePériode de minage (secondes)", "game.grace-period-seconds", "Durée avant l'activation du PvP"));
        inv.setItem(31, numberItem(Material.PAPER, "§eÉpisodes (minutes)", "game.episode-length-minutes", "Durée d'un épisode en minutes"));

        // Ligne 3 : Map Gen
        inv.setItem(37, AdminItemUtils.createLabelItem(Material.STAINED_GLASS_PANE, "§2§l── Map ──", (short) 5));
        inv.setItem(38, mapGenOreItem());
        inv.setItem(39, mapGenOceanItem());
        inv.setItem(40, mapGenDesertItem());
        inv.setItem(41, mapGenRadiusItem());

        // Ligne 6 : Générer + Retour
        inv.setItem(49, mapGenButton());
        inv.setItem(53, backItem());

        player.openInventory(inv);
    }

    // ================================================================
    //  STAFF FUSIONNÉ (54 slots — Mod + Host)
    // ================================================================

    public static void openStaffMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, STAFF_TITLE);

        // Ligne 1 : Header
        inv.setItem(4, AdminItemUtils.createLabelItem(Material.STAINED_GLASS_PANE, "§9§l── Modérateurs ──", (short) 11));
        inv.setItem(13, AdminItemUtils.createLabelItem(Material.STAINED_GLASS_PANE, "§d§l── Hosts ──", (short) 10));

        List<String> mods = ConfigUtil.getStringList("moderation.moderators");
        List<String> hosts = ConfigUtil.getStringList("hosts");
        Player[] online = Bukkit.getOnlinePlayers().toArray(new Player[0]);

        // Modérateurs : slots 2-7 (rangée 1)
        for (int i = 0; i < Math.min(online.length, 6); i++) {
            inv.setItem(2 + i, createStaffHead(online[i], mods.contains(online[i].getName()), true));
        }

        // Hosts : slots 11-16 (rangée 2)
        for (int i = 0; i < Math.min(online.length, 6); i++) {
            inv.setItem(11 + i, createStaffHead(online[i], hosts.contains(online[i].getName()), false));
        }

        inv.setItem(53, backItem());
        player.openInventory(inv);
    }

    // ================================================================
    //  SCENARIOS (27 slots)
    // ================================================================

    public static void openScenariosMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, SCENARIOS_TITLE);

        // ── Décoration ──
        for (int i = 0; i < 9; i++) {
            inv.setItem(i, AdminItemUtils.getBlueGlassItem());
        }

        int slot = 9;
        for (Map.Entry<String, Material> entry : SCENARIO_ICONS.entrySet()) {
            if (slot > 25) break;
            String path = "scenarios." + entry.getKey() + ".";
            boolean enabled = ConfigUtil.getBoolean(path + "enabled", false);
            String name = ConfigUtil.getString(path + "name", entry.getKey());
            String desc = ConfigUtil.getString(path + "description", "");
            inv.setItem(slot, createScenarioItem(entry.getValue(), entry.getKey(),
                    enabled, name, desc));
            slot++;
        }
        for (int i = slot; i < 26; i++) {
            inv.setItem(i, AdminItemUtils.getBlueGlassItem());
        }
        inv.setItem(26, backItem());
        player.openInventory(inv);
    }

    // ================================================================
    //  ROLES (18 slots)
    // ================================================================

    public static void openRolesMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 18, ROLES_TITLE);
        int slot = 0;
        for (Map.Entry<String, fr.uhcroles.plugin.role.Role> entry :
                fr.uhcroles.plugin.role.Role.getAll().entrySet()) {
            if (slot >= 17) break;
            inv.setItem(slot, createRoleItem(entry.getKey(), entry.getValue()));
            slot++;
        }
        inv.setItem(17, backItem());
        player.openInventory(inv);
    }

    // ================================================================
    //  ITEM BUILDERS
    // ================================================================

    private static ItemStack createScenarioItem(Material icon, String key,
                                                 boolean enabled, String name, String desc) {
        short data = enabled ? (short) 5 : (short) 14;
        ItemStack item = new ItemStack(Material.STAINED_GLASS_PANE, 1, data);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName((enabled ? "§a✓ " : "§c✗ ") + name);
        meta.setLore(Arrays.asList(
                "§7" + desc,
                "",
                "§7État: " + (enabled ? "§aActivé" : "§cDésactivé"),
                "",
                "§e► Clic: §7activer / désactiver"
        ));
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack createRoleItem(String roleKey, fr.uhcroles.plugin.role.Role role) {
        fr.uhcroles.plugin.role.Camp camp = fr.uhcroles.plugin.role.Camp.get(role.getCampKey());
        String campName = camp != null ? camp.getDisplayName() : role.getCampKey();

        boolean enabled = role.isEnabled();
        short data = enabled ? (short) 5 : (short) 14;
        ItemStack item = new ItemStack(Material.STAINED_GLASS_PANE, 1, data);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName((enabled ? "§a" : "§c") + role.getDisplayName());
        meta.setLore(Arrays.asList(
                "§7Camp: " + campName,
                enabled ? "§a✓ Activé" : "§c✗ Désactivé",
                "",
                "§e► Clic: §7activer / désactiver"
        ));
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack numberItem(Material icon, String label, String path, String description) {
        int value = ConfigUtil.getInt(path, 0);
        ItemStack item = new ItemStack(icon);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§e" + label + ": §f" + value);
        List<String> lore = new ArrayList<>();
        if (description != null && !description.isEmpty()) {
            lore.add("§7" + description);
            lore.add("");
        }
        lore.add("§7Valeur actuelle: §f" + value);
        lore.add("");
        lore.add("§e► Clic: §7+1  |  §eShift+clic: §7-1");
        meta.setLore(lore);
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack mapGenOreItem() {
        int oreBoost = ConfigUtil.getInt("map.ore-boost-percentage", 100);
        ItemStack item = new ItemStack(Material.DIAMOND_ORE);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§eBoost Minerai: §f" + oreBoost + "%");
        meta.setLore(Arrays.asList(
            "§7Pourcentage de minerai supplémentaire",
            "",
            "§e► Clic: §7modifier"
        ));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack mapGenOceanItem() {
        boolean replaceOceans = ConfigUtil.getBoolean("world.replace-oceans", false);
        short data = replaceOceans ? (short) 5 : (short) 14;
        ItemStack item = new ItemStack(Material.STAINED_GLASS_PANE, 1, data);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(replaceOceans ? "§a✓ Océans désactivés" : "§c✗ Océans activés");
        meta.setLore(Arrays.asList(
            "§7Remplacer les océans par des forêts",
            "",
            "§e► Clic: §7activer / désactiver"
        ));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack mapGenDesertItem() {
        boolean replaceDeserts = ConfigUtil.getBoolean("world.replace-deserts", false);
        short data = replaceDeserts ? (short) 5 : (short) 14;
        ItemStack item = new ItemStack(Material.STAINED_GLASS_PANE, 1, data);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(replaceDeserts ? "§a✓ Déserts désactivés" : "§c✗ Déserts activés");
        meta.setLore(Arrays.asList(
            "§7Remplacer les déserts par des forêts",
            "",
            "§e► Clic: §7activer / désactiver"
        ));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack mapGenRadiusItem() {
        int centerRadius = ConfigUtil.getInt("world.game.center-radius", 300);
        ItemStack item = new ItemStack(Material.GRASS);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§eRayon Biome Central: §f" + centerRadius + " blocs");
        meta.setLore(Arrays.asList(
            "§7Rayon du biome ROOFED_FOREST au spawn",
            "",
            "§e► Clic: §7modifier"
        ));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack mapGenButton() {
        ItemStack item = new ItemStack(Material.BEDROCK);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§c§lGÉNÉRER LA MAP");
        meta.setLore(Arrays.asList(
            "§7Supprime et régénère le monde UHC",
            "",
            "§c► Attention: §7Irréversible !"
        ));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack createStaffHead(Player target, boolean active, boolean isMod) {
        ItemStack head = new ItemStack(Material.SKULL_ITEM, 1, (short) 3);
        ItemMeta meta = head.getItemMeta();
        meta.setDisplayName("§e" + target.getName());
        List<String> lore = new ArrayList<>();
        if (active) {
            lore.add(isMod ? "§a✓ Modérateur" : "§a✓ Host");
        } else {
            lore.add(isMod ? "§cPas mod" : "§cPas host");
        }
        lore.add("");
        lore.add("§e► Clic: §7basculer");
        meta.setLore(lore);
        head.setItemMeta(meta);
        return head;
    }

    public static ItemStack backItem() {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§7◄ Retour");
        meta.setLore(Arrays.asList("§7Revenir au menu précédent"));
        item.setItemMeta(meta);
        return item;
    }

    // ================================================================
    //  NAVIGATION HELPER
    // ================================================================

    public static void openByTitle(Player player, String title) {
        if (title.equals(SETTINGS_TITLE)) {
            openSettingsMenu(player);
        } else if (title.equals(SCENARIOS_TITLE)) {
            openScenariosMenu(player);
        } else if (title.equals(ROLES_TITLE)) {
            openRolesMenu(player);
        } else if (title.equals(STAFF_TITLE)) {
            openStaffMenu(player);
        }
    }
}
