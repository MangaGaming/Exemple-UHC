package fr.uhcroles.plugin.gui;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.GameState;
import fr.uhcroles.plugin.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

/**
 * Panneau de modération interactif (/modpanel).
 * Permet aux modérateurs de :
 * - Freeze/Unfreeze les joueurs
 * - Vanish avancé (invisibilité totale)
 * - Se téléporter rapidement à un joueur
 * - Changer de gamemode
 */
public class ModerationPanel {

    private static final String MOD_PANEL_TITLE = "§9§lPanneau de Modération";
    private static final String PLAYER_LIST_TITLE = "§9§lTéléportation — Joueurs";
    private static final Set<UUID> vanishedMods = new HashSet<>();
    private static final Map<UUID, UUID> frozenPlayers = new HashMap<>(); // mod -> target
    private static final Set<UUID> frozenTargets = new HashSet<>(); // targets frozen
    private static final Map<UUID, Location> frozenLocations = new HashMap<>();

    private ModerationPanel() {
        // Démarrer le ticker de notification de freeze
        startFreezeNotificationTicker();
    }

    // Historique des actions de modération
    private static final List<ModerationAction> moderationHistory = new ArrayList<>();
    private static final int MAX_HISTORY_ENTRIES = 50;

    /**
     * Représente une action de modération dans l'historique.
     */
    public static class ModerationAction {
        public final String moderatorName;
        public final String targetName;
        public final String actionType; // "FREEZE", "UNFREEZE", "VANISH", etc.
        public final long timestamp;
        public final String details;

        public ModerationAction(String moderatorName, String targetName, String actionType, String details) {
            this.moderatorName = moderatorName;
            this.targetName = targetName;
            this.actionType = actionType;
            this.timestamp = System.currentTimeMillis();
            this.details = details;
        }
    }

