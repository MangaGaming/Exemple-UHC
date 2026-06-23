package fr.uhcroles.plugin.listener.roles.village;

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
 * Listener du role Berserker (camp village).
 * <p>
 * Pouvoir 1 — Berserk : Donne Force I + Speed I pendant 15s sur soi. (CD: 120s) — /berserk
 * Pouvoir 2 — Infusion : Donne Force I pendant 10s sur un joueur cible. (CD: 100s) — /infusion <joueur>
 */
public class BerserkerListener extends AbstractRoleListener implements CommandExecutor {

    private final CooldownManager berserkCooldown = new CooldownManager();
    private final CooldownManager infusionCooldown = new CooldownManager();

    private static final int BERSERK_COOLDOWN = 120;
    private static final int INFUSION_COOLDOWN = 100;
    private static final int BERSERK_DURATION = 15; // secondes
    private static final int INFUSION_DURATION = 10; // secondes
    private static final double STRENGTH_PERCENT = 30.0; // Force I ≈ 30%
    private static final double SPEED_PERCENT = 20.0; // Speed I ≈ 20%

    public BerserkerListener(Main plugin) {
        super(plugin, "village_berserk");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;
        Player player = (Player) sender;

        if (!canUseAbility(player)) return true;

        if (label.equalsIgnoreCase("berserk")) {
            handleBerserk(player);
        } else if (label.equalsIgnoreCase("infusion")) {
            if (args.length < 1) {
                MessageUtil.send(player, "§6Utilisation: §f/infusion <joueur>");
                return true;
            }
            handleInfusion(player, args[0]);
        }
        return true;
    }

    /**
     * Pouvoir 1 — Berserk : Donne Force I + Speed I au lanceur pendant 15s.
     */
    private void handleBerserk(Player player) {
        if (berserkCooldown.isOnCooldown(player.getUniqueId())) {
            long remaining = berserkCooldown.getRemainingSeconds(player.getUniqueId());
            MessageUtil.send(player, "§cBerserker en recharge : §e" + remaining + "s");
            return;
        }

        EffectManager.setStrength(player, STRENGTH_PERCENT, BERSERK_DURATION);
        EffectManager.setSpeed(player, SPEED_PERCENT, BERSERK_DURATION);
        berserkCooldown.setCooldown(player.getUniqueId(), BERSERK_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(player);

        // Feedback
        MessageUtil.sendTitle(player, "§6§lBERSERKER", "§eForce I + Speed I (§7" + BERSERK_DURATION + "s§e)");
        MessageUtil.send(player, "§aForce I §7et §aSpeed I §7pendant §e" + BERSERK_DURATION + "s §7! (CD: §e" + BERSERK_COOLDOWN + "s§7)");

        // Effets visuels et sonores du berserk
        player.playSound(player.getLocation(), Sound.GHAST_FIREBALL, 0.8f, 1.0f);
        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count >= 4) {
                    this.cancel();
                    return;
                }
                Location pLoc = player.getLocation().clone().add(0, 1, 0);
                player.getWorld().playEffect(pLoc, Effect.BLAZE_SHOOT, 0);
                player.getWorld().playEffect(pLoc, Effect.SPELL, 0);
                count++;
            }
        }.runTaskTimer(plugin, 0L, 5L);

        plugin.getScoreboardManager().updateAll();
    }

    /**
     * Pouvoir 2 — Infusion : Donne Force I au joueur cible pendant 10s.
     */
    private void handleInfusion(Player player, String targetName) {
        if (infusionCooldown.isOnCooldown(player.getUniqueId())) {
            long remaining = infusionCooldown.getRemainingSeconds(player.getUniqueId());
            MessageUtil.send(player, "§cInfusion en recharge : §e" + remaining + "s");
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

        EffectManager.setStrength(target, STRENGTH_PERCENT, INFUSION_DURATION);
        infusionCooldown.setCooldown(player.getUniqueId(), INFUSION_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(player);

        // Feedback
        target.playSound(target.getLocation(), Sound.ZOMBIE_REMEDY, 0.8f, 1.8f);
        MessageUtil.sendTitle(target, "§6§lINFUSION", "§eForce I pendant " + INFUSION_DURATION + "s");
        MessageUtil.send(target, "§aForce I §7pendant §e" + INFUSION_DURATION + "s §7! (CD: §e" + INFUSION_COOLDOWN + "s§7)");

        if (!player.equals(target)) {
            MessageUtil.send(player, "§aVous avez donné Force I à §f" + target.getName() + " §apendant §e" + INFUSION_DURATION + "s§a.");
            player.playSound(player.getLocation(), Sound.NOTE_PLING, 0.8f, 1.5f);
        }

        plugin.getScoreboardManager().updateAll();

        // Particules d'infusion : HAPPY_VILLAGER sur la cible + MOBSPAWNER_FLAMES autour
        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count >= 5) {
                    this.cancel();
                    return;
                }
                target.getWorld().playEffect(target.getLocation().clone().add(0, 1, 0), Effect.HAPPY_VILLAGER, 0);
                target.getWorld().playEffect(target.getLocation().clone().add(0, 1, 0), Effect.MOBSPAWNER_FLAMES, 0);
                count++;
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }
}
