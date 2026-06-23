package fr.uhcroles.plugin.manager;

import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.generator.BlockPopulator;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

public class OrePopulator extends BlockPopulator {

    private final Map<String, Double> oreMultipliers;
    private final int borderRadius;

    private static final Map<String, int[]> ORE_DATA = new LinkedHashMap<>();
    private static final Map<String, String> ORE_MAT_NAMES = new HashMap<>();

    static {
        ORE_DATA.put("coal",    new int[]{20, 80, 17});
        ORE_DATA.put("iron",    new int[]{20, 64,  9});
        ORE_DATA.put("gold",    new int[]{ 2, 32,  9});
        ORE_DATA.put("diamond", new int[]{ 1, 16,  8});
        ORE_DATA.put("lapis",   new int[]{ 1, 25,  7});
        ORE_DATA.put("redstone",new int[]{ 8, 16,  8});

        ORE_MAT_NAMES.put("coal",    "COAL_ORE");
        ORE_MAT_NAMES.put("iron",    "IRON_ORE");
        ORE_MAT_NAMES.put("gold",    "GOLD_ORE");
        ORE_MAT_NAMES.put("diamond", "DIAMOND_ORE");
        ORE_MAT_NAMES.put("lapis",   "LAPIS_ORE");
        ORE_MAT_NAMES.put("redstone","REDSTONE_ORE");
    }

    public OrePopulator(Map<String, Double> oreMultipliers, int borderRadius) {
        this.oreMultipliers = oreMultipliers;
        this.borderRadius = borderRadius;
    }

    @Override
    public void populate(World world, Random random, Chunk chunk) {
        int chunkCenterX = chunk.getX() * 16 + 8;
        int chunkCenterZ = chunk.getZ() * 16 + 8;
        if (chunkCenterX * chunkCenterX + chunkCenterZ * chunkCenterZ > (long) borderRadius * borderRadius) {
            return;
        }

        for (Map.Entry<String, Double> entry : oreMultipliers.entrySet()) {
            if (entry.getValue() <= 1.0) continue;
            int[] data = ORE_DATA.get(entry.getKey());
            if (data == null) continue;
            int extraAttempts = (int) (data[0] * (entry.getValue() - 1.0));
            extraAttempts = Math.min(extraAttempts, 50);
            for (int i = 0; i < extraAttempts; i++) {
                generateVein(chunk, random, entry.getKey(), data);
            }
        }
    }

    private void generateVein(Chunk chunk, Random random, String oreType, int[] data) {
        Material mat = Material.valueOf(ORE_MAT_NAMES.get(oreType));
        int maxY = data[1];
        int veinSize = data[2];

        int baseX = chunk.getX() * 16;
        int baseZ = chunk.getZ() * 16;
        int x = baseX + random.nextInt(16);
        int z = baseZ + random.nextInt(16);
        int y = 5 + random.nextInt(Math.max(1, maxY - 5));

        for (int i = 0; i < veinSize; i++) {
            int ox = x + random.nextInt(3) - 1;
            int oy = y + random.nextInt(3) - 1;
            int oz = z + random.nextInt(3) - 1;
            if (oy < 5 || oy > maxY) continue;

            int localX = ox - baseX;
            int localZ = oz - baseZ;
            if (localX < 0 || localX > 15 || localZ < 0 || localZ > 15) continue;

            Block block = chunk.getBlock(localX, oy, localZ);
            if (block.getType() == Material.STONE) {
                block.setType(mat);
            }
        }
    }
}
