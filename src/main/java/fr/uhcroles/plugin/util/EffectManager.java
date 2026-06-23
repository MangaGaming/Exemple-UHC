package fr.uhcroles.plugin.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gère les effets de role sous forme de pourcentages avec des écouteurs d'événements.
 *
 * Chaque effet est appliqué via un listener Bukkit qui modifie mathématiquement
 * l'événement concerné de façon PROPORTIONNELLE au pourcentage configuré.
 *
 * 20% et 30% produisent des résultats DIFFÉRENTS :
 * - Force 20% → dégâts × 1.20
 * - Force 30% → dégâts × 1.30
 *
 * Effets supportés : Force, Speed, Résistance, No-Fall.
 */
public class EffectManager implements Listener {

    private static EffectManager instance;

    /** Pourcentage actif pour chaque joueur. null = pas d'effet. */
    private static final Map<UUID, EffectData> STRENGTH = new ConcurrentHashMap<>();
    private static final Map<UUID, EffectData> SPEED     = new ConcurrentHashMap<>();
    private static final Map<UUID, EffectData> RESISTANCE = new ConcurrentHashMap<>();
    private static final Map<UUID, EffectData> WEAKNESS  = new ConcurrentHashMap<>();
    /** Joueurs ayant actuellement l'effet No-Fall (immunité totale aux dégâts de chute). */
    private static final Set<UUID> NO_FALL = ConcurrentHashMap.newKeySet();

    private EffectManager() {}

    // ────────────────────── Initialisation ──────────────────────

