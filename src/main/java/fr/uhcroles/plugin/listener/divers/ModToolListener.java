package fr.uhcroles.plugin.listener.divers;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.GameState;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.Arrays;

/**
 * Gère les outils de modération donnés aux modérateurs :
 * - Épée → menu kick/ban
 * - Boussole → se téléporter à un joueur
 */
public class ModToolListener implements Listener {

    private final Main plugin;

    public ModToolListener(Main plugin) {
        this.plugin = plugin;
    }

    private static final String KICK_BAN_GUI_TITLE = "§c§lModération — Joueurs";
    private static final String MOD_SWORD_NAME = "§c§l♠ Modération";
    private static final String MOD_COMPASS_NAME = "§a§l❖ TP Joueur";

    // ── Donner les items au modérateur ──

    public static void giveModItems(Player player) {
        player.getInventory().clear();

        // Épée de modération
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        org.bukkit.inventory.meta.ItemMeta swordMeta = sword.getItemMeta();
        swordMeta.setDisplayName(MOD_SWORD_NAME);
        swordMeta.setLore(Arrays.asList("§7Clic droit pour ouvrir", "§7le menu de modération"));
        swordMeta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        sword.setItemMeta(swordMeta);
        player.getInventory().setItem(0, sword);

        // Boussole de TP
        ItemStack compass = new ItemStack(Material.COMPASS);
        org.bukkit.inventory.meta.ItemMeta compassMeta = compass.getItemMeta();
        compassMeta.setDisplayName(MOD_COMPASS_NAME);
        compassMeta.setLore(Arrays.asList("§7Clic droit pour", "§7se téléporter à un joueur"));
        compass.setItemMeta(compassMeta);
        player.getInventory().setItem(1, compass);
    }

    // ── Clic droit avec l'épée ou la boussole ──

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        Player player = e.getPlayer();
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getItem() == null) return;

        GameState state = this.plugin.getGameManager().getState();
        if (state != GameState.GRACE && state != GameState.PLAYING && state != GameState.MEETUP) return;
        if (!this.plugin.getModeratorManager().isModerator(player.getUniqueId())) return;

        ItemStack item = e.getItem();
        if (!item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) return;

        String displayName = item.getItemMeta().getDisplayName();

        if (displayName.equals(MOD_SWORD_NAME)) {
            e.setCancelled(true);
            openKickBanMenu(player);
        } else if (displayName.equals(MOD_COMPASS_NAME)) {
            e.setCancelled(true);
            openTpMenu(player);
        }
    }

    // ── Menu kick/ban ──

    private void openKickBanMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, KICK_BAN_GUI_TITLE);
        int slot = 0;

        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.getUniqueId().equals(player.getUniqueId())) continue;
            if (slot >= 27) break;

            ItemStack head = new ItemStack(Material.SKULL_ITEM, 1, (short) 3);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwner(target.getName());
            meta.setDisplayName("§c" + target.getName());
            meta.setLore(Arrays.asList(
                    "§7Clic gauche : §eKick",
                    "§7Clic droit / Shift+clic : §4Ban",
                    "",
                    "§8§oAttention, action irréversible"
            ));
            head.setItemMeta(meta);
            inv.setItem(slot++, head);
        }

        player.openInventory(inv);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onKickBanClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        if (!e.getView().getTitle().equals(KICK_BAN_GUI_TITLE)) return;

        e.setCancelled(true);
        if (e.getCurrentItem() == null || e.getCurrentItem().getType() != Material.SKULL_ITEM) return;

        Player moderator = (Player) e.getWhoClicked();
        if (!this.plugin.getModeratorManager().isModerator(moderator.getUniqueId())) {
            moderator.closeInventory();
            return;
        }

        SkullMeta meta = (SkullMeta) e.getCurrentItem().getItemMeta();
        if (meta == null || meta.getOwner() == null) return;

        Player target = Bukkit.getPlayerExact(meta.getOwner());
        if (target == null || !target.isOnline()) {
            moderator.sendMessage("§cCe joueur n'est plus en ligne.");
            moderator.closeInventory();
            return;
        }

        boolean isBan = e.isRightClick() || e.isShiftClick();

        if (isBan) {
            // Ban the player
            String reason = "§4Vous avez été banni par un modérateur.";
            target.kickPlayer(reason);
            Bukkit.getBanList(BanList.Type.NAME).addBan(target.getName(), reason, null, moderator.getName());
            Bukkit.broadcastMessage("§c§l" + target.getName() + " §7a été banni par §c" + moderator.getName());
        } else {
            // Kick the player
            String reason = "§cVous avez été expulsé par un modérateur.";
            target.kickPlayer(reason);
            Bukkit.broadcastMessage("§c" + target.getName() + " §7a été expulsé par §c" + moderator.getName());
        }

        moderator.closeInventory();
    }

    // ── Menu TP (boussole) ──

    private void openTpMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, "§a§lTP — Joueurs");
        int slot = 0;

        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.getUniqueId().equals(player.getUniqueId())) continue;
            if (slot >= 27) break;

            fr.uhcroles.plugin.util.PlayerData data = this.plugin.getRoleManager().getData(target.getUniqueId());
            if (data != null && !data.isAlive()) continue;

            ItemStack head = new ItemStack(Material.SKULL_ITEM, 1, (short) 3);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();
            skullMeta.setOwner(target.getName());
            skullMeta.setDisplayName("§a" + target.getName());
            head.setItemMeta(skullMeta);
            inv.setItem(slot++, head);
        }

        player.openInventory(inv);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onTpClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        if (!e.getView().getTitle().equals("§a§lTP — Joueurs")) return;

        e.setCancelled(true);
        if (e.getCurrentItem() == null || e.getCurrentItem().getType() != Material.SKULL_ITEM) return;

        Player moderator = (Player) e.getWhoClicked();
        SkullMeta meta = (SkullMeta) e.getCurrentItem().getItemMeta();
        if (meta == null || meta.getOwner() == null) return;

        Player target = Bukkit.getPlayerExact(meta.getOwner());
        if (target != null && target.isOnline()) {
            moderator.teleport(target.getLocation());
            moderator.sendMessage("§7Téléporté à §a" + target.getName());
        } else {
            moderator.sendMessage("§cCe joueur n'est plus en ligne.");
        }

        moderator.closeInventory();
    }
}
