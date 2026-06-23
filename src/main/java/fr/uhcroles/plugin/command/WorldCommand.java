package fr.uhcroles.plugin.command;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.manager.WorldManager;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class WorldCommand implements CommandExecutor {

    private final Main plugin;

    public WorldCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("uhc.admin") && !sender.isOp()) {
            sender.sendMessage("§cVous n'avez pas la permission.");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        WorldManager worldManager = plugin.getWorldManager();

        switch (args[0].toLowerCase()) {
            case "gen":
            case "generate":
                handleGenerate(sender, worldManager);
                break;
            case "stop":
                handleStop(sender, worldManager);
                break;
            case "progress":
                handleProgress(sender, worldManager);
                break;
            case "info":
                handleInfo(sender);
                break;
            default:
                sendHelp(sender);
                break;
        }

        return true;
    }

    private void handleGenerate(CommandSender sender, WorldManager worldManager) {
        if (worldManager.getWorldLoader().isGenerating()) {
            sender.sendMessage("§cLa génération est déjà en cours !");
            sender.sendMessage("§7Progression: §e" + String.format("%.1f", worldManager.getGenerationProgress() * 100) + "%");
            return;
        }

        World gameWorld = worldManager.getGameWorld();
        if (gameWorld == null) {
            sender.sendMessage("§cLe monde de jeu n'existe pas. Utilisez /uhc regenerate pour le recréer.");
            return;
        }

        int radius = plugin.getMapGeneratorManager().getWorldSize() / 2 / 16; // en chunks
        int chunksPerRun = plugin.getConfig().getInt("world.game.chunks-per-run", 3);

        sender.sendMessage("§a§l[Génération] §eDémarrage de la génération en spirale...");
        sender.sendMessage("§7Rayon: §e" + radius + " §7chunks (~§e" + (radius * 16) + " §7blocs)");
        sender.sendMessage("§7Chunks par tick: §e" + chunksPerRun);

        worldManager.getWorldLoader().startGeneration(gameWorld, radius, chunksPerRun, false);
    }

    private void handleStop(CommandSender sender, WorldManager worldManager) {
        if (!worldManager.getWorldLoader().isGenerating()) {
            sender.sendMessage("§cAucune génération en cours.");
            return;
        }

        worldManager.getWorldLoader().stopGeneration();
        sender.sendMessage("§a§l[Génération] §eGénération arrêtée avec succès.");
    }

    private void handleProgress(CommandSender sender, WorldManager worldManager) {
        if (!worldManager.isGenerating()) {
            sender.sendMessage("§eAucune génération en cours.");
            return;
        }

        double percentage = worldManager.getGenerationProgress() * 100;
        sender.sendMessage("§a§l[Progression] §e" + String.format("%.1f", percentage) + "%");

        if (worldManager.getWorldLoader().isGenerating()) {
            World generatingWorld = worldManager.getWorldLoader().getGeneratingWorld();
            if (generatingWorld != null) {
                sender.sendMessage("§7Monde: §e" + generatingWorld.getName());
            }
        }
    }

    private void handleInfo(CommandSender sender) {
        if (sender instanceof Player) {
            Player player = (Player) sender;
            World world = player.getWorld();
            sender.sendMessage("§6§l[INFO] §eMonde actuel : §f" + world.getName());
            sender.sendMessage("§6§l[INFO] §eType : §f" + world.getEnvironment().name());
            sender.sendMessage("§6§l[INFO] §eCoordonnées : §fX: " + player.getLocation().getBlockX()
                    + " Y: " + player.getLocation().getBlockY()
                    + " Z: " + player.getLocation().getBlockZ());
        } else {
            sender.sendMessage("§cCette commande est réservée aux joueurs.");
        }
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6§l=== World Command ===");
        sender.sendMessage("§e/world gen §7- Démarrer la génération en spirale");
        sender.sendMessage("§e/world stop §7- Arrêter la génération");
        sender.sendMessage("§e/world progress §7- Voir la progression");
        sender.sendMessage("§e/world info §7- Infos sur le monde actuel");
    }
}