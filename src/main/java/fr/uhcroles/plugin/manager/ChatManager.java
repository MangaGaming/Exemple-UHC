package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

public class ChatManager implements Listener {

    private final Main plugin;
    private boolean chatFrozen = false;

    public ChatManager(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(AsyncPlayerChatEvent e) {
        Player player = e.getPlayer();
        GameState state = this.plugin.getGameManager().getState();
        RoleManager rm = this.plugin.getRoleManager();
        PlayerData data = rm.getData(player.getUniqueId());

        String message = e.getMessage();
        if (message.contains("!loc")) {
            org.bukkit.Location loc = player.getLocation();
            message = message.replace("!loc", "§b[X: " + loc.getBlockX() + ", Y: " + loc.getBlockY() + ", Z: " + loc.getBlockZ() + "]§f");
        }

        // Lobby/Starting — normal chat
        if (state == GameState.WAITING || state == GameState.STARTING) {
            e.setFormat("§7" + player.getName() + " §7: §f" + message);
            return;
        }

        // Chat frozen
        if (chatFrozen && !player.isOp()
                && !this.plugin.getModeratorManager().isModerator(player.getUniqueId())) {
            e.setCancelled(true);
            player.sendMessage("§cLe chat est gelé.");
            return;
        }

        // Moderator — always talk
        if (this.plugin.getModeratorManager().isModerator(player.getUniqueId())) {
            e.setFormat("§6[MOD] §r§7" + player.getName() + " §7: §f" + message);
            return;
        }

        // Dead player — spectator chat
        if (data != null && !data.isAlive()) {
            e.setCancelled(true);
            String formatted = "§7[SPECTATEUR] §r" + player.getName() + " : " + message;
            for (Player online : Bukkit.getOnlinePlayers()) {
                PlayerData onlineData = rm.getData(online.getUniqueId());
                if (onlineData != null && !onlineData.isAlive()) {
                    online.sendMessage(formatted);
                }
            }
            return;
        }

        // Team chat with @ prefix
        if (message.startsWith("@")) {
            e.setCancelled(true);
            String teamMessage = message.substring(1).trim();
            if (teamMessage.isEmpty()) {
                player.sendMessage("§cUtilisation: @ <message>");
                return;
            }

            if (data == null || data.getCampKey() == null) {
                player.sendMessage("§cVous n'avez pas de camp.");
                return;
            }

            Camp camp = Camp.get(data.getCampKey());
            Role role = Role.get(data.getRoleKey());
            String campColor = camp != null ? camp.getColor().toString() : "§7";
            String roleDisplay = role != null ? role.getDisplayName() : "§7?";

            String formatted = campColor + "§l[TEAM] §r" + campColor + player.getName() + " §7: §f" + teamMessage;

            // Send to all alive players of the same camp
            for (Player online : Bukkit.getOnlinePlayers()) {
                PlayerData onlineData = rm.getData(online.getUniqueId());
                if (onlineData != null && onlineData.isAlive()
                        && data.getCampKey().equals(onlineData.getCampKey())) {
                    online.sendMessage(formatted);
                }
            }
            return;
        }

        // Alive player, game in progress — chat disabled unless role has can-speak
        if (state == GameState.PLAYING || state == GameState.GRACE || state == GameState.MEETUP) {
            if (data == null) {
                e.setCancelled(true);
                return;
            }
            Role role = Role.get(data.getRoleKey());
            if (role == null || !role.canSpeak()) {
                e.setCancelled(true);
                player.sendMessage("§cLe chat est désactivé pendant la partie. Utilisez §f@ <message> §cpour parler à votre camp.");
                return;
            }
            Camp camp = Camp.get(data.getCampKey());
            String color = camp != null ? camp.getColor().toString() : "§7";
            e.setFormat(color + player.getName() + " §7: §f" + message);
        }
    }

    public void freezeChat() {
        chatFrozen = true;
        Bukkit.broadcastMessage("§c§lChat gelé !");
    }

    public void unfreezeChat() {
        chatFrozen = false;
        Bukkit.broadcastMessage("§a§lChat dégelé !");
    }

    public boolean isChatFrozen() {
        return chatFrozen;
    }
}
