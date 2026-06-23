package fr.uhcroles.plugin;

import fr.uhcroles.plugin.command.UHCCommand;
import fr.uhcroles.plugin.command.ColorCommand;
import fr.uhcroles.plugin.command.AnnonceCommand;
import fr.uhcroles.plugin.command.WorldCommand;
import fr.uhcroles.plugin.gui.AdminClickHandler;
import fr.uhcroles.plugin.gui.ColorClickListener;
import fr.uhcroles.plugin.listener.divers.ModToolListener;
import fr.uhcroles.plugin.gui.ModPanelListener;
import fr.uhcroles.plugin.gui.ModerationPanel;
import fr.uhcroles.plugin.listener.divers.*;
import fr.uhcroles.plugin.listener.roles.independant.MercenaireListener;
import fr.uhcroles.plugin.listener.roles.independant.TraqueurListener;
import fr.uhcroles.plugin.listener.roles.mafia.EspionListener;
import fr.uhcroles.plugin.listener.roles.mafia.SicarioListener;
import fr.uhcroles.plugin.listener.roles.village.BerserkerListener;
import fr.uhcroles.plugin.listener.roles.village.HealerListener;
import fr.uhcroles.plugin.manager.*;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.ConfigUtil;
import fr.uhcroles.plugin.util.EffectManager;
import fr.uhcroles.plugin.util.GameState;
import fr.uhcroles.plugin.util.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public class Main extends JavaPlugin {

    private static Main plugin;

    // Managers
    private GameManager gameManager;
    private RoleManager roleManager;
    private LobbyManager lobbyManager;
    private ChatManager chatManager;
    private UHCScoreboardManager scoreboardManager;
    private HUDManager hudManager;
    private VictoryManager victoryManager;
    private SpectatorManager spectatorManager;
    private ModeratorManager moderatorManager;
    private MeetupManager meetupManager;
    private MapGeneratorManager mapGeneratorManager;
    private ColorManager colorManager;
    private PlayerDamageListener playerDamageListener;
    private WorldManager worldManager;

    @Override
    public void onEnable() {
        plugin = this;

        // Save default config
        saveDefaultConfig();

        // Load camps and roles from config
        Camp.loadFromConfig(getConfig().getConfigurationSection("camps"));
        Role.loadFromConfig(getConfig().getConfigurationSection("roles"));

        getLogger().info("Loaded " + Camp.getAll().size() + " camps and " + Role.getAll().size() + " roles.");

        // Init mapGeneratorManager FIRST (for ore multipliers)
        mapGeneratorManager = new MapGeneratorManager(this);

        // Init world manager (uses ore multipliers from mapGeneratorManager)
        worldManager = new WorldManager(this);
        worldManager.initWorlds();

        // Auto-générer le monde de jeu 5 secondes après le démarrage
        // (permet d'avoir le temps que tout soit bien chargé)
        new BukkitRunnable() {
            @Override
            public void run() {
                if (worldManager.getGameWorld() == null) {
                    getLogger().info("Génération automatique du monde de jeu...");
                    worldManager.regenerateGameWorld();
                }
            }
        }.runTaskLater(this, 100L); // 5 secondes (100 ticks)

        // Init other managers
        gameManager = new GameManager(this);
        roleManager = new RoleManager();
        lobbyManager = new LobbyManager(this);
        chatManager = new ChatManager(this);
        scoreboardManager = new UHCScoreboardManager(this);
        hudManager = new HUDManager(this);
        victoryManager = new VictoryManager(this);
        spectatorManager = new SpectatorManager(this);
        moderatorManager = new ModeratorManager();
        meetupManager = new MeetupManager(this);
        colorManager = new ColorManager();
        playerDamageListener = new PlayerDamageListener(this);

        // Load moderator list from config
        moderatorManager.loadFromConfig();

        // Init PresetManager (create default presets if needed)
        PresetManager.init();

        // Init BossBarManager
        BossBarManager.init();

        // Register listeners
        EffectManager.init(this);
        Bukkit.getPluginManager().registerEvents(new PlayerDeathListener(this), this);
        Bukkit.getPluginManager().registerEvents(playerDamageListener, this);
        Bukkit.getPluginManager().registerEvents(new PlayerJoinQuitListener(this), this);
        Bukkit.getPluginManager().registerEvents(new PlayerInteractListener(), this);
        Bukkit.getPluginManager().registerEvents(new WorldListener(), this);
        Bukkit.getPluginManager().registerEvents(lobbyManager, this);
        Bukkit.getPluginManager().registerEvents(spectatorManager, this);
        Bukkit.getPluginManager().registerEvents(chatManager, this);
        Bukkit.getPluginManager().registerEvents(new AdminClickHandler(this), this);
        Bukkit.getPluginManager().registerEvents(new ModPanelListener(), this);
        // ── Villageois ──
        BerserkerListener berserkerListener = new BerserkerListener(this);
        Bukkit.getPluginManager().registerEvents(berserkerListener, this);
        getCommand("berserk").setExecutor(berserkerListener);
        getCommand("infusion").setExecutor(berserkerListener);

        HealerListener healerListener = new HealerListener(this);
        Bukkit.getPluginManager().registerEvents(healerListener, this);
        getCommand("soigner").setExecutor(healerListener);
        getCommand("regeneration").setExecutor(healerListener);

        // ── Mafia ──
        EspionListener espionListener = new EspionListener(this);
        Bukkit.getPluginManager().registerEvents(espionListener, this);
        getCommand("scan").setExecutor(espionListener);
        getCommand("boussole").setExecutor(espionListener);

        SicarioListener sicarioListener = new SicarioListener(this);
        Bukkit.getPluginManager().registerEvents(sicarioListener, this);
        getCommand("dechainement").setExecutor(sicarioListener);
        getCommand("distance").setExecutor(sicarioListener);

        // ── Indépendant ──
        TraqueurListener traqueurListener = new TraqueurListener(this);
        Bukkit.getPluginManager().registerEvents(traqueurListener, this);
        getCommand("traque").setExecutor(traqueurListener);
        getCommand("detection").setExecutor(traqueurListener);

        MercenaireListener mercenaireListener = new MercenaireListener(this);
        Bukkit.getPluginManager().registerEvents(mercenaireListener, this);
        getCommand("soin").setExecutor(mercenaireListener);
        getCommand("revelation").setExecutor(mercenaireListener);
        Bukkit.getPluginManager().registerEvents(new ColorClickListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ModToolListener(this), this);
        Bukkit.getPluginManager().registerEvents(new OreTrackingListener(), this);
        Bukkit.getPluginManager().registerEvents(new RoleGuiListener(), this);
        Bukkit.getPluginManager().registerEvents(new ScenarioListener(), this);

        // Register commands
        getCommand("uhc").setExecutor(new UHCCommand(this));
        getCommand("color").setExecutor(new ColorCommand());
        getCommand("annonce").setExecutor(new AnnonceCommand(this));
        getCommand("world").setExecutor(new WorldCommand(this));

        // Setup UHC rules for both worlds (delayed - worlds not created yet)
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                setupUHCWorld(worldManager.getLobbyWorld());
                setupUHCWorld(worldManager.getGameWorld());
            }
        }.runTaskLater(this, 5L);

        hudManager.startTicker();

        // Start lobby ticker if game is waiting
        if (gameManager.getState() == GameState.WAITING) {
            lobbyManager.startLobbyTicker();
        }

        // Start freeze tick & combat check
        startFreezeTick();
        startCombatCheck();

        // Start stale PlayerData cleanup (every 60s)
        startStaleDataCleanup();

        getLogger().info("UHC Roles plugin enabled!");
    }

    @Override
    public void onDisable() {
        // Nettoyage minimal pendant la désactivation
        // Ne pas appeler stopGame() qui tenterait de relancer le lobby ticker
        if (gameManager != null) {
            gameManager.cancelTimers();
        }
        if (hudManager != null) {
            hudManager.stopTicker();
        }
        if (lobbyManager != null) {
            lobbyManager.stopLobbyTicker();
            lobbyManager.stopParticles();
        }
        // Cleanup freeze/vanish
        ModerationPanel.clearAll();
        BossBarManager.removeAll();
        getLogger().info("UHC Roles plugin disabled!");
    }

    /**
     * Applique les règles UHC à un monde.
     */
    private void setupUHCWorld(World world) {
        if (world == null) return;
        world.setGameRuleValue("naturalRegeneration", "false");
        world.setGameRuleValue("doDaylightCycle", "false");
        world.setGameRuleValue("mobGriefing", "false");
        world.setGameRuleValue("doWeatherCycle", "false");
        world.setStorm(false);
        world.setThundering(false);
    }

    /**
     * Tick périodique pour les joueurs gelés.
     */
    private void startFreezeTick() {
        new BukkitRunnable() {
            @Override
            public void run() {
                ModerationPanel.tickFreeze();
            }
        }.runTaskTimer(this, 10L, 10L); // toutes les 0.5s
    }

    /**
     * Tick périodique pour vérifier les combats prolongés.
     */
    private void startCombatCheck() {
        new BukkitRunnable() {
            @Override
            public void run() {
                GameState state = gameManager.getState();
                if (state == GameState.PLAYING || state == GameState.MEETUP) {
                    playerDamageListener.checkLongCombats();
                }
            }
        }.runTaskTimer(this, 40L, 40L); // toutes les 2s
    }

    /**
     * Nettoyage périodique des PlayerData orphelins (joueurs déconnectés depuis > 5 min).
     * Empêche les fuites mémoire lors de parties longues.
     */
    private void startStaleDataCleanup() {
        new BukkitRunnable() {
            @Override
            public void run() {
                GameState state = gameManager.getState();
                if (state == GameState.WAITING || state == GameState.ENDED) return;

                long now = System.currentTimeMillis();
                long maxOfflineMs = 5 * 60 * 1000L; // 5 minutes

                for (java.util.UUID uuid : new java.util.ArrayList<>(roleManager.getAllData().stream()
                        .map(PlayerData::getUuid).collect(java.util.stream.Collectors.toList()))) {
                    org.bukkit.entity.Player player = Bukkit.getPlayer(uuid);
                    if (player != null && player.isOnline()) continue;

                    PlayerData data = roleManager.getData(uuid);
                    if (data == null) continue;

                    // Don't cleanup alive players (they might reconnect)
                    if (data.isAlive()) continue;

                    // Cleanup dead/spectator players offline for > 5 minutes
                    long deathTime = data.getDeathTime();
                    if (deathTime > 0 && (now - deathTime) > maxOfflineMs) {
                        roleManager.removePlayerData(uuid);
                    }
                }
            }
        }.runTaskTimer(this, 1200L, 1200L); // every 60 seconds
    }

    public static Main getPlugin() {
        return plugin;
    }

    public GameManager getGameManager() { return gameManager; }
    public RoleManager getRoleManager() { return roleManager; }
    public LobbyManager getLobbyManager() { return lobbyManager; }
    public ChatManager getChatManager() { return chatManager; }
    public UHCScoreboardManager getScoreboardManager() { return scoreboardManager; }
    public HUDManager getHUDManager() { return hudManager; }
    public VictoryManager getVictoryManager() { return victoryManager; }
    public SpectatorManager getSpectatorManager() { return spectatorManager; }
    public ModeratorManager getModeratorManager() { return moderatorManager; }
    public MeetupManager getMeetupManager() { return meetupManager; }
    public WorldManager getWorldManager() { return worldManager; }
    public MapGeneratorManager getMapGeneratorManager() { return mapGeneratorManager; }
    public ColorManager getColorManager() { return colorManager; }
    public PlayerDamageListener getDamageListener() { return playerDamageListener; }
}
