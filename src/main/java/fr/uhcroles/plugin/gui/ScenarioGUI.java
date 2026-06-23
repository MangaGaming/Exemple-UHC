package fr.uhcroles.plugin.gui;

import fr.uhcroles.plugin.util.ConfigUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;

public class ScenarioGUI {

    public static final String TITLE = "§b§lScénarios Actifs";

    public static void open(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, TITLE);
        
        int slot = 0;
        if (ConfigUtil.getSection("scenarios") != null) {
            for (String key : ConfigUtil.getSection("scenarios").getKeys(false)) {
                boolean enabled = ConfigUtil.getBoolean("scenarios." + key + ".enabled", false);
                if (enabled) {
                    String name = ConfigUtil.getString("scenarios." + key + ".name");
                    String desc = ConfigUtil.getString("scenarios." + key + ".description");
                    ItemStack item = new ItemStack(Material.PAPER);
                    ItemMeta meta = item.getItemMeta();
                    meta.setDisplayName(name);
                    meta.setLore(Arrays.asList("§7" + desc));
                    item.setItemMeta(meta);
                    inv.setItem(slot++, item);
                }
            }
        }
        
        player.openInventory(inv);
    }
}
