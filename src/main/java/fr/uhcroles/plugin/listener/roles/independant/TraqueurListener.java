package fr.uhcroles.plugin.listener.roles.independant;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.listener.roles.AbstractRoleListener;
import fr.uhcroles.plugin.role.Camp;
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
 * Listener du role Traqueur (camp independant).
 * <p>
 * Pouvoir 1 — Traque : Donne Force I pendant 20s sur soi. (CD: 100s) — /traque
 * Pouvoir 2 — Détection : Révèle le camp d'un joueur cible. (CD: 120s) — /detection <joueur>
 */
public class TraqueurListener extends AbstractRoleListener implements CommandExecutor {

    private final CooldownManager strengthCooldown = new CooldownManager();
    private final CooldownManager detectCooldown = new CooldownManager();

    private static final int STRENGTH_COOLDOWN = 100;
    private static final int DETECT_COOLDOWN = 120;
    private static final int STRENGTH_DURATION = 20; // secondes
    private static final double STRENGTH_PERCENT = 30.0; // Force I ≈ 30%

    public TraqueurListener(Main plugin) {
        super(plugin, "indep_traqueur");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;
        Player player = (Player) sender;

        if (!canUseAbility(player)) return true;

        if (label.equalsIgnoreCase("traque")) {
            handleStrength(player);
        } else if (label.equalsIgnoreCase("detection")) {
            if (args.length < 1) {
                MessageUtil.send(player, "§6Utilisation: §f/detection <joueur>");
                return true;
            }
            handleDetect(player, args[0]);
        }
        return true;
    }

    /**
     * Pouvoir 1 — Traque : Donne Force I au lanceur pendant 20s.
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
        player.playSound(player.getLocation(), Sound.ZOMBIE_REMEDY, 0.8f, 1.8f);
        MessageUtil.sendTitle(player, "§c§lTRAQUE", "§eForce I pendant " + STRENGTH_DURATION + "s");
        MessageUtil.send(player, "§cForce I §7pendant §e" + STRENGTH_DURATION + "s §7! (CD: §e" + STRENGTH_COOLDOWN + "s§7)");

        plugin.getScoreboardManager().updateAll();

        // Particules de feu tournantes autour du joueur (4 rotations)
        final Location origin = player.getLocation().clone();
        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (tick >= 16) {
                    this.cancel();
                    return;
                }
                double angle = tick * Math.PI / 4;
                double x = Math.cos(angle) * 2.0;
                double z = Math.sin(angle) * 2.0;
                origin.getWorld().playEffect(origin.clone().add(x, 0.5, z), Effect.MOBSPAWNER_FLAMES, 0);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    /**
     * Pouvoir 2 — Détection : Révèle le camp du joueur cible.
     */
    private void handleDetect(Player player, String targetName) {
        if (detectCooldown.isOnCooldown(player.getUniqueId())) {
            long remaining = detectCooldown.getRemainingSeconds(player.getUniqueId());
            MessageUtil.send(player, "§cDétection en recharge : §e" + remaining + "s");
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

        detectCooldown.setCooldown(player.getUniqueId(), DETECT_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(player);

        // Feedback
        MessageUtil.send(player, "§5§lDÉTECTION §7► §f" + target.getName() + " §7appartient au camp " + campDisplay);
        player.playSound(player.getLocation(), Sound.ORB_PICKUP, 0.8f, 1.0f);
        player.sendMessage("§8(CD: " + DETECT_COOLDOWN + "s)");

        plugin.getScoreboardManager().updateAll();

        // Particules ENDER_SIGNAL sur la cible
        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count >= 3) {
                    this.cancel();
                    return;
                }
                target.getWorld().playEffect(target.getLocation().clone().add(0, 1, 0), Effect.ENDER_SIGNAL, 0);
                count++;
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }
}
