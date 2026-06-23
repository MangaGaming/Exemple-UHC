package fr.uhcroles.plugin.command;

import fr.uhcroles.plugin.gui.ColorClickListener;
import fr.uhcroles.plugin.gui.ColorMenu;
import fr.uhcroles.plugin.util.GameState;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ColorCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cSeul un joueur peut utiliser cette commande.");
            return true;
        }

        Player viewer = (Player) sender;

        if (args.length < 1) {
            viewer.sendMessage("§cUtilisation : /color <joueur>");
            viewer.sendMessage("§7Colore le nametag et le tab du joueur dans TA vue§7.");
            viewer.sendMessage("§7Utile pour noter qui est dans quel camp !");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null || !target.isOnline()) {
            viewer.sendMessage("§cJoueur introuvable.");
            return true;
        }

        if (target.getUniqueId().equals(viewer.getUniqueId())) {
            viewer.sendMessage("§cTu ne peux pas te colorer toi-même.");
            return true;
        }

        // Ouvre le menu de sélection de couleur
        ColorClickListener.setTarget(viewer.getUniqueId(), target.getUniqueId());
        ColorMenu.open(viewer, target.getUniqueId());

        return true;
    }
}
