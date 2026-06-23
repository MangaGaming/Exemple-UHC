package fr.uhcroles.plugin.listener.divers;

import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.inventory.BrewEvent;

public class WorldListener implements Listener {

    // Block nether portal — règles UHC strictes (toujours actives)
    @EventHandler
    public void onPortal(PlayerPortalEvent e) {
        if (e.getTo() != null && e.getTo().getWorld().getEnvironment()
                == org.bukkit.World.Environment.NETHER) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cLe nether est désactivé dans cette UHC.");
        }
        if (e.getTo() != null && e.getTo().getWorld().getEnvironment()
                == org.bukkit.World.Environment.THE_END) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cL'end est désactivé dans cette UHC.");
        }
    }

    // Block brewing — règle UHC stricte (toujours active)
    @EventHandler
    public void onBrew(BrewEvent e) {
        e.setCancelled(true);
        for (HumanEntity human : e.getContents().getViewers()) {
            if (human instanceof Player) {
                ((Player) human).sendMessage("§cLe brewing est désactivé dans cette UHC.");
            }
        }
    }

    // Disable natural food regen
    @EventHandler
    public void onRegen(EntityRegainHealthEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        // Block satiated regen (food-based)
        if (e.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED) {
            e.setCancelled(true);
        }
    }
}
