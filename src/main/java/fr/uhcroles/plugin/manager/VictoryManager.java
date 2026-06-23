package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.util.MessageUtil;
import fr.uhcroles.plugin.util.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Effect;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class VictoryManager {

    private final Main plugin;

    public VictoryManager(Main plugin) {
        this.plugin = plugin;
    }

    public String checkVictory() {
        List<PlayerData> alive = this.plugin.getRoleManager().getAlivePlayers();
        Map<String, Long> alivePerCamp = alive.stream()
                .collect(Collectors.groupingBy(PlayerData::getCampKey, Collectors.counting()));

        for (Camp camp : Camp.getAll().values()) {
            String winCond = camp.getWinCondition();
            long campAlive = alivePerCamp.getOrDefault(camp.getKey(), 0L);

            if ("last-remaining".equals(winCond)) {
                boolean othersAlive = false;
                for (Map.Entry<String, Long> entry : alivePerCamp.entrySet()) {
                    if (!entry.getKey().equals(camp.getKey()) && entry.getValue() > 0) {
                        othersAlive = true;
                        break;
                    }
                }
                if (!othersAlive && campAlive > 0) return camp.getKey();
            }

            if ("majority".equals(winCond)) {
                long othersTotal = 0;
                for (Map.Entry<String, Long> entry : alivePerCamp.entrySet()) {
                    if (!entry.getKey().equals(camp.getKey())) {
                        othersTotal += entry.getValue();
                    }
                }
                if (campAlive >= othersTotal && campAlive > 0) return camp.getKey();
            }

            if ("last-alive".equals(winCond)) {
                if (alive.size() == 1 && campAlive == 1) return camp.getKey();
            }
        }

        if (alive.size() == 1) {
            return alive.get(0).getCampKey();
        }

        return null;
    }

    public void announceVictory(String campKey) {
        Camp camp = Camp.get(campKey);
        String winnerName = camp != null ? camp.getDisplayName() : campKey;

        MessageUtil.broadcastFadeToBlack(20);

        MessageUtil.broadcast("");
        MessageUtil.broadcast("§6§l═══════════════════════════");
        MessageUtil.broadcast("§6§l   ★ VICTOIRE ! ★");
        MessageUtil.broadcast("§6§l   Camp gagnant: " + winnerName);
        MessageUtil.broadcast("§6§l═══════════════════════════");
        MessageUtil.broadcast("");

        MessageUtil.broadcastTitle("§6§l★ VICTOIRE ★", winnerName);
        MessageUtil.broadcastSound(Sound.LEVEL_UP, 1.0f, 1.0f);
        MessageUtil.broadcastSound(Sound.FIREWORK_LAUNCH, 1.0f, 1.0f);
        MessageUtil.broadcastSound(Sound.FIREWORK_BLAST, 0.6f, 1.2f);

        List<Player> winners = new ArrayList<>();
        for (PlayerData data : plugin.getRoleManager().getAllData()) {
            if (data.isAlive() && campKey.equals(data.getCampKey())) {
                Player player = Bukkit.getPlayer(data.getUuid());
                if (player != null && player.isOnline()) {
                    winners.add(player);
                }
            }
        }

        Color campColor = getCampFireworkColor(campKey);

        for (Player winner : winners) {
            new BukkitRunnable() {
                int fireworks = 0;
                @Override
                public void run() {
                    if (fireworks >= 10) { cancel(); return; }
                    Location loc = winner.getLocation().add(0, 5, 0);
                    org.bukkit.entity.Firework fw = (org.bukkit.entity.Firework)
                        winner.getWorld().spawnEntity(loc, EntityType.FIREWORK);
                    FireworkMeta meta = fw.getFireworkMeta();
                    meta.addEffect(FireworkEffect.builder()
                        .withColor(campColor)
                        .withFade(Color.WHITE)
                        .with(FireworkEffect.Type.BALL_LARGE)
                        .trail(true)
                        .flicker(true)
                        .build());
                    meta.setPower(1);
                    fw.setFireworkMeta(meta);
                    fireworks++;
                }
            }.runTaskTimer(plugin, 0L, 15L);
        }

        new BukkitRunnable() {
            int wave = 0;
            @Override
            public void run() {
                if (wave >= 3) { cancel(); return; }
                for (Player winner : winners) {
                    for (int i = 0; i < 5; i++) {
                        double angle = Math.random() * 2 * Math.PI;
                        double radius = 3 + Math.random() * 5;
                        Location loc = winner.getLocation().add(
                            Math.cos(angle) * radius, 3 + Math.random() * 3, Math.sin(angle) * radius);
                        org.bukkit.entity.Firework fw = (org.bukkit.entity.Firework)
                            winner.getWorld().spawnEntity(loc, EntityType.FIREWORK);
                        FireworkMeta meta = fw.getFireworkMeta();
                        meta.addEffect(FireworkEffect.builder()
                            .withColor(campColor)
                            .withFade(Color.fromRGB(255, 255, 200))
                            .with(FireworkEffect.Type.BALL)
                            .trail(true)
                            .build());
                        meta.setPower(0);
                        fw.setFireworkMeta(meta);
                    }
                }
                wave++;
            }
        }.runTaskTimer(plugin, 0L, 30L);

        long duration = System.currentTimeMillis() - plugin.getGameManager().getGameStartTime();
        long durationMinutes = duration / 1000 / 60;
        int aliveCount = (int) plugin.getRoleManager().getAllData().stream().filter(PlayerData::isAlive).count();
        int totalCount = plugin.getRoleManager().getAllData().size();
        int episode = plugin.getGameManager().getCurrentEpisode();

        List<PlayerData> topKills = plugin.getRoleManager().getAllData().stream()
            .sorted(Comparator.comparingInt(PlayerData::getKills).reversed())
            .limit(3)
            .collect(Collectors.toList());

        MessageUtil.broadcast("§6§l═══════════════════════════");
        MessageUtil.broadcast("§6§l   ★ STATISTIQUES ★");
        MessageUtil.broadcast("§6§l═══════════════════════════");
        MessageUtil.broadcast("§eVainqueur: §f" + winnerName);
        MessageUtil.broadcast("§eDurée: §f" + durationMinutes + " minutes");
        MessageUtil.broadcast("§eJoueurs: §f" + aliveCount + "/" + totalCount);
        MessageUtil.broadcast("§eÉpisodes: §f" + episode);
        if (!topKills.isEmpty()) {
            MessageUtil.broadcast("");
            MessageUtil.broadcast("§e§l★ Top Kills:");
            String[] medals = {"§6★", "§7★", "§c★"};
            for (int i = 0; i < topKills.size(); i++) {
                PlayerData pd = topKills.get(i);
                MessageUtil.broadcast(medals[i] + " §f" + pd.getName() + " §c(" + pd.getKills() + " kills)");
            }
        }
        MessageUtil.broadcast("§6§l═══════════════════════════");

        new BukkitRunnable() {
            int iterations = 0;
            @Override
            public void run() {
                if (iterations >= 5) { cancel(); return; }
                for (Player winner : winners) {
                    Location loc = winner.getLocation().add(0, 1, 0);
                    winner.getWorld().playEffect(loc, Effect.HAPPY_VILLAGER, 0);
                    winner.getWorld().playEffect(loc, Effect.SPELL, 0);
                    winner.getWorld().playEffect(loc, Effect.MOBSPAWNER_FLAMES, 0);
                }
                iterations++;
            }
        }.runTaskTimer(plugin, 0L, 12L);

        this.plugin.getGameManager().stopGame();
    }

    private Color getCampFireworkColor(String campKey) {
        switch (campKey) {
            case "village": return Color.LIME;
            case "mafia": return Color.RED;
            case "independant": return Color.PURPLE;
            default: return Color.WHITE;
        }
    }
}