    /**
     * Enregistre les écouteurs d'événements et démarre le nettoyage périodique.
     * À appeler UNE FOIS dans {@code Main.onEnable()}.
     */
    public static void init(JavaPlugin plugin) {
        if (instance != null) return;
        instance = new EffectManager();
        Bukkit.getPluginManager().registerEvents(instance, plugin);

        // Nettoie les effets expirés toutes les secondes (20 ticks)
        Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, EffectManager::cleanupAll, 20L, 20L);
    }

    /**
     * Parcourt toutes les maps d'effets et retire les entrées expirées.
     * Pour Speed, la vitesse de marche est restaurée à la valeur par défaut.
     */
    private static void cleanupAll() {
        cleanupMap(STRENGTH);
        cleanupMap(SPEED, true);
        cleanupMap(RESISTANCE);
        cleanupMap(WEAKNESS);
        // NO_FALL est un Set binaire, pas besoin de cleanup
    }

    /**
     * Supprime tous les effets actifs et réinitialise les vitesses de marche.
     */
    public static void clearAll() {
        for (UUID uuid : SPEED.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                p.setWalkSpeed(0.2f);
            }
        }
        STRENGTH.clear();
        SPEED.clear();
        RESISTANCE.clear();
        WEAKNESS.clear();
        NO_FALL.clear();
    }

    private static void cleanupMap(Map<UUID, EffectData> map) {
        cleanupMap(map, false);
    }

    private static void cleanupMap(Map<UUID, EffectData> map, boolean restoreSpeed) {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, EffectData>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, EffectData> entry = it.next();
            if (entry.getValue().expiry > 0 && now >= entry.getValue().expiry) {
                if (restoreSpeed) {
                    Player p = Bukkit.getPlayer(entry.getKey());
                    if (p != null && p.isOnline()) {
                        p.setWalkSpeed(0.2f);
                    }
                }
                it.remove();
            }
        }
    }

    // ============================================================
    //  FORCE  — augmente les dégâts infligés
    // ============================================================

    /**
     * Applique l'effet Force.
     * L'écouteur {@link #onStrengthDamage} multiplie les dégâts infligés
     * par {@code (1 + percent/100)}.
     *
     * @param percent         Pourcentage (0-100). 50 = ×1.50, 100 = ×2.00
     * @param durationSeconds Durée en secondes (0 = permanent)
     */
    public static void setStrength(Player player, double percent, int durationSeconds) {
        if (percent <= 0) {
            removeEffect(STRENGTH, player, false);
            return;
        }
        STRENGTH.put(player.getUniqueId(), new EffectData(percent, durationSeconds));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onStrengthDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player)) return;
        Player damager = (Player) e.getDamager();
        EffectData data = STRENGTH.get(damager.getUniqueId());
        if (data == null) return;

        double multiplier = 1.0 + (data.percent / 100.0);
        e.setDamage(e.getDamage() * multiplier);
    }

    // ============================================================
    //  SPEED  — augmente la vitesse de déplacement
    // ============================================================

    /**
     * Applique l'effet Speed.
     * Modifie directement la {@code walkSpeed} du joueur :
     * {@code 0.2 × (1 + percent/100)}.
     * <p>
     * Exemples :
     * <ul>
     *   <li>Speed 20% → walkSpeed = 0.24</li>
     *   <li>Speed 40% → walkSpeed = 0.28</li>
     *   <li>Speed 50% → walkSpeed = 0.30</li>
     * </ul>
     *
     * @param percent         Pourcentage (0-100)
     * @param durationSeconds Durée en secondes (0 = permanent)
     */
    public static void setSpeed(Player player, double percent, int durationSeconds) {
        if (percent <= 0) {
            removeEffect(SPEED, player, true);
            return;
        }
        SPEED.put(player.getUniqueId(), new EffectData(percent, durationSeconds));
        float newSpeed = (float) Math.min(1.0, 0.2 * (1.0 + percent / 100.0));
        player.setWalkSpeed(newSpeed);
    }

    // ============================================================
    //  RÉSISTANCE  — réduit les dégâts subis
    // ============================================================

    /**
     * Applique l'effet Résistance.
     * L'écouteur {@link #onResistanceDamage} réduit les dégâts reçus
     * de {@code percent}%.
     * <p>
     * Exemples :
     * <ul>
     *   <li>Résistance 20% → dégâts × 0.80</li>
     *   <li>Résistance 50% → dégâts × 0.50</li>
     *   <li>Résistance 100% → dégâts × 0.00 (invulnérabilité)</li>
     * </ul>
     *
     * @param percent         Pourcentage de réduction (0-100)
     * @param durationSeconds Durée en secondes (0 = permanent)
     */
    public static void setResistance(Player player, double percent, int durationSeconds) {
        if (percent <= 0) {
            removeEffect(RESISTANCE, player, false);
            return;
        }
        RESISTANCE.put(player.getUniqueId(), new EffectData(percent, durationSeconds));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onResistanceDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Player player = (Player) e.getEntity();
        EffectData data = RESISTANCE.get(player.getUniqueId());
        if (data == null) return;

        double reduction = 1.0 - (data.percent / 100.0);
        e.setDamage(e.getDamage() * Math.max(0.0, reduction));
    }

    // ============================================================
    //  WEAKNESS  — réduit les dégâts infligés (inverse de Force)
    // ============================================================

    /**
     * Applique l'effet Weakness.
     * L'écouteur {@link #onWeaknessDamage} réduit les dégâts infligés
     * de {@code percent}%.
     * <p>
     * Exemples :
     * <ul>
     *   <li>Weakness 30% → dégâts × 0.70</li>
     *   <li>Weakness 50% → dégâts × 0.50</li>
     * </ul>
     *
     * @param percent         Pourcentage de réduction des dégâts infligés (0-100)
     * @param durationSeconds Durée en secondes (0 = permanent)
     */
    public static void setWeakness(Player player, double percent, int durationSeconds) {
        if (percent <= 0) {
            removeEffect(WEAKNESS, player, false);
            return;
        }
        WEAKNESS.put(player.getUniqueId(), new EffectData(percent, durationSeconds));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onWeaknessDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player)) return;
        Player damager = (Player) e.getDamager();
        EffectData data = WEAKNESS.get(damager.getUniqueId());
        if (data == null) return;

        double multiplier = Math.max(0.0, 1.0 - (data.percent / 100.0));
        e.setDamage(e.getDamage() * multiplier);
    }

    // ============================================================
    //  NO-FALL  — immunité totale aux dégâts de chute (true/false)
    // ============================================================

    /**
     * Active ou désactive l'effet No-Fall (immunité totale aux dégâts de chute).
     * L'écouteur {@link #onFallDamage} annule complètement les dégâts de chute si actif.
     *
     * @param player  Joueur cible
     * @param enabled true = immunité, false = désactive
     */
    public static void setNoFall(Player player, boolean enabled) {
        if (enabled) {
            NO_FALL.add(player.getUniqueId());
        } else {
            NO_FALL.remove(player.getUniqueId());
        }
    }

    /**
     * Vérifie si un joueur a l'effet No-Fall actif.
     */
    public static boolean hasNoFall(Player player) {
        return NO_FALL.contains(player.getUniqueId());
    }

    /**
     * Retire l'effet No-Fall d'un joueur (appelé à la mort, etc.).
     */
    public static void removeNoFall(Player player) {
        NO_FALL.remove(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onFallDamage(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (!(e.getEntity() instanceof Player)) return;
        if (NO_FALL.contains(e.getEntity().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    // ============================================================
    //  UTILITAIRES
    // ============================================================

    private static void removeEffect(Map<UUID, EffectData> map, Player player, boolean restoreSpeed) {
        map.remove(player.getUniqueId());
        if (restoreSpeed) {
            player.setWalkSpeed(0.2f);
        }
    }

    // ============================================================
    //  FOOTER TAB — affiche les effets actifs du joueur
    // ============================================================

    /**
     * Retourne une chaîne formatée listant les effets actifs du joueur
     * avec leurs pourcentages, destinée au footer de la tab list.
     *
     * @param player Joueur cible
     * @return Chaîne formatée (ex: "§6§lEffets: §cForce §7(20%) §bSpeed §7(40%)")
     */
    public static String getEffectsFooter(Player player) {
        UUID uuid = player.getUniqueId();
        StringBuilder sb = new StringBuilder();

        EffectData strength = STRENGTH.get(uuid);
        if (strength != null) {
            sb.append(" §cForce §7(").append((int) strength.percent).append("%)");
        }

        EffectData speed = SPEED.get(uuid);
        if (speed != null) {
            sb.append(" §bSpeed §7(").append((int) speed.percent).append("%)");
        }

        EffectData resistance = RESISTANCE.get(uuid);
        if (resistance != null) {
            sb.append(" §aRésistance §7(").append((int) resistance.percent).append("%)");
        }

        EffectData weakness = WEAKNESS.get(uuid);
        if (weakness != null) {
            sb.append(" §cWeakness §7(").append((int) weakness.percent).append("%)");
        }

        if (NO_FALL.contains(uuid)) {
            sb.append(" §eNo-Fall §7(✓)");
        }

        if (sb.length() == 0) {
            return "§7Aucun effet actif";
        }

        return "§6§lEffets:" + sb.toString();
    }

    /**
     * Données d'un effet actif : pourcentage + temps d'expiration.
     */
    private static class EffectData {
        final double percent;
        final long expiry; // 0 = permanent (n'expire jamais)

        EffectData(double percent, int durationSeconds) {
            this.percent = percent;
            this.expiry = durationSeconds > 0 ? System.currentTimeMillis() + durationSeconds * 1000L : 0;
        }
    }
}
