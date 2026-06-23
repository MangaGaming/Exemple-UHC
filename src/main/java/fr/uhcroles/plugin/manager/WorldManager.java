package fr.uhcroles.plugin.manager;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.util.MessageUtil;
import fr.uhcroles.plugin.worldloader.WorldLoader;
import net.minecraft.server.v1_8_R3.BiomeBase;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.Biome;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.scheduler.BukkitRunnable;
import fr.uhcroles.plugin.manager.BossBarManager;

import java.io.File;
import java.util.Map;
import java.util.Random;

/**
 * Gère deux mondes distincts :
 * - world_lobby : monde d'attente avec la plateforme BARRIER
 * - world_uhc : monde de jeu créé via WorldCreator avec BiomeMapping
 *
 * Implémente la régénération du monde de jeu entre les parties.
 */
public class WorldManager {

    private final Main plugin;
    private World lobbyWorld;
    private World gameWorld;
    private WorldLoader worldLoader;

    // Pour suivre la progression de génération
    private int totalChunks = 0;
    private int generatedChunks = 0;

    public WorldManager(Main plugin) {
        this.plugin = plugin;
        this.worldLoader = new WorldLoader(plugin);
    }

    /**
     * Initialise les deux mondes au démarrage du plugin (STARTUP).
     * À appeler depuis onEnable().
     */
    public void initWorlds() {
        new BukkitRunnable() {
            @Override
            public void run() {
                createLobbyWorld();
                createGameWorld();

                // Build lobby platform AFTER the world is created
                if (lobbyWorld != null) {
                    plugin.getLobbyManager().buildPlatform(lobbyWorld);
                }
            }
        }.runTaskLater(plugin, 1L);
    }

    // ==================== LOBBY WORLD ====================

    private void createLobbyWorld() {
        String name = plugin.getConfig().getString("world.lobby.name", "world_lobby");
        lobbyWorld = Bukkit.getWorld(name);

        if (lobbyWorld == null) {
            File worldFolder = new File(Bukkit.getWorldContainer(), name);
            if (worldFolder.exists()) {
                lobbyWorld = Bukkit.createWorld(new WorldCreator(name));
                if (lobbyWorld != null) {
                    plugin.getLogger().info("Monde lobby chargé : " + name);
                } else {
                    plugin.getLogger().severe("Échec du chargement du monde lobby : " + name);
                }
            } else {
                WorldCreator creator = new WorldCreator(name);
                creator.environment(World.Environment.NORMAL);
                creator.generateStructures(false);
                creator.type(WorldType.FLAT);
                creator.generatorSettings("2;0;1");
                lobbyWorld = Bukkit.createWorld(creator);
                if (lobbyWorld != null) {
                    lobbyWorld.setSpawnLocation(0, 101, 0);
                    plugin.getLogger().info("Monde lobby créé : " + name);
                } else {
                    plugin.getLogger().severe("Échec de la création du monde lobby : " + name);
                }
            }
        } else {
            plugin.getLogger().info("Monde lobby déjà existant : " + name);
        }
    }

    // ==================== BIOMEMAPPING ====================

    /**
     * Applique les remplacements de biomes en toute sécurité via l'API Bukkit.
     * Doit être appelé APRÈS la création du monde (pas avant, car le tableau
     * global BiomeBase.biomes ne doit JAMAIS être modifié — ça casse CraftBukkit).
     */
    private void applySafeBiomeReplacements() {
        if (gameWorld == null) return;

        boolean replaceOceans = plugin.getConfig().getBoolean("world.replace-oceans", false);
        boolean replaceDeserts = plugin.getConfig().getBoolean("world.replace-deserts", false);
        if (!replaceOceans && !replaceDeserts) return;

        org.bukkit.configuration.ConfigurationSection section =
                plugin.getConfig().getConfigurationSection("world.biome-replacements");
        if (section == null) return;

        int radius = plugin.getMapGeneratorManager().getWorldSize() / 2;
        int chunkRadius = (int) Math.ceil(radius / 16.0) + 2;
        int count = 0;

        for (int cx = -chunkRadius; cx <= chunkRadius; cx++) {
            for (int cz = -chunkRadius; cz <= chunkRadius; cz++) {
                int blockX = cx * 16 + 8;
                int blockZ = cz * 16 + 8;
                if (blockX * blockX + blockZ * blockZ > radius * radius) continue;

                org.bukkit.block.Biome currentBiome = gameWorld.getBiome(blockX, blockZ);

                for (String key : section.getKeys(false)) {
                    String fromName = section.getString(key + ".from", "");
                    String toName = section.getString(key + ".to", "");

                    boolean isOcean = fromName.contains("OCEAN") || fromName.contains("RIVER");
                    boolean isDesert = fromName.contains("DESERT");

                    if (isOcean && !replaceOceans) continue;
                    if (isDesert && !replaceDeserts) continue;

                    try {
                        org.bukkit.block.Biome from = org.bukkit.block.Biome.valueOf(fromName);
                        org.bukkit.block.Biome to = org.bukkit.block.Biome.valueOf(toName);
                        if (currentBiome == from) {
                            gameWorld.setBiome(blockX, blockZ, to);
                            count++;
                            break;
                        }
                    } catch (IllegalArgumentException ignored) {}
                }
            }
        }

        if (count > 0) {
            plugin.getLogger().info("Biomes remplacés sur " + count + " chunks (API Bukkit)");
        }
    }

