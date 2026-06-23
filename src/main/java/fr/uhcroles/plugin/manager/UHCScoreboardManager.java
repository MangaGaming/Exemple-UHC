package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scoreboard.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gère les scoreboards sidebar personnalisés pour chaque joueur.
 * <p>
 * Renommé depuis {@code ScoreboardManager} pour éviter le conflit de nom
 * avec {@link org.bukkit.scoreboard.ScoreboardManager} de l'API Bukkit,
 * qui causait des ambiguïtés d'import et des résolutions incorrectes.
 */
public class UHCScoreboardManager {

    private final Main plugin;
    private final Map<UUID, Scoreboard> playerScoreboards = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> lastEntries = new ConcurrentHashMap<>();
    private BukkitRunnable ticker;

    public UHCScoreboardManager(Main plugin) {
        this.plugin = plugin;
    }

    /**
     * Starts a periodic scoreboard updater that refreshes every second (20 ticks).
     */
    public void startTicker() {
        stopTicker();
        final Main plugin = this.plugin;
        ticker = new BukkitRunnable() {
            @Override
            public void run() {
                GameState state = plugin.getGameManager().getState();
                if (state == GameState.WAITING || state == GameState.STARTING || state == GameState.ENDED) {
                    return;
                }
                updateAll();
            }
        };
        ticker.runTaskTimer(this.plugin, 0L, 20L);
    }

    /**
     * Stops the periodic ticker.
     */
    public void stopTicker() {
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
    }

    public void reset() {
        for (UUID uuid : new ArrayList<>(playerScoreboards.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                player.setScoreboard(Bukkit.getScoreboardManager().getNewScoreboard());
            }
        }
        playerScoreboards.clear();
        lastEntries.clear();
    }

