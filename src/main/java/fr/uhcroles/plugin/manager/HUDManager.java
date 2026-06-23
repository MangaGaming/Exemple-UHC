package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class HUDManager {

    private final Main plugin;
    private BukkitRunnable ticker;
    private int tickCount = 0;
    private int rotationIndex = 0;
    private int rotationInterval = 3;
    private long meetupStartTime = 0;
    private GameState lastState = GameState.WAITING;

    public HUDManager(Main plugin) {
        this.plugin = plugin;
    }

    public void startTicker() {
        stopTicker();
        ticker = new BukkitRunnable() {
            @Override
            public void run() {
                tickCount++;
                if (tickCount >= rotationInterval) {
                    tickCount = 0;
                    rotationIndex = (rotationIndex + 1) % 5;
                }
                updateAll();
            }
        };
        ticker.runTaskTimer(plugin, 0L, 10L);
    }

    public void stopTicker() {
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
        tickCount = 0;
        rotationIndex = 0;
        meetupStartTime = 0;
        lastState = GameState.WAITING;
    }

    public void updateAll() {
        GameState state = plugin.getGameManager().getState();

        if (state == GameState.STARTING || state == GameState.ENDED) {
            return;
        }

        if (state != lastState) {
            if (state == GameState.MEETUP) {
                meetupStartTime = System.currentTimeMillis();
            } else {
                meetupStartTime = 0;
            }
            lastState = state;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            String message = getMessageForPlayer(player, state);
            MessageUtil.sendActionBar(player, message);

            if (ConfigUtil.getBoolean("visual.border-warning", true)) {
                checkBorderProximity(player);
            }
        }
    }

    private void checkBorderProximity(Player player) {
        World gameWorld = plugin.getWorldManager().getGameWorld();
        if (gameWorld == null) return;

        WorldBorder border = gameWorld.getWorldBorder();
        double distToBorder = getDistanceToBorder(player, border);

        if (distToBorder < 20) {
            if (tickCount % 5 == 0) {
                player.getWorld().playEffect(player.getLocation().add(0, 1, 0), Effect.MOBSPAWNER_FLAMES, 0);
            }
        } else if (distToBorder < 50) {
            if (tickCount % 10 == 0) {
                player.getWorld().playEffect(player.getLocation().add(0, 1, 0), Effect.SMOKE, 0);
            }
        }
    }

    public void setRotationInterval(int ticks) {
        this.rotationInterval = Math.max(1, ticks);
    }

    private String getMessageForPlayer(Player player, GameState state) {
        if (state == GameState.WAITING) {
            return getWaitingMessage();
        }

        String separator = " §8| ";
        List<String> segments = new ArrayList<>();

        switch (state) {
            case GRACE:
                segments.add(getGraceSegment());
                segments.add(getDirectionSegment(player));
                segments.add(getHealthSegment(player));
                break;
            case PLAYING:
                segments.add(getPhaseSegment());
                segments.add(getDirectionSegment(player));
                segments.add(getHealthSegment(player));
                segments.add(getKillsSegment(player));
                break;
            case MEETUP:
                segments.add(getMeetupSegment());
                segments.add(getDirectionSegment(player));
                segments.add(getHealthSegment(player));
                segments.add(getKillsSegment(player));
                break;
            default:
                return "§6§l[" + ConfigUtil.getGameName().toUpperCase() + "] §eEn attente...";
        }

        return String.join(separator, segments);
    }

    private String getWaitingMessage() {
        WorldManager wm = plugin.getWorldManager();

        if (wm != null && wm.isGenerating()) {
            float progress = wm.getGenerationProgress();
            int percent = (int) (progress * 100);
            return "§6§l[" + ConfigUtil.getGameName().toUpperCase() + "] §eGénération de la carte... §b" + percent + "%";
        }

        int online = Bukkit.getOnlinePlayers().size();
        int max = Bukkit.getMaxPlayers();
        return "§6§l[" + ConfigUtil.getGameName().toUpperCase() + "] §eEn attente de joueurs... §7(" + online + "/" + max + ")";
    }

    private String getGraceSegment() {
        long elapsed = (System.currentTimeMillis() - plugin.getGameManager().getGameStartTime()) / 1000;
        int invincibilitySeconds = ConfigUtil.getInt("game.invincibility-seconds", 30);
        int graceSeconds = ConfigUtil.getInt("game.grace-period-seconds", 1200);

        // Afficher invincibilité si encore en cours
        if (elapsed < invincibilitySeconds) {
            int remaining = (int) (invincibilitySeconds - elapsed);
            int minutes = remaining / 60;
            int seconds = remaining % 60;
            return "§a§lINVINCIBILITÉ §7" + String.format("%02d:%02d", minutes, seconds);
        }

        // Sinon afficher PvP countdown
        int remaining = Math.max(0, graceSeconds - (int) elapsed);
        int minutes = remaining / 60;
        int seconds = remaining % 60;
        return "§c§lPvP §7" + String.format("%02d:%02d", minutes, seconds);
    }

    private String getPhaseSegment() {
        GameManager gm = plugin.getGameManager();
        String phase = gm.isDay() ? "§e☀ JOUR" : "§8☾ NUIT";
        return phase;
    }

    private String getDirectionSegment(Player player) {
        Location loc = player.getLocation();
        double dx = 0 - loc.getX();
        double dz = 0 - loc.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        int distInt = (int) dist;

        double angle = Math.toDegrees(Math.atan2(-dx, dz));
        double yaw = loc.getYaw();
        if (yaw < 0) yaw += 360;
        double relAngle = (angle - yaw + 360) % 360;

        String arrow;
        String color;
        if (dist < 50) {
            color = "§a";
        } else if (dist < 200) {
            color = "§e";
        } else {
            color = "§c";
        }

        if (relAngle >= 337.5 || relAngle < 22.5) {
            arrow = "§f▲";
        } else if (relAngle >= 22.5 && relAngle < 67.5) {
            arrow = "§f◤";
        } else if (relAngle >= 67.5 && relAngle < 112.5) {
            arrow = "§f▶";
        } else if (relAngle >= 112.5 && relAngle < 157.5) {
            arrow = "§f◥";
        } else if (relAngle >= 157.5 && relAngle < 202.5) {
            arrow = "§f▼";
        } else if (relAngle >= 202.5 && relAngle < 247.5) {
            arrow = "§f◢";
        } else if (relAngle >= 247.5 && relAngle < 292.5) {
            arrow = "§f◀";
        } else {
            arrow = "§f◣";
        }

        return color + arrow + " §7" + distInt + "m";
    }

    private String getHealthSegment(Player player) {
        double health = Math.min(20.0, player.getHealth());
        String hearts = buildHeartBar(health);
        return hearts;
    }

    private String buildHeartBar(double health) {
        int fullHearts = (int) (health / 2);
        int halfHeart = (health % 2 >= 1) ? 1 : 0;
        int emptyHearts = 10 - fullHearts - halfHeart;

        StringBuilder sb = new StringBuilder();
        String color = health >= 16 ? "§a" : health >= 10 ? "§e" : health >= 4 ? "§c" : "§4";
        sb.append(color);
        for (int i = 0; i < fullHearts; i++) sb.append("❤");
        if (halfHeart > 0) sb.append("♥");
        for (int i = 0; i < emptyHearts; i++) sb.append("§8♡");
        return sb.toString();
    }

    private String getKillsSegment(Player player) {
        PlayerData data = plugin.getRoleManager().getData(player.getUniqueId());
        int kills = data != null ? data.getKills() : 0;
        String killIcon = kills >= 5 ? "§c☠" : "§6⚔";
        return killIcon + " §7" + kills;
    }

    private String getMeetupSegment() {
        if (meetupStartTime == 0) return "§6⚔ MEETUP";
        long elapsed = (System.currentTimeMillis() - meetupStartTime) / 1000;
        int minutes = (int) (elapsed / 60);
        int seconds = (int) (elapsed % 60);
        return "§6⚔ MEETUP §7" + String.format("%02d:%02d", minutes, seconds);
    }

    /**
     * Calculate the distance from a player to the nearest border edge.
     */
    private double getDistanceToBorder(Player player, WorldBorder border) {
        Location center = border.getCenter();
        double size = border.getSize();
        double halfSize = size / 2.0;

        double dx = Math.abs(player.getLocation().getX() - center.getX());
        double dz = Math.abs(player.getLocation().getZ() - center.getZ());

        double distX = halfSize - dx;
        double distZ = halfSize - dz;

        return Math.min(distX, distZ);
    }
}
