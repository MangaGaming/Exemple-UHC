package fr.uhcroles.plugin.listener.divers;

import fr.uhcroles.plugin.manager.GameEventLogger;
import fr.uhcroles.plugin.util.GameState;
import fr.uhcroles.plugin.Main;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Traque les premières découvertes de minerais et les enchantements
 * pour les signaler automatiquement aux modérateurs via {@link GameEventLogger}.
 */
public class OreTrackingListener implements Listener {

    // Pour éviter les doublons de logs entre plusieurs joueurs cassant le même bloc
    private final Set<String> trackedDrops = new HashSet<>();

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBlockBreak(BlockBreakEvent e) {
        if (e.isCancelled()) return;

        GameState state = Main.getPlugin().getGameManager().getState();
        if (state != GameState.PLAYING && state != GameState.GRACE && state != GameState.MEETUP) return;

        Player player = e.getPlayer();
        Material block = e.getBlock().getType();

        switch (block) {
            case DIAMOND_ORE:
                if (GameEventLogger.markOreFound(player, "diamond")) {
                    GameEventLogger.log(GameEventLogger.EventType.FIRST_DIAMOND, player, "a trouvé son premier diamant !");
                }
                break;
            case IRON_ORE:
                if (GameEventLogger.markOreFound(player, "iron")) {
                    GameEventLogger.log(GameEventLogger.EventType.FIRST_IRON, player, "a trouvé son premier fer.");
                }
                break;
            case GOLD_ORE:
                if (GameEventLogger.markOreFound(player, "gold")) {
                    GameEventLogger.log(GameEventLogger.EventType.FIRST_GOLD, player, "a trouvé son premier or.");
                }
                break;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEnchant(EnchantItemEvent e) {
        GameState state = Main.getPlugin().getGameManager().getState();
        if (state != GameState.PLAYING && state != GameState.MEETUP) return;

        Player player = e.getEnchanter();
        GameEventLogger.log(GameEventLogger.EventType.ENCHANT, player,
                "a enchanté " + e.getItem().getType().name().toLowerCase().replace("_", " "));
    }
}
