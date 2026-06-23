package fr.uhcroles.plugin.listener.roles.mafia;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.listener.roles.AbstractRoleListener;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Listener du role Sicario (camp mafia).
 * <p>
 * Pouvoir 1 — Déchaînement : Donne Force I pendant 15s sur soi. (CD: 90s) — /dechainement
 * Pouvoir 2 — Distance : Révèle la distance approximative d'un joueur cible. (CD: 60s) — /distance <joueur>
 */
public class SicarioListener extends AbstractRoleListener implements CommandExecutor {

    private final CooldownManager strengthCooldown = new CooldownManager();
    private final CooldownManager distanceCooldown = new CooldownManager();

    private static final int STRENGTH_COOLDOWN = 90;
    private static final int DISTANCE_COOLDOWN = 60;
    private static final int STRENGTH_DURATION = 15; // secondes
    private static final double STRENGTH_PERCENT = 30.0; // Force I ≈ 30%

    public SicarioListener(Main plugin) {
        super(plugin, "mafia_sicario");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;
        Player player = (Player) sender;

        if (!canUseAbility(player)) return true;

        if (label.equalsIgnoreCase("dechainement")) {
            handleStrength(player);
        } else if (label.equalsIgnoreCase("distance")) {
            if (args.length < 1) {
                MessageUtil.send(player, "§6Utilisation: §f/distance <joueur>");
                return true;
            }
            handleDistance(player, args[0]);
        }
        return true;
    }

    /**
     * Pouvoir 1 — Déchaînement : Donne Force I au lanceur pendant 15s.
     */
    private void handleStrength(Player player) {
        if (strengthCooldown.isOnCooldown(player.getUniqueId())) {
            long remaining = strengthCooldown.getRemainingSeconds(player.getUniqueId());
            MessageUtil.send(player, "§cPouvoir de Force en recharge : §e" + remaining + "s");
            return;
        }

        EffectManager.setStrength(player, STRENGTH_PERCENT, STRENGTH_DURATION);
        strengthCooldown.setCooldown(player.getUniqueId(), STRENGTH_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(player);

        // Feedback
        player.playSound(player.getLocation(), Sound.GHAST_FIREBALL, 0.8f, 0.9f);
        MessageUtil.sendTitle(player, "§c§lDÉCHAÎNEMENT", "§eForce I pendant " + STRENGTH_DURATION + "s");
        MessageUtil.send(player, "§cForce I §7pendant §e" + STRENGTH_DURATION + "s §7! (CD: §e" + STRENGTH_COOLDOWN + "s§7)");

        plugin.getScoreboardManager().updateAll();

        // Particules MOBSPAWNER_FLAMES + SMOKE autour du joueur
        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (tick >= 12) {
                    this.cancel();
                    return;
                }
                double angle = tick * Math.PI / 3;
                double x = Math.cos(angle) * 2.0;
                double z = Math.sin(angle) * 2.0;
                Location pLoc = player.getLocation().clone().add(x, 0.5, z);
                player.getWorld().playEffect(pLoc, Effect.MOBSPAWNER_FLAMES, 0);
                player.getWorld().playEffect(pLoc, Effect.SMOKE, 0);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 3L);
    }

    /**
     * Pouvoir 2 — Distance : Révèle la distance approximative d'un joueur cible.
     */
    private void handleDistance(Player player, String targetName) {
        if (distanceCooldown.isOnCooldown(player.getUniqueId())) {
            long remaining = distanceCooldown.getRemainingSeconds(player.getUniqueId());
            MessageUtil.send(player, "§cPouvoir de distance en recharge : §e" + remaining + "s");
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

        distanceCooldown.setCooldown(player.getUniqueId(), DISTANCE_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(player);

        // Calculer la distance approximative
        Location playerLoc = player.getLocation();
        Location targetLoc = target.getLocation();
        int distance = (int) Math.round(playerLoc.distance(targetLoc));

        // Catégorie approximative
        String category;
        if (distance < 50) {
            category = "§aà proximité";
        } else if (distance < 200) {
            category = "§eassez proche";
        } else if (distance < 500) {
            category = "§6à moyenne distance";
        } else {
            category = "§ctrès loin";
        }

        // Direction cardinale (via la classe abstraite)
        String direction = getDirection(playerLoc, targetLoc);

        // Feedback
        MessageUtil.send(player, "§6§lSICARIO §7► §f" + target.getName() + " §7est " + category + " §7[" + direction + " §7(§e" + distance + " blocs§7)]");
        MessageUtil.sendActionBar(player, "§6§l► §f" + target.getName() + " §7: " + category);
        player.playSound(player.getLocation(), Sound.NOTE_PLING, 0.8f, 1.2f);
        player.sendMessage("§8(CD: " + DISTANCE_COOLDOWN + "s)");

        plugin.getScoreboardManager().updateAll();

        // Particules ENDER_SIGNAL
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
