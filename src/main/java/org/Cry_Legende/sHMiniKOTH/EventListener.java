package org.Cry_Legende.sHMiniKOTH;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Règles de la zone (dégâts, PvP, durabilité) et départ du roi. Ces événements arrivent sur plusieurs fils de
 * région à la fois : seuls des champs volatiles et la zone immuable sont lus.
 */
public final class EventListener implements Listener {

    private final SHMiniKOTH plugin;
    private final KingManager kingManager;
    private final ZoneManager zoneManager;
    // Lus une fois (et à chaque reload) : ces événements (dégâts, durabilité) sont fréquents
    private volatile boolean loseHealth;
    private volatile boolean pvpEnabled;
    private volatile boolean loseDurability;

    public EventListener(SHMiniKOTH plugin, KingManager kingManager, ZoneManager zoneManager) {
        this.plugin = plugin;
        this.kingManager = kingManager;
        this.zoneManager = zoneManager;
        reload(plugin);
    }

    /** Relit la section features de config.yml. */
    void reload(SHMiniKOTH plugin) {
        this.loseHealth = plugin.getConfig().getBoolean("features.lose_health", true);
        this.pvpEnabled = plugin.getConfig().getBoolean("features.pvp", true);
        this.loseDurability = plugin.getConfig().getBoolean("features.lose_durability", true);
    }

    /** Dégâts qui ne viennent pas d'une entité : annulés dans la zone si les joueurs ne perdent pas de vie. */
    @EventHandler(ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (loseHealth || event instanceof EntityDamageByEntityEvent || !(event.getEntity() instanceof Player player)) {
            return;
        }
        if (zoneManager.isInZone(player)) {
            event.setCancelled(true);
        }
    }

    /** Coups entre joueurs dans la zone : annulés sans PvP, sans dégâts si les joueurs ne perdent pas de vie. */
    @EventHandler(ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if ((pvpEnabled && loseHealth) || !(event.getEntity() instanceof Player victim) || !zoneManager.isInZone(victim)) {
            return;
        }
        if (!pvpEnabled) {
            event.setCancelled(true);
        } else {
            event.setDamage(0);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        if (!loseDurability && zoneManager.isInZone(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    /** Le roi qui meurt garde la couronne, même si le serveur le met en spectateur le temps de réapparaître. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        kingManager.died(event.getPlayer());
    }

    /** Le roi parti en se déconnectant lit le total de son règne à son retour. */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        plugin.sendPendingSummary(event.getPlayer());
    }

    /** Le roi qui se déconnecte perd la couronne. */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        kingManager.clear(event.getPlayer());
    }
}
