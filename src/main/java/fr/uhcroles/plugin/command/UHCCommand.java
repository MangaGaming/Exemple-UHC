package fr.uhcroles.plugin.command;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.gui.AdminMenu;
import fr.uhcroles.plugin.gui.ModerationPanel;
import fr.uhcroles.plugin.manager.GameEventLogger;
import fr.uhcroles.plugin.manager.PresetManager;
import fr.uhcroles.plugin.util.*;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class UHCCommand implements CommandExecutor {

    private final Main plugin;

    public UHCCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage("§cVous n'avez pas la permission.");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage("§6§l[" + ConfigUtil.getGameName().toUpperCase() + "] §eUsage: /uhc <start|stop|reload|meetup|generate|preset|modpanel|logs|tp|admin>");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "start":
                plugin.getGameManager().startGame();
                break;

            case "stop":
                plugin.getGameManager().stopGame();
                break;

            case "reload":
                plugin.reloadConfig();
                plugin.getModeratorManager().loadFromConfig();
                plugin.getMapGeneratorManager().loadConfig();
                fr.uhcroles.plugin.role.Camp.loadFromConfig(plugin.getConfig().getConfigurationSection("camps"));
                fr.uhcroles.plugin.role.Role.clearOverrides();
                fr.uhcroles.plugin.role.Role.loadFromConfig(plugin.getConfig().getConfigurationSection("roles"));
                sender.sendMessage("§aConfig, roles et camps rechargés !");
                break;

            case "meetup":
                plugin.getGameManager().forceMeetup();
                break;

            case "generate":
                if (plugin.getWorldManager().regenerateGameWorld()) {
                    // Le boost d'ores est automatiquement appliqué par UHCChunkGenerator pendant la génération
                    sender.sendMessage("§aMonde de jeu régénéré avec succès !");
                    sender.sendMessage("§7Boost de minerais: " + plugin.getMapGeneratorManager().getOreBoostPercentage() + "%");
                } else {
                    sender.sendMessage("§cErreur lors de la régénération du monde.");
                }
                break;

            case "admin":
                if (sender instanceof Player) {
                    AdminMenu.openMainMenu((Player) sender);
                } else {
                    sender.sendMessage("§cConsole uniquement pour les commandes.");
                }
                break;

            case "preset":
                handlePreset(sender, args);
                break;

            case "modpanel":
                if (sender instanceof Player) {
                    Player player = (Player) sender;
                    if (plugin.getModeratorManager().isModerator(player.getUniqueId()) || player.isOp()) {
                        ModerationPanel.openModPanel(player);
                    } else {
                        player.sendMessage("§cVous devez être modérateur pour utiliser /modpanel.");
                    }
                } else {
                    sender.sendMessage("§cCette commande est reservée aux joueurs.");
                }
                break;

            case "logs":
                if (sender instanceof Player) {
                    Player player = (Player) sender;
                    if (plugin.getModeratorManager().isModerator(player.getUniqueId()) || player.isOp()) {
                        int count = 10;
                        if (args.length > 1) {
                            try { count = Math.min(Integer.parseInt(args[1]), 50); } catch (NumberFormatException ignored) {}
                        }
                        GameEventLogger.showRecent(player, count);
                    } else {
                        player.sendMessage("§cVous devez être modérateur.");
                    }
                }
                break;

            case "tp":
                if (sender instanceof Player) {
                    handleTp((Player) sender, args);
                }
                break;

            case "spec":
                if (sender instanceof Player) {
                    handleSpec((Player) sender, args);
                } else {
                    sender.sendMessage("§cCette commande est réservée aux joueurs.");
                }
                break;

            default:
                sender.sendMessage("§6§l[" + ConfigUtil.getGameName().toUpperCase() + "] §eUsage: /uhc <start|stop|reload|meetup|generate|preset|modpanel|logs|tp|spec|admin>");
                break;
        }
        return true;
    }

    private void handlePreset(CommandSender sender, String[] args) {
        if (args.length < 2) {
            PresetManager.sendPresetList(sender instanceof Player ? (Player) sender : null);
            return;
        }

        switch (args[1].toLowerCase()) {
            case "load":
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /uhc preset load <nom>");
                    return;
                }
                String name = args[2].toLowerCase();
                if (PresetManager.loadPreset(name)) {
                    sender.sendMessage("§aPreset '" + name + "' chargé avec succès !");
                } else {
                    sender.sendMessage("§cPreset '" + name + "' introuvable.");
                }
                break;

            case "save":
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /uhc preset save <nom>");
                    return;
                }
                if (PresetManager.savePreset(args[2].toLowerCase())) {
                    sender.sendMessage("§aPreset '" + args[2] + "' sauvegardé !");
                } else {
                    sender.sendMessage("§cErreur lors de la sauvegarde.");
                }
                break;

            case "list":
                PresetManager.sendPresetList(sender instanceof Player ? (Player) sender : null);
                break;

            default:
                sender.sendMessage("§cUsage: /uhc preset <load|save|list> [nom]");
                break;
        }
    }

    private void handleTp(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /uhc tp <joueur>");
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null || !target.isOnline()) {
            player.sendMessage("§cJoueur introuvable.");
            return;
        }

        player.teleport(target.getLocation());
        player.sendMessage("§aTéléporté à §f" + target.getName());
    }

    private void handleSpec(Player player, String[] args) {
        // Vérifier si le joueur est un spectateur
        PlayerData data = plugin.getRoleManager().getData(player.getUniqueId());
        boolean isSpectator = data != null && data.isSpectator() ||
                            player.getGameMode() == GameMode.CREATIVE ||
                            player.getGameMode() == GameMode.SPECTATOR;

        if (!isSpectator) {
            player.sendMessage("§cCette commande est réservée aux spectateurs.");
            return;
        }

        if (args.length < 2) {
            player.sendMessage("§cUsage: /uhc spec <joueur>");
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null || !target.isOnline()) {
            player.sendMessage("§cJoueur introuvable.");
            return;
        }

        // Vérifier que la cible est bien un joueur (pas un spectateur/modérateur)
        PlayerData targetData = plugin.getRoleManager().getData(target.getUniqueId());
        if (targetData == null) {
            player.sendMessage("§cImpossible de trouver les données de ce joueur.");
            return;
        }

        if (targetData.isSpectator()) {
            player.sendMessage("§cVous ne pouvez pas regarder l'inventaire d'un autre spectateur.");
            return;
        }

        // Ouvrir l'inventaire du joueur ciblé
        plugin.getSpectatorManager().viewPlayerInventory(player, target);
        player.sendMessage("§aVous regardez maintenant l'inventaire de §f" + target.getName() + "§a.");
    }
}
