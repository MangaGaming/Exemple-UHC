package fr.uhcroles.plugin.gui;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Menu de sélection de couleur pour annoter un joueur cible.
 * Chaque joueur choisit une couleur qui s'applique dans SA propre vue.
 */
public class ColorMenu {

    public static final String TITLE = "§8§lChoisir une couleur";

    /** Couleurs proposées dans le menu (nom d'affichage -> ChatColor + laine correspondante) */
    private static final Map<String, ChatColor> COLOR_OPTIONS = new LinkedHashMap<>();
    static {
        COLOR_OPTIONS.put("§cRouge", ChatColor.RED);
        COLOR_OPTIONS.put("§4Rouge foncé", ChatColor.DARK_RED);
        COLOR_OPTIONS.put("§6Orange", ChatColor.GOLD);
        COLOR_OPTIONS.put("§eJaune", ChatColor.YELLOW);
        COLOR_OPTIONS.put("§aVert", ChatColor.GREEN);
        COLOR_OPTIONS.put("§2Vert foncé", ChatColor.DARK_GREEN);
        COLOR_OPTIONS.put("§3Bleu foncé", ChatColor.DARK_BLUE);
        COLOR_OPTIONS.put("§9Bleu", ChatColor.BLUE);
        COLOR_OPTIONS.put("§bCyan", ChatColor.AQUA);
        COLOR_OPTIONS.put("§3Turquoise", ChatColor.DARK_AQUA);
        COLOR_OPTIONS.put("§5Violet", ChatColor.DARK_PURPLE);
        COLOR_OPTIONS.put("§dRose", ChatColor.LIGHT_PURPLE);
        COLOR_OPTIONS.put("§7Gris foncé", ChatColor.DARK_GRAY);
        COLOR_OPTIONS.put("§8Gris", ChatColor.GRAY);
        COLOR_OPTIONS.put("§fBlanc", ChatColor.WHITE);
    }

    private ColorMenu() {}

    /**
     * Ouvre le menu de sélection de couleur pour le joueur, ciblant un autre joueur.
     */
    public static void open(Player viewer, UUID targetUUID) {
        int size = ((COLOR_OPTIONS.size() / 9) + 1) * 9;
        Inventory inv = Bukkit.createInventory(null, size, TITLE);
        int slot = 0;

        for (Map.Entry<String, ChatColor> entry : COLOR_OPTIONS.entrySet()) {
            inv.setItem(slot, createColorItem(entry.getKey(), entry.getValue()));
            slot++;
        }

        // Option "reset" (aucune couleur)
        ItemStack resetItem = new ItemStack(Material.BARRIER);
        ItemMeta resetMeta = resetItem.getItemMeta();
        resetMeta.setDisplayName("§c§lAucune couleur");
        resetMeta.setLore(Arrays.asList("§7Supprime la couleur", "§7de ce joueur"));
        resetItem.setItemMeta(resetMeta);
        inv.setItem(slot, resetItem);

        // Store target UUID in the inventory title metadata
        viewer.setMetadata("color_target", new org.bukkit.metadata.FixedMetadataValue(
                fr.uhcroles.plugin.Main.getPlugin(), targetUUID.toString()));

        viewer.openInventory(inv);
    }

    private static ItemStack createColorItem(String displayName, ChatColor color) {
        // Map ChatColor to wool data value
        short woolData = getWoolData(color);
        ItemStack item = new ItemStack(Material.WOOL, 1, woolData);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(displayName);
        meta.setLore(Arrays.asList("§7Clic pour appliquer cette couleur"));
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Correspondance ChatColor -> wool damage value (1.8)
     */
    private static short getWoolData(ChatColor color) {
        switch (color) {
            case RED: return 14;      // RED
            case DARK_RED: return 14; // RED (pas de rouge vraiment foncé en laine)
            case GOLD: return 1;      // ORANGE
            case YELLOW: return 4;    // YELLOW
            case GREEN: return 5;     // LIME
            case DARK_GREEN: return 13; // GREEN
            case DARK_BLUE: return 11;  // BLUE
            case BLUE: return 3;        // LIGHT_BLUE / CYAN
            case AQUA: return 3;        // LIGHT_BLUE
            case DARK_AQUA: return 9;   // CYAN
            case DARK_PURPLE: return 10; // PURPLE
            case LIGHT_PURPLE: return 2; // MAGENTA / PINK
            case DARK_GRAY: return 8;    // GRAY (light gray)
            case GRAY: return 7;         // LIGHT_GRAY (gray in 1.8 naming)
            case WHITE: return 0;        // WHITE
            default: return 0;
        }
    }
}
