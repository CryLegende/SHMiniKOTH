package org.Cry_Legende.sHMiniKOTH;

import org.Cry_Legende.socle.FichierConfig;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * La zone du roi : un pavé de blocs entiers dans un monde donné par son nom. Le monde reste un nom, car il peut ne
 * pas être encore chargé au démarrage (PhantomWorlds) : il est cherché à chaque usage.
 * <p>
 * La zone lue par les écouteurs (qui tournent sur plusieurs fils de région) est un objet immuable dans un champ
 * volatile : un changement de coin la remplace d'un bloc.
 */
public final class ZoneManager {

    /** Coin de la zone : le bloc, monde donné par son nom. */
    public record Pos(String world, int x, int y, int z) {

        static Pos of(Location loc) {
            return new Pos(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        }

        /** Format de config.yml : monde,x,y,z. */
        String serialize() {
            return world + "," + x + "," + y + "," + z;
        }

        /** Les coordonnées décimales sont arrondies au bloc qui les contient. */
        static Pos parse(String text) {
            if (text == null) {
                return null;
            }
            String[] parts = text.split(",");
            if (parts.length != 4) {
                return null;
            }
            try {
                return new Pos(parts[0].trim(),
                        (int) Math.floor(Double.parseDouble(parts[1].trim())),
                        (int) Math.floor(Double.parseDouble(parts[2].trim())),
                        (int) Math.floor(Double.parseDouble(parts[3].trim())));
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    /** La zone, bornes comprises : de {@code min} à {@code max} blocs. Un joueur y est quand son bloc y est. */
    public record Zone(String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {

        public boolean contains(double x, double y, double z) {
            return x >= minX && x < maxX + 1.0 && z >= minZ && z < maxZ + 1.0 && y >= minY && y < maxY + 1.0;
        }

        public int width() {
            return maxX - minX + 1;
        }

        public int depth() {
            return maxZ - minZ + 1;
        }

        Pos corner1() {
            return new Pos(world, minX, minY, minZ);
        }

        Pos corner2() {
            return new Pos(world, maxX, maxY, maxZ);
        }

        /** Zone élargie de {@code blocks} de chaque côté en x et en z (négatif : rétrécie), ou null si plus rien ne reste. */
        Zone grown(int blocks) {
            if (minX - blocks > maxX + blocks || minZ - blocks > maxZ + blocks) {
                return null;
            }
            return new Zone(world, minX - blocks, minY, minZ - blocks, maxX + blocks, maxY, maxZ + blocks);
        }
    }

    private final SHMiniKOTH plugin;
    private volatile Zone zone;
    private volatile Pos pos1;
    private volatile Pos pos2;

    public ZoneManager(SHMiniKOTH plugin) {
        this.plugin = plugin;
        loadZone();
    }

    /** Relit la zone dans config.yml. */
    public synchronized void loadZone() {
        FileConfiguration config = plugin.getConfig();
        pos1 = Pos.parse(config.getString("zone.pos1"));
        pos2 = Pos.parse(config.getString("zone.pos2"));
        if (pos1 == null || pos2 == null) {
            plugin.getLogger().warning("Zone du roi non définie (zone.pos1 et zone.pos2 : monde,x,y,z).");
        }
        rebuild();
    }

    private void rebuild() {
        Pos a = pos1;
        Pos b = pos2;
        if (a == null || b == null) {
            zone = null;
        } else if (!a.world().equals(b.world())) {
            plugin.getLogger().warning("zone.pos1 et zone.pos2 ne sont pas dans le même monde : zone ignorée.");
            zone = null;
        } else {
            zone = new Zone(a.world(),
                    Math.min(a.x(), b.x()), Math.min(a.y(), b.y()), Math.min(a.z(), b.z()),
                    Math.max(a.x(), b.x()), Math.max(a.y(), b.y()), Math.max(a.z(), b.z()));
        }
    }

    /** La zone en cours, ou null si elle n'est pas définie. */
    public Zone zone() {
        return zone;
    }

    public boolean isInZone(Entity entity) {
        Zone z = zone;
        return z != null && entity.getWorld().getName().equals(z.world()) && z.contains(entity.getX(), entity.getY(), entity.getZ());
    }

    public boolean isInZone(Location loc) {
        Zone z = zone;
        return z != null && loc != null && loc.getWorld() != null && loc.getWorld().getName().equals(z.world())
                && z.contains(loc.getX(), loc.getY(), loc.getZ());
    }

    /** Vrai si les deux coins sont définis dans le même monde. */
    public boolean isDefined() {
        return zone != null;
    }

    public synchronized Pos setPos1(Location loc) {
        pos1 = Pos.of(loc);
        rebuild();
        save();
        return pos1;
    }

    public synchronized Pos setPos2(Location loc) {
        pos2 = Pos.of(loc);
        rebuild();
        save();
        return pos2;
    }

    /**
     * Élargit la zone de {@code blocks} de chaque côté en x et en z (négatif : rétrécit).
     *
     * @return la nouvelle zone, ou null si la zone n'est pas définie ou ne peut pas rétrécir autant
     */
    public synchronized Zone expand(int blocks) {
        Zone current = zone;
        Zone next = current == null ? null : current.grown(blocks);
        if (next == null) {
            return null;
        }
        pos1 = next.corner1();
        pos2 = next.corner2();
        rebuild();
        save();
        return next;
    }

    /** Écrit les deux coins dans config.yml sans toucher au reste du fichier. */
    private void save() {
        Map<String, String> values = new LinkedHashMap<>();
        if (pos1 != null) {
            values.put("pos1", pos1.serialize());
            plugin.getConfig().set("zone.pos1", pos1.serialize());
        }
        if (pos2 != null) {
            values.put("pos2", pos2.serialize());
            plugin.getConfig().set("zone.pos2", pos2.serialize());
        }
        try {
            FichierConfig.ecrireValeurs(plugin, "config.yml", "zone", values);
        } catch (IOException e) {
            plugin.getLogger().warning("config.yml : zone non enregistrée (" + e.getMessage() + ")");
        }
    }

    /** Centre de la zone, ou null si elle n'est pas définie ou si son monde n'est pas chargé. */
    public Location getCenterLocation() {
        Zone z = zone;
        World world = z == null ? null : Bukkit.getWorld(z.world());
        if (world == null) {
            return null;
        }
        return new Location(world, (z.minX() + z.maxX() + 1) / 2.0, (z.minY() + z.maxY() + 1) / 2.0, (z.minZ() + z.maxZ() + 1) / 2.0);
    }
}
