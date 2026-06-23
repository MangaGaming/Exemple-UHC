package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Gère une barre de boss (Wither) pour les timers de jeu en Spigot 1.8.8.
 * Utilise l'entité Wither invisible via NMS reflection pour afficher
 * une barre de boss custom au-dessus du hotbar.
 *
 * Compatible spigot-api uniquement (pas de dépendance craftbukkit).
 */
public class BossBarManager {

    private static final Map<UUID, BossBarSession> activeBars = new HashMap<>();
    private static final Map<UUID, Integer> witherEntityIds = new HashMap<>();
    private static BukkitTask tickTask;

    // NMS reflection cache
    private static String nmsVersion;
    private static Class<?> entityWitherClass;
    private static Class<?> packetSpawnClass;
    private static Class<?> packetDestroyClass;
    private static Class<?> packetMetadataClass;
    private static Class<?> dataWatcherClass;
    private static Class<?> craftWorldClass;
    private static Class<?> craftPlayerClass;

    private static Constructor<?> entityWitherCtor;
    private static Constructor<?> packetSpawnCtor;
    private static Constructor<?> packetDestroyCtor;
    private static Constructor<?> packetMetadataCtor;
    private static Constructor<?> dataWatcherCtor;

    private static Method craftWorldGetHandle;
    private static Method craftPlayerGetHandle;
    private static Method sendPacketMethod;

    private static Method entitySetLocation;
    private static Method entitySetCustomName;
    private static Method entitySetCustomNameVisible;
    private static Method entitySetInvisible;
    private static Method entityGetId;
    private static Method entityLivingSetHealth;
    private static Method entityLivingGetMaxHealth;
    private static Method dataWatcherSet;

    private static Field playerConnectionField;

    private static boolean reflectionOk = false;

    private BossBarManager() {}

    static {
        try {
            String pkg = Bukkit.getServer().getClass().getPackage().getName();
            nmsVersion = pkg.substring(pkg.lastIndexOf('.') + 1);

            // NMS classes
            entityWitherClass    = getNMSClass("EntityWither");
            packetSpawnClass     = getNMSClass("PacketPlayOutSpawnEntityLiving");
            packetDestroyClass   = getNMSClass("PacketPlayOutEntityDestroy");
            packetMetadataClass  = getNMSClass("PacketPlayOutEntityMetadata");
            dataWatcherClass     = getNMSClass("DataWatcher");

            // CraftBukkit classes
            craftWorldClass  = getOBCClass("CraftWorld");
            craftPlayerClass = getOBCClass("entity.CraftPlayer");

            // Constructors
            entityWitherCtor    = entityWitherClass.getConstructor(getNMSClass("World"));
            packetSpawnCtor     = packetSpawnClass.getConstructor(getNMSClass("EntityLiving"));
            packetDestroyCtor   = packetDestroyClass.getConstructor(int[].class);
            packetMetadataCtor  = packetMetadataClass.getConstructor(int.class, dataWatcherClass, boolean.class);
            dataWatcherCtor     = dataWatcherClass.getConstructor(getNMSClass("Entity"));

            // Methods — Entity
            Class<?> entityClass = getNMSClass("Entity");
            entitySetLocation            = entityClass.getMethod("setLocation", double.class, double.class, double.class, float.class, float.class);
            entitySetCustomName          = entityClass.getMethod("setCustomName", String.class);
            entitySetCustomNameVisible   = entityClass.getMethod("setCustomNameVisible", boolean.class);
            entitySetInvisible           = entityClass.getMethod("setInvisible", boolean.class);
            entityGetId                  = entityClass.getMethod("getId");

            // Methods — EntityLiving
            Class<?> entityLivingClass = getNMSClass("EntityLiving");
            entityLivingSetHealth      = entityLivingClass.getMethod("setHealth", float.class);
            entityLivingGetMaxHealth   = entityLivingClass.getMethod("getMaxHealth");

            // DataWatcher.a(int, Object)
            dataWatcherSet = dataWatcherClass.getMethod("a", int.class, Object.class);

            // CraftWorld.getHandle()
            craftWorldGetHandle = craftWorldClass.getMethod("getHandle");

            // CraftPlayer.getHandle()
            craftPlayerGetHandle = craftPlayerClass.getMethod("getHandle");

            // PlayerConnection.sendPacket(Packet)
            Class<?> entityPlayerClass = getNMSClass("EntityPlayer");
            playerConnectionField = entityPlayerClass.getField("playerConnection");
            Class<?> playerConnectionClass = getNMSClass("PlayerConnection");
            sendPacketMethod = playerConnectionClass.getMethod("sendPacket", getNMSClass("Packet"));

            reflectionOk = true;
        } catch (Exception e) {
            Bukkit.getLogger().severe("[BossBarManager] Failed to initialize NMS reflection: " + e.getMessage());
        }
    }

