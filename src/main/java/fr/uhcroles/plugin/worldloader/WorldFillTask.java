package fr.uhcroles.plugin.worldloader;

import fr.uhcroles.plugin.Main;
import fr.uhcroles.plugin.manager.OrePopulator;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitRunnable;

import java.text.DecimalFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * Tâche asynchrone qui génère le terrain en suivant un pattern en spirale depuis le centre.
 * Cette méthode est copiée du plugin WereWolfPlugin de Ph1Lou.
 *
 * Le spiral permet de générer les chunks de manière ordonnée depuis le centre vers les bords,
 * en s'assurant que les chunks voisins sont chargés pour une génération correcte (arbres, neige, etc.).
 */
public class WorldFillTask implements Runnable {
    private static final Runtime rt = Runtime.getRuntime();

    private World world;
    private final int chunksPerRun;
    private final boolean forceLoad;
    private final CoordXZ lastChunk = new CoordXZ(0, 0);

    // Données de référence
    private Server server;
    private final BorderData border;
    private final WorldFileData worldData;

    private boolean readyToGo = false;
    private boolean paused = false;
    private boolean pausedForMemory = false;
    private int taskId = -1;

    // Valeurs pour le pattern en spirale
    private int x = 0;
    private int z = 0;
    private boolean isZLeg = false;
    private boolean isNeg = false;
    private int length = -1;
    private int current = 0;
    private boolean insideBorder = true;

    // Rapport de progression
    private long lastReport = System.currentTimeMillis();
    private long lastAutosave = System.currentTimeMillis();
    private int reportTarget = 0;
    private int reportTotal = 0;
    private int reportNum = 0;

    // Map des chunks en attente
    private Map<CompletableFuture<Chunk>, CoordXZ> pendingChunks;
    private Set<UnloadDependency> preventUnload;
    private boolean ended = false;

    private final Main plugin;
    private final OrePopulator orePopulator;
    private final Random random = new Random();

    public WorldFillTask(Main plugin, World world, int chunksPerRun, boolean forceLoad, int radius) {
        this.plugin = plugin;
        this.server = Bukkit.getServer();
        this.chunksPerRun = chunksPerRun;
        this.forceLoad = forceLoad;
        this.world = world;

        // Créer une bordure ronde centrée sur 0,0
        this.border = new BorderData(0, 0, radius, radius, true, false);

        // Initialiser l'OrePopulator avec les multiplicateurs du config
        this.orePopulator = new OrePopulator(plugin.getMapGeneratorManager().getOreMultipliers(), plugin.getMapGeneratorManager().getWorldSize() / 2);

        // Charger WorldFileData pour scanner les chunks déjà générés
        this.worldData = WorldFileData.create(world);
        if (worldData == null) {
            this.stop();
            return;
        }

        pendingChunks = new HashMap<>();
        preventUnload = new HashSet<>();

        // Distance de remplissage supplémentaire pour éviter les bords coupés
        int fillDistance = 208;
        this.border.setRadiusX(border.getRadiusX() + fillDistance);
        this.border.setRadiusZ(border.getRadiusZ() + fillDistance);

        this.x = CoordXZ.blockToChunk((int) border.getX());
        this.z = CoordXZ.blockToChunk((int) border.getZ());

        // Calculer le nombre total de chunks à générer
        int chunkWidthX = (int) Math.ceil((double) ((border.getRadiusX() + 16) * 2) / 16);
        int chunkWidthZ = (int) Math.ceil((double) ((border.getRadiusZ() + 16) * 2) / 16);
        int biggerWidth = Math.max(chunkWidthX, chunkWidthZ);
        this.reportTarget = (biggerWidth * biggerWidth) + biggerWidth + 1;

        this.readyToGo = true;

        plugin.getLogger().info("Démarrage de la génération du monde en spirale (rayon: " + radius + " chunks)");
    }

    public void setTaskId(int id) {
        if (id == -1) this.stop();
        this.taskId = id;
    }

