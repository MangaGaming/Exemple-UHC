package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.ConfigUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ModeratorManager {

    private final Set<UUID> moderators = ConcurrentHashMap.newKeySet();
    private final Set<UUID> mutedPlayers = ConcurrentHashMap.newKeySet();

    public void loadFromConfig() {
        moderators.clear();
        List<String> names = ConfigUtil.getStringList("moderation.moderators");
        for (String name : names) {
            Player player = Bukkit.getPlayerExact(name);
            if (player != null) {
                moderators.add(player.getUniqueId());
            }
        }
    }

    public void onPlayerJoin(Player player) {
        if (ConfigUtil.getStringList("moderation.moderators").contains(player.getName())) {
            moderators.add(player.getUniqueId());
            updateModTab(player);
        }
    }

    public Set<UUID> getModerators() {
        return moderators;
    }

    public boolean isModerator(UUID uuid) {
        return moderators.contains(uuid);
    }

    public boolean isMuted(UUID uuid) {
        return mutedPlayers.contains(uuid);
    }

    public void mutePlayer(UUID uuid) {
        mutedPlayers.add(uuid);
    }

    public void unmutePlayer(UUID uuid) {
        mutedPlayers.remove(uuid);
    }

    public boolean canModChat(Player player) {
        return isModerator(player.getUniqueId()) || player.isOp();
    }

    private void updateModTab(Player player) {
        Scoreboard sb = player.getScoreboard();
        Team modTeam = sb.getTeam("mod_prefix");
        if (modTeam == null) modTeam = sb.registerNewTeam("mod_prefix");
        modTeam.setPrefix("§6[MOD] §r");
        modTeam.addEntry(player.getName());
    }
}
