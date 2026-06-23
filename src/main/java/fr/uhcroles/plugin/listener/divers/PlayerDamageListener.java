package fr.uhcroles.plugin.listener.divers;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.manager.GameEventLogger;
import fr.uhcroles.plugin.util.ConfigUtil;
import fr.uhcroles.plugin.util.GameState;
import fr.uhcroles.plugin.util.MessageUtil;
import fr.uhcroles.plugin.util.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class PlayerDamageListener implements Listener {

    private final Main plugin;
    private final Map<UUID, Long> lastCombatTime = new HashMap<>();
    private final Map<UUID, Long> combatNotificationCooldown = new HashMap<>();
    private final Random random = new Random();

    // Seuil pour alerter les mods : combat > 30 secondes
    private static final long LONG_COMBAT_THRESHOLD = 30000;
    // Intervalle entre les alertes de combat long
    private static final long ALERT_COOLDOWN = 15000;

    public PlayerDamageListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Player player = (Player) e.getEntity();
        GameState state = this.plugin.getGameManager().getState();

        // Lobby / Starting — no damage
        if (state == GameState.WAITING || state == GameState.STARTING) {
            e.setCancelled(true);
            return;
        }

        // Invincibility period — no damage at all (first 30s)
        if (state == GameState.GRACE || state == GameState.PLAYING) {
            long elapsed = (System.currentTimeMillis() - this.plugin.getGameManager().getGameStartTime()) / 1000;
            int invincibilitySeconds = ConfigUtil.getInt("game.invincibility-seconds", 30);
            if (elapsed < invincibilitySeconds) {
                e.setCancelled(true);
                return;
            }
        }

        // Grace period — no PvP
        if (state == GameState.GRACE && e instanceof EntityDamageByEntityEvent) {
            e.setCancelled(true);
            return;
        }

        // Anti-lightning
        if (e.getCause() == EntityDamageEvent.DamageCause.LIGHTNING) {
            e.setCancelled(true);
            return;
        }

        // Void protection
        if (player.getLocation().getY() < -10) {
            player.teleport(player.getWorld().getSpawnLocation().add(0, 100, 0));
            e.setCancelled(true);
            return;
        }

        // Strength nerf + combat tracking
        if (e instanceof EntityDamageByEntityEvent) {
            EntityDamageByEntityEvent entityEvent = (EntityDamageByEntityEvent) e;
            if (entityEvent.getDamager() instanceof Player) {
                Player damager = (Player) entityEvent.getDamager();

                // Strength nerf
                if (damager.hasPotionEffect(PotionEffectType.INCREASE_DAMAGE)) {
                    int amplifier = 0;
                    for (PotionEffect pe : damager.getActivePotionEffects()) {
                        if (pe.getType().equals(PotionEffectType.INCREASE_DAMAGE)) {
                            amplifier = pe.getAmplifier();
                            break;
                        }
                    }
                    double reduction = 3.0 * (1.0 + amplifier * 0.5);
                    e.setDamage(e.getDamage() - reduction);
                }

                // Combat tracking
                long now = System.currentTimeMillis();
                lastCombatTime.put(player.getUniqueId(), now);
                lastCombatTime.put(damager.getUniqueId(), now);

                // Track combat start for prolonged combat alerts
                GameEventLogger.startCombat(player);
                GameEventLogger.startCombat(damager);

                // Particules de critique
                if (random.nextDouble() < 0.3) {
                    player.getWorld().playEffect(player.getLocation(), Effect.STEP_SOUND, 1);
                }

                // Action bar damage notification
                double damage = e.getDamage();
                MessageUtil.sendActionBar(player,
                        String.format("§c-%.1f ♥ §7par §f%s", damage, damager.getName()));

                // Log PvP hit to event logger (spam-protected)
                GameEventLogger.log(GameEventLogger.EventType.PVP_HIT, damager, player,
                        "a frappé");
            }
        }

    }

    /**
     * Vérifie les combats prolongés (appelé périodiquement depuis le tick).
     */
    public void checkLongCombats() {
        long now = System.currentTimeMillis();
        for (PlayerData data : plugin.getRoleManager().getAlivePlayers()) {
            Player player = Bukkit.getPlayer(data.getUuid());
            if (player == null || !player.isOnline()) continue;
            Long lastCombat = lastCombatTime.get(player.getUniqueId());
            if (lastCombat == null) continue;

            long duration = now - lastCombat;
            if (duration > LONG_COMBAT_THRESHOLD) {
                // Vérifier cooldown d'alerte
                Long lastAlert = combatNotificationCooldown.get(player.getUniqueId());
                if (lastAlert == null || now - lastAlert > ALERT_COOLDOWN) {
                    combatNotificationCooldown.put(player.getUniqueId(), now);
                    GameEventLogger.checkCombatDuration(player);
                }
            } else {
                // Combat terminé
                GameEventLogger.endCombat(player);
            }
        }
    }

    /**
     * Retourne le timestamp du dernier combat pour un joueur.
     */
    public long getLastCombatTime(UUID uuid) {
        return lastCombatTime.getOrDefault(uuid, 0L);
    }

    /**
     * Vérifie si un joueur est encore en combat (dans les 10 secondes).
     */
    public boolean isInCombat(UUID uuid) {
        long lastTime = lastCombatTime.getOrDefault(uuid, 0L);
        return (System.currentTimeMillis() - lastTime) < 10000;
    }

    /**
     * Nettoie toutes les données de combat.
     */
    public void clearCombatData() {
        lastCombatTime.clear();
        combatNotificationCooldown.clear();
    }
}
