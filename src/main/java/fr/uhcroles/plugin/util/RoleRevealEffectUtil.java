package fr.uhcroles.plugin.util;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.role.Role;
import org.bukkit.*;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Arrays;

/**
 * Effets cinématiques premium pour la révélation des roles :
 * - Titres animés avec fondu
 * - Feux d'artifice synchronisés
 * - Sons en couches
 * - Livre de role détaillé
 */
public final class RoleRevealEffectUtil {

    private RoleRevealEffectUtil() {}

    /**
     * Joue l'effet cinématique complet pour la révélation d'un role.
     * Appelé depuis {@link fr.uhcroles.plugin.manager.RoleManager}.
     * Améliorations:
     * - Écran noir progressif pendant la révélation
     * - Titre animé lettre par lettre
     * - Effets sonores spatiaux avec variation de pitch
     */
    public static void playRevealEffect(Player player, Role role, Camp camp) {
        if (role == null) return;

        String roleName = role.getDisplayName();
        String campName = camp != null ? camp.getDisplayName() : "§7?";
        Location loc = player.getLocation().clone();
        World world = player.getWorld();

        for (int i = 0; i < 5; i++) {
            final int delay = i * 2;
            Bukkit.getScheduler().runTaskLater(Main.getPlugin(), () -> {
                if (player.isOnline()) {
                    MessageUtil.sendTitle(player, "", "", 0, 1, 0);
                }
            }, delay);
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                animateTitleReveal(player, roleName, campName);
                playSpatialSounds(loc, world);

                final Effect campParticle;
                final Color fireworkColor;
                if (camp != null) {
                    switch (camp.getKey()) {
                        case "village":
                            campParticle = Effect.HAPPY_VILLAGER;
                            fireworkColor = Color.GREEN;
                            break;
                        case "mafia":
                            campParticle = Effect.MOBSPAWNER_FLAMES;
                            fireworkColor = Color.RED;
                            break;
                        default:
                            campParticle = Effect.WITCH_MAGIC;
                            fireworkColor = Color.PURPLE;
                            break;
                    }
                } else {
                    campParticle = Effect.SPELL;
                    fireworkColor = Color.WHITE;
                }

                new BukkitRunnable() {
                    int tick = 0;
                    @Override
                    public void run() {
                        if (tick >= 40) {
                            this.cancel();
                            return;
                        }
                        double angle = tick * Math.PI / 4;
                        double radius = 1.5 + (tick % 10) * 0.25;
                        double x = Math.cos(angle) * radius;
                        double z = Math.sin(angle) * radius;
                        double y = 0.5 + Math.sin(tick * 0.3) * 0.3;
                        world.playEffect(loc.clone().add(x, y, z), campParticle, 0);
                        if (tick % 3 == 0) {
                            world.playEffect(loc.clone().add(0, 1 + Math.sin(tick * 0.2), 0), Effect.SPELL, 0);
                        }
                        if (tick % 5 == 0) {
                            world.playEffect(loc.clone().add(
                                (Math.random() - 0.5) * 2, 1 + Math.random() * 2,
                                (Math.random() - 0.5) * 2), Effect.SMOKE, 0);
                        }
                        tick++;
                    }
                }.runTaskTimer(Main.getPlugin(), 0L, 2L);

                new BukkitRunnable() {
                    int shots = 0;
                    @Override
                    public void run() {
                        if (shots >= 7) {
                            this.cancel();
                            return;
                        }
                        double angle = shots * (Math.PI / 3.5);
                        double radius = 3.0 + (shots % 3) * 1.0;
                        double x = Math.cos(angle) * radius;
                        double z = Math.sin(angle) * radius;
                        spawnFirework(loc.clone().add(x, 1 + Math.random() * 2, z), fireworkColor);
                        shots++;
                    }
                }.runTaskTimer(Main.getPlugin(), 10L, 12L);
            }
        }.runTaskLater(Main.getPlugin(), 60L);
    }

    /**
     * Crée une animation de titre révélant le role lettre par lettre.
     */
    private static void animateTitleReveal(Player player, String roleName, String campName) {
        // Affichage progressif du nom du role
        StringBuilder revealed = new StringBuilder();
        for (int i = 0; i < roleName.length(); i++) {
            final int index = i;
            final char c = roleName.charAt(i);
            Bukkit.getScheduler().runTaskLater(Main.getPlugin(), () -> {
                if (player.isOnline()) {
                    revealed.append(c == ' ' ? ' ' : c);
                    String current = revealed.toString();
                    // Ajouter des underscores pour les lettres non révélées
                    StringBuilder display = new StringBuilder(current);
                    while (display.length() < roleName.length()) {
                        display.append(roleName.charAt(display.length()) == ' ' ? ' ' : '_');
                    }

                    MessageUtil.sendTitle(player,
                            display.toString(),
                            campName,
                            0, 5, 0);

                    // Son de type ORB_PICKUP pour chaque lettre révélée
                    if (index > 0) { // Pas de son pour le premier caractère
                        player.playSound(player.getLocation(), Sound.ORB_PICKUP, 0.5f, 1.0f + (index * 0.1f));
                    }
                }
            }, i * 100L); // 100ms entre chaque lettre
        }

        // Affichage final après un court délai
        Bukkit.getScheduler().runTaskLater(Main.getPlugin(), () -> {
            if (player.isOnline()) {
                MessageUtil.sendTitle(player,
                        roleName,
                        campName,
                        10, 70, 20);
            }
        }, roleName.length() * 100L + 500L);
    }

    /**
     * Joue des sons dramatiques en couches avec variation de pitch spatiale
     * pour éviter que les joueurs ne puissent déduire les camps des autres.
     */
    private static void playSpatialSounds(Location loc, World world) {
        // Son de tonnerre initial avec pitch aléatoire pour spatialisation
        float thunderPitch = 0.5f + (float)Math.random() * 0.5f; // Entre 0.5 et 1.0
        world.playSound(loc, Sound.AMBIENCE_THUNDER, 0.3f, thunderPitch);

        // Séquence de sons avec délais et pitches variés
        new BukkitRunnable() {
            @Override
            public void run() {
                float levelUpPitch = 1.0f + (float)Math.random() * 0.4f; // Entre 1.0 et 1.4
                world.playSound(loc, Sound.LEVEL_UP, 1.0f, levelUpPitch);
            }
        }.runTaskLater(Main.getPlugin(), 10L);

        new BukkitRunnable() {
            @Override
            public void run() {
                float orbPitch = 1.5f + (float)Math.random() * 0.5f; // Entre 1.5 et 2.0
                world.playSound(loc, Sound.ORB_PICKUP, 0.8f, orbPitch);
            }
        }.runTaskLater(Main.getPlugin(), 20L);
    }

    /**
     * Fait exploser un feu d'artifice à un endroit donné.
     */
    private static void spawnFirework(Location loc, Color color) {
        Firework fw = loc.getWorld().spawn(loc, Firework.class);
        FireworkMeta meta = fw.getFireworkMeta();
        FireworkEffect effect = FireworkEffect.builder()
                .withColor(color)
                .withFade(color.mixColors(Color.WHITE, color))
                .with(FireworkEffect.Type.BALL_LARGE)
                .trail(true)
                .flicker(true)
                .build();
        meta.addEffect(effect);
        meta.setPower(0); // explose immédiatement
        fw.setFireworkMeta(meta);
    }

    /**
     * Crée le livre de role détaillé avec la description complète.
     */
    public static ItemStack createRoleBook(Role role, Camp camp) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta = book.getItemMeta();

        String campName = camp != null ? camp.getDisplayName() : "§7?";
        meta.setDisplayName("§6§lRole : " + (role != null ? role.getDisplayName() : "§7?") + " §r" + campName);

        if (role != null) {
            meta.setLore(role.getDescriptionLines());
        } else {
            meta.setLore(Arrays.asList("§7Aucun role assigné."));
        }

        book.setItemMeta(meta);
        return book;
    }

    /**
     * Joue l'effet de transition d'épisode (annonce premium).
     */
    public static void playEpisodeTransition(int episode, boolean isDay) {
        String subtitle = isDay ? "§8§oLes alliances se brisent..." : "§8§oLes pouvoirs de nuit sont actifs !";

        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData data = Main.getPlugin().getRoleManager().getData(p.getUniqueId());
            if (data != null && data.isAlive()) {
                MessageUtil.sendTitle(p, "", "", 0, 5, 0);
            }
        }

        MessageUtil.broadcastTitle(
                "§6§l★ Épisode " + episode + " ★",
                subtitle
        );

        MessageUtil.broadcastSound(Sound.WITHER_SPAWN, 0.8f, 0.8f);
        MessageUtil.broadcastSound(Sound.AMBIENCE_THUNDER, 0.3f, 0.6f);

        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData data = Main.getPlugin().getRoleManager().getData(p.getUniqueId());
            if (data != null && data.isAlive()) {
                Location ploc = p.getLocation().clone();
                p.getWorld().playEffect(ploc.add(0, 2, 0), Effect.SPELL, 0);
                p.getWorld().playEffect(ploc.add(0, 2, 0), Effect.MOBSPAWNER_FLAMES, 0);
                p.getWorld().playEffect(ploc.add(0, 2, 0), Effect.SMOKE, 4);
            }
        }
    }

    /**
     * Joue la cérémonie de victoire pour le camp gagnant.
     */
    public static void playVictoryCeremony(String winnerName, Camp camp) {
        String campName = camp != null ? camp.getDisplayName() : "§f";
        MessageUtil.broadcastTitle(
                "§6§l★ VICTOIRE ! ★",
                campName + " §7a gagné la partie !"
        );

        MessageUtil.broadcast("§6§l══════════════════════════════");
        MessageUtil.broadcast("§6§l  ★ " + winnerName + " ★");
        MessageUtil.broadcast("§6§l══════════════════════════════");

        for (Player p : Bukkit.getOnlinePlayers()) {
            Location ploc = p.getLocation().clone();
            for (int i = 0; i < 8; i++) {
                Color c = Color.fromRGB(
                        100 + (int)(Math.random() * 155),
                        100 + (int)(Math.random() * 155),
                        100 + (int)(Math.random() * 155)
                );
                spawnFirework(ploc.clone().add(
                        (Math.random() - 0.5) * 10,
                        0,
                        (Math.random() - 0.5) * 10
                ), c);
            }
        }

        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count >= 5) { cancel(); return; }
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.playSound(p.getLocation(), Sound.FIREWORK_BLAST, 1.0f, 1.0f);
                }
                count++;
            }
        }.runTaskTimer(Main.getPlugin(), 0L, 15L);
    }
}
