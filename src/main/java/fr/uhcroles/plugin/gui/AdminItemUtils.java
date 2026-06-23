package fr.uhcroles.plugin.gui;

import fr.uhcroles.plugin.util.ConfigUtil;
import org.bukkit.Material;
import org.bukkit.SkullType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Utilitaire de création d'items pour les menus admin.
 * Reprend le style UI de la config UHC originale (têtes texturées, verres colorés).
 */
public final class AdminItemUtils {

    private AdminItemUtils() {}

    // ====================== ITEMS DE DÉCORATION ======================

    public static ItemStack getBlueGlassItem() {
        ItemStack item = new ItemStack(Material.STAINED_GLASS_PANE, 1, (short) 11);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§f");
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack getAquaGlassItem() {
        ItemStack glassAquaItem = new ItemStack(Material.STAINED_GLASS_PANE, 1, (short) 3);
        ItemMeta meta = glassAquaItem.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§f");
            glassAquaItem.setItemMeta(meta);
        }
        return glassAquaItem;
    }

    /**
     * Item décoratif avec un label (verre coloré avec texte).
     */
    public static ItemStack createLabelItem(Material material, String displayName, short data) {
        ItemStack item = new ItemStack(material, 1, data);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(displayName);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    // ====================== TÊTES TEXTURÉES ======================

    /**
     * Crée une tête de joueur avec une texture custom (Base64).
     * Utilise la réflexion pour charger GameProfile/Property afin d'éviter
     * une dépendance de compilation sur com.mojang.authlib.
     */
    private static ItemStack createSkullItem(String displayName, String textureBase64) {
        ItemStack item = new ItemStack(Material.SKULL_ITEM, 1, (short) SkullType.PLAYER.ordinal());
        SkullMeta itemMeta = (SkullMeta) item.getItemMeta();
        if (itemMeta != null) {
            itemMeta.setDisplayName(displayName);

            try {
                // Charger GameProfile et Property par réflexion
                Class<?> gameProfileClass = Class.forName("com.mojang.authlib.GameProfile");
                Class<?> propertyClass = Class.forName("com.mojang.authlib.properties.Property");

                Constructor<?> profileConstr = gameProfileClass.getConstructor(UUID.class, String.class);
                Object profile = profileConstr.newInstance(UUID.randomUUID(), null);

                // profile.getProperties().put("textures", new Property("textures", value))
                Method getProperties = gameProfileClass.getMethod("getProperties");
                Object propertyMap = getProperties.invoke(profile);
                Method put = propertyMap.getClass().getMethod("put", Object.class, Object.class);

                Constructor<?> propConstr = propertyClass.getConstructor(String.class, String.class);
                Object property = propConstr.newInstance("textures", textureBase64);
                put.invoke(propertyMap, "textures", property);

                Field field = itemMeta.getClass().getDeclaredField("profile");
                field.setAccessible(true);
                field.set(itemMeta, profile);
            } catch (Exception e) {
                e.printStackTrace();
            }

            item.setItemMeta(itemMeta);
        }
        return item;
    }

    // ─── Têtes des items de configuration ───

    /** Tête §a§lLancer — démarre la partie */
    public static ItemStack getStartItem() {
        return createSkullItem("§a§lLancer",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNjFlOTc0YTI2MDhiZDZlZTU3ZjMzNDg1NjQ1ZGQ5MjJkMTZiNGEzOTc0NGViYWI0NzUzZjRkZWI0ZWY3ODIifX19");
    }

    /** Tête §9§lBordure */
    public static ItemStack getBorderItem() {
        return createSkullItem("§9§lBordure",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNTljNGVhZTAwYmQ3ZjM5YTlhZDk3MjVhMWZlMDEwZjc1ZmM3ZDNiMDk2Y2QyYzU4ODk5NDZlZDdjYTIzNjZiZCJ9fX0");
    }

    /** Tête §c§lMode de jeu (roles) */
    public static ItemStack getMdjItem() {
        return createSkullItem("§c§lMode de jeu",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTVmMjFkN2NjZTAxNmM2YWFiMzk1M2E0NGM3YmMzYjczZmQwZDlmMDZjMjU0ZDdhOGY0YzI0NGVlZjA4ZjA5NSJ9fX0");
    }

    /** Tête §7§lMeetup */
    public static ItemStack getMeetupItem() {
        return createSkullItem("§7§lMeetup",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYzBjZjc0ZTI2MzhiYTVhZDMyMjM3YTM3YjFkNzZhYTEyM2QxODU0NmU3ZWI5YTZiOTk2MWU0YmYxYzNhOTE5In19fQ");
    }

    /** Tête décorative avec le nom de la partie configuré */
    public static ItemStack getUhcHead() {
        return createSkullItem("§6§l" + ConfigUtil.getGameName(),
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZTkyZWFhY2QyOTBlYWQzN2ViMWEyMDJhYzczNjdmMzJiZTc0Y2Y0YWM3NzIzZTA2N2M0NjU4YmY2MmMzZGJkNiJ9fX0=");
    }

    /** Tête §9§lStaff (Mod+Host fusionnés) */
    public static ItemStack getStaffItem() {
        return createSkullItem("§9§lStaff",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMmQzMGEzZGZlN2UyOWY0YmFkNzM4MTMxYWZjM2RkZmQ2OWIxNDQ5ZDVmZTU2YjI1YzY0YmI0ODkxMTNjNTQ4ZCJ9fX0");
    }

    /** Tête §d§lScenario */
    public static ItemStack getScenarioItem() {
        return createSkullItem("§d§lScenario",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvM2JlYzEzNzc4ZDNlNzg5NzYwYmQ2NThhOWM2OWJmNWZkNTcyNjMzOGQ4ZWViYjZkYjI0MDgyMzI2YWZiIn19fQ");
    }

    /** Tête §e§lParamètres (engrenage) */
    public static ItemStack getSettingsItem() {
        return createSkullItem("§e§lParamètres",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTYzYmNhZjZkMjY3OWQ4ZDdkOWJmNmE0NzRhNDhhNzdhOGU5MTc0N2ExMDg0YzA5MjU2ZWJjODZjYjc0ODExIn19fQ==");
    }

    // ====================== ITEMS DE NAVIGATION (TÊTES SEULEMENT) ======================
    // Le menu principal n'affiche que les items avec têtes texturées.
    // Les items avec des matériaux standards (WATCH, BOOK, DIAMOND_SWORD, etc.)
    // ont été retirés — voir AdminMenu.openMainMenu().
}
