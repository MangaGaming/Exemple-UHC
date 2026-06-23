package fr.uhcroles.plugin.listener.divers;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

import fr.uhcroles.plugin.gui.RoleGUI;

/**
 * Écouteur pour les clics dans l'inventaire du GUI de role.
 */
public class RoleGuiListener implements Listener {

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player player = (Player) e.getWhoClicked();
        String title = e.getView().getTitle();
        int slot = e.getRawSlot();

        if (slot < 0 || slot >= e.getView().getTopInventory().getSize()) return;

        if (RoleGUI.TITLE.equals(title)) {
            e.setCancelled(true);
            RoleGUI.handleClick(player, e);
        }
    }
}
