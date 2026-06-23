package fr.uhcroles.plugin.manager;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.*;

/**
 * Gère les annotations de couleur personnelles des joueurs.
 * Chaque joueur peut colorer le nametag et le tab des autres joueurs
 * dans SA propre vue uniquement (pour noter ses informations).
 */
public class ColorManager {

    /** viewer -> (target -> color) */
    private final Map<UUID, Map<UUID, ChatColor>> annotations = new HashMap<>();

    /**
     * Définit la couleur d'un joueur cible pour un joueur viewer.
     */
    public void setAnnotation(Player viewer, Player target, ChatColor color) {
        UUID viewerId = viewer.getUniqueId();
        annotations.computeIfAbsent(viewerId, k -> new HashMap<>())
                   .put(target.getUniqueId(), color);

        applyToScoreboard(viewer);
    }

    /**
     * Supprime l'annotation d'un joueur cible pour un joueur viewer.
     */
    public void removeAnnotation(Player viewer, Player target) {
        UUID viewerId = viewer.getUniqueId();
        Map<UUID, ChatColor> viewerAnnotations = annotations.get(viewerId);
        if (viewerAnnotations != null) {
            viewerAnnotations.remove(target.getUniqueId());
        }
        applyToScoreboard(viewer);
    }

    /**
     * Récupère la couleur d'un target pour un viewer.
     */
    public ChatColor getAnnotation(UUID viewerId, UUID targetId) {
        Map<UUID, ChatColor> viewerAnnotations = annotations.get(viewerId);
        if (viewerAnnotations == null) return null;
        return viewerAnnotations.get(targetId);
    }

    /**
     * Ajoute les équipes de couleur au scoreboard d'un viewer.
     * Appelé depuis UHCScoreboardManager.updateScoreboard() après création du scoreboard.
     */
    public void applyToScoreboard(Scoreboard sb, UUID viewerId) {
        Map<UUID, ChatColor> viewerAnnotations = annotations.get(viewerId);
        if (viewerAnnotations == null || viewerAnnotations.isEmpty()) return;

        // Regrouper les targets par couleur
        Map<ChatColor, List<UUID>> byColor = new HashMap<>();
        for (Map.Entry<UUID, ChatColor> entry : viewerAnnotations.entrySet()) {
            byColor.computeIfAbsent(entry.getValue(), k -> new ArrayList<>())
                   .add(entry.getKey());
        }

        for (Map.Entry<ChatColor, List<UUID>> entry : byColor.entrySet()) {
            ChatColor color = entry.getKey();
            List<UUID> targets = entry.getValue();

            String teamName = "c_" + color.ordinal();
            Team team = sb.getTeam(teamName);
            if (team == null) {
                team = sb.registerNewTeam(teamName);
                team.setPrefix(color.toString());
                team.setCanSeeFriendlyInvisibles(false);
            }

            for (UUID targetId : targets) {
                Player targetPlayer = Bukkit.getPlayer(targetId);
                if (targetPlayer != null && targetPlayer.isOnline()) {
                    team.addPlayer(targetPlayer);
                }
            }
        }
    }

    /**
     * Applique les annotations au scoreboard actuel du viewer.
     */
    public void applyToScoreboard(Player viewer) {
        Scoreboard sb = viewer.getScoreboard();
        if (sb == null || sb == Bukkit.getScoreboardManager().getMainScoreboard()) {
            sb = Bukkit.getScoreboardManager().getNewScoreboard();
        }
        applyToScoreboard(sb, viewer.getUniqueId());
        viewer.setScoreboard(sb);
    }

    /**
     * Nettoie les annotations d'un joueur (quand il meurt ou se déconnecte).
     */
    public void clearViewer(UUID viewerId) {
        annotations.remove(viewerId);
    }

    /**
     * Nettoie tout (fin de partie).
     */
    public void clearAll() {
        annotations.clear();
    }
}
