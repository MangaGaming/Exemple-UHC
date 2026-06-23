package fr.uhcroles.plugin.manager;

import org.bukkit.World;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;

import java.util.*;

/**
 * ChunkGenerator qui génère le terrain vanilla + ajoute nos populators (minerais boostés + RoofedForest).
 */
public class UHCChunkGenerator extends ChunkGenerator {

    private final Map<String, Double> oreMultipliers;
    private final List<BlockPopulator> populators = new ArrayList<>();

    public UHCChunkGenerator(Map<String, Double> oreMultipliers, int worldSize) {
        this.oreMultipliers = oreMultipliers != null ? oreMultipliers : new HashMap<>();
        this.populators.add(new OrePopulator(oreMultipliers, worldSize / 2));
    }

    public void addPopulator(BlockPopulator populator) {
        populators.add(populator);
    }

    @Override
    public byte[] generate(World world, Random random, int chunkX, int chunkZ) {
        return null;
    }

    @Override
    public ChunkData generateChunkData(World world, Random random, int chunkX, int chunkZ, BiomeGrid biomes) {
        return createChunkData(world);
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        List<BlockPopulator> allPopulators = new ArrayList<>(super.getDefaultPopulators(world));
        allPopulators.addAll(populators);
        return allPopulators;
    }

    public Map<String, Double> getOreMultipliers() {
        return Collections.unmodifiableMap(oreMultipliers);
    }
}