    /**
     * Initialise le tick scheduler pour les boss bars.
     */
    public static void init() {
        if (!reflectionOk) {
            Bukkit.getLogger().warning("[BossBarManager] NMS reflection failed — boss bars disabled. Timer display will use chat fallback.");
            return;
        }
        if (tickTask != null) return;
        tickTask = new BukkitRunnable() {
            @Override
            public void run() {
                for (BossBarSession bar : activeBars.values()) {
                    bar.tick();
                }
            }
        }.runTaskTimer(Main.getPlugin(), 0L, 1L);
    }

    /**
     * Affiche une barre de boss temporaire à un joueur.
     */
    public static void showBar(Player player, String text, int durationTicks, float progress) {
        if (!reflectionOk) return;
        removeBar(player);
        BossBarSession session = new BossBarSession(player, text, durationTicks, progress);
        activeBars.put(player.getUniqueId(), session);
        session.spawn();
    }

    /**
     * Affiche une barre de boss persistante avec compte à rebours.
     */
    public static void showCountdown(Player player, String text, int totalTicks) {
        showBar(player, text, totalTicks, 1.0f);
    }

    /**
     * Met à jour le texte et la progression d'une barre existante.
     */
    public static void updateBar(Player player, String text, float progress) {
        BossBarSession session = activeBars.get(player.getUniqueId());
        if (session != null) {
            session.setText(text);
            session.setProgress(progress);
        }
    }

    /**
     * Supprime la barre d'un joueur.
     */
    public static void removeBar(Player player) {
        BossBarSession session = activeBars.remove(player.getUniqueId());
        if (session != null) {
            session.despawn();
        }
    }

    /**
     * Supprime toutes les barres (fin de partie / reload).
     */
    public static void removeAll() {
        for (BossBarSession session : activeBars.values()) {
            session.despawn();
        }
        activeBars.clear();
    }