    public void updateAll() {
        boolean showTabHealth = this.plugin.getConfig().getBoolean("visual.tab-health", false);
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isSpectator(player)) {
                updateSpectatorScoreboard(player);
            } else {
                updateScoreboard(player);
            }
            if (showTabHealth) {
                updateTabHealth(player);
            }
            updateTabFooter(player);
        }
    }

    private boolean isSpectator(Player player) {
        PlayerData data = this.plugin.getRoleManager().getData(player.getUniqueId());
        if (data != null && data.isSpectator()) return true;
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) return true;
        return false;
    }

    public void updateScoreboard(Player player) {
        UUID uuid = player.getUniqueId();
        Scoreboard sb = playerScoreboards.get(uuid);

        if (sb != null && sb != player.getScoreboard()) {
            playerScoreboards.remove(uuid);
            lastEntries.remove(uuid);
            sb = null;
        }

        if (sb == null || sb.getObjective("uhc") == null) {
            sb = Bukkit.getScoreboardManager().getNewScoreboard();
            player.setScoreboard(sb);
            Objective obj = sb.registerNewObjective("uhc", "dummy");
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            obj.setDisplayName("§6§l[" + ConfigUtil.getGameName().toUpperCase() + "]");
            playerScoreboards.put(uuid, sb);
        }

        Set<String> previous = lastEntries.remove(uuid);
        if (previous != null) {
            for (String entry : previous) {
                sb.resetScores(entry);
            }
        }

        Objective obj = sb.getObjective("uhc");
        GameState state = this.plugin.getGameManager().getState();
        PlayerData data = this.plugin.getRoleManager().getData(uuid);

        Set<String> current = new HashSet<>();
        int line = 15;

        addLine(obj, current, "§8§m═════════════════════", line--);
        String phaseIcon = state == GameState.MEETUP ? "§c⚔" : "§6★";
        addLine(obj, current, phaseIcon + " " + getStateLabel(state), line--);
        addLine(obj, current, "§8§m═════════════════════", line--);

        addLine(obj, current, " §e♦ §7Épisode: §f" + this.plugin.getGameManager().getCurrentEpisode(), line--);

        String phase;
        if (state == GameState.GRACE) phase = "§a⛏ Minage";
        else if (state == GameState.PLAYING)
            phase = this.plugin.getGameManager().isDay() ? "§e☀ Jour" : "§8☾ Nuit";
        else if (state == GameState.MEETUP) phase = "§c☠ Meetup";
        else phase = "§7?";
        addLine(obj, current, " §e♦ §7Phase: " + phase, line--);

        long gameStart = this.plugin.getGameManager().getGameStartTime();
        long elapsed = gameStart > 0 ? (System.currentTimeMillis() - gameStart) / 1000 : 0;
        int minutes = (int) (elapsed / 60);
        int seconds = (int) (elapsed % 60);
        addLine(obj, current, " §e♦ §7Temps: §f" + String.format("%02d:%02d", minutes, seconds), line--);

        int alive = this.plugin.getRoleManager().getAlivePlayers().size();
        int total = Bukkit.getOnlinePlayers().size();
        String aliveColor = alive <= 3 ? "§c" : alive <= 6 ? "§e" : "§a";
        addLine(obj, current, " §e♦ §7Vivants: " + aliveColor + alive + "§7/" + total, line--);

        World w = plugin.getWorldManager().getGameWorld();
        double border = w != null ? w.getWorldBorder().getSize() / 2 : 0;
        addLine(obj, current, " §e♦ §7Bordure: §f" + (int) border, line--);

        if (data != null) {
            int kills = data.getKills();
            if (kills > 0) {
                String killIcon = kills >= 5 ? "§c☠" : "§6⚔";
                addLine(obj, current, " " + killIcon + " §7Kills: §f" + kills, line--);
            }
        }

        if (state == GameState.GRACE) {
            long elapsedGrace = (System.currentTimeMillis() - plugin.getGameManager().getGameStartTime()) / 1000;
            int invincibilitySeconds = ConfigUtil.getInt("game.invincibility-seconds", 30);
            int graceSeconds = ConfigUtil.getInt("game.grace-period-seconds", 1200);

            addLine(obj, current, "§8§m───────────────────", line--);

            if (elapsedGrace < invincibilitySeconds) {
                int remainingInv = (int) (invincibilitySeconds - elapsedGrace);
                addLine(obj, current, " §a♥ Invincibilité: §f" + formatTime(remainingInv), line--);
            }

            int remainingPvp = Math.max(0, graceSeconds - (int) elapsedGrace);
            addLine(obj, current, " §c⚔ PvP: §f" + formatTime(remainingPvp), line--);
        }

        addLine(obj, current, "§8§m───────────────────", line--);

        if (data != null && data.getRoleKey() != null && data.isRoleRevealed()) {
            Role role = Role.get(data.getRoleKey());
            if (role != null) {
                addLine(obj, current, " §7| " + role.getDisplayName(), line--);
                Camp camp = Camp.get(data.getCampKey());
                if (camp != null) {
                    addLine(obj, current, " §7| " + camp.getDisplayName(), line--);
                }
                if (role.hasPowerItem() || role.hasUniqueCommand()) {
                    String status;
                    if (data.isAbilityUsed() && data.getAbilityCooldown() > System.currentTimeMillis()) {
                        long cdRemaining = (data.getAbilityCooldown() - System.currentTimeMillis()) / 1000;
                        status = "§cCD: " + cdRemaining + "s";
                    } else if (data.isAbilityUsed()) {
                        status = "§cUtilisé";
                    } else {
                        status = "§aDisponible";
                    }
                    addLine(obj, current, " §7| Pouvoir: " + status, line--);
                }

                if (camp != null && camp.hasAllies()) {
                    int allyAlive = countAllyAlive(uuid, data.getCampKey());
                    if (allyAlive > 0) {
                        String allyColor = allyAlive <= 1 ? "§c" : "§a";
                        addLine(obj, current, " §7| Alliés: " + allyColor + allyAlive, line--);
                    }
                }
            }
        }

        this.plugin.getColorManager().applyToScoreboard(sb, uuid);

        lastEntries.put(uuid, current);
    }

    private String buildProgressBar(double value, double max, int segments) {
        double ratio = Math.max(0.0, Math.min(1.0, value / max));
        int filled = (int) (ratio * segments);
        int empty = segments - filled;

        String color = ratio > 0.6 ? "§a" : ratio > 0.3 ? "§e" : "§c";
        StringBuilder bar = new StringBuilder(color);
        for (int i = 0; i < filled; i++) bar.append("█");
        bar.append("§8");
        for (int i = 0; i < empty; i++) bar.append("░");
        bar.append(" §f").append((int) value);
        return bar.toString();
    }

    /**
     * Compte les alliés vivants d'un joueur (même camp, hors lui-même).
     */
    private int countAllyAlive(UUID playerUuid, String campKey) {
        int count = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getUniqueId().equals(playerUuid)) continue;
            PlayerData d = this.plugin.getRoleManager().getData(online.getUniqueId());
            if (d != null && d.isAlive() && campKey.equals(d.getCampKey())) {
                count++;
            }
        }
        return count;
    }

    /**
     * Retourne le label affiché dans le header du scoreboard selon l'état.
     */
    private String getStateLabel(GameState state) {
        switch (state) {
            case GRACE: return "§aGRACE";
            case PLAYING: return "§6PARTIE";
            case MEETUP: return "§cMEETUP";
            default: return "§7?";
        }
    }

    /**
     * Scoreboard simplifié pour les spectateurs : stats globales, pas d'identités.
     */
    public void updateSpectatorScoreboard(Player player) {
        UUID uuid = player.getUniqueId();
        Scoreboard sb = playerScoreboards.get(uuid);

        if (sb != null && sb != player.getScoreboard()) {
            playerScoreboards.remove(uuid);
            lastEntries.remove(uuid);
            sb = null;
        }

        if (sb == null || sb.getObjective("uhc") == null) {
            sb = Bukkit.getScoreboardManager().getNewScoreboard();
            player.setScoreboard(sb);
            Objective obj = sb.registerNewObjective("uhc", "dummy");
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            obj.setDisplayName("§7§l[SPEC " + ConfigUtil.getGameName().toUpperCase() + "]");
            playerScoreboards.put(uuid, sb);
        }

        Set<String> previous = lastEntries.remove(uuid);
        if (previous != null) {
            for (String entry : previous) {
                sb.resetScores(entry);
            }
        }

        Objective obj = sb.getObjective("uhc");
        int line = 15;
        Set<String> current = new HashSet<>();

        int aliveCount = 0;
        int specCount = 0;
        int villageCount = 0;
        int mafiaCount = 0;
        int indieCount = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            PlayerData d = this.plugin.getRoleManager().getData(online.getUniqueId());
            if (d == null) continue;
            if (d.isAlive()) {
                aliveCount++;
                if (d.getCampKey() != null) {
                    switch (d.getCampKey()) {
                        case "village": villageCount++; break;
                        case "mafia": mafiaCount++; break;
                        default: indieCount++; break;
                    }
                }
            } else {
                specCount++;
            }
        }

        addLine(obj, current, "§8§m═════════════════════", line--);
        addLine(obj, current, " §c☠ Mode Spectateur", line--);
        addLine(obj, current, "§8§m═════════════════════", line--);

        addLine(obj, current, " §e♦ §7Vivants: §f" + aliveCount + "§7/" + Bukkit.getOnlinePlayers().size(), line--);
        addLine(obj, current, " §a♦ §7Village: §f" + villageCount, line--);
        addLine(obj, current, " §c♦ §7Mafia: §f" + mafiaCount, line--);
        addLine(obj, current, " §5♦ §7Indé: §f" + indieCount, line--);
        addLine(obj, current, " §8♦ §7Morts: §f" + specCount, line--);

        addLine(obj, current, "§8§m───────────────────", line--);

        World gameWorld = plugin.getWorldManager().getGameWorld();
        double border = gameWorld != null ? gameWorld.getWorldBorder().getSize() / 2 : 0;
        addLine(obj, current, " §e♦ §7Bordure: §f" + (int) border, line--);

        addLine(obj, current, " §e♦ §7Épisode: §f" + this.plugin.getGameManager().getCurrentEpisode(), line--);

        GameState state = this.plugin.getGameManager().getState();
        String phase = state == GameState.GRACE ? "§a⛏ Minage" :
                       state == GameState.PLAYING ? (this.plugin.getGameManager().isDay() ? "§e☀ Jour" : "§8☾ Nuit") :
                       state == GameState.MEETUP ? "§c☠ Meetup" : "§7?";
        addLine(obj, current, " §e♦ §7Phase: " + phase, line--);

        this.plugin.getColorManager().applyToScoreboard(sb, uuid);
        lastEntries.put(uuid, current);
    }

    private String formatTime(int totalSeconds) {
        int min = totalSeconds / 60;
        int sec = totalSeconds % 60;
        return String.format("%02d:%02d", min, sec);
    }

    private void addLine(Objective obj, Set<String> tracker, String text, int score) {
        obj.getScore(text).setScore(score);
        tracker.add(text);
    }

    public void updateTabHealth(Player player) {
        Scoreboard sb = player.getScoreboard();
        for (Player online : Bukkit.getOnlinePlayers()) {
            PlayerData data = this.plugin.getRoleManager().getData(online.getUniqueId());
            if (data == null) continue;

            String healthText;
            if (data.isAlive()) {
                double hearts = online.getHealth() / 2.0;
                String color;
                if (hearts >= 8) color = "§a";
                else if (hearts >= 4) color = "§e";
                else if (hearts >= 2) color = "§c";
                else color = "§4";

                int fullHearts = (int) hearts;
                StringBuilder heartsStr = new StringBuilder(color);
                for (int i = 0; i < Math.min(fullHearts, 10); i++) heartsStr.append("❤");
                healthText = heartsStr.toString() + " " + color + String.format("%.1f", hearts);
            } else {
                healthText = "§8☠";
            }

            String teamName = "hp_" + online.getName().substring(0, Math.min(14, online.getName().length()));
            Team team = sb.getTeam(teamName);
            if (team == null) team = sb.registerNewTeam(teamName);
            team.setPrefix(healthText + " ");
            team.addEntry(online.getName());
        }
    }

    public void updateTabFooter(Player player) {
        String header = "§6§l═══════════════════════\n"
                + "§6§l  ★ " + ConfigUtil.getGameName().toUpperCase() + " ★\n"
                + "§6§l═══════════════════════";
        String footer = "§6§l═══════════════════════\n"
                + EffectManager.getEffectsFooter(player)
                + "\n§6§l═══════════════════════";
        MessageUtil.sendTabHeaderFooter(player, header, footer);
    }
}