    @Override
    public void run() {
        if (pausedForMemory) {
            if (availableMemoryTooLow())
                return;

            pausedForMemory = false;
            readyToGo = true;
            sendMessage("Mémoire disponible suffisante, reprise automatique.");
        }

        if (server == null || !readyToGo || paused)
            return;

        readyToGo = false;
        long loopStartTime = System.currentTimeMillis();

        // Traiter les résultats asynchrones du tick précédent
        int chunksProcessedLastTick = 0;
        Map<CompletableFuture<Chunk>, CoordXZ> newPendingChunks = new HashMap<>();
        Set<CoordXZ> chunksToUnload = new HashSet<>();

        for (CompletableFuture<Chunk> cf : pendingChunks.keySet()) {
            if (cf.isDone()) {
                ++chunksProcessedLastTick;
                CoordXZ xz = pendingChunks.get(cf);
                worldData.chunkExistsNow(xz.x, xz.z);
                chunksToUnload.add(xz);

                // Appliquer le boost des minerais sur ce chunk (synchrone)
                try {
                    Chunk chunk = cf.getNow(null);
                    if (chunk != null && world != null) {
                        // Appel direct - le chunk est déjà chargé
                        orePopulator.populate(world, random, chunk);
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("Erreur lors du boost des minerais: " + e.getMessage());
                }
            } else {
                newPendingChunks.put(cf, pendingChunks.get(cf));
            }
        }
        pendingChunks = newPendingChunks;

        // Vérifier les dépendances de déchargement
        Set<UnloadDependency> newPreventUnload = new HashSet<>();
        for (UnloadDependency dependency : preventUnload) {
            if (worldData.doesChunkExist(dependency.forX, dependency.forZ)) {
                chunksToUnload.add(new CoordXZ(dependency.neededX, dependency.neededZ));
            } else {
                newPreventUnload.add(dependency);
            }
        }
        preventUnload = newPreventUnload;

        // Décharger les chunks qui ne sont plus nécessaires
        for (CoordXZ unload : chunksToUnload) {
            if (!chunkOnUnloadPreventionList(unload.x, unload.z)) {
                world.unloadChunkRequest(unload.x, unload.z);
            }
        }

        // Limiter le nombre de chunks à traiter
        int chunksToProcess = chunksPerRun;
        if (chunksProcessedLastTick > 0 || pendingChunks.size() > 0) {
            int chunksExpectedToGetProcessed = (chunksProcessedLastTick - pendingChunks.size()) / 3 + 3;
            if (chunksExpectedToGetProcessed < chunksToProcess)
                chunksToProcess = chunksExpectedToGetProcessed;
        }

        for (int loop = 0; loop < chunksToProcess; loop++) {
            if (paused || pausedForMemory)
                return;

            long now = System.currentTimeMillis();

            // Rapport de progression toutes les 5 secondes
            if (now > lastReport + 5000)
                reportProgress();

            // Arrêter après 45ms pour ne pas lag le serveur
            if (now > loopStartTime + 45) {
                readyToGo = true;
                return;
            }

            // Skip les chunks en dehors des bordures
            while (!border.insideBorder(CoordXZ.chunkToBlock(x) + 8, CoordXZ.chunkToBlock(z) + 8)) {
                if (!moveToNext())
                    return;
            }
            insideBorder = true;

            if (!forceLoad) {
                // Skip les chunks déjà générés
                int rLoop = 0;
                while (worldData.isChunkFullyGenerated(x, z)) {
                    rLoop++;
                    insideBorder = true;
                    if (!moveToNext())
                        return;

                    if (rLoop > 255) {
                        readyToGo = true;
                        return;
                    }
                }
            }

            // Charger le chunk avec generazioni
            pendingChunks.put(getChunkAsync(world, x, z, true), new CoordXZ(x, z));

            // Charger les chunks voisins pour la population (arbres, etc.)
            int popX = !isZLeg ? x : (x + (isNeg ? -1 : 1));
            int popZ = isZLeg ? z : (z + (!isNeg ? -1 : 1));

            pendingChunks.put(getChunkAsync(world, popX, popZ, false), new CoordXZ(popX, popZ));
            preventUnload.add(new UnloadDependency(popX, popZ, x, z));

            // Charger le chunk précédent dans la spirale
            pendingChunks.put(getChunkAsync(world, lastChunk.x, lastChunk.z, false), new CoordXZ(lastChunk.x, lastChunk.z));
            preventUnload.add(new UnloadDependency(lastChunk.x, lastChunk.z, x, z));

            if (!moveToNext())
                return;
        }

        readyToGo = true;
    }

    /**
     * Déplace la position actuelle d'un chunk dans le pattern en spirale.
     * Retourne false si terminé.
     */
    public boolean moveToNext() {
        if (paused || pausedForMemory)
            return false;

        reportNum++;

        if (current < length)
            current++;
        else {
            current = 0;
            isZLeg ^= true;
            if (isZLeg) {
                isNeg ^= true;
                length++;
            }
        }

        lastChunk.x = x;
        lastChunk.z = z;

        if (isZLeg)
            z += (isNeg) ? -1 : 1;
        else
            x += (isNeg) ? -1 : 1;

        // Vérifier si on a fait un tour complet
        if (isZLeg && isNeg && current == 0) {
            if (!insideBorder) {
                finish();
                return false;
            } else {
                insideBorder = false;
            }
        }
        return true;
    }

    public void finish() {
        this.paused = true;
        reportProgress();
        world.save();
        this.ended = true;
        sendMessage("Génération du monde terminée avec succès !");
        //Notifier WorldLoader que la génération est terminée
        WorldLoader.setGenerating(false);
        this.stop();
    }

    public void cancel() {
        this.stop();
    }

    private void stop() {
        if (server == null)
            return;

        readyToGo = false;
        if (taskId != -1) {
            server.getScheduler().cancelTask(taskId);
        }
        server = null;

        if (preventUnload != null) {
            Set<UnloadDependency> tempPreventUnload = preventUnload;
            preventUnload = null;
            for (UnloadDependency entry : tempPreventUnload) {
                world.unloadChunkRequest(entry.neededX, entry.neededZ);
            }
        }
        world = null;
    }

    public boolean chunkOnUnloadPreventionList(int x, int z) {
        if (preventUnload != null) {
            for (UnloadDependency entry : preventUnload) {
                if (entry.neededX == x && entry.neededZ == z)
                    return true;
            }
        }
        return false;
    }

    public World getWorld() {
        return world;
    }

    private void reportProgress() {
        lastReport = System.currentTimeMillis();
        double perc = getPercentageCompleted();
        if (perc > 100) perc = 100;
        sendMessage(reportNum + " chunks supplémentaires générés (" + (reportTotal + reportNum)
                + " total, ~" + new DecimalFormat("0.0").format(perc) + "%)");
        reportTotal += reportNum;
        reportNum = 0;

        // Sauvegarde périodique toutes les 30 secondes
        if (lastAutosave + (30 * 1000) < lastReport) {
            lastAutosave = lastReport;
            sendMessage("Sauvegarde du monde en cours...");
            world.save();
        }
    }

    private void sendMessage(String text) {
        int availMem = availableMemory();

        Bukkit.getLogger().info("[Fill] " + text + " (mémoire libre: " + availMem + " MB)");

        if (availMem < 200) {
            pausedForMemory = true;
            text = "Mémoire disponible très faible, tâche en pause. Nettoyage en cours...";
            Bukkit.getLogger().info("[Fill] " + text);
            System.gc();
        }
    }

    public String refWorld() {
        return world.getName();
    }

    public double getPercentageCompleted() {
        if (this.ended) {
            return 100;
        }
        return ((double) (reportTotal + reportNum) / (double) reportTarget) * 100;
    }

    /**
     * Charge un chunk de manière asynchrone.
     * Sur Spigot 1.8.8, on utilise une approche sync avec scheduler async
     */
    private CompletableFuture<Chunk> getChunkAsync(World world, int x, int z, boolean gen) {
        CompletableFuture<Chunk> future = new CompletableFuture<>();

        // Sur Spigot 1.8.8, pas de getChunkAtAsync - on utilise une approche sync
        // mais on peut charger plusieurs chunks par tick
        try {
            Chunk chunk = world.getChunkAt(x, z);
            if (chunk != null && gen) {
                // Forcer le chargement
                Bukkit.getScheduler().runTask(plugin, () -> {
                    world.getChunkAt(x, z);
                    future.complete(chunk);
                });
            } else {
                future.complete(chunk);
            }
        } catch (Exception e) {
            future.completeExceptionally(e);
        }

        return future;
    }

    public int availableMemory() {
        return (int) ((rt.maxMemory() - rt.totalMemory() + rt.freeMemory()) / 1048576);
    }

    public boolean availableMemoryTooLow() {
        int fillMemoryTolerance = 500;
        return availableMemory() < fillMemoryTolerance;
    }

    /**
     * Classe interne pour gérer les dépendances de déchargement des chunks.
     */
    private static class UnloadDependency {
        final int neededX;
        final int neededZ;
        final int forX;
        final int forZ;

        UnloadDependency(int neededX, int neededZ, int forX, int forZ) {
            this.neededX = neededX;
            this.neededZ = neededZ;
            this.forX = forX;
            this.forZ = forZ;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof UnloadDependency))
                return false;

            UnloadDependency dep = (UnloadDependency) other;
            return this.neededX == dep.neededX
                    && this.neededZ == dep.neededZ
                    && this.forX == dep.forX
                    && this.forZ == dep.forZ;
        }

        @Override
        public int hashCode() {
            int hash = 7;
            hash = 79 * hash + this.neededX;
            hash = 79 * hash + this.neededZ;
            hash = 79 * hash + this.forX;
            hash = 79 * hash + this.forZ;
            return hash;
        }
    }
}