    /**
     * Ticker qui envoie des notifications de titre aux joueurs gelés.
     */
    private void startFreezeNotificationTicker() {
        BukkitRunnable freezeNotifier = new BukkitRunnable() {
            @Override
            public void run() {
                for (UUID uuid : frozenTargets) {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p != null && p.isOnline()) {
                        // Envoyer un title discret mais visible
                        MessageUtil.sendTitle(p,
                                "§c♣ Vous êtes gelé ♣",
                                "",
                                5, 20, 5);
                        // Aussi un petit son pour attirer l'attention
                        // Sound.ENTITY_ITEM_BREAK indisponible en 1.8.8 — fallback sur ITEM_PICKUP.
                        p.playSound(p.getLocation(), Sound.ITEM_PICKUP, 0.3f, 1.5f);
                    } else {
                        // Nettoyer les références aux joueurs hors ligne
                        frozenTargets.remove(uuid);
                        frozenLocations.remove(uuid);
                    }
                }
            }
        };
        freezeNotifier.runTaskTimer(Main.getPlugin(), 100L, 100L); // Toutes les 5 secondes
    }

    // ================================================================
    //  MENU PRINCIPAL
    // ================================================================

    /**
     * Ouvre le panneau de modération pour un modérateur.
     */
    public static void openModPanel(Player moderator) {
        Inventory inv = Bukkit.createInventory(null, 27, MOD_PANEL_TITLE);

        // Décoration
        for (int i = 0; i < 9; i++) {
            inv.setItem(i, getGlassItem((short) 11));
        }
        inv.setItem(18, getGlassItem((short) 11));
        inv.setItem(26, getGlassItem((short) 11));

        // Slot 10: Vanish
        boolean isVanished = vanishedMods.contains(moderator.getUniqueId());
        ItemStack vanishItem = new ItemStack(Material.ENDER_PEARL);
        ItemMeta vanishMeta = vanishItem.getItemMeta();
        vanishMeta.setDisplayName(isVanished ? "§aVanish: §2ACTIVÉ" : "§7Vanish: §cDÉSACTIVÉ");
        vanishMeta.setLore(Arrays.asList(
                "§7Rend le mod totalement invisible",
                "§7(particules, nom, sons désactivés)",
                "",
                isVanished ? "§e► Cliquez pour désactiver" : "§e► Cliquez pour activer"
        ));
        vanishItem.setItemMeta(vanishMeta);
        inv.setItem(10, vanishItem);

        // Slot 12: Freeze/Unfreeze
        ItemStack freezeItem = new ItemStack(Material.PACKED_ICE);
        ItemMeta freezeMeta = freezeItem.getItemMeta();
        freezeMeta.setDisplayName("§bFreeze / Unfreeze");
        freezeMeta.setLore(Arrays.asList(
                "§7Cliquez pour ouvrir la liste des joueurs",
                "§7et geler/dégeler un joueur"
        ));
        freezeItem.setItemMeta(freezeMeta);
        inv.setItem(12, freezeItem);

        // Slot 14: Téléportation
        ItemStack tpItem = new ItemStack(Material.COMPASS);
        ItemMeta tpMeta = tpItem.getItemMeta();
        tpMeta.setDisplayName("§aTéléportation rapide");
        tpMeta.setLore(Arrays.asList(
                "§7Affiche la liste des joueurs en vie",
                "§7Cliquez sur une tête pour vous téléporter"
        ));
        tpItem.setItemMeta(tpMeta);
        inv.setItem(14, tpItem);

        // Slot 16: Toggle Gamemode
        ItemStack gmItem = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta gmMeta = gmItem.getItemMeta();
        gmMeta.setDisplayName("§eToggle Gamemode");
        gmMeta.setLore(Arrays.asList(
                "§7Cycle: Spectateur → Créatif → Survie",
                "§7Mode actuel: §f" + formatGameMode(moderator.getGameMode())
        ));
        gmItem.setItemMeta(gmMeta);
        inv.setItem(16, gmItem);

        // Slot 18: Historique de modération
        ItemStack historyItem = new ItemStack(Material.BOOK);
        ItemMeta historyMeta = historyItem.getItemMeta();
        historyMeta.setDisplayName("§lHistorique");
        historyMeta.setLore(Arrays.asList(
                "§7Voir les dernières actions de modération",
                "§7(freeze, vanish, etc.)",
                "",
                "§e► Cliquez pour ouvrir l'historique"
        ));
        historyItem.setItemMeta(historyMeta);
        inv.setItem(18, historyItem);

        moderator.openInventory(inv);
    }

    // ================================================================
    //  LISTE DES JOUEURS (TÉLÉPORTATION / FREEZE)
    // ================================================================

    /**
     * Ouvre la liste des joueurs en vie (têtes) pour téléportation.
     */
    public static void openPlayerList(Player moderator) {
        Inventory inv = Bukkit.createInventory(null, 54, PLAYER_LIST_TITLE);

        // Décoration
        for (int i = 0; i < 9; i++) {
            inv.setItem(i, getGlassItem((short) 15));
        }
        for (int i = 45; i < 54; i++) {
            inv.setItem(i, getGlassItem((short) 15));
        }
        inv.setItem(49, getGlassItem((short) 15));

        // Têtes des joueurs
        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                        19, 20, 21, 22, 23, 24, 25,
                        28, 29, 30, 31, 32, 33, 34,
                        37, 38, 39, 40, 41, 42, 43};
        int idx = 0;

        for (Player target : Bukkit.getOnlinePlayers()) {
            if (idx >= slots.length) break;
            fr.uhcroles.plugin.util.PlayerData data = Main.getPlugin().getRoleManager().getData(target.getUniqueId());
            boolean isAlive = data != null && data.isAlive() && !data.isModerator();

            ItemStack head = new ItemStack(Material.SKULL_ITEM, 1, (short) 3);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwner(target.getName());

            String displayName = target.getName();
            List<String> lore = new ArrayList<>();

            if (isAlive) {
                displayName = "§a" + target.getName();
                // Ajouter l'icone de neige si le joueur est gelé
                if (frozenTargets.contains(target.getUniqueId())) {
                    displayName = "§b♣ " + displayName;
                }
                lore.addAll(Arrays.asList(
                        "§7♥ " + String.format("%.1f", target.getHealth() / 2) + " coeurs",
                        "§7📍 " + target.getLocation().getBlockX() + " " + target.getLocation().getBlockY() + " " + target.getLocation().getBlockZ(),
                        "",
                        "§e► Cliquez pour vous téléporter"
                ));
            } else {
                displayName = "§7" + target.getName();
                // Ajouter l'icone de neige si le joueur est gelé (même mort)
                if (frozenTargets.contains(target.getUniqueId())) {
                    displayName = "§b♣ " + displayName;
                }
                lore.addAll(Arrays.asList(
                        "§7Mort / Modérateur",
                        "",
                        "§7► Cliquez quand même"
                ));
            }

            meta.setDisplayName(displayName);
            meta.setLore(lore);
            head.setItemMeta(meta);
            inv.setItem(slots[idx++], head);
        }

        moderator.openInventory(inv);
    }

    // ================================================================
    //  ACTIONS
    // ================================================================

    /**
     * Active ou désactive le vanish avancé.
     */
    public static void toggleVanish(Player moderator) {
        UUID uuid = moderator.getUniqueId();
        if (vanishedMods.contains(uuid)) {
            // Désactiver vanish
            vanishedMods.remove(uuid);
            for (Player online : Bukkit.getOnlinePlayers()) {
                online.showPlayer(moderator);
            }
            moderator.removePotionEffect(PotionEffectType.INVISIBILITY);
            moderator.sendMessage("§cVanish désactivé — vous êtes de nouveau visible.");

            // Enregistrer dans l'historique
            recordModerationAction(moderator.getName(), "Console", "VANISH_DISABLED", "Vanish désactivé");
        } else {
            // Activer vanish avancé
            vanishedMods.add(uuid);
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online != moderator) {
                    online.hidePlayer(moderator);
                }
            }
            moderator.addPotionEffect(new PotionEffect(
                    PotionEffectType.INVISIBILITY, Integer.MAX_VALUE, 1, false, false), true);
            moderator.sendMessage("§aVanish activé — vous êtes complètement invisible.");

            // Enregistrer dans l'historique
            recordModerationAction(moderator.getName(), "Console", "VANISH_ENABLED", "Vanish activé");
        }
    }

    /**
     * Gèle ou dégèle un joueur cible.
     */
    public static void toggleFreeze(Player moderator, Player target) {
        UUID targetId = target.getUniqueId();
        if (frozenTargets.contains(targetId)) {
            // Dégeler
            frozenTargets.remove(targetId);
            frozenLocations.remove(targetId);
            target.setAllowFlight(false);
            target.setWalkSpeed(0.2f);
            target.sendMessage("§aVous avez été dégelé !");
            moderator.sendMessage("§a" + target.getName() + " a été dégelé.");

            // Enregistrer dans l'historique
            recordModerationAction(moderator.getName(), target.getName(), "UNFREEZE", "Joueur dégelé");
        } else {
            // Geler
            frozenTargets.add(targetId);
            frozenLocations.put(targetId, target.getLocation().clone());
            target.setAllowFlight(true);
            target.setWalkSpeed(0.0f);
            target.sendMessage("§cVous avez été gelé par un modérateur !");
            moderator.sendMessage("§c" + target.getName() + " a été gelé.");

            // Enregistrer dans l'historique
            recordModerationAction(moderator.getName(), target.getName(), "FREEZE", "Joueur gelé");
        }
    }

    /**
     * Vérifie si un joueur est gelé.
     */
    public static boolean isFrozen(UUID uuid) {
        return frozenTargets.contains(uuid);
    }

    /**
     * Remet un joueur gelé à sa position de gel (appelé dans PlayerMoveEvent).
     */
    public static boolean enforceFreeze(Player player) {
        Location frozenLoc = frozenLocations.get(player.getUniqueId());
        if (frozenLoc != null) {
            if (player.getLocation().distanceSquared(frozenLoc) > 1.0) {
                player.teleport(frozenLoc);
                return true;
            }
        }
        return false;
    }

    /**
     * Cycle le gamemode.
     */
    public static void cycleGamemode(Player moderator) {
        GameMode current = moderator.getGameMode();
        GameMode next;
        switch (current) {
            case SPECTATOR:
                next = GameMode.CREATIVE;
                break;
            case CREATIVE:
                next = GameMode.SURVIVAL;
                break;
            default:
                next = GameMode.SPECTATOR;
                break;
        }
        moderator.setGameMode(next);
        moderator.sendMessage("§7Gamemode changé: §e" + formatGameMode(next));
    }

    /**
     * Nettoie toutes les données (fin de partie).
     */
    public static void clearAll() {
        vanishedMods.clear();
        frozenPlayers.clear();
        for (UUID uuid : frozenTargets) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                p.setAllowFlight(false);
                p.setWalkSpeed(0.2f);
            }
        }
        frozenTargets.clear();
        frozenLocations.clear();
        moderationHistory.clear();
    }

    /**
     * Ouvre le GUI de l'historique de modération.
     */
    public static void openModerationHistory(Player moderator) {
        Inventory inv = Bukkit.createInventory(null, 54, "§9§lHistorique de Modération");

        // Fond noir
        ItemStack blackPane = new ItemStack(Material.STAINED_GLASS_PANE, 1, (short) 15);
        ItemMeta blackMeta = blackPane.getItemMeta();
        blackMeta.setDisplayName(" ");
        blackPane.setItemMeta(blackMeta);

        for (int i = 0; i < 54; i++) {
            if (i < 9 || i >= 45 || i % 9 == 0 || i % 9 == 8) {
                inv.setItem(i, blackPane);
            }
        }

        // Entrées de l'historique (les plus récentes en premier)
        List<ModerationAction> reversedHistory = new ArrayList<>(moderationHistory);
        Collections.reverse(reversedHistory);

        int slot = 10; // Commencer après la bordure supérieure
        for (ModerationAction action : reversedHistory) {
            if (slot >= 45) break; // Ne pas dépasser la bordure inférieure

            ItemStack item = new ItemStack(Material.PAPER);
            ItemMeta meta = item.getItemMeta();

            // Formatage de la date
            String timeStr = new java.text.SimpleDateFormat("HH:mm:ss")
                    .format(new java.util.Date(action.timestamp));

            // Icone selon le type d'action
            String actionIcon;
            String actionName;
            switch (action.actionType) {
                case "FREEZE":
                    actionIcon = "§c♣";
                    actionName = "Gel";
                    break;
                case "UNFREEZE":
                    actionIcon = "§a♦";
                    actionName = "Dégel";
                    break;
                case "VANISH_ENABLED":
                    actionIcon = "§e👁";
                    actionName = "Vanish activé";
                    break;
                case "VANISH_DISABLED":
                    actionIcon = "§7👁";
                    actionName = "Vanish désactivé";
                    break;
                default:
                    actionIcon = "§7❓";
                    actionName = action.actionType;
                    break;
            }

            meta.setDisplayName(actionIcon + " " + actionName);
            List<String> lore = new ArrayList<>();
            lore.add("§7Modérateur: §f" + action.moderatorName);
            lore.add("§7Cible: §f" + action.targetName);
            lore.add("§7Heure: §f" + timeStr);
            if (!action.details.isEmpty()) {
                lore.add("§7Details: §f" + action.details);
            }
            lore.add(" ");
            lore.add("§7► Cliquez pour plus de détails");
            meta.setLore(lore);
            item.setItemMeta(meta);

            inv.setItem(slot++, item);
        }

        // Si l'historique est vide, afficher un message
        if (moderationHistory.isEmpty()) {
            ItemStack emptyItem = new ItemStack(Material.PAPER);
            ItemMeta emptyMeta = emptyItem.getItemMeta();
            emptyMeta.setDisplayName("§7Aucune action dans l'historique");
            emptyMeta.setLore(Arrays.asList(
                    "§7L'historique des actions de modération est vide.",
                    "§7Les actions apparaîtront ici dès qu'une action",
                    "§7de modération sera effectuée."
            ));
            emptyItem.setItemMeta(emptyMeta);
            inv.setItem(23, emptyItem); // Position centrale
        }

        // Bouton de retour
        ItemStack backItem = new ItemStack(Material.ARROW);
        ItemMeta backMeta = backItem.getItemMeta();
        backMeta.setDisplayName("§c§lRetour au panneau de modération");
        backItem.setItemMeta(backMeta);
        inv.setItem(49, backItem);

        moderator.openInventory(inv);
    }

    /**
     * Enregistre une action de modération dans l'historique.
     */
    private static void recordModerationAction(String moderatorName, String targetName, String actionType, String details) {
        // Limiter la taille de l'historique
        if (moderationHistory.size() >= MAX_HISTORY_ENTRIES) {
            moderationHistory.remove(0);
        }
        moderationHistory.add(new ModerationAction(moderatorName, targetName, actionType, details));
    }

    // ================================================================
    //  HELPERS
    // ================================================================

    private static ItemStack getGlassItem(short color) {
        ItemStack item = new ItemStack(Material.STAINED_GLASS_PANE, 1, color);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§f");
        item.setItemMeta(meta);
        return item;
    }

    private static String formatGameMode(GameMode gm) {
        switch (gm) {
            case SURVIVAL:   return "§aSurvie";
            case CREATIVE:   return "§eCréatif";
            case SPECTATOR:  return "§7Spectateur";
            case ADVENTURE:  return "§6Aventure";
            default:         return "§f?";
        }
    }

    // ================================================================
    //  CLICK HANDLER
    // ================================================================

    /**
     * Gère les clics dans les inventaires du panneau de modération.
     * Appelé depuis un InventoryClickEvent.
     * @return true si le clic a été traité
     */
    public static boolean handleClick(Player moderator, String title, int slot) {
        if (title.equals(MOD_PANEL_TITLE)) {
            switch (slot) {
                case 10: // Vanish
                    toggleVanish(moderator);
                    moderator.closeInventory();
                    return true;
                case 12: // Freeze
                    openPlayerList(moderator);
                    return true;
                case 14: // Téléportation
                    openPlayerList(moderator);
                    return true;
                case 16: // Gamemode
                    cycleGamemode(moderator);
                    moderator.closeInventory();
                    return true;
                case 18: // Historique
                    openModerationHistory(moderator);
                    moderator.closeInventory();
                    return true;
            }
            return true;
        }

        if (title.equals(PLAYER_LIST_TITLE)) {
            ItemStack item = moderator.getOpenInventory().getTopInventory().getItem(slot);
            if (item == null || item.getType() != Material.SKULL_ITEM) return true;

            SkullMeta meta = (SkullMeta) item.getItemMeta();
            if (meta == null || !meta.hasOwner()) return true;

            Player target = Bukkit.getPlayer(meta.getOwner());
            if (target == null || !target.isOnline()) {
                moderator.sendMessage("§cCe joueur n'est plus en ligne.");
                return true;
            }

            // Téléportation
            moderator.teleport(target.getLocation());
            moderator.sendMessage("§aTéléporté à §f" + target.getName());
            return true;
        }

        return false;
    }

    /**
     * Vérifie si un titre correspond à un inventaire de modération.
     */
    public static boolean isModPanelTitle(String title) {
        return title.equals(MOD_PANEL_TITLE) || title.equals(PLAYER_LIST_TITLE);
    }

    /**
     * Tick de freeze — empêche les joueurs gelés de bouger.
     */
    public static void tickFreeze() {
        if (frozenTargets.isEmpty()) return;
        for (UUID uuid : frozenTargets) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                enforceFreeze(p);
                p.sendMessage("§c♣ Vous êtes gelé !");
            } else {
                frozenTargets.remove(uuid);
                frozenLocations.remove(uuid);
            }
        }
    }
}
