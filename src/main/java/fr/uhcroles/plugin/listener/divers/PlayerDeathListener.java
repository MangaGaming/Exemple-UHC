package fr.uhcroles.plugin.listener.divers;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.manager.GameEventLogger;
import fr.uhcroles.plugin.manager.VictoryManager;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public class PlayerDeathListener implements Listener {

    private final Main plugin;

    public PlayerDeathListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        PlayerData data = this.plugin.getRoleManager().getData(victim.getUniqueId());

        if (data == null) return;

        data.setAlive(false);
        data.setDeathTime(System.currentTimeMillis());
        data.addDeath();

        if (killer != null) {
            PlayerData killerData = this.plugin.getRoleManager().getData(killer.getUniqueId());
            if (killerData != null) killerData.addKill();
            GameEventLogger.log(GameEventLogger.EventType.DEATH, killer, victim, "a tué");
        } else {
            GameEventLogger.log(GameEventLogger.EventType.DEATH, victim, "est mort");
        }

        e.setDeathMessage(null);

        Role role = Role.get(data.getRoleKey());
        Camp camp = Camp.get(data.getCampKey());
        if (role != null) {
            String roleName = role.getDisplayName();
            String campName = camp != null ? camp.getDisplayName() : "§7?";

            data.setRoleRevealed(true);

            MessageUtil.broadcast("");
            MessageUtil.broadcast("§4☠ §c" + victim.getName() + " §7était " + roleName + " §7(" + campName + "§7)");
            MessageUtil.broadcastTitle("§4☠ " + victim.getName(), roleName + " §7(" + campName + "§7)");
            MessageUtil.broadcastSound(Sound.WITHER_SPAWN, 0.8f, 0.7f);
            MessageUtil.broadcastSound(Sound.GLASS, 0.4f, 1.5f);
        }

        sendPrivateDeathRecap(victim, killer);
        notifySameCampAllies(victim, data);

        Location deathLoc = victim.getLocation().clone();
        victim.getWorld().playEffect(deathLoc, Effect.SMOKE, 4);
        victim.getWorld().playEffect(deathLoc, Effect.MOBSPAWNER_FLAMES, 0);
        victim.getWorld().playEffect(deathLoc, Effect.WITCH_MAGIC, 0);
        victim.getWorld().playEffect(deathLoc.clone().add(0, 1, 0), Effect.WITCH_MAGIC, 0);
        victim.getWorld().playSound(deathLoc, Sound.GHAST_DEATH, 0.5f, 0.8f);
        victim.getWorld().playSound(deathLoc, Sound.LAVA_POP, 0.4f, 1.2f);

        this.plugin.getSpectatorManager().makeSpectator(victim);

        VictoryManager vm = this.plugin.getVictoryManager();
        String winner = vm.checkVictory();
        if (winner != null) {
            vm.announceVictory(winner);
        }

        this.plugin.getScoreboardManager().updateAll();
    }

    private void sendPrivateDeathRecap(Player victim, Player killer) {
        PlayerData data = plugin.getRoleManager().getData(victim.getUniqueId());
        if (data == null) return;

        long survivalTime = System.currentTimeMillis() - plugin.getGameManager().getGameStartTime();
        int minutes = (int) (survivalTime / 60000);
        int seconds = (int) ((survivalTime / 1000) % 60);

        Role role = Role.get(data.getRoleKey());
        Camp camp = Camp.get(data.getCampKey());
        String roleName = role != null ? role.getDisplayName() : "?";
        String campName = camp != null ? camp.getDisplayName() : "?";

        victim.sendMessage("");
        victim.sendMessage("§4§l═══════════════════════════");
        victim.sendMessage("§4§l      ★ VOUS ÊTES MORT ★");
        victim.sendMessage("§4§l═══════════════════════════");
        victim.sendMessage("§7Role: " + roleName + " §7(" + campName + "§7)");
        victim.sendMessage("§7Survie: §f" + String.format("%02d:%02d", minutes, seconds));
        victim.sendMessage("§7Kills: §f" + data.getKills());
        victim.sendMessage("§7Vous avez été éliminé.");
        victim.sendMessage("§4§l═══════════════════════════");
        victim.sendMessage("");

        MessageUtil.sendTitle(victim, "§4§l★ MORT ★", "§7" + roleName + " §7(" + campName + "§7)", 10, 80, 20);
        victim.playSound(victim.getLocation(), Sound.WITHER_SPAWN, 1.0f, 0.5f);
    }

    /**
     * Discreet notification to same-camp allies.
     * Only shows "§8§l..." — no name, no camp, just a sign.
     */
    private void notifySameCampAllies(Player victim, PlayerData victimData) {
        if (victimData.getCampKey() == null) return;

        for (Player online : plugin.getServer().getOnlinePlayers()) {
            if (online.getUniqueId().equals(victim.getUniqueId())) continue;
            PlayerData onlineData = plugin.getRoleManager().getData(online.getUniqueId());
            if (onlineData == null || !onlineData.isAlive()) continue;
            if (!victimData.getCampKey().equals(onlineData.getCampKey())) continue;

            // Same camp ally — send discreet sign
            MessageUtil.sendActionBar(online, "§8§l...");
            online.playSound(online.getLocation(), Sound.NOTE_PLING, 0.3f, 0.5f);
        }
    }
}
