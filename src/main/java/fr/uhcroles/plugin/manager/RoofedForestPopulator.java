package fr.uhcroles.plugin.manager;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.TreeType;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.generator.BlockPopulator;

import java.util.Random;

/**
 * Custom populator that replaces the terrain of the center biome with
 * Roofed Forest features: dense dark oak + oak trees, podzol ground,
 * mushrooms, ferns, and double-tall ferns.
 *
 * Only operates on chunks within the centerRadius.
 *
 * Spigot 1.8.8 compatible — uses World.generateTree() and manual block placement.
 */
public class RoofedForestPopulator extends BlockPopulator {

    // Tree density: minimum spacing between tree centers (blocks)
    private static final int DARK_OAK_SPACING = 6;
    private static final int OAK_SPACING = 8;

    // Podzol coverage: probability per block in a 3x3 patch
    private static final double PODZOL_CHANCE = 0.6;

    // Mushroom density
    private static final int MUSHROOMS_PER_CHUNK = 3;

    // Fern density (short + tall)
    private static final int FERN_PER_CHUNK = 5;
    private static final int TALL_FERN_PER_CHUNK = 2;

    private final int centerRadius;

    public RoofedForestPopulator(int centerRadius) {
        this.centerRadius = centerRadius;
    }

    @Override
    public void populate(World world, Random random, Chunk chunk) {
        int baseX = chunk.getX() * 16;
        int baseZ = chunk.getZ() * 16;

        // Vérifier si le chunk est dans le rayon circulaire
        int chunkCenterX = baseX + 8;
        int chunkCenterZ = baseZ + 8;
        double distanceFromSpawn = Math.sqrt(chunkCenterX * chunkCenterX + chunkCenterZ * chunkCenterZ);

        if (distanceFromSpawn > centerRadius) {
            return; // Hors de la zone Roofed Forest
        }

        org.bukkit.Bukkit.getLogger().fine("[RoofedForest] Populating chunk " + chunk.getX() + "," + chunk.getZ() + " (dist=" + (int) distanceFromSpawn + ")");

        // Phase A: Place podzol patches
        placePodzol(world, baseX, baseZ, random);

        // Phase B: Place ferns and tall ferns
        placeFerns(world, baseX, baseZ, random);

        // Phase C: Place mushrooms
        placeMushrooms(world, baseX, baseZ, random);

        // Phase D: Generate dark oak trees (2x2 large trees) — dense
        placeDarkOakTrees(world, baseX, baseZ, random);

        // Phase E: Generate regular oak trees — sparse, fill gaps
        placeOakTrees(world, baseX, baseZ, random);
    }

    // ==================== TREE PLACEMENT ====================

    private void placeDarkOakTrees(World world, int baseX, int baseZ, Random random) {
        // Dark oaks are 2x2, need more space. Place on a grid with jitter.
        for (int x = 2; x < 14; x += DARK_OAK_SPACING) {
            for (int z = 2; z < 14; z += DARK_OAK_SPACING) {
                if (random.nextDouble() > 0.75) continue; // Skip ~25% for variety

                int tx = baseX + x + random.nextInt(3) - 1;
                int tz = baseZ + z + random.nextInt(3) - 1;
                int ty = getSurfaceY(world, tx, tz);

                if (ty < 1 || ty > 250) continue;

                Location loc = new Location(world, tx, ty, tz);
                // Ensure 2x2 base is clear (dark oaks need 2x2 trunk)
                if (canPlaceTree(world, tx, ty, tz, true)) {
                    world.generateTree(loc, TreeType.DARK_OAK);
                }
            }
        }
    }

    private void placeOakTrees(World world, int baseX, int baseZ, Random random) {
        // Smaller oaks fill gaps between dark oaks
        for (int x = 0; x < 16; x += OAK_SPACING) {
            for (int z = 0; z < 16; z += OAK_SPACING) {
                if (random.nextDouble() > 0.5) continue; // 50% chance

                int tx = baseX + x + random.nextInt(4);
                int tz = baseZ + z + random.nextInt(4);
                int ty = getSurfaceY(world, tx, tz);

                if (ty < 1 || ty > 250) continue;

                Location loc = new Location(world, tx, ty, tz);
                TreeType treeType = random.nextBoolean() ? TreeType.TREE : TreeType.BIG_TREE;
                if (canPlaceTree(world, tx, ty, tz, false)) {
                    world.generateTree(loc, treeType);
                }
            }
        }
    }

