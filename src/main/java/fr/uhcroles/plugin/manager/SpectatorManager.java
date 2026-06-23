package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.util.Vector;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class SpectatorManager implements Listener {

    private final Main plugin;
    private final Map<UUID, UUID> autoSpectateTargets = new HashMap<>();
    private final Map<UUID, Boolean> nightVisionEnabled = new HashMap<>();
    private final Map<UUID, Boolean> speedEnabled = new HashMap<>();
    private final Map<UUID, Boolean> noClipEnabled = new HashMap<>();
    private BukkitRunnable autoSpectateRunnable;

    private static final String GUI_TITLE = "§7§lSpectateurs — Joueurs";
    private static final int[] HEAD_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    public SpectatorManager(Main plugin) {
        this.plugin = plugin;
        startAutoSpectateRunnable();
    }

    /**
     * Vérifie si un joueur est considéré comme spectateur (mode créatif/spectateur,
     * ou flag spectateur dans ses données joueur).
     */
    public boolean isSpectator(Player player) {
        if (player == null) return false;
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return true;
        }
        PlayerData data = this.plugin.getRoleManager().getData(player.getUniqueId());
        return data != null && data.isSpectator();
    }

    /**
     * Ouvre un GUI montrant l'inventaire d'un joueur spécifique.
     * @param spectator Le spectateur qui regarde l'inventaire
     * @param target Le joueur dont l'inventaire est affiché
     */
    public void viewPlayerInventory(Player spectator, Player target) {
        if (!isSpectator(spectator)) {
            spectator.sendMessage("§cSeuls les spectateurs peuvent utiliser cette commande.");
            return;
        }

        PlayerData targetData = plugin.getRoleManager().getData(target.getUniqueId());
        if (targetData == null) {
            spectator.sendMessage("§cImpossible de trouver les données de ce joueur.");
            return;
        }

        Inventory gui = Bukkit.createInventory(null, 54, "§7§lInventaire de §f" + target.getName());

        // Fond noir
        ItemStack blackPane = new ItemStack(Material.STAINED_GLASS_PANE, 1, (short) 15);
        ItemMeta blackMeta = blackPane.getItemMeta();
        blackMeta.setDisplayName(" ");
        blackPane.setItemMeta(blackMeta);

        for (int i = 0; i < 54; i++) {
            if (i < 9 || i >= 45 || i % 9 == 0 || i % 9 == 8) {
                gui.setItem(i, blackPane);
            }
        }

        // Affichage de l'inventaire du joueur cible
        Inventory targetInv = target.getInventory();
        for (int i = 0; i < Math.min(targetInv.getSize(), 36); i++) {
            ItemStack item = targetInv.getItem(i);
            if (item == null || item.getType() == Material.AIR) {
                gui.setItem(i + 9, new ItemStack(Material.AIR));
            } else {
                gui.setItem(i + 9, item.clone());
            }
        }

        // Informations sur le joueur
        ItemStack infoItem = new ItemStack(Material.PAPER);
        ItemMeta infoMeta = infoItem.getItemMeta();
        infoMeta.setDisplayName("§6§lInformations sur §f" + target.getName());
        List<String> infoLore = new ArrayList<>();
        infoLore.add("§7♥ Santé: §f" + (int) target.getHealth() + "§7/§c20");
        infoLore.add("§7🍗 Nourriture: §f" + target.getFoodLevel() + "§7/§e20");
        infoLore.add("§7♠ Kills: §f" + targetData.getKills());
        if (targetData.isRoleRevealed()) {
            Role role = Role.get(targetData.getRoleKey());
            Camp camp = Camp.get(targetData.getCampKey());
            if (role != null) {
                infoLore.add("§7Role: §f" + role.getDisplayName());
            }
            if (camp != null) {
                infoLore.add("§7Camp: §f" + camp.getDisplayName());
            }
            infoLore.add("§7État: §f" + (targetData.isAlive() ? "§aVivant" : "§cMort"));
        } else {
            infoLore.add("§7Role: §7?");
            infoLore.add("§7Camp: §7?");
            infoLore.add("§7État: §f" + (targetData.isAlive() ? "§aVivant" : "§cMort"));
        }
        infoLore.add(" ");
        infoLore.add("§7Position: §f" + target.getLocation().getBlockX() + ", " +
                     target.getLocation().getBlockY() + ", " + target.getLocation().getBlockZ());
        infoMeta.setLore(infoLore);
        infoItem.setItemMeta(infoMeta);
        gui.setItem(48, infoItem);

        // Bouton pour retourner à la liste des spectateurs
        ItemStack backItem = new ItemStack(Material.ARROW);
        ItemMeta backMeta = backItem.getItemMeta();
        backMeta.setDisplayName("§c§lRetour à la liste des spectateurs");
        backItem.setItemMeta(backMeta);
        gui.setItem(49, backItem);

        spectator.openInventory(gui);
    }

    /**
     * Active ou désactive le mode no-clip pour un spectateur.
     * Permet de traverser les blocs lorsqu'activé.
     */
    public void toggleNoClip(Player spectator) {
        if (!isSpectator(spectator)) {
            spectator.sendMessage("§cSeuls les spectateurs peuvent utiliser le mode no-clip.");
            return;
        }

        UUID uuid = spectator.getUniqueId();
        Boolean current = noClipEnabled.get(uuid);
        boolean newState = current == null || !current;

        if (newState) {
            // Activer no-clip
            noClipEnabled.put(uuid, true);
            spectator.addPotionEffect(new PotionEffect(
                    PotionEffectType.DAMAGE_RESISTANCE, Integer.MAX_VALUE, 5, false, false), true);
            spectator.sendMessage("§a§lNO-CLIP §aactivé - Vous pouvez maintenant traverser les blocs.");
        } else {
            // Désactiver no-clip
            noClipEnabled.remove(uuid);
            spectator.removePotionEffect(PotionEffectType.DAMAGE_RESISTANCE);
            spectator.sendMessage("§c§lNO-CLIP §cdésactivé.");
        }
    }

    /**
     * Vérifie si le no-clip est activé pour un spectateur.
     */
    public boolean isNoClipEnabled(Player spectator) {
        if (!isSpectator(spectator)) return false;
        return noClipEnabled.getOrDefault(spectator.getUniqueId(), false);
    }

    /**
     * Tick pour appliquer le effet no-clip (éviter les collisions avec les blocs).
     */
    public void tickNoClip() {
        for (Map.Entry<UUID, Boolean> entry : noClipEnabled.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline() || !isSpectator(player)) {
                noClipEnabled.remove(entry.getKey());
                continue;
            }

            if (entry.getValue()) {
                // Appliquer l'effet de glissement pour simuler le no-clip
                Location loc = player.getLocation();
                // Vérifier si le joueur est dans un bloc et le pousser doucement vers l'extérieur
                Block block = player.getLocation().getBlock();
                if (block.getType().isSolid()) {
                    // Trouver la direction la plus proche vers l'air
                    for (BlockFace face : BlockFace.values()) {
                        Block adjacent = block.getRelative(face);
                        if (!adjacent.getType().isSolid()) {
                            // Pousser légèrement dans cette direction
                            Vector push = adjacent.getLocation().toVector().subtract(block.getLocation().toVector()).normalize().multiply(0.1);
                            player.setVelocity(push);
                            break;
                        }
                    }
                }
            }
        }
    }

    public void makeSpectator(Player player) {
        player.setGameMode(GameMode.CREATIVE);
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.INVISIBILITY, Integer.MAX_VALUE, 1, false, false), true);
        player.setCanPickupItems(false);
        player.setAllowFlight(true);
        player.setFlying(true);
        player.setHealth(20.0);
        player.setFoodLevel(20);
        player.getInventory().clear();

        // Slot 0: Compass — TP menu
        ItemStack compass = new ItemStack(Material.COMPASS);
        ItemMeta meta = compass.getItemMeta();
        meta.setDisplayName("§7§lTP Spectateur");
        meta.setLore(Arrays.asList("§7Clic droit pour", "§7téléporter à un joueur"));
        compass.setItemMeta(meta);
        player.getInventory().setItem(0, compass);

        // Slot 1: Eye of Ender — Night Vision toggle
        ItemStack eye = new ItemStack(Material.EYE_OF_ENDER);
        ItemMeta eyeMeta = eye.getItemMeta();
        eyeMeta.setDisplayName("§bNight Vision §7(ON/OFF)");
        eyeMeta.setLore(Arrays.asList("§7Clic droit pour activer", "§7ou désactiver la vision nocturne"));
        eye.setItemMeta(eyeMeta);
        player.getInventory().setItem(1, eye);

        // Slot 2: Feather — Flight Speed toggle
        ItemStack feather = new ItemStack(Material.FEATHER);
        ItemMeta featherMeta = feather.getItemMeta();
        featherMeta.setDisplayName("§eSpeed §7(ON/OFF)");
        featherMeta.setLore(Arrays.asList("§7Clic droit pour activer", "§7ou désactiver la vitesse de vol"));
        feather.setItemMeta(featherMeta);
        player.getInventory().setItem(2, feather);
    }

    public void removeSpectator(Player player) {
        player.setGameMode(GameMode.SURVIVAL);
        player.removePotionEffect(PotionEffectType.INVISIBILITY);
        player.removePotionEffect(PotionEffectType.NIGHT_VISION);
        player.setCanPickupItems(true);
        player.setAllowFlight(false);
        player.setFlying(false);
        player.setFlySpeed(0.1f);
        autoSpectateTargets.remove(player.getUniqueId());
        nightVisionEnabled.remove(player.getUniqueId());
        speedEnabled.remove(player.getUniqueId());
    }

    private void openSpectatorGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, 54, GUI_TITLE);

        // Black glass pane border
        ItemStack border = new ItemStack(Material.STAINED_GLASS_PANE, 1, (short) 15);
        ItemMeta borderMeta = border.getItemMeta();
        borderMeta.setDisplayName("§f");
        border.setItemMeta(borderMeta);

        // Top row (0-8)
        for (int i = 0; i < 9; i++) {
            gui.setItem(i, border);
        }
        // Bottom row (45-53)
        for (int i = 45; i < 54; i++) {
            gui.setItem(i, border);
        }
        // Left column (9, 18, 27, 36)
        gui.setItem(9, border);
        gui.setItem(18, border);
        gui.setItem(27, border);
        gui.setItem(36, border);
        // Right column (17, 26, 35, 44)
        gui.setItem(17, border);
        gui.setItem(26, border);
        gui.setItem(35, border);
        gui.setItem(44, border);

        // Auto-Spectate item at slot 49
        ItemStack autoItem = new ItemStack(Material.DIODE);
        ItemMeta autoMeta = autoItem.getItemMeta();
        boolean isAutoSpectating = autoSpectateTargets.containsKey(player.getUniqueId());
        autoMeta.setDisplayName("§aMode Auto");
        autoMeta.setLore(Arrays.asList(
                "§7Suit automatiquement le joueur",
                "§7avec le plus de kills",
                "",
                (isAutoSpectating ? "§cCliquez pour désactiver" : "§aCliquez pour activer")
        ));
        autoItem.setItemMeta(autoMeta);
        gui.setItem(49, autoItem);

        // Player heads in the middle area
        int slotIdx = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (slotIdx >= HEAD_SLOTS.length) break;

            PlayerData data = this.plugin.getRoleManager().getData(p.getUniqueId());
            if (data != null && data.isAlive()) {
                ItemStack head = new ItemStack(Material.SKULL_ITEM, 1, (short) 3);
                SkullMeta skullMeta = (SkullMeta) head.getItemMeta();
                skullMeta.setOwner(p.getName());
                skullMeta.setDisplayName("§a" + p.getName());

                List<String> lore = new ArrayList<>();
                lore.add("§7♥ Santé: " + ((int) p.getHealth()) + "/20");
                lore.add("§7♠ Kills: " + data.getKills());

                if (data.isRoleRevealed()) {
                    Role role = Role.get(data.getRoleKey());
                    Camp camp = Camp.get(data.getCampKey());
                    String roleDisplay = role != null ? role.getDisplayName() : "§7?";
                    String campDisplay = camp != null ? camp.getDisplayName() : "§7?";
                    lore.add("§7Role: " + roleDisplay);
                    lore.add("§7Camp: " + campDisplay);
                } else {
                    lore.add("§7Role: §7?");
                    lore.add("§7Camp: §7?");
                }

                lore.add("");
                lore.add("§eClic gauche: §7se téléporter");
                skullMeta.setLore(lore);

                head.setItemMeta(skullMeta);
                gui.setItem(HEAD_SLOTS[slotIdx++], head);
            }
        }

        player.openInventory(gui);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getPlayer().getGameMode() != GameMode.CREATIVE) return;
        if (e.getItem() == null || e.getItem().getType() == Material.AIR) return;
        GameState state = this.plugin.getGameManager().getState();
        if (state != GameState.PLAYING && state != GameState.MEETUP) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = e.getPlayer();
        Material type = e.getItem().getType();

        // Compass -> open spectator GUI
        if (type == Material.COMPASS) {
            openSpectatorGui(player);
            e.setCancelled(true);
            return;
        }

        // Eye of Ender -> toggle night vision
        if (type == Material.EYE_OF_ENDER) {
            Boolean current = nightVisionEnabled.get(player.getUniqueId());
            if (current == null || !current) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, 0, false, false), true);
                nightVisionEnabled.put(player.getUniqueId(), true);
                player.sendMessage("§b§lNIGHT VISION §aactivée");
            } else {
                player.removePotionEffect(PotionEffectType.NIGHT_VISION);
                nightVisionEnabled.put(player.getUniqueId(), false);
                player.sendMessage("§b§lNIGHT VISION §cdésactivée");
            }
            e.setCancelled(true);
            return;
        }

        // Feather -> toggle flight speed
        if (type == Material.FEATHER) {
            Boolean current = speedEnabled.get(player.getUniqueId());
            if (current == null || !current) {
                player.setFlySpeed(0.2f);
                speedEnabled.put(player.getUniqueId(), true);
                player.sendMessage("§e§lSPEED §aactivé");
            } else {
                player.setFlySpeed(0.1f);
                speedEnabled.put(player.getUniqueId(), false);
                player.sendMessage("§e§lSPEED §cdésactivé");
            }
            e.setCancelled(true);
            return;
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player player = (Player) e.getWhoClicked();
        if (!e.getView().getTitle().equals(GUI_TITLE)) return;
        e.setCancelled(true);

        int slot = e.getRawSlot();
        if (slot < 0 || slot >= 54) return;

        ItemStack item = e.getView().getTopInventory().getItem(slot);
        if (item == null || item.getType() == Material.AIR) return;

        // Auto-Spectate toggle at slot 49
        if (slot == 49 && item.getType() == Material.DIODE) {
            UUID playerId = player.getUniqueId();
            if (autoSpectateTargets.containsKey(playerId)) {
                autoSpectateTargets.remove(playerId);
                player.sendMessage("§c§lMode Auto §cdésactivé");
            } else {
                Player target = findMostKillsPlayer();
                if (target != null) {
                    autoSpectateTargets.put(playerId, target.getUniqueId());
                    player.sendMessage("§a§lMode Auto §aactivé — Suivi de §f" + target.getName());
                } else {
                    player.sendMessage("§cAucun joueur vivant trouvé !");
                }
            }
            openSpectatorGui(player);
            return;
        }

        // Player head -> quick teleport on click
        if (item.getType() == Material.SKULL_ITEM && item.getDurability() == 3) {
            SkullMeta skullMeta = (SkullMeta) item.getItemMeta();
            if (skullMeta.hasOwner()) {
                Player target = Bukkit.getPlayer(skullMeta.getOwner());
                if (target != null && target.isOnline()) {
                    player.teleport(target.getLocation());
                    player.sendMessage("§7Téléportation à §f" + target.getName());
                    // Set as auto-spectate target
                    autoSpectateTargets.put(player.getUniqueId(), target.getUniqueId());
                    player.closeInventory();
                } else {
                    player.sendMessage("§cCe joueur n'est plus en ligne.");
                }
            }
        }
    }

    private Player findMostKillsPlayer() {
        Player best = null;
        int mostKills = -1;
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData data = this.plugin.getRoleManager().getData(p.getUniqueId());
            if (data != null && data.isAlive()) {
                if (data.getKills() > mostKills) {
                    mostKills = data.getKills();
                    best = p;
                }
            }
        }
        return best;
    }

    private void startAutoSpectateRunnable() {
        this.autoSpectateRunnable = new BukkitRunnable() {
            @Override
            public void run() {
                if (autoSpectateTargets.isEmpty()) return;

                for (Iterator<Map.Entry<UUID, UUID>> it = autoSpectateTargets.entrySet().iterator(); it.hasNext();) {
                    Map.Entry<UUID, UUID> entry = it.next();
                    Player spectator = Bukkit.getPlayer(entry.getKey());
                    if (spectator == null || !spectator.isOnline()) {
                        it.remove();
                        continue;
                    }

                    UUID targetId = entry.getValue();
                    Player target = Bukkit.getPlayer(targetId);

                    // If target is offline or dead, find a new target
                    if (target == null || !target.isOnline()) {
                        target = findMostKillsPlayer();
                        if (target != null) {
                            entry.setValue(target.getUniqueId());
                            spectator.sendMessage("§7Cible perdue, nouveau suivi: §f" + target.getName());
                        } else {
                            it.remove();
                            spectator.sendMessage("§c§lMode Auto §cdésactivé — aucun joueur trouvé");
                            continue;
                        }
                    } else {
                        PlayerData targetData = plugin.getRoleManager().getData(target.getUniqueId());
                        if (targetData != null && !targetData.isAlive()) {
                            target = findMostKillsPlayer();
                            if (target != null) {
                                entry.setValue(target.getUniqueId());
                                spectator.sendMessage("§7Cible éliminée, nouveau suivi: §f" + target.getName());
                            } else {
                                it.remove();
                                spectator.sendMessage("§c§lMode Auto §cdésactivé — aucun joueur trouvé");
                                continue;
                            }
                        }
                    }

                    if (target != null && target.isOnline()) {
                        spectator.teleport(target.getLocation());
                    }
                }
            }
        };
        this.autoSpectateRunnable.runTaskTimer(this.plugin, 20L, 10L);

        // Ticker pour le no-clip
        BukkitRunnable noClipTicker = new BukkitRunnable() {
            @Override
            public void run() {
                tickNoClip();
            }
        };
        noClipTicker.runTaskTimer(this.plugin, 1L, 1L); // Chaque tick pour une réponse fluide
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Player player = (Player) e.getEntity();
        if (player.getGameMode() == GameMode.CREATIVE) {
            PlayerData data = this.plugin.getRoleManager().getData(player.getUniqueId());
            if (data != null && data.isSpectator()) {
                e.setCancelled(true);
            }
        }
    }
}
