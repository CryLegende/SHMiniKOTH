package org.Cry_Legende.sHMiniKOTH;

import org.Cry_Legende.sHMiniKOTH.ZoneManager.Zone;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Contour de la zone en particules, vu par l'administrateur qui l'a demandé et par personne d'autre. */
final class ZoneOutline {

    /** Ticks entre deux envois : les particules durent plus longtemps que cela. */
    private static final int PERIOD_TICKS = 10;

    /** Distance entre deux particules sur une arête. */
    private static final double STEP = 0.5;

    private final SHMiniKOTH plugin;
    private final Map<UUID, BukkitTask> tasks = new ConcurrentHashMap<>();

    ZoneOutline(SHMiniKOTH plugin) {
        this.plugin = plugin;
    }

    /** Affiche le contour de {@code zone} à {@code admin} pendant {@code seconds} secondes (remplace l'affichage en cours). */
    void show(Player admin, Zone zone, int seconds) {
        stop(admin);
        Particle.DustOptions dust = new Particle.DustOptions(color(), 1.6f);
        int[] remainingPasses = {Math.max(1, seconds * 20 / PERIOD_TICKS)};
        BukkitTask[] self = new BukkitTask[1];
        self[0] = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (!admin.isOnline() || --remainingPasses[0] < 0) {
                self[0].cancel();
                tasks.remove(admin.getUniqueId(), self[0]);
                return;
            }
            draw(admin, zone, dust);
        }, 0L, PERIOD_TICKS);
        tasks.put(admin.getUniqueId(), self[0]);
    }

    void stop(Player admin) {
        BukkitTask task = tasks.remove(admin.getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    void stopAll() {
        tasks.values().forEach(BukkitTask::cancel);
        tasks.clear();
    }

    private Color color() {
        String hex = plugin.getConfig().getString("show.couleur", "#55FF55").trim();
        try {
            return Color.fromRGB(Integer.parseInt(hex.startsWith("#") ? hex.substring(1) : hex, 16));
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("config.yml show.couleur : « " + hex + " » n'est pas une couleur hexadécimale (#RRGGBB).");
            return Color.LIME;
        }
    }

    /** Les douze arêtes du pavé, un point tous les demi-blocs. */
    private static void draw(Player admin, Zone zone, Particle.DustOptions dust) {
        double x0 = zone.minX();
        double x1 = zone.maxX() + 1.0;
        double y0 = zone.minY();
        double y1 = zone.maxY() + 1.0;
        double z0 = zone.minZ();
        double z1 = zone.maxZ() + 1.0;
        for (double x = x0; x <= x1; x += STEP) {
            point(admin, x, y0, z0, dust);
            point(admin, x, y0, z1, dust);
            point(admin, x, y1, z0, dust);
            point(admin, x, y1, z1, dust);
        }
        for (double z = z0 + STEP; z < z1; z += STEP) {
            point(admin, x0, y0, z, dust);
            point(admin, x1, y0, z, dust);
            point(admin, x0, y1, z, dust);
            point(admin, x1, y1, z, dust);
        }
        for (double y = y0 + STEP; y < y1; y += STEP) {
            point(admin, x0, y, z0, dust);
            point(admin, x1, y, z0, dust);
            point(admin, x0, y, z1, dust);
            point(admin, x1, y, z1, dust);
        }
    }

    private static void point(Player admin, double x, double y, double z, Particle.DustOptions dust) {
        admin.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, dust);
    }
}
