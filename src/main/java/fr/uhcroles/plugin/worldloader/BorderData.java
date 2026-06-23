package fr.uhcroles.plugin.worldloader;

import java.text.DecimalFormat;

/**
 * Gère les données de bordure du monde : centre, rayons, et forme (ronde/carrée).
 * Inclut des optimisations pour vérifier rapidement si une position est dans les bordures.
 */
public class BorderData {
    private final DecimalFormat format = new DecimalFormat("0.0");

    // Données principales
    private double x = 0;
    private double z = 0;
    private int radiusX = 0;
    private int radiusZ = 0;
    private Boolean shapeRound = null;
    private boolean wrapping = false;

    // Données calculées pour des vérifications rapides
    private double maxX;
    private double minX;
    private double maxZ;
    private double minZ;
    private double radiusXSquared;
    private double radiusZSquared;
    private double DefiniteRectangleX;
    private double DefiniteRectangleZ;
    private double radiusSquaredQuotient;

    public BorderData(double x, double z, int radiusX, int radiusZ, Boolean shapeRound, boolean wrap) {
        setData(x, z, radiusX, radiusZ, shapeRound, wrap);
    }

    public final void setData(double x, double z, int radiusX, int radiusZ, Boolean shapeRound, boolean wrap) {
        this.x = x;
        this.z = z;
        this.shapeRound = shapeRound;
        this.wrapping = wrap;
        this.setRadiusX(radiusX);
        this.setRadiusZ(radiusZ);
    }

    public double getX() {
        return x;
    }

    public double getZ() {
        return z;
    }

    public int getRadiusX() {
        return radiusX;
    }

    public void setRadiusX(int radiusX) {
        this.radiusX = radiusX;
        this.maxX = x + radiusX;
        this.minX = x - radiusX;
        this.radiusXSquared = (double) radiusX * (double) radiusX;
        this.radiusSquaredQuotient = this.radiusXSquared / this.radiusZSquared;
        this.DefiniteRectangleX = Math.sqrt(.5 * this.radiusXSquared);
    }

    public int getRadiusZ() {
        return radiusZ;
    }

    public void setRadiusZ(int radiusZ) {
        this.radiusZ = radiusZ;
        this.maxZ = z + radiusZ;
        this.minZ = z - radiusZ;
        this.radiusZSquared = (double) radiusZ * (double) radiusZ;
        this.radiusSquaredQuotient = this.radiusXSquared / this.radiusZSquared;
        this.DefiniteRectangleZ = Math.sqrt(.5 * this.radiusZSquared);
    }

    public Boolean getShapeRound() {
        return shapeRound;
    }

    public boolean isWrapping() {
        return wrapping;
    }

    @Override
    public String toString() {
        return "rayon " + ((radiusX == radiusZ) ? radiusX : radiusX + "x" + radiusZ)
                + " à X: " + format.format(x) + " Z: " + format.format(z)
                + (shapeRound != null ? " (forme: elliptique/ronde)" : "")
                + (wrapping ? " (wrapping)" : "");
    }

    /**
     * Vérifie si une position est dans les bordures.
     * Algorithme optimisé pour être exécuté très fréquemment.
     *
     * @param xLoc Coordonnée X de la position
     * @param zLoc Coordonnée Z de la position
     * @param round true pour une bordure ronde, false pour carrée
     * @return true si la position est dans les bordures
     */
    public boolean insideBorder(double xLoc, double zLoc, boolean round) {
        // Si la bordure a une forme override, l'utiliser
        if (shapeRound != null)
            round = shapeRound;

        // Bordure carrée - vérification simple
        if (!round)
            return !(xLoc < minX || xLoc > maxX || zLoc < minZ || zLoc > maxZ);

        // Bordure ronde - algorithme optimisé
        else {
            double X = Math.abs(x - xLoc);
            double Z = Math.abs(z - zLoc);

            if (X < DefiniteRectangleX && Z < DefiniteRectangleZ)
                return true;    // Définitivement à l'intérieur
            else if (X >= radiusX || Z >= radiusZ)
                return false;   // Définitivement à l'extérieur
            else
                return X * X + Z * Z * radiusSquaredQuotient < radiusXSquared;    // Calcul détaillé
        }
    }

    public boolean insideBorder(double xLoc, double zLoc) {
        return insideBorder(xLoc, zLoc, true);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        else if (obj == null || obj.getClass() != this.getClass())
            return false;

        BorderData test = (BorderData) obj;
        return test.x == this.x && test.z == this.z
                && test.radiusX == this.radiusX && test.radiusZ == this.radiusZ;
    }

    @Override
    public int hashCode() {
        return (((int) (this.x * 10) << 4) + (int) this.z + (this.radiusX << 2) + (this.radiusZ << 3));
    }
}