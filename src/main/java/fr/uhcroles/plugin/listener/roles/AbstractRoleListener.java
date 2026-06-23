package fr.uhcroles.plugin.listener.roles;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Classe abstraite pour tous les listeners de role.
 * <p>
 * Centralise la vérification d'utilisation des pouvoirs via {@link #canUseAbility(Player)},
 * qui vérifie l'état du jeu, le role exact du joueur (via sa clé de configuration)
 * et son état de vie/mort.
 */
public abstract class AbstractRoleListener implements Listener {

    protected final Main plugin;
    private final String roleKey;

    /**
     * @param plugin Instance du plugin
     * @param roleKey Identifiant exact du role dans la config (ex: "village_berserk", "mafia_espion")
     */
    public AbstractRoleListener(Main plugin, String roleKey) {
        this.plugin = plugin;
        this.roleKey = roleKey;
    }

    /**
     * Vérifie si le joueur peut utiliser le pouvoir de son role.
     */
    protected boolean canUseAbility(Player player) {
        GameState state = plugin.getGameManager().getState();
        if (state != GameState.PLAYING && state != GameState.MEETUP) {
            MessageUtil.send(player, "§cVous ne pouvez utiliser ce pouvoir qu'en phase de jeu.");
            return false;
        }

        PlayerData data = plugin.getRoleManager().getData(player.getUniqueId());
        if (data == null || !roleKey.equals(data.getRoleKey())) {
            MessageUtil.send(player, "§cVous n'avez pas ce role.");
            return false;
        }

        if (!data.isAlive()) {
            MessageUtil.send(player, "§cVous êtes mort, vous ne pouvez plus utiliser vos pouvoirs.");
            return false;
        }

        return true;
    }

    /**
     * Play subtle particles around the player when a power is activated.
     * Visible to nearby players — does NOT reveal the power type.
     */
    protected void playPowerActivationParticles(Player player) {
        final Location loc = player.getLocation().clone();
        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (tick >= 10) {
                    this.cancel();
                    return;
                }
                double angle = tick * Math.PI / 5;
                double x = Math.cos(angle) * 1.5;
                double z = Math.sin(angle) * 1.5;
                player.getWorld().playEffect(loc.clone().add(x, 1, z), Effect.SPELL, 0);
                if (tick % 2 == 0) {
                    player.getWorld().playEffect(loc.clone().add(0, 1.5, 0), Effect.ENDER_SIGNAL, 0);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 2L);

        // Subtle sound for the caster only
        player.playSound(player.getLocation(), Sound.ORB_PICKUP, 0.5f, 1.5f);
    }

    /**
     * Calcule une direction cardinale approximative entre deux positions.
     */
    protected static String getDirection(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double angle = Math.atan2(dz, dx) * 180.0 / Math.PI;

        if (angle < 0) angle += 360;

        if (angle >= 315 || angle < 45) return "§fEst";
        if (angle >= 45 && angle < 135) return "§fSud";
        if (angle >= 135 && angle < 225) return "§fOuest";
        return "§fNord";
    }
}
