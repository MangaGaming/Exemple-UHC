package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.ConfigUtil;
import org.bukkit.World;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Gère la configuration de la map UHC et le boost d'ores.
 * La création du monde est déléguée à WorldManager.
 */
public class MapGeneratorManager {

    private int worldSize = 2000;
    private boolean customOres = true;
    private Map<String, Double> oreMultipliers = new LinkedHashMap<>();

    private final Main plugin;

    public MapGeneratorManager(Main plugin) {
        this.plugin = plugin;
        loadConfig();
    }

    public void loadConfig() {
        worldSize = ConfigUtil.getInt("world.game.size", 2000);
        customOres = ConfigUtil.getBoolean("map.custom-ores", true);

        // Lire le pourcentage de boost et convertir en multiplicateur
        // 100% = x2, 0% = x1, 200% = x3, etc.
        int oreBoostPercentage = ConfigUtil.getInt("map.ore-boost-percentage", 100);
        double baseMultiplier = 1.0 + (oreBoostPercentage / 100.0);

        oreMultipliers.clear();
        oreMultipliers.put("coal", ConfigUtil.getDouble("map.ore-multipliers.coal", 1.0) * baseMultiplier);
        oreMultipliers.put("iron", ConfigUtil.getDouble("map.ore-multipliers.iron", 1.5) * baseMultiplier);
        oreMultipliers.put("gold", ConfigUtil.getDouble("map.ore-multipliers.gold", 2.0) * baseMultiplier);
        oreMultipliers.put("diamond", ConfigUtil.getDouble("map.ore-multipliers.diamond", 2.5) * baseMultiplier);
        oreMultipliers.put("lapis", ConfigUtil.getDouble("map.ore-multipliers.lapis", 2.0) * baseMultiplier);
        oreMultipliers.put("redstone", ConfigUtil.getDouble("map.ore-multipliers.redstone", 1.5) * baseMultiplier);
    }

    /**
     * Applique le boost d'ores sur un monde via OrePopulator.
     * NOTE: Avec le nouveau système UHCChunkGenerator, cette méthode ne fait rien
     * car le boost est appliqué pendant la génération du chunk.
     * Pour appliquer de nouveaux multiplicateurs, il faut régénérer le monde.
     */
    public void applyOreBoost(World gameWorld) {
        // Le boost d'ores est maintenant géré par UHCChunkGenerator pendant la génération
        // Cette méthode est conservée pour compatibilité mais n'a plus d'effet
        if (!customOres) return;
        if (gameWorld == null) return;

        // Calculer le pourcentage de boost actuel
        int oreBoostPercentage = ConfigUtil.getInt("map.ore-boost-percentage", 100);
        plugin.getLogger().info("Ore boost configuré: +" + oreBoostPercentage + "% (sera appliqué à la génération du monde)");
        plugin.getLogger().info("Pour appliquer les changements, régénérez le monde avec /uhc regenerate");
    }

    public int getWorldSize() {
        return worldSize;
    }

    public boolean isCustomOres() {
        return customOres;
    }

    public Map<String, Double> getOreMultipliers() {
        return oreMultipliers;
    }

    /**
     * Get the ore boost percentage (100% = x2, 0% = x1, 200% = x3).
     */
    public int getOreBoostPercentage() {
        return ConfigUtil.getInt("map.ore-boost-percentage", 100);
    }
}
