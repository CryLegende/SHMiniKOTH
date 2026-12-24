package org.Cry_Legende.sHMiniKOTH;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.DoubleAdder;

/**
 * Le roi du spawn. L'état est un objet immuable dans une référence atomique : les placeholders, les écouteurs
 * (fils de région) et le minuteur le lisent et le changent sans verrou, le roi et le début de son règne restent
 * toujours cohérents.
 */
public final class KingManager {

    /** Le roi, le début de son règne (millisecondes), ce que ce règne lui a déjà rapporté, et s'il est en train de réapparaître. */
    record Reign(Player king, long since, DoubleAdder money, AtomicInteger rewards, AtomicBoolean dying) {
        Reign(Player king, long since) {
            this(king, since, new DoubleAdder(), new AtomicInteger(), new AtomicBoolean());
        }
    }

    private final SHMiniKOTH plugin;
    private final AtomicReference<Reign> reign = new AtomicReference<>();

    public KingManager(SHMiniKOTH plugin) {
        this.plugin = plugin;
    }

    public Player getCurrentKing() {
        Reign current = reign.get();
        return current == null ? null : current.king();
    }

    public long getKingStartTime() {
        Reign current = reign.get();
        return current == null ? 0 : current.since();
    }

    /**
     * Peut devenir roi : en ligne, vivant, en survie ou en aventure, et pas en vanish (PremiumVanish, comme
     * SuperVanish et Essentials, pose la métadonnée « vanished »).
     */
    public static boolean eligible(Player player) {
        return player.isOnline() && !player.isDead() && keepsCrown(player.getGameMode(), vanished(player), false);
    }

    /** Le roi en cours garde-t-il la couronne ? Relu à chaque passage du minuteur, qui sait ainsi quand il a réapparu. */
    boolean keepsCrown() {
        Reign current = reign.get();
        if (current == null) {
            return false;
        }
        Player king = current.king();
        GameMode mode = king.getGameMode();
        if (mode != GameMode.SPECTATOR && !king.isDead()) {
            current.dying().set(false);
        }
        return king.isOnline() && keepsCrown(mode, vanished(king), current.dying().get());
    }

    /**
     * En survie ou en aventure, pas en vanish. Un mort peut être mis en spectateur le temps de réapparaître (la mort en
     * spectateur du serveur) : il n'a pas choisi ce mode et garde la couronne.
     */
    static boolean keepsCrown(GameMode mode, boolean vanished, boolean dying) {
        return !vanished && (mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE || dying && mode == GameMode.SPECTATOR);
    }

    /** Un joueur vient de mourir : s'il est roi, il le reste. */
    void died(Player player) {
        Reign current = reign.get();
        if (current != null && current.king().getUniqueId().equals(player.getUniqueId())) {
            current.dying().set(true);
        }
    }

    public static boolean vanished(Player player) {
        for (MetadataValue value : player.getMetadata("vanished")) {
            if (value.asBoolean()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Couronne {@code newKing}. Le nouveau roi est annoncé aux joueurs de la zone ; l'ancien roi, s'il est ailleurs,
     * apprend qui lui a pris sa place.
     *
     * @param worldPlayers les joueurs du monde de la zone
     * @return l'ancien roi, ou null
     */
    public Player crown(Player newKing, Collection<? extends Player> worldPlayers) {
        Reign previous = reign.getAndSet(new Reign(newKing, System.currentTimeMillis()));
        Player oldKing = previous == null ? null : previous.king();
        var announcement = plugin.getMessages().get("new_king", "%player%", newKing.getName());
        for (Player player : worldPlayers) {
            if (plugin.getZoneManager().isInZone(player)) {
                plugin.getMessages().send(player, "new_king", "%player%", newKing.getName());
            }
        }
        if (oldKing != null && oldKing.isOnline() && !plugin.getZoneManager().isInZone(oldKing)) {
            plugin.getMessages().send(oldKing, "king_lost", "%player%", newKing.getName());
        }
        if (previous != null) {
            plugin.reignEnded(previous, false);
        }
        return oldKing;
    }

    /** Une récompense vient d'être donnée au roi : elle entre dans le total de son règne. */
    public void rewarded(Player king, double money) {
        Reign current = reign.get();
        if (current != null && current.king().getUniqueId().equals(king.getUniqueId())) {
            current.money().add(money);
            current.rewards().incrementAndGet();
        }
    }

    /** Arrêt du plugin : le règne en cours se termine, son total est dit au roi. */
    void end() {
        Reign current = reign.getAndSet(null);
        if (current != null) {
            plugin.reignEnded(current, false);
        }
    }

    /** Retire la couronne à {@code player} s'il est roi (déconnexion). */
    public void clear(Player player) {
        Reign current = reign.get();
        if (current != null && current.king().getUniqueId().equals(player.getUniqueId()) && reign.compareAndSet(current, null)) {
            plugin.reignEnded(current, true);
        }
    }

    /** Retire la couronne au roi qui n'y a plus droit et lui dit pourquoi. */
    public void disqualify(Player king) {
        Reign current = reign.get();
        if (current != null && current.king().getUniqueId().equals(king.getUniqueId()) && reign.compareAndSet(current, null)
                && king.isOnline()) {
            plugin.getMessages().send(king, "king_disqualified");
            plugin.reignEnded(current, false);
        }
    }
}
