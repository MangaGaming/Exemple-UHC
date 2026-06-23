package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.MessageUtil;
import fr.uhcroles.plugin.util.PlayerData;
import fr.uhcroles.plugin.util.RoleRevealEffectUtil;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

public class RoleManager {

    private final Map<UUID, PlayerData> playerData = new ConcurrentHashMap<>();

    public void createPlayerData(Player player) {
        playerData.put(player.getUniqueId(), new PlayerData(player.getUniqueId(), player.getName()));
    }

    public PlayerData getData(UUID uuid) {
        return playerData.get(uuid);
    }

    public Collection<PlayerData> getAllData() {
        return playerData.values();
    }

    public List<PlayerData> getAlivePlayers() {
        return playerData.values().stream()
                .filter(PlayerData::isAlive)
                .collect(Collectors.toList());
    }

    public void distributeRoles() {
        Map<String, Role> roles = Role.getAll();
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        Collections.shuffle(players);

        Map<String, Integer> assignedCount = new HashMap<>();
        for (String key : roles.keySet()) {
            assignedCount.put(key, 0);
        }

        // First pass: weighted random (skip disabled roles + moderators)
        for (Player player : players) {
            PlayerData data = getData(player.getUniqueId());
            if (data == null || data.isModerator()) continue;

            List<Map.Entry<String, Role>> available = new ArrayList<>();
            int totalWeight = 0;
            for (Map.Entry<String, Role> entry : roles.entrySet()) {
                Role role = entry.getValue();
                if (!role.isEnabled()) continue;
                int count = assignedCount.getOrDefault(entry.getKey(), 0);
                if (count < role.getMaxCount()) {
                    available.add(entry);
                    totalWeight += role.getWeight();
                }
            }

            if (available.isEmpty()) continue;

            int roll = new Random().nextInt(totalWeight);
            int cumulative = 0;
            for (Map.Entry<String, Role> entry : available) {
                cumulative += entry.getValue().getWeight();
                if (roll < cumulative) {
                    assignRole(player, data, entry.getKey(), entry.getValue());
                    assignedCount.put(entry.getKey(), assignedCount.getOrDefault(entry.getKey(), 0) + 1);
                    break;
                }
            }
        }

        // Second pass: ensure min counts (skip disabled roles)
        for (Map.Entry<String, Role> entry : roles.entrySet()) {
            Role role = entry.getValue();
            if (!role.isEnabled()) continue;
            int count = assignedCount.getOrDefault(entry.getKey(), 0);
            for (Player player : players) {
                if (count >= role.getMinCount()) break;
                PlayerData data = getData(player.getUniqueId());
                if (data != null && !data.isModerator() && data.getRoleKey() == null) {
                    assignRole(player, data, entry.getKey(), role);
                    assignedCount.put(entry.getKey(), assignedCount.getOrDefault(entry.getKey(), 0) + 1);
                    count++;
                }
            }
        }
    }

    private void assignRole(Player player, PlayerData data, String roleKey, Role role) {
        data.setRoleKey(roleKey);
        data.setCampKey(role.getCampKey());
        data.setAbilityCharges(1);
        // Items and reveal are done later at revealAllRoles().
        // This avoids spoiling the role at game start.
    }

    /**
     * Reveal a single player's role: mark as revealed, send role card,
     * give role-specific items (starting items + power item), and apply
     * permanent passive effects.
     * Used by {@link #revealAllRoles()} and by {@link MeetupManager}
     * to avoid duplicating role-reveal logic.
     */
    public void revealRole(Player player) {
        PlayerData data = getData(player.getUniqueId());
        if (data == null || !data.isAlive()) return;

        Role role = Role.get(data.getRoleKey());
        if (role == null) return;

        // Mark as revealed BEFORE giving items so scoreboard hides role until now
        data.setRoleRevealed(true);

        // Give role-specific items now
        for (org.bukkit.inventory.ItemStack item : role.getStartingItems()) {
            player.getInventory().addItem(item.clone());
        }
        if (role.hasPowerItem() && role.getPowerItem() != null) {
            player.getInventory().addItem(role.getPowerItem());
        }

        // Cinematic role reveal effect
        Camp camp = Camp.get(data.getCampKey());
        RoleRevealEffectUtil.playRevealEffect(player, role, camp);

        // Give role book
        player.getInventory().addItem(RoleRevealEffectUtil.createRoleBook(role, camp));

        // Send role reveal card
        sendRoleAssignmentMessage(player, role);

        // Apply permanent passive effects
        applyPermanentPassives(player, data.getRoleKey());
    }

