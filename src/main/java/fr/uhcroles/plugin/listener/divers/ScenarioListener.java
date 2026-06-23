package fr.uhcroles.plugin.listener.divers;

import fr.uhcroles.plugin.util.ConfigUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * Centralise l'ensemble des scénarios UHC restants.
 * Chaque scénario ne s'exécute que si son booléen
 * {@code scenarios.<nom>.enabled} vaut {@code true}.
 */
public class ScenarioListener implements Listener {

    // ───────────────────────────────────────────────
    // CONSTANTES
    // ───────────────────────────────────────────────

    private static final Set<Material> LOG_BLOCKS = new HashSet<>(Arrays.asList(
            Material.LOG, Material.LOG_2
    ));

    private static final Set<Material> ORES = new HashSet<>(Arrays.asList(
            Material.DIAMOND_ORE, Material.GOLD_ORE, Material.IRON_ORE,
            Material.EMERALD_ORE, Material.COAL_ORE
    ));

    /** Minerais traités par CutClean (fer → lingot, or → lingot). */
    private static final Set<Material> CUT_CLEAN_ORES = new HashSet<>(Arrays.asList(
            Material.IRON_ORE, Material.GOLD_ORE
    ));

    private static final Map<Material, Material> SMELTED_RESULTS = new HashMap<>();

    private static final Map<Material, Material> COOKED_MEATS = new HashMap<>();

    private static final int MAX_TIMBER_BLOCKS = 200;

    static {
        SMELTED_RESULTS.put(Material.IRON_ORE, Material.IRON_INGOT);
        SMELTED_RESULTS.put(Material.GOLD_ORE, Material.GOLD_INGOT);

        COOKED_MEATS.put(Material.RAW_BEEF, Material.COOKED_BEEF);
        COOKED_MEATS.put(Material.PORK, Material.GRILLED_PORK);
        COOKED_MEATS.put(Material.RAW_CHICKEN, Material.COOKED_CHICKEN);
        COOKED_MEATS.put(Material.MUTTON, Material.COOKED_MUTTON);
    }

    private static final Map<Material, Integer> ORE_XP = new HashMap<>();

    static {
        ORE_XP.put(Material.COAL_ORE, 1);
        ORE_XP.put(Material.IRON_ORE, 1);
        ORE_XP.put(Material.GOLD_ORE, 2);
        ORE_XP.put(Material.DIAMOND_ORE, 3);
        ORE_XP.put(Material.EMERALD_ORE, 3);
    }

    // ───────────────────────────────────────────────
    // A. CUT CLEAN — Minerais cuits + Viande cuite
    // ───────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockBreakCutClean(BlockBreakEvent e) {
        if (!ConfigUtil.getBoolean("scenarios.cutclean.enabled", false)) return;

        Block block = e.getBlock();
        Material type = block.getType();
        if (!CUT_CLEAN_ORES.contains(type)) return;

        e.setCancelled(true);
        block.setType(Material.AIR);

        // Fortune
        int fortuneLevel = getFortuneLevel(e.getPlayer());
        int count = 1 + new Random().nextInt(fortuneLevel + 1);

        // Triple Ores synergy
        boolean tripleOres = ConfigUtil.getBoolean("scenarios.tripleores.enabled", false);
        int multiplier = tripleOres ? 3 : 1;

        Material result = SMELTED_RESULTS.get(type);
        World world = block.getWorld();
        Location loc = block.getLocation().add(0.5, 0.5, 0.5);

        world.dropItemNaturally(loc, new ItemStack(result, count * multiplier));
        world.spawn(loc, ExperienceOrb.class).setExperience(ORE_XP.getOrDefault(type, 1) * multiplier);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDeathCutClean(EntityDeathEvent e) {
        if (!ConfigUtil.getBoolean("scenarios.cutclean.enabled", false)) return;

        ListIterator<ItemStack> it = e.getDrops().listIterator();
        while (it.hasNext()) {
            ItemStack item = it.next();
            Material cooked = COOKED_MEATS.get(item.getType());
            if (cooked != null) {
                item.setType(cooked);
            }
        }
    }

    // ───────────────────────────────────────────────
    // B. TIMBER — Arbres d'un seul coup
    // ───────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockBreakTimber(BlockBreakEvent e) {
        if (!ConfigUtil.getBoolean("scenarios.timber.enabled", false)) return;
        if (e.isCancelled()) return;

        Block block = e.getBlock();
        if (!LOG_BLOCKS.contains(block.getType())) return;

        ItemStack tool = e.getPlayer().getItemInHand();
        Set<Block> toBreak = new HashSet<>();
        findConnectedLogs(block, toBreak);

