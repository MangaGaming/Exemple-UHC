package fr.uhcroles.plugin.command;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.GameState;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class AnnonceCommand implements CommandExecutor {

    private final Main plugin;

    public AnnonceCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cSeul un joueur peut utiliser cette commande.");
            return true;
        }

        Player player = (Player) sender;

        // Only moderators during the game
        if (!this.plugin.getModeratorManager().isModerator(player.getUniqueId())) {
            player.sendMessage("§cVous n'êtes pas modérateur.");
            return true;
        }

        GameState state = this.plugin.getGameManager().getState();
        if (state != GameState.GRACE && state != GameState.PLAYING && state != GameState.MEETUP) {
            player.sendMessage("§cVous ne pouvez pas faire d'annonce maintenant.");
            return true;
        }

        if (args.length < 1) {
            player.sendMessage("§cUtilisation : /annonce <message>");
            return true;
        }

        String message = String.join(" ", args);
        Bukkit.broadcastMessage("§6§l[ANNONCE] §r§7" + player.getName() + " §8» §f" + message);

        return true;
    }
}
