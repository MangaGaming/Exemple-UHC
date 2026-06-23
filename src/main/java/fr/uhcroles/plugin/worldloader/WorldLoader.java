package fr.uhcroles.plugin.worldloader;

import fr.uhcroles.plugin.Main;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;

/**
 * Point d'entrée principal pour la génération de terrain en spirale.
 * Fournit une API simple pour démarrer et suivre la génération du monde.
 */
public class WorldLoader {

    private static WorldFillTask currentTask = null;
    private static boolean isGenerating = false;

    private final Main plugin;

    public WorldLoader(Main plugin) {
        this.plugin = plugin;
    }

    /**
     * Démarre la génération pré-générée d'un monde en pattern spirale.
     *
     * @param world Le monde à générer
     * @param radius Le rayon de génération en chunks (ex: 500 pour une bordure de 8000 blocs)
     * @param chunksPerRun Nombre de chunks à générer par tick (2-5 recommandé)
     * @param forceLoad Forcer le chargement même si le chunk existe
     */
    public void startGeneration(World world, int radius, int chunksPerRun, boolean forceLoad) {
        if (isGenerating) {
            plugin.getLogger().warning("Une génération est déjà en cours !");
            return;
        }

        if (world == null) {
            plugin.getLogger().warning("Monde nul, impossible de démarrer la génération");
            return;
        }

        isGenerating = true;
        currentTask = new WorldFillTask(plugin, world, chunksPerRun, forceLoad, radius);

        // Démarrer la tâche répétitive (tous les ticks = 1L)
        int taskId = Bukkit.getScheduler().runTaskTimer(plugin, currentTask, 20L, 1L).getTaskId();
        currentTask.setTaskId(taskId);

        plugin.getLogger().info("Lancement de la génération en spirale pour le monde: " + world.getName());
        plugin.getLogger().info("Rayon: " + radius + " chunks, Chunks/tick: " + chunksPerRun);
    }

    /**
     * Arrête la génération en cours.
     */
    public void stopGeneration() {
        if (currentTask != null) {
            currentTask.cancel();
            currentTask = null;
        }
        isGenerating = false;
        plugin.getLogger().info("Génération arrêtée.");
    }

    /**
     * Vérifie si une génération est en cours.
     */
    public boolean isGenerating() {
        return isGenerating;
    }

    /**
     * Définit l'état de génération (utilisé par WorldFillTask pour notifier la fin).
     */
    public static void setGenerating(boolean generating) {
        isGenerating = generating;
    }

    /**
     * Obtient le pourcentage de génération complété.
     */
    public double getProgressPercentage() {
        if (currentTask == null)
            return 0;
        return currentTask.getPercentageCompleted();
    }

    /**
     * Obtient le monde en cours de génération.
     */
    public World getGeneratingWorld() {
        if (currentTask == null)
            return null;
        return currentTask.getWorld();
    }

    /**
     * Force une génération complète et synchrone (à utiliser avec précaution).
     * Utile pour forcer la régénération d'un monde existant.
     *
     * @param world Le monde à régénérer
     * @param radius Rayon en chunks
     * @param callback Callback appelé après chaque % de progression
     */
    public void forceRegenerate(World world, int radius, GenerationCallback callback) {
        if (world == null) return;

        // Sauvegarder et décharger tous les chunks d'abord
        world.save();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                // Supprimer les fichiers de région existants
                File regionFolder = new File(world.getWorldFolder(), "region");
                if (regionFolder.exists()) {
                    deleteDirectory(regionFolder);
                }

                // Recréer le monde avec WorldCreator
                Bukkit.getScheduler().runTask(plugin, () -> {
                    try {
                        File worldFolder = new File(Bukkit.getWorldContainer(), world.getName());
                        if (worldFolder.exists()) {
                            deleteDirectory(worldFolder);
                        }

                        // Créer un nouveau monde avec WorldCreator
                        org.bukkit.WorldCreator creator = new org.bukkit.WorldCreator(world.getName());
                        creator.environment(world.getEnvironment());
                        World newWorld = Bukkit.createWorld(creator);

                        if (newWorld != null) {
                            // Démarrer la nouvelle génération
                            startGeneration(newWorld, radius, 3, false);
                        }

                        if (callback != null) {
                            callback.onComplete(newWorld != null);
                        }
                    } catch (Exception e) {
                        plugin.getLogger().severe("Erreur lors de la recréation du monde: " + e.getMessage());
                        if (callback != null) {
                            callback.onComplete(false);
                        }
                    }
                });
            } catch (Exception e) {
                plugin.getLogger().severe("Erreur lors de la régénération: " + e.getMessage());
                if (callback != null) {
                    Bukkit.getScheduler().runTask(plugin, () -> callback.onComplete(false));
                }
            }
        });
    }

    private boolean deleteDirectory(File dir) {
        if (dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File file : files) {
                    deleteDirectory(file);
                }
            }
            return dir.delete();
        } else {
            return dir.delete();
        }
    }

    /**
     * Callback pour la génération asynchrone.
     */
    public interface GenerationCallback {
        void onComplete(boolean success);
    }
}