        for (Block log : toBreak) {
            if (log.equals(block)) continue; // déjà cassé par l'événement
            log.breakNaturally(tool);
        }
    }

    private void findConnectedLogs(Block start, Set<Block> result) {
        Queue<Block> queue = new LinkedList<>();
        queue.add(start);

        while (!queue.isEmpty() && result.size() < MAX_TIMBER_BLOCKS) {
            Block current = queue.poll();
            if (!LOG_BLOCKS.contains(current.getType())) continue;
            if (!result.add(current)) continue;

            // 6 directions
            queue.add(current.getRelative(0, 1, 0));
            queue.add(current.getRelative(0, -1, 0));
            queue.add(current.getRelative(1, 0, 0));
            queue.add(current.getRelative(-1, 0, 0));
            queue.add(current.getRelative(0, 0, 1));
            queue.add(current.getRelative(0, 0, -1));
        }
    }

    // ───────────────────────────────────────────────
    // C. HASTEY BOYS — Hâte III + Solidité III
    // ───────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareCraftHasteyBoys(PrepareItemCraftEvent e) {
        if (!ConfigUtil.getBoolean("scenarios.hasteyboys.enabled", false)) return;

        ItemStack result = e.getInventory().getResult();
        if (result == null || result.getType() == Material.AIR) return;
        if (!isTool(result.getType())) return;

        result.addUnsafeEnchantment(Enchantment.DIG_SPEED, 3);
        result.addUnsafeEnchantment(Enchantment.DURABILITY, 3);
    }

    private boolean isTool(Material type) {
        String name = type.name();
        return name.contains("PICKAXE") || name.contains("AXE")
                || name.contains("SPADE") || name.contains("HOE");
    }

    // ───────────────────────────────────────────────
    // D. TRIPLE ORES — ×3 sur tous les minerais
    // ───────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockBreakTripleOres(BlockBreakEvent e) {
        if (!ConfigUtil.getBoolean("scenarios.tripleores.enabled", false)) return;

        Block block = e.getBlock();
        Material type = block.getType();
        if (!ORES.contains(type)) return;

        // Si CutClean est actif, il gère déjà le fer et l'or (avec le ×3 intégré)
        if (ConfigUtil.getBoolean("scenarios.cutclean.enabled", false)
                && CUT_CLEAN_ORES.contains(type)) {
            return;
        }

        e.setCancelled(true);
        block.setType(Material.AIR);

        // Fortune
        int fortuneLevel = getFortuneLevel(e.getPlayer());
        int count = 1 + new Random().nextInt(fortuneLevel + 1);

        // Pour fer/or sans CutClean on laisse tomber le bloc brut (ou un lingot équivalent)
        Material drop = type;
        if (type == Material.IRON_ORE) drop = Material.IRON_INGOT;
        if (type == Material.GOLD_ORE) drop = Material.GOLD_INGOT;

        World world = block.getWorld();
        Location loc = block.getLocation().add(0.5, 0.5, 0.5);

        world.dropItemNaturally(loc, new ItemStack(drop, count * 3));
        world.spawn(loc, ExperienceOrb.class).setExperience(ORE_XP.getOrDefault(type, 1) * 3);
    }

    // ───────────────────────────────────────────────
    // E. NIGHT VISION — Vision nocturne permanente
    // ───────────────────────────────────────────────

    @EventHandler
    public void onPlayerJoinNightVision(PlayerJoinEvent e) {
        applyNightVision(e.getPlayer());
    }

    @EventHandler
    public void onPlayerRespawnNightVision(PlayerRespawnEvent e) {
        applyNightVision(e.getPlayer());
    }

    private void applyNightVision(Player player) {
        if (!ConfigUtil.getBoolean("scenarios.nightvision.enabled", false)) return;
        player.addPotionEffect(
                new PotionEffect(PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, 0, false, false),
                true);
    }

    /**
     * Applique la Night Vision à tous les joueurs en ligne (appelé au lancement
     * de la partie après {@code clearPotionEffects}).
     */
    public static void applyNightVisionToAll() {
        if (!ConfigUtil.getBoolean("scenarios.nightvision.enabled", false)) return;
        for (Player player : org.bukkit.Bukkit.getOnlinePlayers()) {
            player.addPotionEffect(
                    new PotionEffect(PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, 0, false, false),
                    true);
        }
    }

    // ───────────────────────────────────────────────
    // F. BOWLESS — Arcs désactivés
    // ───────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareCraftBowLess(PrepareItemCraftEvent e) {
        if (!ConfigUtil.getBoolean("scenarios.bowless.enabled", false)) return;

        ItemStack result = e.getInventory().getResult();
        if (result != null && result.getType() == Material.BOW) {
            e.getInventory().setResult(new ItemStack(Material.AIR));
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityShootBowLess(EntityShootBowEvent e) {
        if (!ConfigUtil.getBoolean("scenarios.bowless.enabled", false)) return;
        e.setCancelled(true);
    }

    /**
     * @return true si BowLess est actif et l'item est un arc ou une flèche
     */
    public static boolean isBowBlocked(ItemStack item) {
        if (!ConfigUtil.getBoolean("scenarios.bowless.enabled", false)) return false;
        Material type = item.getType();
        return type == Material.BOW || type == Material.ARROW;
    }

    // ───────────────────────────────────────────────
    // G. XP BOOST — +75% d'XP (175% au total)
    // ───────────────────────────────────────────────

    @EventHandler
    public void onPlayerExpChange(PlayerExpChangeEvent e) {
        if (!ConfigUtil.getBoolean("scenarios.xpboost.enabled", false)) return;
        int boosted = (int) (e.getAmount() * 1.75);
        if (boosted < 1) boosted = 1;
        e.setAmount(boosted);
    }

    // ───────────────────────────────────────────────
    // OUTILS COMMUNS
    // ───────────────────────────────────────────────

    private int getFortuneLevel(Player player) {
        ItemStack tool = player.getItemInHand();
        if (tool != null && tool.containsEnchantment(Enchantment.LOOT_BONUS_BLOCKS)) {
            return tool.getEnchantmentLevel(Enchantment.LOOT_BONUS_BLOCKS);
        }
        return 0;
    }
}