    /**
     * Reveal roles to all alive players — each player learns their own role
     * privately. No public broadcast of who has which role.
     * Called when the grace period ends (normal mode) or after the meetup
     * countdown (meetup mode).
     * Uses neutral particles so nearby players cannot deduce your camp.
     */
    public void revealAllRoles() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            revealOwnRole(player);
        }
    }

    /**
     * Private role reveal for a single player.
     * Gives role card, items, powers, and generic ambient particles.
     * NO public broadcast — only the player knows their own role.
     */
    private void revealOwnRole(Player player) {
        PlayerData data = getData(player.getUniqueId());
        if (data == null || !data.isAlive()) return;

        Role role = Role.get(data.getRoleKey());
        if (role == null) return;

        data.setRoleRevealed(true);

        for (ItemStack item : role.getStartingItems()) {
            player.getInventory().addItem(item.clone());
        }
        if (role.hasPowerItem() && role.getPowerItem() != null) {
            player.getInventory().addItem(role.getPowerItem());
        }

        player.getInventory().addItem(RoleRevealEffectUtil.createRoleBook(role, Camp.get(data.getCampKey())));

        sendRoleAssignmentMessage(player, role);

        applyPermanentPassives(player, data.getRoleKey());

        Location pLoc = player.getLocation().clone();
        World world = player.getWorld();

        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (tick >= 16) {
                    this.cancel();
                    return;
                }
                double angle = tick * Math.PI / 4;
                double x = Math.cos(angle) * 1.5;
                double z = Math.sin(angle) * 1.5;
                world.playEffect(pLoc.clone().add(x, 1, z), Effect.SPELL, 0);
                if (tick % 4 == 0) {
                    world.playEffect(pLoc.clone().add(0, 2, 0), Effect.SMOKE, 4);
                }
                tick++;
            }
        }.runTaskTimer(Main.getPlugin(), 0L, 2L);

        player.playSound(pLoc, Sound.LEVEL_UP, 0.8f, 1.2f);
        player.playSound(pLoc, Sound.ORB_PICKUP, 0.5f, 1.5f);
    }

    /**
     * Broadcast a dead player's role to ALL players.
     * Called from PlayerDeathListener when someone dies.
     * This is the ONLY public role reveal — dramatic effects + chat + title.
     */
    public void broadcastDeathRole(Player victim) {
        PlayerData data = getData(victim.getUniqueId());
        if (data == null || data.getRoleKey() == null) return;

        Role role = Role.get(data.getRoleKey());
        Camp camp = Camp.get(data.getCampKey());
        if (role == null) return;

        String roleName = role.getDisplayName();
        String campName = camp != null ? camp.getDisplayName() : "§7?";

        data.setRoleRevealed(true);

        MessageUtil.broadcast("");
        MessageUtil.broadcast("§4☠ §c" + victim.getName() + " §7était " + roleName + " §7(" + campName + "§7)");
        MessageUtil.broadcastTitle("§4☠ " + victim.getName(), roleName + " §7(" + campName + "§7)");
        MessageUtil.broadcastSound(Sound.WITHER_SPAWN, 0.8f, 0.7f);

        Location loc = victim.getLocation().clone();
        World world = victim.getWorld();

        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count >= 12) { cancel(); return; }
                world.playEffect(loc.clone().add(0, 1, 0), Effect.MOBSPAWNER_FLAMES, 0);
                world.playEffect(loc.clone().add(0, 1, 0), Effect.SMOKE, 4);
                if (count % 3 == 0) {
                    world.playEffect(loc.clone().add(0, 2, 0), Effect.WITCH_MAGIC, 0);
                }
                count++;
            }
        }.runTaskTimer(Main.getPlugin(), 0L, 5L);
    }

    private void sendRoleAssignmentMessage(Player player, Role role) {
        MessageUtil.sendTitle(player, role.getDisplayName(), "", 10, 80, 20);

        player.playSound(player.getLocation(), Sound.LEVEL_UP, 1.0f, 1.2f);
        player.playSound(player.getLocation(), Sound.ORB_PICKUP, 0.6f, 1.5f);
        player.sendMessage("");

        for (String line : role.getDescriptionLines()) {
            player.sendMessage(line);
        }

        if (role.hasUniqueCommand()) {
            player.sendMessage("");
            String cmd = getRoleCommand(role.getKey());
            player.sendMessage("  §e► §7Utilisez §f" + cmd + " §7pour utiliser votre pouvoir");
        }

        player.sendMessage("");
    }

    /**
     * Retourne la commande associée à un role (pattern générique).
     */
    private String getRoleCommand(String roleKey) {
        return "/" + roleKey + " power";
    }

    public void setAbilityUsed(UUID uuid, boolean used) {
        PlayerData data = playerData.get(uuid);
        if (data != null) data.setAbilityUsed(used);
    }

    public void setLinkedPlayer(UUID uuid, UUID linked) {
        PlayerData data = playerData.get(uuid);
        if (data != null) data.setLinkedPlayer(linked);
    }

    public void clearData() {
        playerData.clear();
    }

    /**
     * Supprime les données d'un joueur (appelé lors de la déconnexion
     * si la partie est terminée ou en attente).
     * Pendant une partie active, on conserve les données pour
     * permettre la reconnexion.
     *
     * @param uuid UUID du joueur
     * @return les PlayerData supprimées, ou null si absent
     */
    public PlayerData removePlayerData(UUID uuid) {
        return playerData.remove(uuid);
    }

    /**
     * Applique les effets passifs permanents de chaque role
     * au moment de la révélation des roles (revealAllRoles).
     * Les effets sont désormais gérés dans chaque listener de role.
     */
    private void applyPermanentPassives(Player player, String roleKey) {
        // Les effets passifs sont gérés dans les listeners de roles.
    }
}
