package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class LobbyManager implements Listener {

    private final Main plugin;
    private BukkitRunnable lobbyTicker;
    private BukkitRunnable lobbyParticles;

    private static final int PLATFORM_Y = 100;
    private static final int PLATFORM_RADIUS = 75;

    public LobbyManager(Main plugin) {
        this.plugin = plugin;
    }

    public void buildPlatform(World world) {
        // Build the glass platform (circular) — le monde est en void,
        // il n'y a rien en dessous automatiquement.
        for (int x = -PLATFORM_RADIUS; x <= PLATFORM_RADIUS; x++) {
            for (int z = -PLATFORM_RADIUS; z <= PLATFORM_RADIUS; z++) {
                if (x * x + z * z > (PLATFORM_RADIUS) * (PLATFORM_RADIUS)) continue;
                Block block = world.getBlockAt(x, PLATFORM_Y, z);
                block.setType(Material.STAINED_GLASS);
                block.setData((byte) 0);
                world.getBlockAt(x, PLATFORM_Y + 1, z).setType(Material.AIR);
                world.getBlockAt(x, PLATFORM_Y + 2, z).setType(Material.AIR);
            }
        }
        world.setSpawnLocation(0, PLATFORM_Y + 1, 0);
        world.getWorldBorder().setCenter(0, 0);
        world.getWorldBorder().setSize(50);

        startParticles(world);
    }

    public void setPlatformColor(World world, byte colorData) {
        for (int x = -PLATFORM_RADIUS; x <= PLATFORM_RADIUS; x++) {
            for (int z = -PLATFORM_RADIUS; z <= PLATFORM_RADIUS; z++) {
                if (x * x + z * z > PLATFORM_RADIUS * PLATFORM_RADIUS) continue;
                Block block = world.getBlockAt(x, PLATFORM_Y, z);
                if (block.getType() == Material.STAINED_GLASS) {
                    block.setData(colorData);
                }
            }
        }
    }

    // ── XP Bar Ticker ──

    public void updateLobbyInfo() {
        int count = Bukkit.getOnlinePlayers().size();
        int max = ConfigUtil.getInt("game.max-players", 40);
        float progress = Math.min(1.0f, (float) count / (float) Math.max(1, max));
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.setLevel(count);
            p.setExp(progress);
        }
        updateLobbyScoreboards();
    }

    /**
     * Met à jour la barre d'XP du lobby (niveau + progression).
     * Alias pour {@link #updateLobbyInfo()} — utilisé par les listeners.
     */
    public void updateLobbyXp() {
        int count = Bukkit.getOnlinePlayers().size();
        int max = ConfigUtil.getInt("game.max-players", 40);
        float progress = Math.min(1.0f, (float) count / (float) Math.max(1, max));
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.setLevel(count);
            p.setExp(progress);
        }
    }

    /**
     * Reconstruit et envoie le scoreboard du lobby pour tous les joueurs en ligne.
     */
    public void updateLobbyScoreboards() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            sendLobbyScoreboard(p);
        }
    }

    public void startLobbyTicker() {
        if (lobbyTicker != null) return;
        lobbyTicker = new BukkitRunnable() {
            @Override
            public void run() {
                updateLobbyInfo();
            }
        };
        lobbyTicker.runTaskTimer(plugin, 0L, 20L);
    }

    public void stopLobbyTicker() {
        if (lobbyTicker != null) {
            lobbyTicker.cancel();
            lobbyTicker = null;
        }
    }

    // ── Lobby Particles ──

    public void startParticles(World world) {
        stopParticles();
        lobbyParticles = new BukkitRunnable() {
            final Random random = new Random();
            final Effect[] effects = {Effect.HAPPY_VILLAGER, Effect.ENDER_SIGNAL, Effect.NOTE, Effect.WITCH_MAGIC, Effect.SPELL};

            @Override
            public void run() {
                for (int i = 0; i < 3; i++) {
                    double angle = random.nextDouble() * 2 * Math.PI;
                    double radius = random.nextDouble() * PLATFORM_RADIUS;
                    double x = Math.cos(angle) * radius;
                    double z = Math.sin(angle) * radius;
                    Location loc = new Location(world, x, PLATFORM_Y + 1 + random.nextDouble() * 2, z);
                    Effect effect = effects[random.nextInt(effects.length)];
                    world.playEffect(loc, effect, 0);
                }
            }
        };
        lobbyParticles.runTaskTimer(plugin, 20L, 8L);
    }

    public void stopParticles() {
        if (lobbyParticles != null) {
            lobbyParticles.cancel();
            lobbyParticles = null;
        }
    }

    // ── Event Handlers ──

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (this.plugin.getGameManager().getState() != GameState.WAITING) return;
        if (e.getTo() == null) return;
        if (e.getTo().getY() < PLATFORM_Y - 5) {
            e.setTo(new Location(e.getTo().getWorld(), e.getTo().getX(), PLATFORM_Y + 1, e.getTo().getZ()));
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (this.plugin.getGameManager().getState() == GameState.WAITING || this.plugin.getGameManager().getState() == GameState.STARTING) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent e) {
        if (this.plugin.getGameManager().getState() == GameState.WAITING) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent e) {
        if (this.plugin.getGameManager().getState() == GameState.WAITING) {
            e.setCancelled(true);
        }
    }

    private final java.util.Map<UUID, Scoreboard> lobbyScoreboards = new ConcurrentHashMap<>();
    private final java.util.Set<UUID> welcomedPlayers = ConcurrentHashMap.newKeySet();

    private Scoreboard buildLobbyScoreboard(Player player) {
        Scoreboard sb = lobbyScoreboards.get(player.getUniqueId());
        if (sb == null) {
            sb = Bukkit.getScoreboardManager().getNewScoreboard();
            lobbyScoreboards.put(player.getUniqueId(), sb);
        }
        player.setScoreboard(sb);

        Objective obj = sb.getObjective("lobby");
        if (obj != null) {
            obj.unregister();
        }
        obj = sb.registerNewObjective("lobby", "dummy");
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        obj.setDisplayName("§6§l[" + ConfigUtil.getGameName().toUpperCase() + "]");

        int line = 10;

        obj.getScore("§8§m════════════════").setScore(line--);
        obj.getScore("§6§l★ WAITING").setScore(line--);
        obj.getScore("§8§m════════════════").setScore(line--);

        int count = Bukkit.getOnlinePlayers().size();
        int max = ConfigUtil.getInt("game.max-players", 40);
        obj.getScore(" §e♦ §7Joueurs: §f" + count + "§7/§f" + max).setScore(line--);

        obj.getScore("§8§m──────────────────").setScore(line--);

        boolean hasHost = !ConfigUtil.getStringList("hosts").isEmpty();
        if (hasHost) {
            List<String> hosts = ConfigUtil.getStringList("hosts");
            obj.getScore(" §6♦ §7Host: §f" + hosts.get(0)).setScore(line--);
        } else {
            obj.getScore(" §c♦ §7Host: §fNon défini").setScore(line--);
        }

        obj.getScore(" §e♦ §7Version: §f1.0.0").setScore(line--);
        obj.getScore("§8§m──────────────────").setScore(line--);

        return sb;
    }

    public void sendLobbyScoreboard(Player player) {
        buildLobbyScoreboard(player);
    }
}
