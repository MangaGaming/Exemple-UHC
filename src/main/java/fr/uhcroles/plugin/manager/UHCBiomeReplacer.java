package fr.uhcroles.plugin.manager;

import net.minecraft.server.v1_8_R3.BiomeBase;
import org.bukkit.Bukkit;

/**
 * Remplace les biomes indésirables par FOREST en utilisant la réflexion NMS.
 * Inspiré de la méthode WereWolfPlugin (Replacer.java).
 *
 * À appeler AVANT la création du monde de jeu pour que le remplacement soit effectif.
 */
public class UHCBiomeReplacer {

    /**
     * Applique le remplacement de tous les biomes indésirables par FOREST.
     * Garantit un terrain uniforme de type forestier pour l'UHC.
     */
    public static void applyForestReplacement() {
        int count = 0;

        // Remplacer les biomes de plage par FOREST
        count += replaceBiome("BEACH", "FOREST");
        count += replaceBiome("FROZEN_OCEAN", "FOREST");

        // Remplacer les collines boisées par PLAINS (puis FOREST via cascade)
        count += replaceBiome("WOODED_HILLS", "FOREST");

        // Remplacer tous les biomes Jungle par FOREST
        count += replaceBiome("BAMBOO_JUNGLE", "FOREST");
        count += replaceBiome("BAMBOO_JUNGLE_HILLS", "FOREST");
        count += replaceBiome("JUNGLE", "FOREST");
        count += replaceBiome("JUNGLE_HILLS", "FOREST");
        count += replaceBiome("JUNGLE_EDGE", "FOREST");

        // Remplacer les biomes de montagne Taiga par FOREST
        count += replaceBiome("TAIGA_MOUNTAINS", "FOREST");

        // Remplacer les montagnes par FOREST
        count += replaceBiome("MOUNTAINS", "FOREST");
        count += replaceBiome("GRAVELLY_MOUNTAINS", "FOREST");

        // Remplacer les collines Taiga par FOREST
        count += replaceBiome("TAIGA_HILLS", "FOREST");
        count += replaceBiome("SNOWY_TAIGA_HILLS", "FOREST");

        // Remplacer les Badlands par FOREST
        count += replaceBiome("BADLANDS", "FOREST");
        count += replaceBiome("ERODED_BADLANDS", "FOREST");

        // Remplacer les montagnes enneigées par FOREST
        count += replaceBiome("SNOWY_TAIGA_MOUNTAINS", "FOREST");
        count += replaceBiome("SNOWY_MOUNTAINS", "FOREST");

        // Remplacer les montagnes boisées par FOREST
        count += replaceBiome("WOODED_MOUNTAINS", "FOREST");

        // Remplacer le désert par FOREST
        count += replaceBiome("DESERT", "FOREST");
        count += replaceBiome("DESERT_HILLS", "FOREST");
        count += replaceBiome("DESERT_LAKES", "FOREST");

        // Remplacer tous les océans par FOREST
        count += replaceBiome("COLD_OCEAN", "FOREST");
        count += replaceBiome("OCEAN", "FOREST");
        count += replaceBiome("WARM_OCEAN", "FOREST");
        count += replaceBiome("LUKEWARM_OCEAN", "FOREST");
        count += replaceBiome("FROZEN_OCEAN", "FOREST");
        count += replaceBiome("DEEP_OCEAN", "FOREST");
        count += replaceBiome("DEEP_WARM_OCEAN", "FOREST");
        count += replaceBiome("DEEP_LUKEWARM_OCEAN", "FOREST");
        count += replaceBiome("DEEP_FROZEN_OCEAN", "FOREST");
        count += replaceBiome("DEEP_COLD_OCEAN", "FOREST");

        // Remplacer les rivières par FOREST
        count += replaceBiome("RIVER", "FOREST");
        count += replaceBiome("FROZEN_RIVER", "FOREST");

        // Remplacer les plaines, savanes et marais par FOREST
        count += replaceBiome("PLAINS", "FOREST");
        count += replaceBiome("SAVANNA", "FOREST");
        count += replaceBiome("SAVANNA_PLATEAU", "FOREST");
        count += replaceBiome("SWAMP", "FOREST");
        count += replaceBiome("SWAMP_HILLS", "FOREST");

        // Remplacer les biomes glacés par FOREST
        count += replaceBiome("ICE_SPIKES", "FOREST");
        count += replaceBiome("SNOWY_TUNDRA", "FOREST");

        // Remplacer la toundra et Taiga par FOREST
        count += replaceBiome("TAIGA", "FOREST");

        Bukkit.getLogger().info("[UHCBiomeReplacer] " + count + " remplacements de biomes appliqués - tous les biomes indésirables sont maintenant FOREST");
    }

    /**
     * Remplace un biome par un autre en utilisant la réflexion NMS.
     *
     * @param fromNom Le nom du biome à remplacer (ex: "DESERT")
     * @param toNom Le nom du biome de destination (ex: "FOREST")
     * @return 1 si réussi, 0 sinon
     */
    private static int replaceBiome(String fromNom, String toNom) {
        try {
            org.bukkit.block.Biome fromB = org.bukkit.block.Biome.valueOf(fromNom);
            org.bukkit.block.Biome toB = org.bukkit.block.Biome.valueOf(toNom);
            int fromId = fromB.ordinal();
            int toId = toB.ordinal();

            // Modifier le tableau BiomeBase.biomes via réflexion
            java.lang.reflect.Field biomesField = BiomeBase.class.getDeclaredField("biomes");
            biomesField.setAccessible(true);
            BiomeBase[] biomes = (BiomeBase[]) biomesField.get(null);

            if (fromId >= 0 && fromId < biomes.length && toId >= 0 && toId < biomes.length) {
                BiomeBase targetBase = biomes[toId];
                if (targetBase != null) {
                    biomes[fromId] = targetBase;
                    return 1;
                }
            }
            return 0;
        } catch (IllegalArgumentException e) {
            // Biome inexistant dans cette version
            return 0;
        } catch (NoSuchFieldException | IllegalAccessException e) {
            Bukkit.getLogger().warning("  [BiomeReplacer] Erreur NMS pour " + fromNom + " → " + toNom + " : " + e.getMessage());
            return 0;
        }
    }

    /**
     * Vérifie si le remplacement de biomes est disponible.
     *
     * @return true si la réflexion NMS est utilisable
     */
    public static boolean isAvailable() {
        try {
            java.lang.reflect.Field field = BiomeBase.class.getDeclaredField("biomes");
            field.setAccessible(true);
            BiomeBase[] biomes = (BiomeBase[]) field.get(null);
            return biomes != null && biomes.length > 0;
        } catch (Exception e) {
            Bukkit.getLogger().severe("[UHCBiomeReplacer] Réflexion NMS impossible : " + e.getMessage());
            return false;
        }
    }
}