    // ==================== GAME WORLD ====================

    private void createGameWorld() {
        String name = plugin.getConfig().getString("world.game.name", "world_uhc");

        // Supprimer l'ancien monde s'il existe
        File worldFolder = new File(Bukkit.getWorldContainer(), name);
        if (worldFolder.exists()) {
            World existing = Bukkit.getWorld(name);
            if (existing != null) {
                Bukkit.unloadWorld(existing, true);
            }
        }

        WorldCreator creator = new WorldCreator(name);
        creator.environment(World.Environment.NORMAL);
        creator.generateStructures(plugin.getConfig().getBoolean("world.game.generate-structures", true));

        String seedStr = plugin.getConfig().getString("world.game.seed", "random");
        if ("random".equalsIgnoreCase(seedStr) || seedStr.isEmpty()) {
            creator.seed(new Random().nextLong());
        } else {
            try {
                creator.seed(Long.parseLong(seedStr));
            } catch (NumberFormatException e) {
                creator.seed((long) seedStr.hashCode());
            }
        }

        generatedChunks = 0;

        // Créer le monde vanilla SANS modifier les biomes globaux
        gameWorld = Bukkit.createWorld(creator);

        if (gameWorld != null) {
            // Appliquer les remplacements de biomes en toute sécurité (API Bukkit)
            applySafeBiomeReplacements();

            // Ajouter OrePopulator au monde pour que le boost minerais
            // s'applique aussi lors des regenerateChunk() du centre
            if (plugin.getMapGeneratorManager().isCustomOres()) {
                gameWorld.getPopulators().add(new OrePopulator(plugin.getMapGeneratorManager().getOreMultipliers(), plugin.getMapGeneratorManager().getWorldSize() / 2));
            }

            // Ajouter RoofedForestPopulator SI le center-biome est ROOFED_FOREST
            String centerBiomeName = plugin.getConfig().getString("world.game.center-biome");
            int centerRadius = plugin.getConfig().getInt("world.game.center-radius", 0);
            RoofedForestPopulator roofedPopulator = null;
            if (centerBiomeName != null && centerBiomeName.toUpperCase().contains("ROOFED") && centerRadius > 0) {
                roofedPopulator = new RoofedForestPopulator(centerRadius);
                gameWorld.getPopulators().add(roofedPopulator);
                plugin.getLogger().info("RoofedForestPopulator ajouté (rayon: " + centerRadius + " blocs)");
            }

            // Appliquer le biome central
            applyCenterBiome();

            int spawnY = Math.max(80, gameWorld.getHighestBlockYAt(0, 0) + 2);
            gameWorld.setSpawnLocation(0, spawnY, 0);
            plugin.getLogger().info("Monde de jeu créé : " + name);

            // === Force-regenerate center chunks so RoofedForestPopulator runs ===
            // Bukkit.createWorld() generated initial chunks BEFORE the populator was added.
            // We must regenerate those center chunks to get dark oak trees.
            if (roofedPopulator != null && centerRadius > 0) {
                int chunkRadius = (int) Math.ceil(centerRadius / 16.0) + 2;
                plugin.getLogger().info("Régénération des chunks centraux pour Roofed Forest (rayon: " + chunkRadius + " chunks)...");
                for (int cx = -chunkRadius; cx <= chunkRadius; cx++) {
                    for (int cz = -chunkRadius; cz <= chunkRadius; cz++) {
                        double dist = Math.sqrt(cx * cx + cz * cz) * 16;
                        if (dist <= centerRadius + 16) {
                            gameWorld.regenerateChunk(cx, cz);
                        }
                    }
                }
                plugin.getLogger().info("Chunks centraux régénérés avec Roofed Forest !");
            }

            // === PRÉ-GÉNÉRATION DES CHUNKS EN SPIRALE ===
            int radius = plugin.getMapGeneratorManager().getWorldSize() / 2;
            int chunkRadiusSpiral = (int) Math.ceil(radius / 16.0);
            int chunksPerRun = plugin.getConfig().getInt("world.game.chunks-per-run", 3);
            boolean forceLoad = plugin.getConfig().getBoolean("world.game.force-load", false);

            worldLoader.startGeneration(gameWorld, chunkRadiusSpiral, chunksPerRun, forceLoad);

            totalChunks = (chunkRadiusSpiral * 2 + 1) * (chunkRadiusSpiral * 2 + 1);
            generatedChunks = 0;
        } else {
            plugin.getLogger().severe("Échec de la création du monde de jeu : " + name);
        }
    }

