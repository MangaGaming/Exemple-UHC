package fr.uhcroles.plugin.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

/**
 * Écouteur pour les clics dans les inventaires du panneau de modération.
 */
public class ModPanelListener implements Listener {

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player player = (Player) e.getWhoClicked();
        String title = e.getView().getTitle();
        int slot = e.getRawSlot();

        if (slot < 0 || slot >= e.getView().getTopInventory().getSize()) return;

        if (ModerationPanel.isModPanelTitle(title)) {
            e.setCancelled(true);
            ModerationPanel.handleClick(player, title, slot);
        }
    }
}
