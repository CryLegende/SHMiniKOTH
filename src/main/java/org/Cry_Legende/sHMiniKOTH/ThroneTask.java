package org.Cry_Legende.sHMiniKOTH;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHMiniKOTH.ZoneManager.Zone;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Le trône : l'unique minuteur du plugin pour la prise de la couronne, sur le fil principal. À chaque passage il
 * ne regarde que les joueurs du monde de la zone (rien du tout quand ce monde est vide) :
 * <ul>
 *   <li>le roi qui n'a plus droit à la couronne (vanish, créatif, spectateur, déconnexion) la perd, pas celui qui meurt ;</li>
 *   <li>un joueur éligible qui reste {@code prise.secondes} d'affilée dans la zone sans être roi devient roi, même si
 *   le roi est dans la zone. Plusieurs prétendants : le premier arrivé passe d'abord, puis les autres repartent de
 *   zéro contre le nouveau roi ;</li>
 *   <li>le prétendant voit la progression de sa prise dans la barre d'action, le roi qu'on détrône aussi.</li>
 * </ul>
 * Avec {@code prise.point} (un seul bloc, celui de la plaque du trône), la prise est immédiate : le joueur éligible qui
 * monte sur ce bloc devient roi, même si le roi y est ; il faut en descendre puis y remonter pour reprendre la
 * couronne. La zone ne sert alors qu'aux règles (combat, vie, durabilité) et au compte du règne.
 * <p>
 * L'état des prétendants n'est touché que par ce minuteur : une instance neuve est créée à chaque rechargement.
 */
final class ThroneTask implements Runnable {

    /** Un joueur en train de prendre le trône. */
    private static final class Claim {
        final Player player;
        /** Instant d'arrivée (ordre de passage entre prétendants). */
        final long arrival;
        /** Début du temps de prise : l'arrivée, ou le dernier changement de roi. */
        long start;
        long generation;

        Claim(Player player, long now) {
            this.player = player;
            this.arrival = now;
            this.start = now;
        }
    }

    private final KingManager kings;
    private final ZoneManager zones;
    private final Messages messages;
    private final long captureNanos;
    private final int segments;
    private final String[] full;
    private final String[] empty;
    private final Component[] claimantBars;
    private final Component doneBar;
    // Barres « on vous détrône » déjà construites, par nom de prétendant : la même instance sert à chaque passage
    private final Map<String, Component[]> kingBars = new HashMap<>();
    private final Son crownSound;
    private final Son lossSound;

    private final Map<UUID, Claim> claims = new HashMap<>();
    /** Point de prise (le bloc de la plaque), ou null : prise par la zone. */
    private final ZoneManager.Pos point;
    /** Joueurs sur le point au passage précédent, et à celui-ci (échangés à chaque passage). */
    private Set<UUID> onPointBefore = new HashSet<>();
    private Set<UUID> onPointNow = new HashSet<>();
    private long generation;
    private Player kingBarTarget;

    private volatile long passes;
    private volatile long totalNanos;
    private volatile long maxNanos;
    private volatile int lastWorldPlayers;
    private volatile int lastInZone;

    ThroneTask(SHMiniKOTH plugin) {
        this.kings = plugin.getKingManager();
        this.zones = plugin.getZoneManager();
        this.messages = plugin.getMessages();
        FileConfiguration config = plugin.getConfig();
        this.captureNanos = (long) (Math.max(0, config.getDouble("prise.secondes", 2)) * 1_000_000_000L);
        this.segments = Math.max(1, config.getInt("prise.barre-longueur", 10));
        String segment = messages.raw("bar-segment");
        this.full = new String[segments + 1];
        this.empty = new String[segments + 1];
        this.claimantBars = new Component[segments + 1];
        for (int filled = 0; filled <= segments; filled++) {
            full[filled] = segment.repeat(filled);
            empty[filled] = segment.repeat(segments - filled);
            claimantBars[filled] = messages.get("capture-claimant", "%full%", full[filled], "%empty%", empty[filled],
                    "%percent%", String.valueOf(filled * 100 / segments));
        }
        this.doneBar = messages.get("capture-done");
        this.crownSound = Son.lire(config.getConfigurationSection("prise.son-roi"), plugin.getLogger(), "prise.son-roi");
        this.lossSound = Son.lire(config.getConfigurationSection("prise.son-perte"), plugin.getLogger(), "prise.son-perte");
        String pointText = config.getString("prise.point", "");
        this.point = pointText == null || pointText.isBlank() ? null : ZoneManager.Pos.parse(pointText);
        if (pointText != null && !pointText.isBlank() && this.point == null) {
            plugin.getLogger().warning("prise.point illisible (« " + pointText + " », format monde,x,y,z) : prise par la zone.");
        }
    }

    /** Le point de prise, ou null quand la couronne se prend dans la zone. */
    ZoneManager.Pos point() {
        return point;
    }

    @Override
    public void run() {
        long begin = System.nanoTime();
        pass(begin);
        long cost = System.nanoTime() - begin;
        passes++;
        totalNanos += cost;
        if (cost > maxNanos) {
            maxNanos = cost;
        }
    }