    /**
     * Envoie une barre temporaire à tous les joueurs en ligne.
     */
    public static void broadcastBar(String text, int durationTicks) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            showBar(player, text, durationTicks, 1.0f);
        }
    }

    /**
     * Envoie le packet à la connection du joueur via reflection.
     */
    private static void sendPacket(Player player, Object packet) {
        try {
            Object craftPlayer = craftPlayerClass.cast(player);
            Object entityPlayer = craftPlayerGetHandle.invoke(craftPlayer);
            Object conn = playerConnectionField.get(entityPlayer);
            sendPacketMethod.invoke(conn, packet);
        } catch (Exception e) {
            if (reflectionOk) {
                Bukkit.getLogger().warning("[BossBarManager] Failed to send packet to " + player.getName() + ": " + e.getMessage());
            }
        }
    }

    // ─── Helpers NMS reflection ───

    private static Class<?> getNMSClass(String name) throws ClassNotFoundException {
        return Class.forName("net.minecraft.server." + nmsVersion + "." + name);
    }

    private static Class<?> getOBCClass(String name) throws ClassNotFoundException {
        return Class.forName("org.bukkit.craftbukkit." + nmsVersion + "." + name);
    }

    /**
     * Crée un DataWatcher via reflection et lui assigne les valeurs clé.
     */
    private static Object createDataWatcher(int entityId, String customName, float health, boolean invisible) {
        try {
            Object watcher = dataWatcherCtor.newInstance((Object) null);
            // Index 0: byte flags (0x20 = invisible bit)
            dataWatcherSet.invoke(watcher, 0, (byte) (invisible ? 0x20 : 0));
            // Index 2: custom name string
            dataWatcherSet.invoke(watcher, 2, customName != null ? customName : "");
            // Index 3: custom name visible (byte 1 = true)
            dataWatcherSet.invoke(watcher, 3, (byte) 1);
            // Index 6: health (float) = bar progress
            dataWatcherSet.invoke(watcher, 6, health);
            return watcher;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Crée l'entité Wither via reflection, positionnée loin (-50 Y).
     */
    private static Object createWitherEntity(Location loc, String text, float progress) {
        try {
            Object craftWorld = craftWorldClass.cast(loc.getWorld());
            Object nmsWorld = craftWorldGetHandle.invoke(craftWorld);

            Object wither = entityWitherCtor.newInstance(nmsWorld);
            entitySetLocation.invoke(wither, loc.getX(), loc.getY() - 50, loc.getZ(), 0f, 0f);
            entitySetCustomName.invoke(wither, text);
            entitySetCustomNameVisible.invoke(wither, true);

            float maxHealth = (float) entityLivingGetMaxHealth.invoke(wither);
            float health = maxHealth * Math.max(0.01f, Math.min(1.0f, progress));
            entityLivingSetHealth.invoke(wither, health);
            entitySetInvisible.invoke(wither, true);

            return wither;
        } catch (Exception e) {
            return null;
        }
    }

    // ================================================================
    //  SESSION INTERNE
    // ================================================================

    private static class BossBarSession {
        private final Player player;
        private String text;
        private int remainingTicks;
        private float progress;
        private int entityId;

        BossBarSession(Player player, String text, int durationTicks, float progress) {
            this.player = player;
            this.text = text;
            this.remainingTicks = durationTicks;
            this.progress = progress;
            this.entityId = -1;
        }

        void spawn() {
            try {
                Object wither = createWitherEntity(player.getLocation(), text, progress);
                if (wither == null) return;

                this.entityId = (int) entityGetId.invoke(wither);
                witherEntityIds.put(player.getUniqueId(), entityId);

                // Spawn packet
                Object spawnPacket = packetSpawnCtor.newInstance(wither);
                sendPacket(player, spawnPacket);
            } catch (Exception e) {
                // Fallback silencieux
            }
        }

        void despawn() {
            if (entityId <= 0) return;
            try {
                int[] ids = {entityId};
                Object destroyPacket = packetDestroyCtor.newInstance((Object) ids);
                sendPacket(player, destroyPacket);
                witherEntityIds.remove(player.getUniqueId());
            } catch (Exception e) {
                // Silencieux
            }
            entityId = -1;
        }

        void tick() {
            if (remainingTicks <= 0) {
                removeBar(player);
                return;
            }

            if (entityId > 0) {
                float health = Math.max(0.01f, progress * 300f);

                // Construire l'affichage avec le temps restant
                String display = text;
                if (remainingTicks > 0) {
                    display = text + " §7" + (remainingTicks / 20) + "s";
                }

                Object watcher = createDataWatcher(entityId, display, health, true);
                if (watcher != null) {
                    try {
                        Object metaPacket = packetMetadataCtor.newInstance(entityId, watcher, true);
                        sendPacket(player, metaPacket);
                    } catch (Exception e) {
                        // Silencieux
                    }
                }
            }

            remainingTicks--;
        }

        void setText(String text) {
            this.text = text;
        }

        void setProgress(float progress) {
            this.progress = Math.max(0.0f, Math.min(1.0f, progress));
        }
    }
}
