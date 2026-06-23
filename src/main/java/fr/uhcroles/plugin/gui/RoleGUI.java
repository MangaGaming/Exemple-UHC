package fr.uhcroles.plugin.gui;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.MessageUtil;
import fr.uhcroles.plugin.util.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;

public class RoleGUI {

    public static final String TITLE = "§6§lVotre Role";

    public static void open(Player player) {
        PlayerData data = Main.getPlugin().getRoleManager().getData(player.getUniqueId());
        if (data == null || data.getRoleKey() == null) {
            player.sendMessage("§cVous n'avez pas de role.");
            return;
        }

        Role role = Role.get(data.getRoleKey());
        Camp camp = Camp.get(data.getCampKey());
        if (role == null || camp == null) return;

        Inventory inv = Bukkit.createInventory(null, 27, TITLE);

        // Fond représentant le camp (laine colorée)
        // Remplir les bords avec de la laine de la couleur du camp
        for (int i = 0; i < 9; i++) { // Ligne supérieure
            inv.setItem(i, createCampBorderItem(camp));
        }
        for (int i = 0; i < 3; i++) { // Cotés (sans les coins déjà remplis)
            inv.setItem(9 + i * 9, createCampBorderItem(camp));     // Gauche
            inv.setItem(17 + i * 9, createCampBorderItem(camp));    // Droite
        }
        for (int i = 0; i < 9; i++) { // Ligne inférieure
            inv.setItem(18 + i, createCampBorderItem(camp));
        }

        // Item central d'information sur le role
        ItemStack info = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta infoMeta = info.getItemMeta();
        infoMeta.setDisplayName("§6§l" + role.getDisplayName());
        List<String> lore = new ArrayList<>();
        lore.add("§7▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.add("§7Camp : " + camp.getDisplayName());
        lore.add("§7▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.add("");
        lore.addAll(role.getDescriptionLines());
        lore.add(" ");
        lore.add("§7▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.add("§e♦ Clic droit pour épingler votre role ♦");
        lore.add("§7▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        infoMeta.setLore(lore);
        info.setItemMeta(infoMeta);
        inv.setItem(13, info);

        // Bouton pour épingler le role (en bas au centre)
        ItemStack pinItem = new ItemStack(Material.PAPER);
        ItemMeta pinMeta = pinItem.getItemMeta();
        pinMeta.setDisplayName("§aÉpingler le role");
        List<String> pinLore = new ArrayList<>();
        pinLore.add("§7Cliquez pour afficher votre role");
        pinLore.add("§7dans l'action bar pendant 10 secondes");
        pinLore.add("§7Utile pour montrer votre role rapidement");
        pinMeta.setLore(pinLore);
        pinItem.setItemMeta(pinMeta);
        inv.setItem(22, pinItem);

        player.openInventory(inv);
    }

    /**
     * Gère les clics dans l'inventario du GUI de role.
     * @return true si le clic a été traité
     */
    public static boolean handleClick(Player player, InventoryClickEvent event) {
        if (!event.getView().getTitle().equals(TITLE)) {
            return false;
        }

        event.setCancelled(true);
        int slot = event.getSlot();

        // Gestion du clic sur le bouton d'épinglage (slot 22)
        if (slot == 22) {
            PlayerData data = Main.getPlugin().getRoleManager().getData(player.getUniqueId());
            if (data == null || data.getRoleKey() == null) {
                player.sendMessage("§cVous n'avez pas de role à épingler.");
                return true;
            }

            Role role = Role.get(data.getRoleKey());
            if (role == null) {
                player.sendMessage("§cErreur lors de la récupération de votre role.");
                return true;
            }

            // Afficher le role dans l'action bar pendant 10 secondes
            final String roleName = role.getDisplayName();
            final Camp camp = Camp.get(data.getCampKey());
            final String campName = camp != null ? camp.getDisplayName() : "§7?";

            // Titre épinglé
            MessageUtil.sendActionBar(player, "§6§l" + roleName + " §r§7| §e" + campName);

            // Répéter l'affichage toutes les 2 secondes pendant 10 secondes (5 fois)
            new BukkitRunnable() {
                int count = 0;
                @Override
                public void run() {
                    if (count >= 5) { // 5 * 2s = 10s
                        this.cancel();
                        return;
                    }
                    if (player.isOnline()) {
                        MessageUtil.sendActionBar(player, "§6§l" + roleName + " §r§7| §e" + campName);
                    }
                    count++;
                }
            }.runTaskTimer(Main.getPlugin(), 40L, 40L); // Toutes les 2 secondes (40 ticks)

            player.sendMessage("§aVotre role a été épinglé dans l'action bar pendant 10 secondes.");
            player.closeInventory();
            return true;
        }

        return true; // Consommer tous les autres clics pour empêcher les actions par défaut
    }

    /**
     * Crée un objet de bordure représentant la couleur du camp.
     */
    private static ItemStack createCampBorderItem(Camp camp) {
        ItemStack item;
        switch (camp.getKey()) {
            case "village":
                item = new ItemStack(Material.WOOL, 1, (short) 5); // Laine verte
                break;
            case "mafia":
                item = new ItemStack(Material.WOOL, 1, (short) 14); // Laine rouge
                break;
            default:
                item = new ItemStack(Material.WOOL, 1, (short) 8); // Laine gris
                break;
        }
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(" "); // Nom invisible
        item.setItemMeta(meta);
        return item;
    }
}
