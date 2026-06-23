package fr.uhcroles.plugin.listener.roles.mafia;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.listener.roles.AbstractRoleListener;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import java.util.UUID;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Listener du role Espion (camp mafia).
 * <p>
 * Pouvoir 1 — Scan : Révèle le camp d'un joueur cible. (CD: 90s) — /scan <joueur>
 * Pouvoir 2 — Boussole : Suivi de la position du dernier joueur scanné. (CD: 45s) — /boussole
 */
public class EspionListener extends AbstractRoleListener implements CommandExecutor {

    private final CooldownManager scanCooldown = new CooldownManager();
    private final CooldownManager compassCooldown = new CooldownManager();

    private static final int SCAN_COOLDOWN = 90;
    private static final int COMPASS_COOLDOWN = 45;

    public EspionListener(Main plugin) {
        super(plugin, "mafia_espion");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;
        Player player = (Player) sender;

        if (!canUseAbility(player)) return true;

        if (label.equalsIgnoreCase("scan")) {
            if (args.length < 1) {
                MessageUtil.send(player, "§6Utilisation: §f/scan <joueur>");
                return true;
            }
            handleScan(player, args[0]);
        } else if (label.equalsIgnoreCase("boussole")) {
            handleCompass(player);
        }
        return true;
    }

    /**
     * Pouvoir 1 — Scan : Révèle le camp d'un joueur cible.
     */
    private void handleScan(Player player, String targetName) {
        if (scanCooldown.isOnCooldown(player.getUniqueId())) {
            long remaining = scanCooldown.getRemainingSeconds(player.getUniqueId());
            MessageUtil.send(player, "§cScan en recharge : §e" + remaining + "s");
            return;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null || !target.isOnline()) {
            MessageUtil.send(player, "§cJoueur introuvable.");
            return;
        }

        PlayerData targetData = plugin.getRoleManager().getData(target.getUniqueId());
        if (targetData == null || !targetData.isAlive()) {
            MessageUtil.send(player, "§cCe joueur n'est pas en vie.");
            return;
        }

        // Révéler le camp
        Camp camp = Camp.get(targetData.getCampKey());
        String campDisplay = camp != null ? camp.getDisplayName() : targetData.getCampKey();

        scanCooldown.setCooldown(player.getUniqueId(), SCAN_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(player);

        // Feedback
        MessageUtil.send(player, "§6§lSCAN §7► §f" + target.getName() + " §7appartient au camp " + campDisplay);
        player.playSound(player.getLocation(), Sound.ENDERMAN_TELEPORT, 0.8f, 1.2f);
        player.sendMessage("§8(CD: " + SCAN_COOLDOWN + "s)");

        // Particules WITCH_MAGIC autour du lanceur
        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (tick >= 12) {
                    this.cancel();
                    return;
                }
                double angle = tick * Math.PI / 3;
                double x = Math.cos(angle) * 1.5;
                double z = Math.sin(angle) * 1.5;
                player.getWorld().playEffect(player.getLocation().clone().add(x, 1, z), Effect.WITCH_MAGIC, 0);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 3L);

        // Stocker la cible pour le suivi boussole
        plugin.getRoleManager().setLinkedPlayer(player.getUniqueId(), target.getUniqueId());

        plugin.getScoreboardManager().updateAll();
    }

    /**
     * Pouvoir 2 — Boussole : Suivi de la position du dernier joueur scanné.
     * Donne la distance et oriente la boussole du lanceur vers la cible.
     */
    private void handleCompass(Player player) {
        if (compassCooldown.isOnCooldown(player.getUniqueId())) {
            long remaining = compassCooldown.getRemainingSeconds(player.getUniqueId());
            MessageUtil.send(player, "§cBoussole en recharge : §e" + remaining + "s");
            return;
        }

        PlayerData data = plugin.getRoleManager().getData(player.getUniqueId());
        UUID linkedUuid = data != null ? data.getLinkedPlayer() : null;

        if (linkedUuid == null) {
            MessageUtil.send(player, "§cVous n'avez personne en suivi. Utilisez §f/scan <joueur> §cpour scanner quelqu'un d'abord.");
            return;
        }

        Player target = Bukkit.getPlayer(linkedUuid);
        if (target == null || !target.isOnline()) {
            MessageUtil.send(player, "§cLe joueur suivi n'est plus en ligne.");
            return;
        }

        PlayerData targetData = plugin.getRoleManager().getData(target.getUniqueId());
        if (targetData == null || !targetData.isAlive()) {
            MessageUtil.send(player, "§cLe joueur suivi est mort.");
            return;
        }

        compassCooldown.setCooldown(player.getUniqueId(), COMPASS_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(player);

        // Calculer la distance
        Location playerLoc = player.getLocation();
        Location targetLoc = target.getLocation();
        int distance = (int) Math.round(playerLoc.distance(targetLoc));

        // Orienter la boussole du joueur vers la cible
        player.setCompassTarget(targetLoc);

        // Donner une boussole si le joueur n'en a pas
        boolean hasCompass = false;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == Material.COMPASS) {
                hasCompass = true;
                break;
            }
        }
        if (!hasCompass) {
            ItemStack compass = new ItemStack(Material.COMPASS, 1);
            player.getInventory().addItem(compass);
        }

        // Direction cardinale (via la classe abstraite)
        String direction = getDirection(playerLoc, targetLoc);

        // Feedback
        MessageUtil.send(player, "§6§lBOUSSOLE §7► §f" + target.getName() + " §7est à §e" + distance + " blocs §7[" + direction + "]");
        MessageUtil.sendActionBar(player, "§6§l► §f" + target.getName() + " §7: §e" + distance + " blocs §7[" + direction + "]");
        player.playSound(player.getLocation(), Sound.NOTE_PLING, 0.8f, 1.2f);

        plugin.getScoreboardManager().updateAll();

        // Particules ENDER_SIGNAL qui pointent vers la cible
        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count >= 4) {
                    this.cancel();
                    return;
                }
                player.getWorld().playEffect(player.getLocation().clone().add(0, 1, 0), Effect.ENDER_SIGNAL, 0);
                count++;
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }
}
