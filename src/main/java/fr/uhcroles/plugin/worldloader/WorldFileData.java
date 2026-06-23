package fr.uhcroles.plugin.worldloader;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.util.HashMap;
import java.util.Map;

/**
 * Analyse les fichiers de région pour déterminer quels chunks sont déjà générés.
 * Permet d'éviter de régénérer des chunks existants pendant le remplissage du monde.
 */
public class WorldFileData {
    private final World world;
    private final File regionFolder;
    // Cache pour stocker l'état des chunks (évite de relire les fichiers)
    private final Map<String, Boolean> chunkCache = new HashMap<>();

    private WorldFileData(World world) {
        this.world = world;
        this.regionFolder = getRegionFolder(world);
    }

    /**
     * Crée une instance WorldFileData pour un monde.
     * Retourne null si le dossier de région n'existe pas.
     */
    public static WorldFileData create(World world) {
        File regionFolder = getRegionFolder(world);
        if (regionFolder == null || !regionFolder.exists()) {
            return null;
        }
        return new WorldFileData(world);
    }

    private static File getRegionFolder(World world) {
        File worldFolder = world.getWorldFolder();
        File regionFolder = new File(worldFolder, "region");

        // Spigot 1.8.8 utilise le dossier "region" standard
        if (regionFolder.exists() && regionFolder.isDirectory()) {
            return regionFolder;
        }

        return null;
    }

    /**
     * Vérifie si un chunk est entièrement généré en lisant le fichier de région.
     *
     * @param x Coordonnée X du chunk
     * @param z Coordonnée Z du chunk
     * @return true si le chunk est généré
     */
    public boolean isChunkFullyGenerated(int x, int z) {
        String cacheKey = x + "," + z;
        Boolean cached = chunkCache.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        try {
            int regionX = CoordXZ.chunkToRegion(x);
            int regionZ = CoordXZ.chunkToRegion(z);
            int localX = x & 31; // modulo 32
            int localZ = z & 31;

            File regionFile = getRegionFile(regionX, regionZ);
            if (!regionFile.exists()) {
                chunkCache.put(cacheKey, false);
                return false;
            }

            // Lire l'en-tête du fichier de région (8KB)
            try (RandomAccessFile raf = new RandomAccessFile(regionFile, "r")) {
                FileChannel channel = raf.getChannel();
                ByteBuffer header = ByteBuffer.allocate(8);

                // Position dans le fichier: offset secteur + taille (4 octets)
                int headerPos = (localX + localZ * 32) * 4;
                channel.read(header, headerPos);

                header.flip();
                int size = header.getInt() & 0xFF; // Taille en secteurs de 4KB

                boolean exists = size > 0;
                chunkCache.put(cacheKey, exists);
                return exists;
            }
        } catch (IOException e) {
            // En cas d'erreur, on suppose que le chunk n'existe pas
            chunkCache.put(cacheKey, false);
            return false;
        }
    }

    /**
     * Marque un chunk comme existant (vient d'être généré).
     */
    public void chunkExistsNow(int x, int z) {
        String cacheKey = x + "," + z;
        chunkCache.put(cacheKey, true);
    }

    /**
     * Vérifie si un chunk existe dans le cache ou les fichiers.
     */
    public boolean doesChunkExist(int x, int z) {
        // D'abord vérifier le cache
        String cacheKey = x + "," + z;
        Boolean cached = chunkCache.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        // Sinon, essayer de charger le chunk
        try {
            Chunk chunk = world.getChunkAt(x, z);
            boolean exists = chunk != null;
            chunkCache.put(cacheKey, exists);
            return exists;
        } catch (Exception e) {
            chunkCache.put(cacheKey, false);
            return false;
        }
    }

    private File getRegionFile(int regionX, int regionZ) {
        String fileName = "r." + regionX + "." + regionZ + ".mcr";
        return new File(regionFolder, fileName);
    }

    /**
     * Nettoie le cache (utile pour économiser la mémoire).
     */
    public void clearCache() {
        chunkCache.clear();
    }

    /**
     * Retourne le nombre d'entrées dans le cache.
     */
    public int getCacheSize() {
        return chunkCache.size();
    }
}