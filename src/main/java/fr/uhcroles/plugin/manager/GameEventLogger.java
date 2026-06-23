package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Logger centralisé qui enregistre les événements importants de la partie
 * pour les modérateurs : combats, minages, entrées Nether, etc.
 * <p>
 * Instance-based (pas static) pour éviter les fuites mémoire entre parties
 * et permettre les tests unitaires.
 */
public class GameEventLogger {

    private static final int MAX_EVENTS = 500;
    private static final List<GameEvent> events = new ArrayList<>();
    private static final Map<UUID, Set<String>> playerFoundOres = new HashMap<>();
    private static final Map<UUID, Long> lastCombatAlert = new HashMap<>();
    private static final Map<UUID, Long> combatStartTime = new HashMap<>();

    /**
     * Types d'événements traqués.
     */
    public enum EventType {
        PVP_HIT,
        DEATH,
        FIRST_DIAMOND,
        FIRST_IRON,
        FIRST_GOLD,
        NETHER_ENTRY,
        ENCHANT,
        BORDER_SHRINK,
        KILLSTREAK,
        TEAM_ELIMINATION
    }

    /**
     * Enregistre un événement dans le log.
     */
    public static void log(EventType type, String message, Location location) {
        GameEvent event = new GameEvent(type, message, location, System.currentTimeMillis());
        synchronized (events) {
            events.add(event);
            if (events.size() > MAX_EVENTS) {
                events.remove(0);
            }
        }

        // Notifier les modérateurs en ligne
        notifyModerators(event);
    }

    /**
     * Enregistre un événement lié à un joueur (PvP, minage, etc.).
     */
    public static void log(EventType type, Player player, String detail) {
        String msg = "§e" + player.getName() + " §7" + detail;
        log(type, msg, player.getLocation());
    }

    /**
     * Enregistre un événement lié à deux joueurs (combat).
     */
    public static void log(EventType type, Player player1, Player player2, String detail) {
        String msg = "§e" + player1.getName() + " §7" + detail + " §e" + player2.getName();
        log(type, msg, player1.getLocation());
    }

    /**
     * Envoie l'événement en temps réel aux modérateurs via le chat.
     */
    private static void notifyModerators(GameEvent event) {
        String prefix = getPrefix(event.type);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (Main.getPlugin().getModeratorManager().isModerator(online.getUniqueId())) {
                online.sendMessage(prefix + " " + event.message);
            }
        }
    }

    /**
     * Retourne le préfixe de couleur pour chaque type d'événement.
     */
    private static String getPrefix(EventType type) {
        switch (type) {
            case PVP_HIT:           return "§c♠";
            case DEATH:             return "§4☠";
            case FIRST_DIAMOND:     return "§b♦";
            case FIRST_IRON:        return "§7♣";
            case FIRST_GOLD:        return "§6♥";
            case NETHER_ENTRY:      return "§c●";
            case ENCHANT:           return "§d★";
            case BORDER_SHRINK:     return "§c■";
            case KILLSTREAK:        return "§6●";
            case TEAM_ELIMINATION:  return "§5☠";
            default:                return "§7•";
        }
    }

    /**
     * Affiche les N derniers événements à un joueur (modérateur).
     * Chaque événement est cliquable pour se téléporter à la position.
     */
    public static void showRecent(Player moderator, int count) {
        int size;
        List<GameEvent> snapshot;
        synchronized (events) {
            size = events.size();
            int start = Math.max(0, size - count);
            snapshot = new ArrayList<>(events.subList(start, size));
        }
        moderator.sendMessage("§6§l════════ DERNIERS ÉVÉNEMENTS ════════");
        for (int i = snapshot.size() - 1; i >= 0; i--) {
            GameEvent ev = snapshot.get(i);
            String time = formatTimeAgo(ev.timestamp);

            moderator.sendMessage("§7[" + time + "] " + getPrefix(ev.type) + " " + ev.message
                    + " §7[§b/tp§7]");
        }
        if (snapshot.isEmpty()) {
            moderator.sendMessage("§7Aucun événement enregistré.");
        }
        moderator.sendMessage("§6§l═══════════════════════════════════════");
    }

    /**
     * Obtient les événements pour une localisation donnée.
     */
    public static List<GameEvent> getEventsNear(Location loc, double radius) {
        synchronized (events) {
            return events.stream()
                    .filter(e -> e.location.getWorld().equals(loc.getWorld())
                            && e.location.distance(loc) <= radius)
                    .collect(Collectors.toList());
        }
    }

    // ─── Traqueurs spécifiques ───

    /**
     * Marque le premier minage d'un minerai pour un joueur.
     * Retourne true si c'est la première fois.
     */
    public static boolean markOreFound(Player player, String oreType) {
        synchronized (playerFoundOres) {
            Set<String> found = playerFoundOres.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>());
            if (found.contains(oreType)) return false;
            found.add(oreType);
            return true;
        }
    }

    /**
     * Vérifie si un joueur est en combat depuis plus de 30 secondes.
     * Envoie une alerte aux modérateurs si c'est le cas (une fois toutes les 10s).
     */
    public static void checkCombatDuration(Player player) {
        Long start;
        synchronized (combatStartTime) {
            start = combatStartTime.get(player.getUniqueId());
        }
        if (start == null) return;

        long elapsed = System.currentTimeMillis() - start;
        if (elapsed > 30000) {
            Long lastAlert;
            synchronized (lastCombatAlert) {
                lastAlert = lastCombatAlert.get(player.getUniqueId());
                if (lastAlert == null || System.currentTimeMillis() - lastAlert > 10000) {
                    lastCombatAlert.put(player.getUniqueId(), System.currentTimeMillis());
                } else {
                    return;
                }
            }
            String msg = "§e" + player.getName()
                    + " §7en combat depuis §c" + (elapsed / 1000) + "s"
                    + " §7| §a" + String.format("%.1f", player.getHealth() / 2) + " ♥";
            log(EventType.PVP_HIT, msg, player.getLocation());
        }
    }

    public static void startCombat(Player player) {
        synchronized (combatStartTime) {
            if (!combatStartTime.containsKey(player.getUniqueId())) {
                combatStartTime.put(player.getUniqueId(), System.currentTimeMillis());
            }
        }
    }

    public static void endCombat(Player player) {
        synchronized (combatStartTime) {
            combatStartTime.remove(player.getUniqueId());
        }
        synchronized (lastCombatAlert) {
            lastCombatAlert.remove(player.getUniqueId());
        }
    }

    /**
     * Nettoie toutes les données (fin de partie).
     */
    public static void clearAll() {
        synchronized (events) {
            events.clear();
        }
        synchronized (playerFoundOres) {
            playerFoundOres.clear();
        }
        synchronized (combatStartTime) {
            combatStartTime.clear();
        }
        synchronized (lastCombatAlert) {
            lastCombatAlert.clear();
        }
    }

    // ─── Formatage temporel ───

    private static String formatTimeAgo(long timestamp) {
        long diff = System.currentTimeMillis() - timestamp;
        long seconds = diff / 1000;
        if (seconds < 60) return seconds + "s";
        long minutes = seconds / 60;
        return minutes + "m" + (seconds % 60) + "s";
    }

    // ─── Classe interne d'événement ───

    public static class GameEvent {
        public final EventType type;
        public final String message;
        public final Location location;
        public final long timestamp;

        public GameEvent(EventType type, String message, Location location, long timestamp) {
            this.type = type;
            this.message = message;
            this.location = location != null ? location.clone() : null;
            this.timestamp = timestamp;
        }
    }
}
