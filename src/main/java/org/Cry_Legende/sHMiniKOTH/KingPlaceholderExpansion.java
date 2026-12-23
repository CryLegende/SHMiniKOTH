package org.Cry_Legende.sHMiniKOTH;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Locale;

/** %shminikoth_king%, %shminikoth_isking% (oui/non), %shminikoth_time% et %shminikoth_reward_countdown%. Appelée depuis n'importe quel fil. */
public final class KingPlaceholderExpansion extends PlaceholderExpansion {

    private final SHMiniKOTH plugin;
    private final KingManager kingManager;

    public KingPlaceholderExpansion(SHMiniKOTH plugin, KingManager kingManager) {
        this.plugin = plugin;
        this.kingManager = kingManager;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String getIdentifier() {
        return "shminikoth";
    }

    @Override
    public String getAuthor() {
        return "Cry_Legende";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public String onPlaceholderRequest(Player player, String identifier) {
        FileConfiguration config = plugin.getConfig();
        Player king = kingManager.getCurrentKing();
        return switch (identifier.toLowerCase(Locale.ROOT)) {
            case "king" -> king != null ? king.getName() : config.getString("placeholder.default_king", "Aucun");
            case "isking" -> player != null && king != null && king.getUniqueId().equals(player.getUniqueId()) ? "oui" : "non";
            case "time" -> formatDuration(king != null ? System.currentTimeMillis() - kingManager.getKingStartTime() : 0,
                    config.getString("placeholder.time_format", "HH:mm:ss"));
            case "reward_countdown" -> {
                if (king == null) {
                    yield config.getString("placeholder.default_reward_countdown", "N/A");
                }
                long remaining = plugin.getLastRewardTimeMillis() + config.getInt("rewards.interval", 60) * 1000L - System.currentTimeMillis();
                yield formatDuration(remaining, config.getString("placeholder.reward_countdown_format", "mm:ss"));
            }
            default -> null;
        };
    }

    private static String formatDuration(long millis, String format) {
        long totalSeconds = Math.max(0, millis) / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        return format
                .replace("HH", String.format("%02d", hours))
                .replace("H", String.valueOf(hours))
                .replace("mm", String.format("%02d", minutes))
                .replace("m", String.valueOf(minutes))
                .replace("ss", String.format("%02d", seconds))
                .replace("s", String.valueOf(seconds));
    }
}
