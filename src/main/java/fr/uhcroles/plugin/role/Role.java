package fr.uhcroles.plugin.role;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class Role {

    private final String key;
    private final String displayName;
    private final String campKey;
    private final String description;
    private final boolean enabled;
    private final boolean hasPowerItem;
    private final boolean hasUniqueCommand;
    private final boolean canSpeak;
    private final boolean canSeeAllChat;
    private final int weight;
    private final int minCount;
    private final int maxCount;
    private final ItemStack powerItem;
    private final List<ItemStack> startingItems;

    private static final Map<String, Role> registry = new LinkedHashMap<>();

    public Role(String key, String displayName, String campKey, String description,
                boolean enabled, boolean hasPowerItem, boolean hasUniqueCommand, boolean canSpeak,
                boolean canSeeAllChat, int weight, int minCount, int maxCount,
                ItemStack powerItem, List<ItemStack> startingItems) {
        this.key = key;
        this.displayName = displayName;
        this.campKey = campKey;
        this.description = description;
        this.enabled = enabled;
        this.hasPowerItem = hasPowerItem;
        this.hasUniqueCommand = hasUniqueCommand;
        this.canSpeak = canSpeak;
        this.canSeeAllChat = canSeeAllChat;
        this.weight = weight;
        this.minCount = minCount;
        this.maxCount = maxCount;
        this.powerItem = powerItem;
        this.startingItems = startingItems;
    }

    public static void loadFromConfig(ConfigurationSection section) {
        registry.clear();
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            ConfigurationSection cs = section.getConfigurationSection(key);
            if (cs == null) continue;
            String name = cs.getString("display-name", key);
            String camp = cs.getString("camp", key); // key = "village", "mafia" ou "independant"
            String desc = cs.getString("description", "");
            boolean enabled = cs.getBoolean("enabled", true);
            boolean powerItem = cs.getBoolean("has-power-item", false);
            boolean cmd = cs.getBoolean("has-unique-command", false);
            boolean speak = cs.getBoolean("can-speak", false);
            boolean seeAll = cs.getBoolean("can-see-all-chat", false);
            int weight = cs.getInt("weight", 5);
            int min = cs.getInt("min-count", 0);
            int max = cs.getInt("max-count", 99);
            ItemStack pwrItem = parseItem(cs.getString("power-item", ""));
            List<ItemStack> items = parseItemList(cs.getStringList("starting-items"));
            registry.put(key, new Role(key, name, camp, desc, enabled, powerItem, cmd, speak, seeAll, weight, min, max, pwrItem, items));
        }
    }

    public static Role get(String key) { return registry.get(key); }
    public static Map<String, Role> getAll() { return Collections.unmodifiableMap(registry); }

    /**
     * Toggle the enabled state of a role in-memory (does NOT touch config).
     * Call ConfigUtil.set() before this to persist the change.
     */
    public static void setEnabled(String key, boolean enabled) {
        // We can't mutate the immutable Role fields, so re-build from config
        // The simplest approach: reload all roles from config, then override enabled
        // But that's heavy. Instead, store a per-role override in a separate map.
        enabledOverrides.put(key, enabled);
    }

    private static final Map<String, Boolean> enabledOverrides = new HashMap<>();

    /**
     * Check if a role is enabled, respecting any runtime overrides.
     */
    public boolean isEnabled() {
        Boolean override = enabledOverrides.get(key);
        if (override != null) return override;
        return enabled;
    }

    /**
     * Clear all runtime enabled overrides (called on full config reload).
     */
    public static void clearOverrides() {
        enabledOverrides.clear();
    }

    public static List<Role> getForCamp(String campKey) {
        List<Role> result = new ArrayList<>();
        for (Role r : registry.values()) {
            if (r.campKey.equals(campKey)) result.add(r);
        }
        return result;
    }

    public static List<Role> getSpeakableRoles() {
        List<Role> result = new ArrayList<>();
        for (Role r : registry.values()) {
            if (r.canSpeak) result.add(r);
        }
        return result;
    }

    // Parse "DIAMOND_SWORD:1:0:sharp1" → ItemStack
    public static ItemStack parseItem(String str) {
        if (str == null || str.isEmpty()) return null;
        String[] parts = str.split(":");
        try {
            Material mat = Material.valueOf(parts[0]);
            int amount = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
            short durability = parts.length > 2 ? Short.parseShort(parts[2]) : 0;
            ItemStack item = new ItemStack(mat, amount, durability);
            if (parts.length > 3 && !parts[3].isEmpty()) {
                applyEnchant(item, parts[3]);
            }
            ItemMeta meta = item.getItemMeta();
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            if (parts.length > 4 && !parts[4].isEmpty()) {
                meta.setDisplayName(parts[4]);
            }
            item.setItemMeta(meta);
            return item;
        } catch (Exception e) {
            return null;
        }
    }

    private static List<ItemStack> parseItemList(List<String> list) {
        List<ItemStack> items = new ArrayList<>();
        if (list == null) return items;
        for (String s : list) {
            ItemStack item = parseItem(s);
            if (item != null) items.add(item);
        }
        return items;
    }

    private static void applyEnchant(ItemStack item, String enchStr) {
        // Parse shorthand: "sharp1" → DAMAGE_ALL level 1, "prot2" → PROTECTION_ENVIRONMENTAL level 2
        Map<String, Enchantment> map = new HashMap<>();
        map.put("sharp", Enchantment.DAMAGE_ALL);
        map.put("smite", Enchantment.DAMAGE_UNDEAD);
        map.put("knock", Enchantment.KNOCKBACK);
        map.put("fire", Enchantment.FIRE_ASPECT);
        map.put("loot", Enchantment.LOOT_BONUS_MOBS);
        map.put("eff", Enchantment.DIG_SPEED);
        map.put("silk", Enchantment.SILK_TOUCH);
        map.put("unbr", Enchantment.DURABILITY);
        map.put("fort", Enchantment.LOOT_BONUS_BLOCKS);
        map.put("power", Enchantment.ARROW_DAMAGE);
        map.put("punch", Enchantment.ARROW_KNOCKBACK);
        map.put("flame", Enchantment.ARROW_FIRE);
        map.put("inf", Enchantment.ARROW_INFINITE);
        map.put("prot", Enchantment.PROTECTION_ENVIRONMENTAL);
        map.put("fprot", Enchantment.PROTECTION_FIRE);
        map.put("bprot", Enchantment.PROTECTION_EXPLOSIONS);
        map.put("pprot", Enchantment.PROTECTION_PROJECTILE);
        map.put("thorn", Enchantment.THORNS);

        // Find matching enchant and level
        for (Map.Entry<String, Enchantment> entry : map.entrySet()) {
            if (enchStr.startsWith(entry.getKey())) {
                String lvlStr = enchStr.substring(entry.getKey().length());
                if (!lvlStr.isEmpty()) {
                    try {
                        int level = Integer.parseInt(lvlStr);
                        item.addUnsafeEnchantment(entry.getValue(), level);
                    } catch (NumberFormatException ignored) {}
                }
                return;
            }
        }
    }

    // Getters
    public String getKey() { return key; }
    public String getDisplayName() { return displayName; }
    public String getCampKey() { return campKey; }
    public String getDescription() { return description; }

    /**
     * Returns the description split into lines, removing empty lines.
     * Each line is a separate chat message for clean multi-line display.
     */
    public List<String> getDescriptionLines() {
        List<String> lines = new ArrayList<>();
        if (description == null || description.isEmpty()) return lines;
        for (String line : description.split("\\n")) {
            if (!line.trim().isEmpty()) {
                lines.add(line);
            }
        }
        return lines;
    }
    public boolean hasPowerItem() { return hasPowerItem; }
    public boolean hasUniqueCommand() { return hasUniqueCommand; }
    public boolean canSpeak() { return canSpeak; }
    public boolean canSeeAllChat() { return canSeeAllChat; }
    public int getWeight() { return weight; }
    public int getMinCount() { return minCount; }
    public int getMaxCount() { return maxCount; }
    public ItemStack getPowerItem() { return powerItem != null ? powerItem.clone() : null; }
    public List<ItemStack> getStartingItems() { return new ArrayList<>(startingItems); }
}
