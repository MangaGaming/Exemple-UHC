package fr.uhcroles.plugin.util;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestionnaire de cooldowns partagé entre tous les listeners de roles.
 * <p>
 * Permet à chaque role d'avoir son propre cooldown sans duplication de code.
 * Les cooldowns sont stockés en mémoire avec une timestamp d'expiration.
 */
public class CooldownManager {

    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    /**
     * Vérifie si un joueur est actuellement en cooldown.
     */
    public boolean isOnCooldown(UUID uuid) {
        Long expiry = cooldowns.get(uuid);
        if (expiry == null) return false;
        if (System.currentTimeMillis() < expiry) return true;
        cooldowns.remove(uuid);
        return false;
    }

    /**
     * Retourne le nombre de secondes restantes avant la fin du cooldown.
     */
    public long getRemainingSeconds(UUID uuid) {
        Long expiry = cooldowns.get(uuid);
        if (expiry == null) return 0;
        long remaining = (expiry - System.currentTimeMillis()) / 1000;
        return Math.max(0, remaining);
    }

    /**
     * Définit un cooldown de {@code seconds} secondes pour un joueur.
     */
    public void setCooldown(UUID uuid, int seconds) {
        if (seconds <= 0) return;
        cooldowns.put(uuid, System.currentTimeMillis() + (seconds * 1000L));
    }

    /**
     * Supprime manuellement un cooldown (à la mort du joueur, fin de partie, etc.).
     */
    public void removeCooldown(UUID uuid) {
        cooldowns.remove(uuid);
    }

    /**
     * Vide tous les cooldowns (fin de partie).
     */
    public void clearAll() {
        cooldowns.clear();
    }
}
