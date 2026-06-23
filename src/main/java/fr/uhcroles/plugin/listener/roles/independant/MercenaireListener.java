package fr.uhcroles.plugin.listener.roles.independant;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.listener.roles.AbstractRoleListener;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Listener du role Mercenaire (camp independant).
 * <p>
 * Pouvoir 1 — Soin : Soin de 6 coeurs sur soi. (CD: 80s) — /soin
 * Pouvoir 2 — Révélation : Révèle le RoLE exact d'un joueur cible. (CD: 140s) — /revelation <joueur>
 */
public class MercenaireListener extends AbstractRoleListener implements CommandExecutor {

    private final CooldownManager healCooldown = new CooldownManager();
    private final CooldownManager revealCooldown = new CooldownManager();

    private static final int HEAL_COOLDOWN = 80;
    private static final int REVEAL_COOLDOWN = 140;
    private static final double HEAL_AMOUNT = 12.0; // 6 coeurs

    public MercenaireListener(Main plugin) {
        super(plugin, "indep_mercenaire");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;
        Player player = (Player) sender;

        if (!canUseAbility(player)) return true;

        if (label.equalsIgnoreCase("soin")) {
            handleHeal(player);
        } else if (label.equalsIgnoreCase("revelation")) {
            if (args.length < 1) {
                MessageUtil.send(player, "§6Utilisation: §f/revelation <joueur>");
                return true;
            }
            handleReveal(player, args[0]);
        }
        return true;
    }

    /**
     * Pouvoir 1 — Soin : Soigne le lanceur de 6 coeurs.
     */
    private void handleHeal(Player player) {
        if (healCooldown.isOnCooldown(player.getUniqueId())) {
            long remaining = healCooldown.getRemainingSeconds(player.getUniqueId());
            MessageUtil.send(player, "§cPouvoir de soin en recharge : §e" + remaining + "s");
            return;
        }

        double newHealth = Math.min(player.getMaxHealth(), player.getHealth() + HEAL_AMOUNT);
        player.setHealth(newHealth);
        healCooldown.setCooldown(player.getUniqueId(), HEAL_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(player);

        // Feedback
        player.playSound(player.getLocation(), Sound.DRINK, 0.8f, 1.2f);
        player.playSound(player.getLocation(), Sound.LEVEL_UP, 0.6f, 1.5f);
        MessageUtil.send(player, "§aVous vous êtes soigné de §f6 coeurs§a.");
        MessageUtil.sendActionBar(player, "§a+6 coeurs §7(Soin)");

        plugin.getScoreboardManager().updateAll();

        // Particules de soin (coeurs) répétées 3 fois
        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count >= 3) {
                    this.cancel();
                    return;
                }
                player.getWorld().playEffect(player.getLocation().clone().add(0, 1, 0), Effect.HEART, 0);
                count++;
            }
        }.runTaskTimer(plugin, 0L, 5L);
        player.playSound(player.getLocation(), Sound.ORB_PICKUP, 0.8f, 1.0f);
    }

    /**
     * Pouvoir 2 — Révélation : Révèle le role exact du joueur cible.
     */
    private void handleReveal(Player player, String targetName) {
        if (revealCooldown.isOnCooldown(player.getUniqueId())) {
            long remaining = revealCooldown.getRemainingSeconds(player.getUniqueId());
            MessageUtil.send(player, "§cRévélation en recharge : §e" + remaining + "s");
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

        // Révéler le role exact
        Role role = Role.get(targetData.getRoleKey());
        String roleDisplay;
        if (role != null) {
            roleDisplay = role.getDisplayName();
        } else if (targetData.getRoleKey() != null) {
            roleDisplay = targetData.getRoleKey();
        } else {
            roleDisplay = "Inconnu";
        }

        revealCooldown.setCooldown(player.getUniqueId(), REVEAL_COOLDOWN);

        // Power activation particles (visible to nearby players)
        playPowerActivationParticles(player);

        // Feedback
        MessageUtil.send(player, "§5§lRÉVÉLATION §7► §f" + target.getName() + " §7est : " + roleDisplay);
        player.playSound(player.getLocation(), Sound.ORB_PICKUP, 0.8f, 1.0f);
        player.sendMessage("§8(CD: " + REVEAL_COOLDOWN + "s)");

        plugin.getScoreboardManager().updateAll();

        // Particules de révélation (WITCH_MAGIC) sur la cible
        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count >= 3) {
                    this.cancel();
                    return;
                }
                target.getWorld().playEffect(target.getLocation().clone().add(0, 1, 0), Effect.WITCH_MAGIC, 0);
                count++;
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }
}
