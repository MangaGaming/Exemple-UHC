package fr.uhcroles.plugin.gui;

import fr.uhcroles.plugin.Main;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Gère les clics dans le menu de sélection de couleur (/color).
 */
public class ColorClickListener implements Listener {

    private final Main plugin;

    public ColorClickListener(Main plugin) {
        this.plugin = plugin;
    }

    /** viewer -> target uuid (qui est en train de choisir une couleur pour qui) */
    private static final Map<UUID, UUID> pendingTargets = new HashMap<>();

    public static void setTarget(UUID viewerId, UUID targetId) {
        pendingTargets.put(viewerId, targetId);
    }

    public static UUID getTarget(UUID viewerId) {
        return pendingTargets.get(viewerId);
    }

    public static void removeTarget(UUID viewerId) {
        pendingTargets.remove(viewerId);
    }

    // Mapping item slot -> ChatColor (doit correspondre à l'ordre de ColorMenu.COLOR_OPTIONS)
    private static final ChatColor[] SLOT_COLORS = {
        ChatColor.RED,         // 0
        ChatColor.DARK_RED,    // 1
        ChatColor.GOLD,        // 2
        ChatColor.YELLOW,      // 3
        ChatColor.GREEN,       // 4
        ChatColor.DARK_GREEN,  // 5
        ChatColor.DARK_BLUE,   // 6
        ChatColor.BLUE,        // 7
        ChatColor.AQUA,        // 8
        ChatColor.DARK_AQUA,   // 9
        ChatColor.DARK_PURPLE, // 10
        ChatColor.LIGHT_PURPLE,// 11
        ChatColor.DARK_GRAY,   // 12
        ChatColor.GRAY,        // 13
        ChatColor.WHITE        // 14 -> slot 14 = reset (BARRIER)
    };

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player viewer = (Player) e.getWhoClicked();
        String title = e.getView().getTitle();

        if (!title.equals(ColorMenu.TITLE)) return;

        e.setCancelled(true);

        int slot = e.getRawSlot();
        if (slot < 0 || slot >= e.getView().getTopInventory().getSize()) return;

        UUID targetId = getTarget(viewer.getUniqueId());
        if (targetId == null) {
            viewer.closeInventory();
            viewer.sendMessage("§cErreur : cible inconnue.");
            return;
        }

        Player target = org.bukkit.Bukkit.getPlayer(targetId);
        if (target == null || !target.isOnline()) {
            viewer.closeInventory();
            viewer.sendMessage("§cCe joueur n'est plus en ligne.");
            removeTarget(viewer.getUniqueId());
            return;
        }

        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;

        // Reset option (BARRIER)
        if (clicked.getType() == Material.BARRIER) {
            this.plugin.getColorManager().removeAnnotation(viewer, target);
            viewer.sendMessage("§cCouleur retirée sur §f" + target.getName());
            viewer.closeInventory();
            removeTarget(viewer.getUniqueId());
            return;
        }

        // Color option (WOOL)
        if (clicked.getType() == Material.WOOL && slot >= 0 && slot < SLOT_COLORS.length) {
            ChatColor color = SLOT_COLORS[slot];
            this.plugin.getColorManager().setAnnotation(viewer, target, color);
            viewer.sendMessage("§a" + target.getName() + " §7est maintenant coloré en "
                    + color + "███" + " §7!"
                    + " §8(visible uniquement par toi)");
            viewer.closeInventory();
            removeTarget(viewer.getUniqueId());
        }
    }

    /**
     * Nettoie les pending quand le joueur ferme le menu sans choisir.
     */
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player) {
            Player viewer = (Player) e.getPlayer();
            if (e.getView().getTitle().equals(ColorMenu.TITLE)) {
                removeTarget(viewer.getUniqueId());
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        clearPending(e.getPlayer().getUniqueId());
    }

    public static void clearPending(UUID viewerId) {
        pendingTargets.remove(viewerId);
    }
}
