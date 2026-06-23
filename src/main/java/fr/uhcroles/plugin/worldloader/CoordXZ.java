package fr.uhcroles.plugin.worldloader;

/**
 * Classe utilitaire pour stocker les coordonnées X/Z d'un chunk.
 * Utilise le bit-shifting pour des conversions rapides entre blocs, chunks et régions.
 */
public class CoordXZ {
    public int x, z;

    public CoordXZ(int x, int z) {
        this.x = x;
        this.z = z;
    }

    /**
     * Convertit une coordonnée de bloc en coordonnée de chunk.
     * 1 chunk = 16x16 blocs
     * @param blockVal La coordonnée en blocs
     * @return La coordonnée en chunks
     */
    public static int blockToChunk(int blockVal) {
        return blockVal >> 4;   // ">>4" == "/16"
    }

    /**
     * Convertit une coordonnée de chunk en coordonnée de région.
     * 1 région = 32x32 chunks
     * @param chunkVal La coordonnée en chunks
     * @return La coordonnée en régions
     */
    public static int chunkToRegion(int chunkVal) {
        return chunkVal >> 5;   // ">>5" == "/32"
    }

    /**
     * Convertit une coordonnée de chunk en coordonnée de bloc.
     * @param chunkVal La coordonnée en chunks
     * @return La coordonnée en blocs
     */
    public static int chunkToBlock(int chunkVal) {
        return chunkVal << 4;   // "<<4" == "*16"
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        else if (obj == null || obj.getClass() != this.getClass())
            return false;

        CoordXZ test = (CoordXZ) obj;
        return test.x == this.x && test.z == this.z;
    }

    @Override
    public int hashCode() {
        return (this.x << 9) + this.z;
    }
}