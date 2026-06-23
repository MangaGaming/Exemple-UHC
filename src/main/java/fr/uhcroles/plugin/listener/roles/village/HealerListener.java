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
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Listener du role Soigneur (camp village).
 * <p>
 * Pouvoir 1 — Soin ciblé : Soigne un joueur cible de 6 coeurs. (CD: 80s) — /soigner <joueur>
 * Pouvoir 2 — Régénération : Donne Régénération I pendant 10s sur soi. (CD: 120s) — /regeneration
 */
public class HealerListener extends AbstractRoleListener implements CommandExecutor {

    private final CooldownManager healCooldown = new CooldownManager();
    private final CooldownManager regenCooldown = new CooldownManager();

    private static final int HEAL_COOLDOWN = 80;
    private static final int REGEN_COOLDOWN = 120;
    private static final double HEAL_AMOUNT = 12.0; // 6 coeurs
    private static final int REGEN_DURATION = 10; // secondes

    public HealerListener(Main plugin) {
        super(plugin, "village_heal");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;
        Player player = (Player) sender;

        if (!canUseAbility(player)) return true;

        if (label.equalsIgnoreCase("soigner")) {
            if (args.length < 1) {
                MessageUtil.send(player, "§6Utilisation: §f/soigner <joueur>");
                return true;
            }
            handleHeal(player, args[0]);
        } else if (label.equalsIgnoreCase("regeneration")) {
            handleRegen(player);
        }
        return true;
    }

    /**
     * Pouvoir 1 — Soin ciblé : Soigne le joueur cible de 6 coeurs.
     */
    private void handleHeal(Player healer, String targetName) {
        if (healCooldown.isOnCooldown(healer.getUniqueId())) {
            long remaining = healCooldown.getRemainingSeconds(healer.getUniqueId());
            MessageUtil.send(healer, "§cPouvoir de soin en recharge : §e" + remaining + "s");
            return;
        }

        Player target = Bukkit.getPlayer(targetName);

        if (target == null || !target.isOnline()) {
            MessageUtil.send(healer, "§cJoueur introuvable.");
            return;
        }

        PlayerData targetData = plugin.getRoleManager().getData(target.getUniqueId());
        if (targetData == null || !targetData.isAlive()) {
            MessageUtil.send(healer, "§cCe joueur n'est pas en vie.");
            return;
        }

        double newHealth = Math.min(target.getMaxHealth(), target.getHealth() + HEAL_AMOUNT);
        target.setHealth(newHealth);
        healCooldown.setCooldown(healer.getUniqueId(), HEAL_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(healer);

        // Feedback visuel et sonore
        target.playSound(target.getLocation(), Sound.DRINK, 0.8f, 1.2f);
        target.playSound(target.getLocation(), Sound.LEVEL_UP, 0.6f, 1.5f);
        MessageUtil.send(target, "§aVous avez été soigné de §f6 coeurs §apar un Soigneur !");
        MessageUtil.sendActionBar(target, "§a+6 coeurs §7(Soin)");

        if (!healer.equals(target)) {
            MessageUtil.send(healer, "§aVous avez soigné §f" + target.getName() + " §ade §f6 coeurs§a.");
            healer.playSound(healer.getLocation(), Sound.NOTE_PLING, 0.8f, 1.5f);
        }

        plugin.getScoreboardManager().updateAll();

        // Particules de soin sur la cible : HEART + HAPPY_VILLAGER (5 itérations)
        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count >= 5) {
                    this.cancel();
                    return;
                }
                Location tLoc = target.getLocation().clone().add(0, 1, 0);
                target.getWorld().playEffect(tLoc, Effect.HEART, 0);
                target.getWorld().playEffect(tLoc, Effect.HAPPY_VILLAGER, 0);
                count++;
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }

    /**
     * Pouvoir 2 — Régénération : Donne Régénération I au lanceur pendant 10s.
     */
    private void handleRegen(Player player) {
        if (regenCooldown.isOnCooldown(player.getUniqueId())) {
            long remaining = regenCooldown.getRemainingSeconds(player.getUniqueId());
            MessageUtil.send(player, "§cPouvoir de régénération en recharge : §e" + remaining + "s");
            return;
        }

        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, REGEN_DURATION * 20, 0));
        regenCooldown.setCooldown(player.getUniqueId(), REGEN_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(player);

        // Feedback
        MessageUtil.sendTitle(player, "§a§lRÉGÉNÉRATION", "§eRégénération I pendant " + REGEN_DURATION + "s");
        MessageUtil.send(player, "§aRégénération I §7pendant §e" + REGEN_DURATION + "s §7! (CD: §e" + REGEN_COOLDOWN + "s§7)");

        plugin.getScoreboardManager().updateAll();

        // Particules SPELL verdâtres autour du lanceur
        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (tick >= 20) {
                    this.cancel();
                    return;
                }
                double angle = tick * Math.PI / 5;
                double x = Math.cos(angle) * 1.5;
                double z = Math.sin(angle) * 1.5;
                player.getWorld().playEffect(player.getLocation().clone().add(x, 0.5, z), Effect.SPELL, 0);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }
}
