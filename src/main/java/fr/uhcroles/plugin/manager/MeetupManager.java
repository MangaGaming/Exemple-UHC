package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.listener.divers.ScenarioListener;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.logging.Level;

import java.util.Arrays;
import java.util.List;

public class MeetupManager {

    private final Main plugin;
    private boolean gearAndTpDone = false;

    public MeetupManager(Main plugin) {
        this.plugin = plugin;
    }

    /**
     * Full meetup flow — border shrink, teleport, countdown, reveal + gear.
     * Called from /uhc meetup during a game.
     */
    public void startMeetup() {
        startMeetup(false);
    }

    /**
     * @param gearAndTpDone true when meetup gear, border, and teleport have
     *                      already been handled at game launch (meetup mode).
     *                      When true, skips border shrink, teleport, and
     *                      giveMeetupGear — only does countdown + role reveal.
     */
    public void startMeetup(boolean gearAndTpDone) {
        this.gearAndTpDone = gearAndTpDone;
        plugin.getGameManager().setState(GameState.MEETUP);

        World world = plugin.getWorldManager().getGameWorld();
        world.setStorm(true);
        world.setThundering(true);
        new BukkitRunnable() {
            @Override
            public void run() {
                world.setStorm(false);
                world.setThundering(false);
            }
        }.runTaskLater(plugin, 20L);

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.WITHER_SPAWN, 1.0f, 0.8f);
        }

        world.strikeLightningEffect(new Location(world, 0, world.getHighestBlockYAt(0, 0), 0));

        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count >= 20) { cancel(); return; }
                Location center = new Location(world, 0, world.getHighestBlockYAt(0, 0) + 2, 0);
                world.playEffect(center, Effect.MOBSPAWNER_FLAMES, 0);
                world.playEffect(center, Effect.SMOKE, 4);
                count++;
            }
        }.runTaskTimer(plugin, 0L, 5L);

        if (gearAndTpDone) {
            MessageUtil.broadcast("§6§lMEETUP ! Les roles seront révélés sous peu.");
            MessageUtil.broadcastTitle("§6§l⚔ MEETUP ⚔", "§f§oRévélation des roles imminente !");
        } else {
            MessageUtil.broadcast("§6§lMEETUP ! Tous les joueurs sont téléportés au centre.");
            MessageUtil.broadcastTitle("§6§l⚔ MEETUP ⚔", "§f§oPréparez-vous !");

            double radius = ConfigUtil.getDouble("meetup.radius", 50);
            world.getWorldBorder().setSize(radius * 2, ConfigUtil.getLong("meetup.shrink-speed", 10));

            for (Player p : Bukkit.getOnlinePlayers()) {
                PlayerData data = plugin.getRoleManager().getData(p.getUniqueId());
                if (data != null && data.isAlive()) {
                    p.teleport(world.getSpawnLocation().add(
                            (Math.random() - 0.5) * 20, 0, (Math.random() - 0.5) * 20));
                }
            }
        }

        int delay = ConfigUtil.getInt("meetup.role-reveal-delay-seconds", 30);
        for (Player p : Bukkit.getOnlinePlayers()) {
            BossBarManager.showCountdown(p, "§c§l⚔ MEETUP", delay * 20);
        }

        new BukkitRunnable() {
            int remaining = delay;
            @Override
            public void run() {
                if (remaining <= 0) {
                    cancel();
                    BossBarManager.removeAll();
                    MessageUtil.broadcastSound(Sound.LEVEL_UP, 1.0f, 1.2f);
                    MessageUtil.broadcastSound(Sound.FIREWORK_LAUNCH, 0.5f, 1.5f);
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        PlayerData data = plugin.getRoleManager().getData(p.getUniqueId());
                        if (data != null && data.isAlive()) {
                            p.getWorld().playEffect(p.getLocation(), Effect.MOBSPAWNER_FLAMES, 0);
                            p.getWorld().playEffect(p.getLocation(), Effect.HAPPY_VILLAGER, 0);
                        }
                    }
                    revealRolesAndGiveGear();
                    return;
                }

                if (remaining == 10) {
                    MessageUtil.broadcastTitle("§c§l" + remaining, "§7§oMeetup imminent !");
                }

                if (remaining <= 5) {
                    MessageUtil.broadcastTitle("§c§l" + remaining, "§7§oPréparez-vous !");
                }

                if (remaining <= 10 || remaining % 10 == 0) {
                    MessageUtil.broadcast("§c§l⚔ Meetup: " + remaining + "s restantes");
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        MessageUtil.sendActionBar(p, "§c§l⚔ " + remaining + "s §7jusqu'aux roles");
                        BossBarManager.updateBar(p, "§c§l⚔ MEETUP", (float) remaining / delay);

                        if (remaining <= 5) {
                            p.playSound(p.getLocation(), Sound.NOTE_PLING, 1.0f, 1.5f - (remaining * 0.1f));
                        } else if (remaining <= 10) {
                            p.playSound(p.getLocation(), Sound.CLICK, 0.5f, 1.2f);
                        }
                    }
                }
                remaining--;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void revealRolesAndGiveGear() {
        RoleManager roleManager = plugin.getRoleManager();
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData data = roleManager.getData(p.getUniqueId());
            if (data == null || !data.isAlive()) continue;

            // Give meetup gear first (clears inventory) if not already given at launch
            if (!gearAndTpDone) {
                giveMeetupGear(p);
            }
        }

        // Révélation privée des roles — chaque joueur découvre le sien, pas de broadcast
        roleManager.revealAllRoles();
        plugin.getGameManager().setState(GameState.PLAYING);
    }

    /**
     * Default meetup gear used when the config section is missing (server config
     * may not have been updated since the plugin was first installed).
     */
    private static final List<String> DEFAULT_MEETUP_GEAR = Arrays.asList(
        "IRON_HELMET:1:0:prot3",
        "DIAMOND_CHESTPLATE:1:0:prot2",
        "IRON_LEGGINGS:1:0:prot3",
        "DIAMOND_BOOTS:1:0:prot2",
        "DIAMOND_SWORD:1:0:sharp3",
        "BOW:1:0:power2",
        "ARROW:64:0",
        "COBBLESTONE:64:0",
        "WATER_BUCKET:1:0",
        "GOLDEN_APPLE:16:0",
        "COOKED_BEEF:64:0",
        "ANVIL:1:0"
    );

    /**
     * Clear the player and give them the shared meetup gear from config.
     * Armor pieces are automatically equipped in the correct armor slots.
     * Role-specific gear is given separately after this.
     */
    public void giveMeetupGear(Player player) {
        // Clear inventory and armor
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);

        // Read meetup starting-gear from config
        List<String> gearStrings = ConfigUtil.getStringList("meetup.starting-gear");

        // Fallback to hardcoded defaults if config is missing/empty
        if (gearStrings == null || gearStrings.isEmpty()) {
            plugin.getLogger().log(Level.WARNING,
                "meetup.starting-gear is missing from config.yml — using default gear. " +
                "Delete your config.yml and restart to get the full config.");
            gearStrings = DEFAULT_MEETUP_GEAR;
        }

        for (String s : gearStrings) {
            ItemStack item = Role.parseItem(s);
            if (item == null || ScenarioListener.isBowBlocked(item)) continue;
            String typeName = item.getType().name();
            // Auto-equip armor pieces in the correct armor slots
            if (typeName.endsWith("_HELMET")) {
                player.getInventory().setHelmet(item);
            } else if (typeName.endsWith("_CHESTPLATE")) {
                player.getInventory().setChestplate(item);
            } else if (typeName.endsWith("_LEGGINGS")) {
                player.getInventory().setLeggings(item);
            } else if (typeName.endsWith("_BOOTS")) {
                player.getInventory().setBoots(item);
            } else {
                player.getInventory().addItem(item);
            }
        }
    }
}
