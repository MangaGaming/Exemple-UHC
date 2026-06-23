package fr.uhcroles.plugin.listener.divers;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;

public class PlayerJoinQuitListener implements Listener {

    private final Main plugin;

    public PlayerJoinQuitListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player player = e.getPlayer();
        GameState state = this.plugin.getGameManager().getState();

        int count = Bukkit.getOnlinePlayers().size();
        int max = ConfigUtil.getInt("game.max-players", 40);

        // Custom join message with player count
        e.setJoinMessage("§a+ §f" + player.getName() + " §7(§e" + count + "/" + max + "§7)");

        // Moderator check
        this.plugin.getModeratorManager().onPlayerJoin(player);

        if (state == GameState.WAITING) {
            // Clear everything when joining during lobby
            player.getInventory().clear();
            player.getInventory().setArmorContents(null);
            for (PotionEffect effect : player.getActivePotionEffects()) {
                player.removePotionEffect(effect.getType());
            }
            player.setHealth(20.0);
            player.setFoodLevel(20);
            player.setSaturation(20.0f);
            player.setExhaustion(0.0f);
            player.setExp(0);
            player.setLevel(0);
            player.setFireTicks(0);
            player.setFallDistance(0);

            // Create player data
            this.plugin.getRoleManager().createPlayerData(player);
            // Teleport to lobby world
            org.bukkit.World lobby = this.plugin.getWorldManager().getLobbyWorld();
            if (lobby != null) {
                player.teleport(lobby.getSpawnLocation());
            }
            // Give lobby scoreboard
            this.plugin.getLobbyManager().sendLobbyScoreboard(player);
            // Update lobby XP bar
            this.plugin.getLobbyManager().updateLobbyXp();

            // Give Scenarios item
            org.bukkit.inventory.ItemStack paper = new org.bukkit.inventory.ItemStack(org.bukkit.Material.PAPER);
            org.bukkit.inventory.meta.ItemMeta paperMeta = paper.getItemMeta();
            paperMeta.setDisplayName("§b§lScénarios Actifs");
            paperMeta.setLore(java.util.Arrays.asList("§7Clic droit pour voir", "§7les règles de la partie"));
            paper.setItemMeta(paperMeta);
            player.getInventory().addItem(paper);

            // Give admin star if OP or Host
            if (player.isOp() || ConfigUtil.getStringList("hosts").contains(player.getName())) {
                org.bukkit.inventory.ItemStack star = new org.bukkit.inventory.ItemStack(org.bukkit.Material.NETHER_STAR);
                org.bukkit.inventory.meta.ItemMeta meta = star.getItemMeta();
                meta.setDisplayName("§6§l♦ Menu Admin");
                meta.setLore(java.util.Arrays.asList("§7Clic droit pour ouvrir", "§7le panneau de configuration"));
                star.setItemMeta(meta);
                player.getInventory().addItem(star);
            }

            // Play join sound for all players
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.playSound(p.getLocation(), Sound.NOTE_PLING, 1.0f, 1.5f);
            }

            // Private join title — only visible to the joining player
            MessageUtil.sendTitle(player, "§6§lUHC RoLES", "§7Infiltration & Trahison", 10, 60, 20);
            player.playSound(player.getLocation(), Sound.LEVEL_UP, 0.8f, 1.2f);
        } else if (state == GameState.GRACE || state == GameState.PLAYING || state == GameState.MEETUP) {
            PlayerData data = this.plugin.getRoleManager().getData(player.getUniqueId());
            if (data != null && !data.isAlive()) {
                // Dead player rejoins as spectator
                this.plugin.getSpectatorManager().makeSpectator(player);
                player.sendMessage("§7Vous avez rejoint en tant que spectateur.");
            } else {
                // Alive player rejoins → tp to game world
                org.bukkit.World game = this.plugin.getWorldManager().getGameWorld();
                if (game != null) {
                    player.teleport(game.getSpawnLocation());
                }
                if (data == null) {
                    // Unknown player mid-game → spectator
                    this.plugin.getSpectatorManager().makeSpectator(player);
                    player.sendMessage("§7Vous avez rejoint en tant que spectateur.");
                }
            }
        }

        // Update scoreboard for everyone
        this.plugin.getScoreboardManager().updateAll();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player player = e.getPlayer();
        GameState state = this.plugin.getGameManager().getState();

        // Update lobby XP if in waiting state
        if (state == GameState.WAITING) {
            int count = Bukkit.getOnlinePlayers().size() - 1; // player already left
            int max = ConfigUtil.getInt("game.max-players", 40);
            e.setQuitMessage("§c- §f" + player.getName() + " §7(§e" + Math.max(0, count) + "/" + max + "§7)");
            this.plugin.getLobbyManager().updateLobbyXp();
        } else {
            e.setQuitMessage("§c- §f" + e.getPlayer().getName());
        }

        // Clean up color annotations
        this.plugin.getColorManager().clearViewer(player.getUniqueId());
        fr.uhcroles.plugin.gui.ColorClickListener.clearPending(player.getUniqueId());

        // Fix: Clean up PlayerData memory leak — remove data when game is not active,
        // so disconnected players don't accumulate indefinitely in memory.
        // During active games we keep data for reconnection support.
        if (state == GameState.WAITING || state == GameState.STARTING || state == GameState.ENDED) {
            this.plugin.getRoleManager().removePlayerData(player.getUniqueId());
        }
    }
}
