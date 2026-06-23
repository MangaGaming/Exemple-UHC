package fr.uhcroles.plugin.listener.divers;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.ConfigUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;

public class PlayerInteractListener implements Listener {

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player player = e.getPlayer();
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getItem() == null) return;

        // Admin star
        boolean isHost = ConfigUtil.getStringList("hosts").contains(player.getName());
        if (e.getItem().getType() == Material.NETHER_STAR && (player.isOp() || isHost)) {
            if (e.getItem().getItemMeta() != null
                    && e.getItem().getItemMeta().getDisplayName() != null
                    && e.getItem().getItemMeta().getDisplayName().contains("Menu Admin")) {
                e.setCancelled(true);
                fr.uhcroles.plugin.gui.AdminMenu.openMainMenu(player);
                return;
            }
        }

        // Scenario Item
        if (e.getItem().getType() == Material.PAPER) {
            if (e.getItem().getItemMeta() != null && "§b§lScénarios Actifs".equals(e.getItem().getItemMeta().getDisplayName())) {
                e.setCancelled(true);
                fr.uhcroles.plugin.gui.ScenarioGUI.open(player);
                return;
            }
        }
        
        // Role Book
        if (e.getItem().getType() == Material.ENCHANTED_BOOK) {
            if (e.getItem().getItemMeta() != null && "§6§lVotre Role".equals(e.getItem().getItemMeta().getDisplayName())) {
                e.setCancelled(true);
                fr.uhcroles.plugin.gui.RoleGUI.open(player);
                return;
            }
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player player = (Player) e.getWhoClicked();

        // Compass spectator GUI — teleport on click
        if (e.getView().getTitle().equals("§7§lSpectateurs — Joueurs")) {
            e.setCancelled(true);
            if (e.getCurrentItem() == null) return;
            if (e.getCurrentItem().getType() == Material.SKULL_ITEM) {
                org.bukkit.inventory.meta.SkullMeta meta = (org.bukkit.inventory.meta.SkullMeta) e.getCurrentItem().getItemMeta();
                if (meta != null && meta.getOwner() != null) {
                    Player target = org.bukkit.Bukkit.getPlayerExact(meta.getOwner());
                    if (target != null) {
                        player.teleport(target.getLocation());
                        player.closeInventory();
                        player.sendMessage("§7Téléporté à §a" + target.getName());
                    }
                }
            }
            return;
        }

        if (e.getView().getTitle().equals(fr.uhcroles.plugin.gui.ScenarioGUI.TITLE)) {
            e.setCancelled(true);
            return;
        }

        if (e.getView().getTitle().equals(fr.uhcroles.plugin.gui.RoleGUI.TITLE)) {
            e.setCancelled(true);
            return;
        }
    }
}
