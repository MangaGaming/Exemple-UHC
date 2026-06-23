package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.listener.divers.ModToolListener;
import fr.uhcroles.plugin.listener.divers.ScenarioListener;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class GameManager {

    private final Main plugin;
    private GameState state = GameState.WAITING;
    private BukkitRunnable episodeTimer;
    private BukkitRunnable graceTimer;
    private int currentEpisode = 0;
    private boolean isDay = true;
    private long gameStartTime = 0;

    public GameState getState() { return state; }
    public void setState(GameState state) { this.state = state; }

    public GameManager(Main plugin) {
        this.plugin = plugin;
    }

    public void startGame() {
        if (state != GameState.WAITING) return;

        if (plugin.getWorldManager().isGenerating()) {
            MessageUtil.broadcast("§c§lGénération de la carte en cours... (" +
                (int)(plugin.getWorldManager().getGenerationProgress() * 100) + "%)");
            return;
        }

        int minPlayers = ConfigUtil.getInt("game.min-players", 4);
        if (Bukkit.getOnlinePlayers().size() < minPlayers) {
            MessageUtil.broadcast("§cPas assez de joueurs ! Minimum: " + minPlayers);
            return;
        }

        setState(GameState.STARTING);
        MessageUtil.broadcast("§6§lLa partie commence dans 5 secondes...");
        MessageUtil.broadcastSound(Sound.NOTE_PLING, 0.5f, 1.2f);

        new BukkitRunnable() {
            int countdown = 5;
            @Override
            public void run() {
                if (countdown <= 0) {
                    cancel();
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        p.playSound(p.getLocation(), Sound.LEVEL_UP, 1.0f, 1.0f);
                    }
                    launchGame();
                    return;
                }

                World lobbyWorld = plugin.getWorldManager().getLobbyWorld();
                byte[] colors = {14, 1, 4, 5, 3};
                if (lobbyWorld != null) {
                    plugin.getLobbyManager().setPlatformColor(lobbyWorld, colors[countdown % colors.length]);
                }

                MessageUtil.broadcast("§6§l" + countdown + "...");
                for (Player p : Bukkit.getOnlinePlayers()) {
                    String pulse = countdown <= 3 ? "§c§l" : "§6§l";
                    MessageUtil.sendTitle(p, pulse + countdown, "§7§oPréparez-vous...", 2, 25, 5);
                    if (countdown <= 3) {
                        p.playSound(p.getLocation(), Sound.NOTE_PLING, 1.0f, 1.5f);
                        p.playSound(p.getLocation(), Sound.NOTE_PLING, 0.6f, 0.8f);
                    } else {
                        p.playSound(p.getLocation(), Sound.CLICK, 1.0f, 1.0f);
                    }
                }
                countdown--;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void launchGame() {
        gameStartTime = System.currentTimeMillis();
        for (World world : Bukkit.getWorlds()) {
            setupUHCRules(world);
        }

        plugin.getHUDManager().startTicker();
        plugin.getLobbyManager().stopLobbyTicker();

        boolean meetupMode = ConfigUtil.getBoolean("meetup.enabled", false);

        // Reset all players — clear inventory, effects, health, food
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.getInventory().clear();
            player.getInventory().setArmorContents(null);
            for (org.bukkit.potion.PotionEffect effect : player.getActivePotionEffects()) {
                player.removePotionEffect(effect.getType());
            }
            player.setHealth(20.0);
            player.setFoodLevel(20);
            player.setSaturation(20.0f);
            player.setLevel(0);
            player.setExp(0);
        }

        // Apply Night Vision if enabled (scenario)
        ScenarioListener.applyNightVisionToAll();

        // Put moderators in spectator mode — they don't get roles or items
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (plugin.getModeratorManager().isModerator(player.getUniqueId())) {
                PlayerData data = plugin.getRoleManager().getData(player.getUniqueId());
                if (data == null) {
                    plugin.getRoleManager().createPlayerData(player);
                    data = plugin.getRoleManager().getData(player.getUniqueId());
                }
                if (data != null) {
                    data.setAlive(false);
                    data.setSpectator(true);
                    data.setModerator(true);
                }
                plugin.getSpectatorManager().makeSpectator(player);
                // Give mod items after clearing inventory
                ModToolListener.giveModItems(player);
                player.sendMessage("§6Vous êtes modérateur. Vous observez la partie en spectateur.");
            }
        }

        // Teleport all alive (non-moderator) players from lobby to game world
        World gameWorld = plugin.getWorldManager().getGameWorld();
        if (gameWorld == null) {
            plugin.getLogger().severe("Monde de jeu (world_uhc) introuvable ! Les joueurs ne peuvent pas être téléportés.");
        } else {
            // Sécurise le spawn avant la téléportation
            int spawnY = Math.max(80, gameWorld.getHighestBlockYAt(0, 0) + 2);
            gameWorld.setSpawnLocation(0, spawnY, 0);
            plugin.getLogger().info("Spawn sécurisé de world_uhc à (0, " + spawnY + ", 0). Téléportement de " + Bukkit.getOnlinePlayers().size() + " joueur(s)...");

            for (Player player : Bukkit.getOnlinePlayers()) {
                if (plugin.getModeratorManager().isModerator(player.getUniqueId())) continue;
                Location spawn = gameWorld.getSpawnLocation();
                player.teleport(spawn);
                plugin.getLogger().info("→ " + player.getName() + " téléporté dans " + spawn.getWorld().getName() + " à " + (int) spawn.getX() + "," + (int) spawn.getY() + "," + (int) spawn.getZ());
            }
        }

        // Load camps & roles, then distribute
        Camp.loadFromConfig(ConfigUtil.getSection("camps"));
        Role.loadFromConfig(ConfigUtil.getSection("roles"));
        plugin.getRoleManager().distributeRoles();

        if (meetupMode) {
            // ─── MEETUP MODE ───
            // 1. Give meetup gear to all alive players
            for (Player player : Bukkit.getOnlinePlayers()) {
                PlayerData data = plugin.getRoleManager().getData(player.getUniqueId());
                if (data != null && data.isAlive()) {
                    plugin.getMeetupManager().giveMeetupGear(player);
                }
            }
            // 2. Border = 300 blocks centered at 0,0
            World meetupWorld = plugin.getWorldManager().getGameWorld();
            if (meetupWorld != null) {
                meetupWorld.getWorldBorder().setCenter(0, 0);
                meetupWorld.getWorldBorder().setSize(300);
                // 3. Random teleport within the border
                meetupScatterPlayers(meetupWorld, 300);
            }
            // 4. Start scoreboard ticker
            plugin.getScoreboardManager().startTicker();
            // 5. Start meetup reveal countdown only (no TP, no gear, no border change)
            plugin.getMeetupManager().startMeetup(true);
        } else {
            // ─── NORMAL UHC MODE ───
            // Give starting kit from config
            boolean kitEnabled = ConfigUtil.getBoolean("starting-kit.enabled", true);
            if (kitEnabled) {
                for (String itemStr : ConfigUtil.getStringList("starting-kit.items")) {
                    ItemStack item = Role.parseItem(itemStr);
                    if (item == null || ScenarioListener.isBowBlocked(item)) continue;
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        if (plugin.getModeratorManager().isModerator(player.getUniqueId())) continue;
                        player.getInventory().addItem(item.clone());
                    }
                }
            }

            scatterPlayers();

            double borderSize = ConfigUtil.getDouble("game.border.initial-size", 2000);
            World world = plugin.getWorldManager().getGameWorld();
            world.getWorldBorder().setCenter(0, 0);
            world.getWorldBorder().setSize(borderSize);

            setState(GameState.GRACE);
            plugin.getScoreboardManager().startTicker();
            int invincibilitySeconds = ConfigUtil.getInt("game.invincibility-seconds", 30);
            int graceSeconds = ConfigUtil.getInt("game.grace-period-seconds", 1200);

            // Message d'invincibilité
            MessageUtil.broadcast("§6§lPériode d'invincibilité ! §f" + invincibilitySeconds + "s sans dégâts.");
            MessageUtil.broadcastTitle("§6§lINVINCIBILITÉ", "§fProtégé pendant " + invincibilitySeconds + "s");

            // BossBar pour le compte à rebours de la période de minage
            for (Player p : Bukkit.getOnlinePlayers()) {
                BossBarManager.showCountdown(p, "§a§lMinage", graceSeconds * 20);
            }
            GameEventLogger.log(GameEventLogger.EventType.BORDER_SHRINK, "§eDébut de la période de minage (" + graceSeconds + "s)", world.getWorldBorder().getCenter());

            graceTimer = new BukkitRunnable() {
                int remaining = graceSeconds;
                @Override
                public void run() {
                    if (remaining <= 0) {
                        cancel();
                        setState(GameState.PLAYING);
                        BossBarManager.removeAll();
                        MessageUtil.broadcast("§c§lLe PvP est activé !");
                        MessageUtil.broadcastTitle("§c§lPvP ACTIVÉ", "§7§oQue le combat commence...");
                        MessageUtil.broadcastSound(Sound.WITHER_SPAWN, 1.0f, 0.8f);
                        MessageUtil.broadcastSound(Sound.GLASS, 0.5f, 1.5f);
                        plugin.getRoleManager().revealAllRoles();
                        startEpisodeTimer();
                        return;
                    }
                    if (remaining % 60 == 0 || remaining <= 10) {
                        MessageUtil.broadcast("§eMinage: " + remaining + "s restantes");
                    }
                    remaining--;
                }
            };
            graceTimer.runTaskTimer(plugin, 0L, 20L);

            // ── Tension effect: private action bar during first 60s ──
            new BukkitRunnable() {
                int tick = 0;
                @Override
                public void run() {
                    if (tick >= 120 || getState() != GameState.GRACE) {
                        cancel();
                        return;
                    }
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        PlayerData pData = plugin.getRoleManager().getData(p.getUniqueId());
                        if (pData != null && pData.isAlive() && !pData.isModerator()) {
                            MessageUtil.sendActionBar(p, "§8§l...");
                        }
                    }
                    tick++;
                }
            }.runTaskTimer(plugin, 0L, 30L); // every 1.5s for 60s
        }
    }

    private void startEpisodeTimer() {
        int episodeLength = ConfigUtil.getInt("game.episode-length-minutes", 20);
        int totalTicks = episodeLength * 60 * 20;
        currentEpisode = 1;
        notifyEpisode();

        episodeTimer = new BukkitRunnable() {
            int tick = 0;
            final int halfPoint = totalTicks / 2;
            @Override
            public void run() {
                if (getState() != GameState.PLAYING && getState() != GameState.MEETUP) {
                    cancel();
                    return;
                }
                tick++;
                World world = plugin.getWorldManager().getGameWorld();

                if (tick == halfPoint) {
                    isDay = false;
                    MessageUtil.broadcastActionBar("§8§lNUIT §7— Les pouvoirs de nuit sont activés !");
                    plugin.getHUDManager().updateAll();
                }
                if (tick >= totalTicks) {
                    tick = 0;
                    currentEpisode++;
                    isDay = true;
                    RoleRevealEffectUtil.playEpisodeTransition(currentEpisode, isDay);
                    plugin.getHUDManager().updateAll();
                    int shrinkStart = ConfigUtil.getInt("game.border.shrink-start-episode", 4);
                    if (currentEpisode >= shrinkStart) {
                        double shrinkSpeed = ConfigUtil.getDouble("game.border.shrink-speed", 50);
                        double currentSize = world.getWorldBorder().getSize();
                        double targetSize = Math.max(100, currentSize - 200);
                        long timeSeconds = (long) ((currentSize - targetSize) / shrinkSpeed);
                        world.getWorldBorder().setSize(targetSize, timeSeconds);
                        MessageUtil.broadcast("§c§lLa bordure rétrécit !");
                        MessageUtil.broadcastTitle("§c§lBORDURE", "§7§oRétrécissement en cours...");
                        MessageUtil.broadcastSound(Sound.AMBIENCE_THUNDER, 1.0f, 0.5f);
                        MessageUtil.broadcastSound(Sound.WITHER_SPAWN, 0.6f, 0.7f);
                        GameEventLogger.log(GameEventLogger.EventType.BORDER_SHRINK,
                                "§cBordure rétrécie: " + (int) currentSize + " → " + (int) targetSize, world.getWorldBorder().getCenter().clone());
                    }
                }

                if (isDay) {
                    world.setTime(0);
                } else {
                    world.setTime(13000);
                }
            }
        };
        episodeTimer.runTaskTimer(plugin, 0L, 1L);
    }

    private void notifyEpisode() {
        MessageUtil.broadcastFadeToBlack(10);
        MessageUtil.broadcastTitle("§6§lÉpisode " + currentEpisode, "§fQue le meilleur gagne !");
        MessageUtil.broadcastSound(Sound.LEVEL_UP, 1.0f, 1.2f);
        MessageUtil.broadcastSound(Sound.AMBIENCE_THUNDER, 0.4f, 0.6f);
    }

    private void scatterPlayers() {
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        Collections.shuffle(players);
        double borderSize = ConfigUtil.getDouble("game.border.initial-size", 2000);
        double radius = borderSize / 2 * 0.8;
        World world = plugin.getWorldManager().getGameWorld();

        for (Player player : players) {
            if (plugin.getModeratorManager().isModerator(player.getUniqueId())) continue;
            double angle = Math.random() * 2 * Math.PI;
            double dist = Math.random() * radius;
            double x = Math.cos(angle) * dist;
            double z = Math.sin(angle) * dist;
            int y = world.getHighestBlockYAt((int) x, (int) z) + 1;
            player.teleport(new Location(world, x, y, z));
        }
    }

    /**
     * Scatter all alive players randomly within a given border size.
     * Used by meetup mode at game launch.
     */
    private void meetupScatterPlayers(World world, double borderSize) {
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        Collections.shuffle(players);
        double radius = borderSize / 2 * 0.8;

        for (Player player : players) {
            PlayerData data = plugin.getRoleManager().getData(player.getUniqueId());
            if (data != null && !data.isAlive()) continue;

            double angle = Math.random() * 2 * Math.PI;
            double dist = Math.random() * radius;
            double x = Math.cos(angle) * dist;
            double z = Math.sin(angle) * dist;
            int y = world.getHighestBlockYAt((int) x, (int) z) + 1;
            player.teleport(new Location(world, x, y, z));
        }
    }

    public void setupUHCRules(World world) {
        world.setGameRuleValue("naturalRegeneration", "false");
        world.setGameRuleValue("doDaylightCycle", "false");
        world.setGameRuleValue("mobGriefing", "false");
        world.setGameRuleValue("doWeatherCycle", "false");
        world.setStorm(false);
        world.setThundering(false);
    }

    public void stopGame() {
        setState(GameState.ENDED);
        if (episodeTimer != null) episodeTimer.cancel();
        if (graceTimer != null) graceTimer.cancel();
        plugin.getScoreboardManager().stopTicker();
        plugin.getHUDManager().stopTicker();
        MessageUtil.broadcast("§c§lLa partie est terminée !");

        // Remettre le jeu à l'état initial pour faciliter le relancement
        resetToInitialState();
    }

    /**
     * Annule tous les timers sans faire de reset.
     * Utilisé exclusivement lors de la désactivation du plugin.
     */
    public void cancelTimers() {
        if (episodeTimer != null) episodeTimer.cancel();
        if (graceTimer != null) graceTimer.cancel();
    }

    private void resetToInitialState() {
        World world = plugin.getWorldManager().getGameWorld();

        // Réinitialiser tous les joueurs (inventaire, effets, santé, téléportation au lobby)
        for (Player player : Bukkit.getOnlinePlayers()) {
            World lobby = plugin.getWorldManager().getLobbyWorld();
            if (lobby != null) {
                player.teleport(lobby.getSpawnLocation());
            } else {
                player.teleport(world != null ? world.getSpawnLocation() : Bukkit.getWorlds().get(0).getSpawnLocation());
            }

            player.getInventory().clear();
            player.getInventory().setArmorContents(null);
            for (org.bukkit.potion.PotionEffect effect : player.getActivePotionEffects()) {
                player.removePotionEffect(effect.getType());
            }
            player.setHealth(20.0);
            player.setFoodLevel(20);
            player.setSaturation(20.0f);
            player.setLevel(0);
            player.setExp(0);
            player.setGameMode(GameMode.SURVIVAL);
            player.setAllowFlight(false);
            player.setFlying(false);
            player.setFlySpeed(0.1f);
            player.setWalkSpeed(0.2f);

            org.bukkit.scoreboard.ScoreboardManager sm = Bukkit.getScoreboardManager();
            if (sm != null) {
                player.setScoreboard(sm.getNewScoreboard());
            }

            plugin.getSpectatorManager().removeSpectator(player);
        }

        // Réinitialiser le monde (bordure, temps)
        if (world != null) {
            world.getWorldBorder().setCenter(0, 0);
            world.getWorldBorder().setSize(25);
            world.setTime(0);
        }

        // Réinitialiser les variables de jeu
        currentEpisode = 0;
        isDay = true;
        gameStartTime = 0;

        // Réinitialiser les managers
        plugin.getRoleManager().clearData();
        plugin.getScoreboardManager().reset();
        plugin.getHUDManager().stopTicker();
        BossBarManager.removeAll();
        fr.uhcroles.plugin.gui.ModerationPanel.clearAll();
        fr.uhcroles.plugin.util.EffectManager.clearAll();

        // Passer en attente et relancer le ticker du lobby uniquement si le plugin est actif
        setState(GameState.WAITING);
        if (plugin.isEnabled()) {
            plugin.getLobbyManager().startLobbyTicker();
        }

        MessageUtil.broadcast("§a§lLe jeu est prêt pour une nouvelle partie !");
    }

    public void forcePvP() {
        if (getState() != GameState.GRACE) {
            MessageUtil.broadcast("§cImpossible d'activer le PvP : état du jeu invalide (§e" + state + "§c).");
            return;
        }
        if (graceTimer != null) {
            graceTimer.cancel();
            graceTimer = null;
        }
        setState(GameState.PLAYING);
        MessageUtil.broadcast("§c§lLe PvP est activé par un administrateur !");
        MessageUtil.broadcastSound(Sound.WITHER_SPAWN);
        plugin.getRoleManager().revealAllRoles();
        startEpisodeTimer();
    }

    public void forceMeetup() {
        if (getState() != GameState.PLAYING) {
            MessageUtil.broadcast("§cImpossible de lancer le meetup : état du jeu invalide (§e" + state + "§c).");
            return;
        }
        plugin.getMeetupManager().startMeetup();
    }

    public int getCurrentEpisode() { return currentEpisode; }
    public boolean isDay() { return isDay; }
    public long getGameStartTime() { return gameStartTime; }
}