    private void pass(long now) {
        Player king = kings.getCurrentKing();
        if (king != null && !kings.keepsCrown()) {
            kings.disqualify(king);
            king = null;
        }

        if (point != null) {
            pointPass(king);
            return;
        }

        Zone zone = zones.zone();
        World world = zone == null ? null : Bukkit.getWorld(zone.world());
        List<Player> players = world == null ? List.of() : world.getPlayers();
        lastWorldPlayers = players.size();
        if (players.isEmpty()) {
            lastInZone = 0;
            if (!claims.isEmpty()) {
                claims.clear();
            }
            clearKingBar(null);
            return;
        }

        long gen = ++generation;
        int inZone = 0;
        Claim winner = null;
        Claim leader = null;
        long leaderElapsed = -1;
        for (Player player : players) {
            if (!zone.contains(player.getX(), player.getY(), player.getZ())) {
                continue;
            }
            inZone++;
            if ((king != null && king.getUniqueId().equals(player.getUniqueId())) || !KingManager.eligible(player)) {
                continue;
            }
            Claim claim = claims.get(player.getUniqueId());
            if (claim == null) {
                claim = new Claim(player, now);
                claims.put(player.getUniqueId(), claim);
            }
            claim.generation = gen;
            long elapsed = now - claim.start;
            if (elapsed >= captureNanos) {
                if (winner == null || claim.arrival < winner.arrival) {
                    winner = claim;
                }
                continue;
            }
            int filled = (int) (elapsed * segments / captureNanos);
            player.sendActionBar(claimantBars[filled]);
            if (elapsed > leaderElapsed) {
                leader = claim;
                leaderElapsed = elapsed;
            }
        }
        lastInZone = inZone;

        if (winner != null) {
            crown(winner, players, now);
            clearKingBar(null);
        } else if (king != null && leader != null) {
            int filled = (int) (leaderElapsed * segments / captureNanos);
            king.sendActionBar(kingBar(leader.player.getName(), filled));
            clearKingBar(king);
            kingBarTarget = king;
        } else {
            clearKingBar(null);
        }

        for (Iterator<Claim> it = claims.values().iterator(); it.hasNext(); ) {
            Claim claim = it.next();
            if (claim.generation != gen) {
                it.remove();
                if (claim.player.isOnline()) {
                    claim.player.sendActionBar(Component.empty());
                }
            }
        }
    }

    /** Prise par le point : le premier joueur éligible qui vient de monter sur le bloc devient roi. */
    private void pointPass(Player king) {
        World world = Bukkit.getWorld(point.world());
        List<Player> players = world == null ? List.of() : world.getPlayers();
        lastWorldPlayers = players.size();
        onPointNow.clear();
        Player newcomer = null;
        for (Player player : players) {
            if (Location.locToBlock(player.getX()) != point.x() || Location.locToBlock(player.getZ()) != point.z()
                    || Location.locToBlock(player.getY()) != point.y() || !KingManager.eligible(player)) {
                continue;
            }
            UUID id = player.getUniqueId();
            onPointNow.add(id);
            if (newcomer == null && !onPointBefore.contains(id) && (king == null || !king.getUniqueId().equals(id))) {
                newcomer = player;
            }
        }
        lastInZone = onPointNow.size();
        Set<UUID> swap = onPointBefore;
        onPointBefore = onPointNow;
        onPointNow = swap;
        if (newcomer != null) {
            crownPlayer(newcomer, players);
        }
    }

    private Component kingBar(String claimant, int filled) {
        if (kingBars.size() > 64) {
            kingBars.clear();
        }
        Component[] bars = kingBars.computeIfAbsent(claimant, name -> new Component[segments + 1]);
        if (bars[filled] == null) {
            bars[filled] = messages.get("capture-king", "%player%", claimant, "%full%", full[filled],
                    "%empty%", empty[filled], "%percent%", String.valueOf(filled * 100 / segments));
        }
        return bars[filled];
    }

    private void crown(Claim winner, List<Player> players, long now) {
        claims.remove(winner.player.getUniqueId());
        for (Claim claim : claims.values()) {
            claim.start = now;
        }
        crownPlayer(winner.player, players);
    }

    private void crownPlayer(Player player, List<Player> players) {
        Player oldKing = kings.crown(player, players);
        player.sendActionBar(doneBar);
        if (crownSound != null) {
            crownSound.jouer(player);
        }
        if (oldKing != null && oldKing.isOnline() && lossSound != null) {
            lossSound.jouer(oldKing);
        }
    }

    /** Efface la barre « on vous détrône » du roi précédent, sauf s'il est toujours celui à qui elle s'adresse. */
    private void clearKingBar(Player keep) {
        Player previous = kingBarTarget;
        if (previous != null && previous != keep) {
            if (previous.isOnline()) {
                previous.sendActionBar(Component.empty());
            }
            kingBarTarget = null;
        }
    }

    long passes() {
        return passes;
    }

    /** Coût moyen d'un passage, en microsecondes. */
    double averageMicros() {
        long count = passes;
        return count == 0 ? 0 : totalNanos / 1000.0 / count;
    }

    double maxMicros() {
        return maxNanos / 1000.0;
    }

    int lastWorldPlayers() {
        return lastWorldPlayers;
    }

    int lastInZone() {
        return lastInZone;
    }
}