    /**
     * Checks if there's room to place a tree at the given position.
     * Verifies the base blocks are solid ground and the space above is mostly clear.
     */
    private boolean canPlaceTree(World world, int x, int y, int z, boolean isLarge) {
        // Check ground is solid (grass or dirt or podzol)
        Block base = world.getBlockAt(x, y - 1, z);
        if (!isGrassOrDirtOrPodzol(base)) {
            return false;
        }

        if (isLarge) {
            // 2x2 dark oak: check 2x2 base
            Block base2 = world.getBlockAt(x + 1, y - 1, z);
            Block base3 = world.getBlockAt(x, y - 1, z + 1);
            if (!isGrassOrDirtOrPodzol(base2) || !isGrassOrDirtOrPodzol(base3)) {
                return false;
            }
            // Check space above is clear (3 blocks high minimum for trunk)
            for (int dy = 0; dy < 4; dy++) {
                for (int dx = 0; dx < 2; dx++) {
                    for (int dz = 0; dz < 2; dz++) {
                        if (!isAirOrLeaves(world.getBlockAt(x + dx, y + dy, z + dz).getType())) {
                            return false;
                        }
                    }
                }
            }
        } else {
            // Small tree: check 1x1 space
            for (int dy = 0; dy < 5; dy++) {
                if (!isAirOrLeaves(world.getBlockAt(x, y + dy, z).getType())) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean isAirOrLeaves(Material mat) {
        return mat == Material.AIR || mat == Material.LEAVES || mat == Material.LEAVES_2;
    }

    // ==================== GROUND COVER ====================

    private void placePodzol(World world, int baseX, int baseZ, Random random) {
        // Place podzol patches on the ground (replaces grass)
        int patches = 4 + random.nextInt(4); // 4-7 patches per chunk
        for (int p = 0; p < patches; p++) {
            int cx = baseX + 2 + random.nextInt(12);
            int cz = baseZ + 2 + random.nextInt(12);
            int radius = 1 + random.nextInt(2); // 1-2 block radius

            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (random.nextDouble() > PODZOL_CHANCE) continue;
                    int bx = cx + dx;
                    int bz = cz + dz;
                    int by = getSurfaceY(world, bx, bz);
                    if (by < 1) continue;

                    Block block = world.getBlockAt(bx, by, bz);
                    if (block.getType() == Material.GRASS && block.getData() == 0) {
                        block.setType(Material.GRASS);
                        block.setData((byte) 2); // Podzol variant
                    }
                }
            }
        }
    }

    private void placeFerns(World world, int baseX, int baseZ, Random random) {
        // Short ferns
        for (int i = 0; i < FERN_PER_CHUNK; i++) {
            int x = baseX + random.nextInt(16);
            int z = baseZ + random.nextInt(16);
            int y = getSurfaceY(world, x, z);
            if (y < 1) continue;

            Block ground = world.getBlockAt(x, y, z);
            Block above = world.getBlockAt(x, y + 1, z);

            if (isGrassOrDirtOrPodzol(ground)
                    && above.getType() == Material.AIR) {
                above.setType(Material.LONG_GRASS);
                above.setData((byte) 2); // Fern variant
            }
        }

        // Tall ferns (double plant)
        for (int i = 0; i < TALL_FERN_PER_CHUNK; i++) {
            int x = baseX + random.nextInt(16);
            int z = baseZ + random.nextInt(16);
            int y = getSurfaceY(world, x, z);
            if (y < 1) continue;

            Block ground = world.getBlockAt(x, y, z);
            Block above1 = world.getBlockAt(x, y + 1, z);
            Block above2 = world.getBlockAt(x, y + 2, z);

            if (isGrassOrDirtOrPodzol(ground)
                    && above1.getType() == Material.AIR
                    && above2.getType() == Material.AIR) {
                above1.setType(Material.DOUBLE_PLANT);
                above1.setData((byte) 4); // Double tall grass — lower half
                above2.setType(Material.DOUBLE_PLANT);
                above2.setData((byte) 5); // Double tall grass — upper half
            }
        }
    }

    private void placeMushrooms(World world, int baseX, int baseZ, Random random) {
        for (int i = 0; i < MUSHROOMS_PER_CHUNK; i++) {
            int x = baseX + random.nextInt(16);
            int z = baseZ + random.nextInt(16);
            int y = getSurfaceY(world, x, z);
            if (y < 1) continue;

            Block ground = world.getBlockAt(x, y, z);
            Block above = world.getBlockAt(x, y + 1, z);

            // Mushrooms prefer podzol, dirt, or low-light ground
            Material groundType = ground.getType();
            if ((isGrassOrDirtOrPodzol(ground) || groundType == Material.MYCEL)
                    && above.getType() == Material.AIR) {
                above.setType(random.nextBoolean()
                        ? Material.BROWN_MUSHROOM : Material.RED_MUSHROOM);
            }
        }
    }

    // ==================== HELPERS ====================

    /**
     * Checks if a block is grass (data 0), podzol (GRASS data 2), or dirt.
     * In Spigot 1.8.8, podzol is not a separate Material — it's Material.GRASS with data=2.
     */
    private boolean isGrassOrDirtOrPodzol(Block block) {
        Material type = block.getType();
        return type == Material.GRASS || type == Material.DIRT;
    }

    /**
     * Checks if a block is podzol specifically (GRASS with data=2).
     */
    private boolean isPodzol(Block block) {
        return block.getType() == Material.GRASS && block.getData() == 2;
    }

    /**
     * Returns the Y of the highest non-air block at (x, z).
     * Returns 0 if the column is empty or below sea level in void.
     */
    private int getSurfaceY(World world, int x, int z) {
        int maxY = world.getHighestBlockYAt(x, z);
        return maxY;
    }
}