    // ==================== CENTER BIOME ====================

    /**
     * Applique un biome central (ex: ROOFED_FOREST) autour du spawn (0, 0).
     * Lit center-biome et center-radius depuis config.yml.
     *
     * Doit être appelé SYNNCHRONE avant la génération des chunks pour que
     * les arbres du RoofedForestPopulator soient corrects.
     */
    private void applyCenterBiome() {
        String centerBiomeName = plugin.getConfig().getString("world.game.center-biome");
        int centerRadius = plugin.getConfig().getInt("world.game.center-radius", 0);

        if (centerBiomeName == null || centerRadius <= 0) {
            return; // Pas de biome central configuré
        }

        org.bukkit.block.Biome centerBiome;
        try {
            centerBiome = org.bukkit.block.Biome.valueOf(centerBiomeName.toUpperCase().replace(" ", "_"));
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Biome central invalide : " + centerBiomeName);
            return;
        }

        final Biome finalBiome = centerBiome;
        final int radius = centerRadius;

        // Appliquer le biome sur une zone circulaire autour de (0, 0)
        int chunksNeeded = (int) Math.ceil(radius / 16.0);
        plugin.getLogger().info("Application du biome " + centerBiomeName + " sur un rayon de " + radius + " blocs (~" + chunksNeeded + " chunks)");

        // Appliquer de manière SYNCHRONE sur tous les chunks concernés
        for (int chunkX = -chunksNeeded; chunkX <= chunksNeeded; chunkX++) {
            for (int chunkZ = -chunksNeeded; chunkZ <= chunksNeeded; chunkZ++) {
                // Vérifier si le chunk est dans le rayon circulaire
                int blockX = chunkX * 16 + 8;
                int blockZ = chunkZ * 16 + 8;
                double distance = Math.sqrt(blockX * blockX + blockZ * blockZ);

                if (distance <= radius) {
                    // Appliquer le biome sur tout le chunk
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            int worldX = chunkX * 16 + x;
                            int worldZ = chunkZ * 16 + z;
                            if (worldX * worldX + worldZ * worldZ <= radius * radius) {
                                gameWorld.setBiome(worldX, worldZ, finalBiome);
                            }
                        }
                    }
                }
            }
        }

        plugin.getLogger().info("Biome central " + centerBiomeName + " appliqué avec succès !");
    }

    /**
     * Ajoute le RoofedForestPopulator au ChunkGenerator pour générer
     * les arbres (dark oak + oak), podzol, champignons et fougères.
     * Ne s'applique que si le center-biome est ROOFED_FOREST.
     * @param chunkGen Le UHCChunkGenerator à utiliser
     */
    private void applyRoofedForestDecoration(UHCChunkGenerator chunkGen) {
        String centerBiomeName = plugin.getConfig().getString("world.game.center-biome");
        int centerRadius = plugin.getConfig().getInt("world.game.center-radius", 0);

        if (centerBiomeName == null || !centerBiomeName.toUpperCase().contains("ROOFED") || centerRadius <= 0) {
            return; // Uniquement pour Roofed Forest
        }

        // Ajouter le populator au ChunkGenerator (sera appelé pendant la génération)
        chunkGen.addPopulator(new RoofedForestPopulator(centerRadius));
        plugin.getLogger().info("RoofedForestPopulator ajouté au ChunkGenerator (rayon: " + centerRadius + " blocs)");
    }

    /**
     * Supprime et recrée le monde de jeu.
     * Téléporte les joueurs vers le lobby avant la suppression.
     * Utilise la génération en spirale WereWolfPlugin.
     *
     * @return true si la régénération a réussi
     */
    public boolean regenerateGameWorld() {
        String name = plugin.getConfig().getString("world.game.name", "world_uhc");
        World oldWorld = Bukkit.getWorld(name);

        // 1. Téléporter tous les joueurs du monde vers le lobby
        if (oldWorld != null) {
            for (org.bukkit.entity.Player p : oldWorld.getPlayers()) {
                World lobby = getLobbyWorld();
                if (lobby != null) {
                    p.teleport(lobby.getSpawnLocation());
                }
            }
        }

        // 2. Arrêter la génération en cours si nécessaire
        if (worldLoader.isGenerating()) {
            worldLoader.stopGeneration();
        }

        // 3. Décharger le monde
        if (oldWorld != null) {
            if (!Bukkit.unloadWorld(name, false)) {
                plugin.getLogger().severe("Impossible de décharger le monde " + name);
                MessageUtil.broadcast("§c§lErreur: impossible de décharger l'ancien monde !");
                return false;
            }
        }

        // 4. Supprimer le dossier du monde sur le disque
        File worldFolder = new File(Bukkit.getWorldContainer(), name);
        deleteFolder(worldFolder);

        // 5. Recréer le monde
        WorldCreator creator = new WorldCreator(name);
        creator.environment(World.Environment.NORMAL);
        creator.generateStructures(plugin.getConfig().getBoolean("world.game.generate-structures", true));

        String seedStr = plugin.getConfig().getString("world.game.seed", "random");
        if ("random".equalsIgnoreCase(seedStr) || seedStr.isEmpty()) {
            creator.seed(new Random().nextLong());
        } else {
            try {
                creator.seed(Long.parseLong(seedStr));
            } catch (NumberFormatException e) {
                creator.seed((long) seedStr.hashCode());
            }
        }

        gameWorld = Bukkit.createWorld(creator);

        if (gameWorld != null) {
            String centerBiomeName = plugin.getConfig().getString("world.game.center-biome");
            int centerRadius = plugin.getConfig().getInt("world.game.center-radius", 0);
            RoofedForestPopulator roofedPopulator = null;
            if (centerBiomeName != null && centerBiomeName.toUpperCase().contains("ROOFED") && centerRadius > 0) {
                roofedPopulator = new RoofedForestPopulator(centerRadius);
                gameWorld.getPopulators().add(roofedPopulator);
            }

            applyCenterBiome();

            int spawnY = Math.max(80, gameWorld.getHighestBlockYAt(0, 0) + 2);
            gameWorld.setSpawnLocation(0, spawnY, 0);

            // Force-regenerate center chunks for Roofed Forest trees
            if (roofedPopulator != null && centerRadius > 0) {
                int chunkRadiusCenter = (int) Math.ceil(centerRadius / 16.0) + 2;
                plugin.getLogger().info("Régénération des chunks centraux pour Roofed Forest...");
                for (int cx = -chunkRadiusCenter; cx <= chunkRadiusCenter; cx++) {
                    for (int cz = -chunkRadiusCenter; cz <= chunkRadiusCenter; cz++) {
                        double dist = Math.sqrt(cx * cx + cz * cz) * 16;
                        if (dist <= centerRadius + 16) {
                            gameWorld.regenerateChunk(cx, cz);
                        }
                    }
                }
            }

            // Démarrer la génération en spirale
            int radius = plugin.getMapGeneratorManager().getWorldSize() / 2;
            int chunkRadius = (int) Math.ceil(radius / 16.0);
            int chunksPerRun = plugin.getConfig().getInt("world.game.chunks-per-run", 3);
            boolean forceLoad = plugin.getConfig().getBoolean("world.game.force-load", false);

            worldLoader.startGeneration(gameWorld, chunkRadius, chunksPerRun, forceLoad);

            plugin.getLogger().info("Monde de jeu régénéré avec succès (génération spirale + boost minerais intégré) !");
            return true;
        } else {
            plugin.getLogger().severe("Échec de la création du monde de jeu : " + name);
            return false;
        }
    }

    private void deleteFolder(File folder) {
        if (!folder.exists()) return;
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) {
                    deleteFolder(file);
                } else {
                    file.delete();
                }
            }
        }
        folder.delete();
    }

    // ==================== VOID GENERATOR FOR LOBBY ====================

    /**
     * Générateur de vide — ne génère aucun bloc.
     * Utilisé pour le monde lobby afin d'avoir une plateforme flottante
     * avec du vide en dessous.
     */
    private static class VoidGenerator extends ChunkGenerator {
        @Override
        public byte[] generate(World world, Random random, int chunkX, int chunkZ) {
            return null;
        }
    }

    // ==================== GETTERS ====================

    public World getLobbyWorld() {
        return lobbyWorld;
    }

    public World getGameWorld() {
        return gameWorld;
    }

    public void setGameWorld(World gameWorld) {
        this.gameWorld = gameWorld;
    }

    public WorldLoader getWorldLoader() {
        return worldLoader;
    }

    // === Génération status ===
    public boolean isGenerating() {
        return worldLoader.isGenerating();
    }

    public float getGenerationProgress() {
        if (worldLoader.isGenerating()) {
            return (float) (worldLoader.getProgressPercentage() / 100.0);
        }
        if (totalChunks == 0) return 0f;
        return (float) generatedChunks / totalChunks;
    }

    public int getGeneratedChunks() {
        return generatedChunks;
    }

    public int getTotalChunks() {
        return totalChunks;
    }
}
