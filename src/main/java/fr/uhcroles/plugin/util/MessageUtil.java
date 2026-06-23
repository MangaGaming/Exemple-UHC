package fr.uhcroles.plugin.util;

import fr.uhcroles.plugin.Main;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

public final class MessageUtil {

    private MessageUtil() {}

    // NMS cached references
    private static String nmsVersion;
    private static Class<?> packetPlayOutTitleClass;
    private static Class<?> titleActionClass;
    private static Class<?> chatSerializerClass;
    private static Class<?> chatComponentTextClass;
    private static Class<?> packetPlayOutChatClass;
    private static Class<?> packetPlayOutHeaderFooterClass;

    static {
        try {
            // Detect NMS version
            String packageName = Bukkit.getServer().getClass().getPackage().getName();
            nmsVersion = packageName.substring(packageName.lastIndexOf('.') + 1);

            // Load classes via reflection
            packetPlayOutTitleClass = getNMSClass("PacketPlayOutTitle");
            titleActionClass = getNMSClass("PacketPlayOutTitle$EnumTitleAction");
            chatSerializerClass = getNMSClass("IChatBaseComponent$ChatSerializer");
            chatComponentTextClass = getNMSClass("ChatComponentText");
            packetPlayOutChatClass = getNMSClass("PacketPlayOutChat");
            packetPlayOutHeaderFooterClass = getNMSClass("PacketPlayOutPlayerListHeaderFooter");
        } catch (Exception e) {
            // Fallback: titles/actionbar won't work, chat messages still fine
        }
    }

    public static String prefix(String msg) {
        return ConfigUtil.getGamePrefix() + msg;
    }

    public static void broadcast(String msg) {
        Bukkit.broadcastMessage(ConfigUtil.getGamePrefix() + msg);
    }

    public static void send(Player player, String msg) {
        player.sendMessage(ConfigUtil.getGamePrefix() + msg);
    }

    // === Titles (via NMS reflection, 1.8.8) ===

    public static void sendTitle(Player player, String title, String subtitle) {
        sendTitle(player, title, subtitle, 10, 60, 20);
    }

    public static void sendTitle(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Object playerConnection = handle.getClass().getField("playerConnection").get(handle);

            // Send times packet
            if (packetPlayOutTitleClass != null && titleActionClass != null) {
                Object timesAction = Enum.valueOf((Class<Enum>) titleActionClass, "TIMES");
                Object chatTitle = newChatComponent(title != null ? title : "");
                Constructor<?> timesCtor = packetPlayOutTitleClass.getConstructor(titleActionClass, chatSerializerClass.getEnclosingClass() != null ? chatSerializerClass : chatComponentTextClass, int.class, int.class, int.class);

                // Alternative: use the 3-arg constructor (action, component, times)
                // In 1.8.8 NMS: PacketPlayOutTitle(EnumTitleAction, IChatBaseComponent, int, int, int)
                Object titlePacket = packetPlayOutTitleClass.getConstructor(
                        titleActionClass,
                        getNMSClass("IChatBaseComponent"),
                        int.class, int.class, int.class
                ).newInstance(timesAction, chatTitle, fadeIn, stay, fadeOut);

                sendPacket(playerConnection, titlePacket);
            }

            // Send subtitle
            if (subtitle != null && !subtitle.isEmpty()) {
                Object subtitleAction = Enum.valueOf((Class<Enum>) titleActionClass, "SUBTITLE");
                Object chatSub = newChatComponent(subtitle);
                Object subPacket = packetPlayOutTitleClass.getConstructor(
                        titleActionClass,
                        getNMSClass("IChatBaseComponent"),
                        int.class, int.class, int.class
                ).newInstance(subtitleAction, chatSub, fadeIn, stay, fadeOut);

                sendPacket(playerConnection, subPacket);
            }
        } catch (Exception e) {
            // Fallback to chat
            if (title != null) player.sendMessage(title);
            if (subtitle != null) player.sendMessage(subtitle);
        }
    }

    public static void broadcastTitle(String title, String subtitle) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            sendTitle(p, title, subtitle);
        }
    }

    // === Action Bar (via NMS reflection, 1.8.8) ===

    public static void sendActionBar(Player player, String message) {
        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Object playerConnection = handle.getClass().getField("playerConnection").get(handle);

            Object chatComp = newChatComponent(message);
            // PacketPlayOutChat(IChatBaseComponent, byte) — byte 2 = action bar in 1.8.8
            Object packet = packetPlayOutChatClass.getConstructor(
                    getNMSClass("IChatBaseComponent"), byte.class
            ).newInstance(chatComp, (byte) 2);

            sendPacket(playerConnection, packet);
        } catch (Exception e) {
            // Fallback to chat
            player.sendMessage(message);
        }
    }

    public static void broadcastActionBar(String message) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            sendActionBar(p, message);
        }
    }

    // === Tab Header/Footer (via NMS reflection, 1.8.8) ===

    /**
     * Envoie un header et footer personnalisé dans la tab list d'un joueur.
     * Utilise le packet {@code PacketPlayOutPlayerListHeaderFooter} via NMS.
     *
     * @param player Joueur cible
     * @param header Texte du header (accepte les codes couleurs §)
     * @param footer Texte du footer (accepte les codes couleurs §)
     */
    public static void sendTabHeaderFooter(Player player, String header, String footer) {
        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Object playerConnection = handle.getClass().getField("playerConnection").get(handle);

            // Créer les composants texte
            Object headerComp = newChatComponent(header != null ? header : "");
            Object footerComp = newChatComponent(footer != null ? footer : "");

            // PacketPlayOutPlayerListHeaderFooter en 1.8.8 : champs 'a' (header) et 'b' (footer)
            Object packet = packetPlayOutHeaderFooterClass.getConstructor().newInstance();

            java.lang.reflect.Field aField = packet.getClass().getDeclaredField("a");
            aField.setAccessible(true);
            aField.set(packet, headerComp);

            java.lang.reflect.Field bField = packet.getClass().getDeclaredField("b");
            bField.setAccessible(true);
            bField.set(packet, footerComp);

            sendPacket(playerConnection, packet);
        } catch (Exception e) {
            // Fallback silencieux — le footer n'est pas critique
        }
    }

    // === Helpers ===

    private static Object newChatComponent(String text) throws Exception {
        Constructor<?> ctor = chatComponentTextClass.getConstructor(String.class);
        return ctor.newInstance(text);
    }

    private static void sendPacket(Object playerConnection, Object packet) throws Exception {
        Method sendPacket = playerConnection.getClass().getMethod("sendPacket", getNMSClass("Packet"));
        sendPacket.invoke(playerConnection, packet);
    }

    private static Class<?> getNMSClass(String name) throws Exception {
        return Class.forName("net.minecraft.server." + nmsVersion + "." + name);
    }

    public static void broadcastSound(org.bukkit.Sound sound) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), sound, 1.0f, 1.0f);
        }
    }

    public static void broadcastSound(org.bukkit.Sound sound, float volume, float pitch) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), sound, volume, pitch);
        }
    }

    public static void sendFadeToBlack(Player player, int fadeTicks) {
        for (int i = 0; i < fadeTicks; i += 2) {
            final int delay = i;
            org.bukkit.Bukkit.getScheduler().runTaskLater(Main.getPlugin(), () -> {
                if (player.isOnline()) {
                    sendTitle(player, "", "", 0, 1, 0);
                }
            }, delay);
        }
    }

    public static void broadcastFadeToBlack(int fadeTicks) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            sendFadeToBlack(p, fadeTicks);
        }
    }
}
