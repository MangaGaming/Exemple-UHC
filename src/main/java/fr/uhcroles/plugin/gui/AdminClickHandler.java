package fr.uhcroles.plugin.gui;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.role.Camp;
import fr.uhcroles.plugin.role.Role;
import fr.uhcroles.plugin.util.ConfigUtil;
import fr.uhcroles.plugin.util.GameState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AdminClickHandler implements Listener {

    private final Main plugin;
    private final Map<UUID, String> pendingChatInput = new HashMap<>();
    private final Map<UUID, String> pendingNumericInput = new HashMap<>();

    public AdminClickHandler(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player player = (Player) e.getWhoClicked();
        String title = e.getView().getTitle();
        int slot = e.getRawSlot();

        if (slot < 0 || slot >= e.getView().getTopInventory().getSize()) return;

        if (title.equals(AdminMenu.MAIN_TITLE)) {
            e.setCancelled(true);
            handleMainMenu(player, slot);
            return;
        }

        if (title.equals(AdminMenu.SETTINGS_TITLE)) {
            e.setCancelled(true);
            handleSettingsMenu(player, slot);
            return;
        }

        if (title.equals(AdminMenu.STAFF_TITLE)) {
            e.setCancelled(true);
            handleStaffMenu(player, slot);
            return;
        }

        if (title.equals(AdminMenu.SCENARIOS_TITLE)) {
            e.setCancelled(true);
            handleScenariosMenu(player, slot);
            return;
        }

        if (title.equals(AdminMenu.ROLES_TITLE)) {
            e.setCancelled(true);
            handleRolesList(player, slot);
            return;
        }
    }

    // ==================== MAIN MENU ====================

    private void handleMainMenu(Player player, int slot) {
        switch (slot) {
            case 13:
                AdminMenu.openSettingsMenu(player);
                break;
            case 22:
                startGame(player);
                break;
            case 31:
                AdminMenu.openRolesMenu(player);
                break;
            case 40:
                AdminMenu.openScenariosMenu(player);
                break;
            case 41:
                AdminMenu.openStaffMenu(player);
                break;
            case 49:
                toggleMeetup(player);
                break;
        }
    }

    private void startGame(Player player) {
        if (this.plugin.getGameManager().getState() != GameState.WAITING) {
            player.sendMessage("§cLa partie est déjà en cours !");
            return;
        }
        player.closeInventory();
        this.plugin.getGameManager().startGame();
    }

    private void toggleMeetup(Player player) {
        String path = "meetup.enabled";
        boolean current = ConfigUtil.getBoolean(path, false);
        ConfigUtil.set(path, !current);
        player.sendMessage("§7Meetup " + (current ? "§cdésactivé" : "§aactivé") + "§7.");
        AdminMenu.openMainMenu(player);
    }

    // ==================== CLEANUP ====================

    private void cleanupPendingInputs(Player player) {
        UUID uuid = player.getUniqueId();
        pendingChatInput.remove(uuid);
        pendingNumericInput.remove(uuid);
    }

    public void cleanupAllPendingInputs() {
        pendingChatInput.clear();
        pendingNumericInput.clear();
    }

    // ==================== SETTINGS (FUSIONNÉ) ====================

    private void handleSettingsMenu(Player player, int slot) {
        // Row 1: Border
        if (slot == 10) {
            promptNumber("game.border.initial-size", player, AdminMenu.SETTINGS_TITLE);
        } else if (slot == 11) {
            promptNumber("game.border.final-size", player, AdminMenu.SETTINGS_TITLE);
        } else if (slot == 12) {
            promptNumber("game.border.shrink-start-episode", player, AdminMenu.SETTINGS_TITLE);
        } else if (slot == 14) {
            promptNumber("game.border.shrink-speed", player, AdminMenu.SETTINGS_TITLE);
        }
        // Row 2: Game
        else if (slot == 27) {
            promptNumber("game.min-players", player, AdminMenu.SETTINGS_TITLE);
        } else if (slot == 28) {
            promptNumber("game.max-players", player, AdminMenu.SETTINGS_TITLE);
        } else if (slot == 29) {
            promptNumber("game.invincibility-seconds", player, AdminMenu.SETTINGS_TITLE);
        } else if (slot == 30) {
            promptNumber("game.grace-period-seconds", player, AdminMenu.SETTINGS_TITLE);
        } else if (slot == 31) {
            promptNumber("game.episode-length-minutes", player, AdminMenu.SETTINGS_TITLE);
        }
        // Row 3: Map Gen
        else if (slot == 38) {
            promptNumber("map.ore-boost-percentage", player, AdminMenu.SETTINGS_TITLE);
        } else if (slot == 39) {
            toggleOceanReplacement(player);
        } else if (slot == 40) {
            toggleDesertReplacement(player);
        } else if (slot == 41) {
            promptNumber("world.game.center-radius", player, AdminMenu.SETTINGS_TITLE);
        }
        // Actions
        else if (slot == 49) {
            generateMap(player);
        } else if (slot == 53) {
            AdminMenu.openMainMenu(player);
        }
    }

    private void toggleOceanReplacement(Player player) {
        String path = "world.replace-oceans";
        boolean current = ConfigUtil.getBoolean(path, false);
        ConfigUtil.set(path, !current);
        player.sendMessage("§7Remplacement des océans " + (current ? "§cdésactivé" : "§aactivé") + "§7.");
        reopenMenu(player, AdminMenu.SETTINGS_TITLE);
    }

    private void toggleDesertReplacement(Player player) {
        String path = "world.replace-deserts";
        boolean current = ConfigUtil.getBoolean(path, false);
        ConfigUtil.set(path, !current);
        player.sendMessage("§7Remplacement des déserts " + (current ? "§cdésactivé" : "§aactivé") + "§7.");
        reopenMenu(player, AdminMenu.SETTINGS_TITLE);
    }

    private void generateMap(Player player) {
        player.closeInventory();
        player.sendMessage("§a§lGénération de la map en cours...");
        boolean success = plugin.getWorldManager().regenerateGameWorld();
        if (success) {
            player.sendMessage("§a§lMap générée avec succès !");
            player.sendMessage("§7Boost de minerais: " + plugin.getMapGeneratorManager().getOreBoostPercentage() + "%");
        } else {
            player.sendMessage("§c§lErreur lors de la génération de la map.");
        }
    }

    // ==================== STAFF (FUSIONNÉ) ====================

    private void handleStaffMenu(Player player, int slot) {
        if (slot == 53) {
            AdminMenu.openMainMenu(player);
            return;
        }

        Player[] online = org.bukkit.Bukkit.getOnlinePlayers().toArray(new Player[0]);
        List<String> mods = ConfigUtil.getStringList("moderation.moderators");
        List<String> hosts = ConfigUtil.getStringList("hosts");

        // Modérateurs : slots 2-7
        if (slot >= 2 && slot <= 7) {
            int index = slot - 2;
            if (index < online.length) {
                Player target = online[index];
                String name = target.getName();
                if (mods.contains(name)) {
                    mods.remove(name);
                    player.sendMessage("§c" + name + " §7n'est plus modérateur.");
                } else {
                    mods.add(name);
                    this.plugin.getModeratorManager().getModerators().add(target.getUniqueId());
                    player.sendMessage("§a" + name + " §7est maintenant modérateur.");
                }
                ConfigUtil.set("moderation.moderators", mods);
                reopenMenu(player, AdminMenu.STAFF_TITLE);
            }
            return;
        }

        // Hosts : slots 11-16
        if (slot >= 11 && slot <= 16) {
            int index = slot - 11;
            if (index < online.length) {
                Player target = online[index];
                String name = target.getName();
                if (hosts.contains(name)) {
                    hosts.remove(name);
                    player.sendMessage("§c" + name + " §7n'est plus host.");
                } else {
                    hosts.add(name);
                    player.sendMessage("§a" + name + " §7est maintenant host.");
                }
                ConfigUtil.set("hosts", hosts);
                reopenMenu(player, AdminMenu.STAFF_TITLE);
            }
        }
    }

    // ==================== SCENARIOS ====================

    private void handleScenariosMenu(Player player, int slot) {
        if (slot == 26) {
            AdminMenu.openMainMenu(player);
            return;
        }
        if (slot < 9 || slot > 25) return;

        int scenarioIndex = slot - 9;
        int i = 0;
        for (String key : AdminMenu.SCENARIO_ICONS.keySet()) {
            if (i == scenarioIndex) {
                String path = "scenarios." + key + ".enabled";
                boolean current = ConfigUtil.getBoolean(path, false);
                ConfigUtil.set(path, !current);
                reopenMenu(player, AdminMenu.SCENARIOS_TITLE);
                return;
            }
            i++;
        }
    }

    // ==================== ROLES LIST ====================

    private void handleRolesList(Player player, int slot) {
        if (slot == 17) {
            AdminMenu.openMainMenu(player);
            return;
        }
        int i = 0;
        for (String roleKey : Role.getAll().keySet()) {
            if (i == slot) {
                String p = "roles." + roleKey + ".";
                boolean current = ConfigUtil.getBoolean(p + "enabled", true);
                boolean newValue = !current;
                ConfigUtil.set(p + "enabled", newValue);
                Role.setEnabled(roleKey, newValue);
                reopenMenu(player, AdminMenu.ROLES_TITLE);
                return;
            }
            i++;
        }
    }

    // ==================== ACTIONS ====================

    private void reopenMenu(Player player, String title) {
        new BukkitRunnable() {
            @Override
            public void run() {
                AdminMenu.openByTitle(player, title);
            }
        }.runTaskLater(this.plugin, 1L);
    }

    private void promptNumber(String path, Player player, String reopenTitle) {
        pendingNumericInput.put(player.getUniqueId(), path + "|" + reopenTitle);
        player.closeInventory();
        player.sendMessage("§6Entrez le nombre pour §f" + path + "§6:");
        player.sendMessage("§8Tapez §f/cancel §8pour annuler.");
    }

    private void promptString(String path, Player player, String reopenTitle) {
        pendingChatInput.put(player.getUniqueId(), path + "|" + reopenTitle);
        player.closeInventory();
        player.sendMessage("§6Entrez la nouvelle valeur pour §f" + path + "§6:");
        player.sendMessage("§8Tapez §f/cancel §8pour annuler.");
    }

    // ==================== CHAT INPUT ====================

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent e) {
        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();

        if (pendingNumericInput.containsKey(uuid)) {
            e.setCancelled(true);
            String message = e.getMessage();

            if (message.equalsIgnoreCase("/cancel")) {
                pendingNumericInput.remove(uuid);
                player.sendMessage("§7Modification annulée.");
                return;
            }

            String pending = pendingNumericInput.remove(uuid);
            String[] parts = pending.split("\\|", 2);
            String path = parts[0];
            String reopenTitle = parts.length > 1 ? parts[1] : AdminMenu.MAIN_TITLE;

            try {
                int value = Integer.parseInt(message.trim());

                if (path.equals("game.min-players")) {
                    if (value < 2) {
                        player.sendMessage("§cLe minimum est de 2 joueurs.");
                        pendingNumericInput.put(uuid, pending);
                        return;
                    }
                    if (value > 100) {
                        player.sendMessage("§cLe maximum est de 100 joueurs.");
                        pendingNumericInput.put(uuid, pending);
                        return;
                    }
                }

                if (path.equals("game.max-players")) {
                    if (value < 2) {
                        player.sendMessage("§cLe minimum est de 2 joueurs.");
                        pendingNumericInput.put(uuid, pending);
                        return;
                    }
                    if (value > 200) {
                        player.sendMessage("§cLe maximum est de 200 joueurs.");
                        pendingNumericInput.put(uuid, pending);
                        return;
                    }
                }

                if (path.equals("map.ore-boost-percentage")) {
                    if (value < 0) {
                        player.sendMessage("§cLe boost doit être ≥ 0%.");
                        pendingNumericInput.put(uuid, pending);
                        return;
                    }
                    if (value > 300) {
                        player.sendMessage("§cLe boost maximum est de 300% (x4).");
                        pendingNumericInput.put(uuid, pending);
                        return;
                    }
                }

                if (path.equals("world.game.center-radius")) {
                    if (value < 0) {
                        player.sendMessage("§cLe rayon doit être ≥ 0.");
                        pendingNumericInput.put(uuid, pending);
                        return;
                    }
                    if (value > 1000) {
                        player.sendMessage("§cLe rayon maximum est de 1000 blocs.");
                        pendingNumericInput.put(uuid, pending);
                        return;
                    }
                }

                final String reopen = reopenTitle;

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        ConfigUtil.set(path, value);
                        player.sendMessage("§a" + path + " §7défini à §f" + value);
                        AdminMenu.openByTitle(player, reopen);
                    }
                }.runTask(this.plugin);
            } catch (NumberFormatException ex) {
                player.sendMessage("§cNombre invalide. Réessayez ou tapez §f/cancel");
                pendingNumericInput.put(uuid, pending);
            }
            return;
        }

        if (!pendingChatInput.containsKey(uuid)) return;

        e.setCancelled(true);
        String message = e.getMessage();

        if (message.equalsIgnoreCase("/cancel")) {
            pendingChatInput.remove(uuid);
            player.sendMessage("§7Modification annulée.");
            return;
        }

        String pending = pendingChatInput.remove(uuid);
        String[] parts = pending.split("\\|", 2);
        String path = parts[0];
        String reopenTitle = parts.length > 1 ? parts[1] : AdminMenu.MAIN_TITLE;

        final String value = message;
        final String reopen = reopenTitle;

        new BukkitRunnable() {
            @Override
            public void run() {
                ConfigUtil.set(path, value);
                player.sendMessage("§a" + path + " §7défini à §f" + value);
                AdminMenu.openByTitle(player, reopen);
            }
        }.runTask(this.plugin);
    }

    // ==================== CLEANUP ====================

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID uuid = e.getPlayer().getUniqueId();
        pendingChatInput.remove(uuid);
        pendingNumericInput.remove(uuid);
    }

    @EventHandler
    public void onKick(PlayerKickEvent e) {
        UUID uuid = e.getPlayer().getUniqueId();
        pendingChatInput.remove(uuid);
        pendingNumericInput.remove(uuid);
    }

    // ==================== SAVE & RELOAD ====================

    public static void saveAndReload(Player player) {
        Main.getPlugin().saveConfig();
        Main.getPlugin().reloadConfig();
        Camp.loadDefaultCamps();
        Role.clearOverrides();
        Role.loadFromConfig(Main.getPlugin().getConfig().getConfigurationSection("roles"));
        Main.getPlugin().getModeratorManager().loadFromConfig();
        player.sendMessage("§a§lConfig sauvegardée et rechargée !");
    }
}
