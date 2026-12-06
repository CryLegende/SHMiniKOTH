package org.Cry_Legende.sHMiniKOTH;

import org.Cry_Legende.sHMiniKOTH.ZoneManager.Pos;
import org.Cry_Legende.sHMiniKOTH.ZoneManager.Zone;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /shminikoth : setpos1, setpos2, setpoint, show, expand, reload et info, chacune avec sa permission. Les sous-commandes qui
 * n'ont pas besoin d'une position (expand, reload, info) marchent depuis la console.
 */
public final class CommandSHMiniKOTH implements TabExecutor {

    private static final String PERMISSION_SETPOS1 = "shminikoth.admin.setpos1";
    private static final String PERMISSION_SETPOS2 = "shminikoth.admin.setpos2";
    private static final String PERMISSION_SETPOINT = "shminikoth.admin.setpoint";
    private static final String PERMISSION_SHOW = "shminikoth.admin.show";
    private static final String PERMISSION_EXPAND = "shminikoth.admin.expand";
    private static final String PERMISSION_RELOAD = "shminikoth.admin.reload";
    private static final String PERMISSION_INFO = "shminikoth.admin.info";

    private final SHMiniKOTH plugin;
    private final ZoneManager zoneManager;
    private final ZoneOutline outline;

    public CommandSHMiniKOTH(SHMiniKOTH plugin, ZoneManager zoneManager, ZoneOutline outline) {
        this.plugin = plugin;
        this.zoneManager = zoneManager;
        this.outline = outline;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        switch (sub) {
            case "setpos1" -> {
                Player player = playerWith(sender, PERMISSION_SETPOS1);
                if (player != null) {
                    Pos pos = zoneManager.setPos1(player.getLocation());
                    player.sendMessage(plugin.getMessages().get("pos1_saved", "%pos%", describe(pos)));
                }
            }
            case "setpos2" -> {
                Player player = playerWith(sender, PERMISSION_SETPOS2);
                if (player != null) {
                    Pos pos = zoneManager.setPos2(player.getLocation());
                    player.sendMessage(plugin.getMessages().get("pos2_saved", "%pos%", describe(pos)));
                }
            }
            case "setpoint" -> {
                Player player = playerWith(sender, PERMISSION_SETPOINT);
                if (player != null) {
                    Pos pos = Pos.of(player.getLocation());
                    plugin.setCapturePoint(pos);
                    player.sendMessage(plugin.getMessages().get("point_saved", "%pos%", describe(pos)));
                }
            }
            case "show" -> {
                Player player = playerWith(sender, PERMISSION_SHOW);
                if (player != null) {
                    show(player, args);
                }
            }
            case "expand" -> {
                if (allowed(sender, PERMISSION_EXPAND)) {
                    expand(sender, args);
                }
            }
            case "reload" -> {
                if (allowed(sender, PERMISSION_RELOAD) && plugin.reload(sender)) {
                    sender.sendMessage(plugin.getMessages().get("reload-done"));
                }
            }
            case "info" -> {
                if (allowed(sender, PERMISSION_INFO)) {
                    info(sender);
                }
            }
            default -> usage(sender);
        }
        return true;
    }

    private boolean allowed(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) {
            return true;
        }
        sender.sendMessage(plugin.getMessages().get("no_permission"));
        return false;
    }

    /** Le joueur qui peut utiliser la sous-commande, ou null après avoir répondu (permission refusée, console). */
    private Player playerWith(CommandSender sender, String permission) {
        if (!allowed(sender, permission)) {
            return null;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getMessages().get("console_not_allowed"));
            return null;
        }
        return player;
    }

    /** Contour de la zone pour l'administrateur, {@code show [secondes]}. */
    private void show(Player player, String[] args) {
        Messages messages = plugin.getMessages();
        Zone zone = zoneManager.zone();
        if (zone == null) {
            player.sendMessage(messages.get("info-no-zone"));
            return;
        }
        if (!player.getWorld().getName().equals(zone.world())) {
            player.sendMessage(messages.get("show-other-world", "%world%", zone.world()));
            return;
        }
        int max = Math.max(1, plugin.getConfig().getInt("show.max-secondes", 120));
        int seconds = plugin.getConfig().getInt("show.secondes", 10);
        if (args.length > 1) {
            try {
                seconds = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                player.sendMessage(messages.get("show-usage"));
                return;
            }
        }
        seconds = Math.max(1, Math.min(max, seconds));
        outline.show(player, zone, seconds);
        player.sendMessage(messages.get("show-started", "%seconds%", String.valueOf(seconds)));
    }

    /** Élargit ou rétrécit la zone de n blocs de chaque côté en x et en z, {@code expand <blocs>}. */
    private void expand(CommandSender sender, String[] args) {
        Messages messages = plugin.getMessages();
        if (!zoneManager.isDefined()) {
            sender.sendMessage(messages.get("info-no-zone"));
            return;
        }
        int blocks;
        try {
            blocks = args.length > 1 ? Integer.parseInt(args[1]) : 0;
        } catch (NumberFormatException e) {
            blocks = 0;
        }
        if (blocks == 0) {
            sender.sendMessage(messages.get("expand-usage"));
            return;
        }
        Zone zone = zoneManager.expand(blocks);
        if (zone == null) {
            sender.sendMessage(messages.get("expand-too-small"));
            return;
        }
        sender.sendMessage(messages.get("expand-done", "%blocks%", String.valueOf(blocks),
                "%pos1%", describe(zone.corner1()), "%pos2%", describe(zone.corner2()),
                "%width%", String.valueOf(zone.width()), "%depth%", String.valueOf(zone.depth())));
    }

    /** Une seule ligne d'usage, limitée aux sous-commandes que l'expéditeur peut utiliser. */
    private void usage(CommandSender sender) {
        List<String> allowed = allowedSubcommands(sender);
        if (allowed.isEmpty()) {
            sender.sendMessage(plugin.getMessages().get("no_permission"));
            return;
        }
        sender.sendMessage(plugin.getMessages().get("usage-list", "%subcommands%", String.join("|", allowed)));
    }

    private List<String> allowedSubcommands(CommandSender sender) {
        List<String> allowed = new ArrayList<>();
        if (sender.hasPermission(PERMISSION_SETPOS1)) allowed.add("setpos1");
        if (sender.hasPermission(PERMISSION_SETPOS2)) allowed.add("setpos2");
        if (sender.hasPermission(PERMISSION_SETPOINT)) allowed.add("setpoint");
        if (sender.hasPermission(PERMISSION_SHOW)) allowed.add("show");
        if (sender.hasPermission(PERMISSION_EXPAND)) allowed.add("expand");
        if (sender.hasPermission(PERMISSION_RELOAD)) allowed.add("reload");
        if (sender.hasPermission(PERMISSION_INFO)) allowed.add("info");
        return allowed;
    }

    /** Zone, règles de prise, roi en cours, prochaine récompense et coût du minuteur. */
    private void info(CommandSender sender) {
        Messages messages = plugin.getMessages();
        sender.sendMessage(messages.get("info-header"));
        Zone zone = zoneManager.zone();
        if (zone != null) {
            String state = Bukkit.getWorld(zone.world()) != null ? messages.raw("info-loaded") : messages.raw("info-not-loaded");
            sender.sendMessage(messages.get("info-zone", "%pos1%", describe(zone.corner1()), "%pos2%", describe(zone.corner2()),
                    "%width%", String.valueOf(zone.width()), "%depth%", String.valueOf(zone.depth())));
            sender.sendMessage(messages.get("info-world", "%world%", zone.world(), "%state%", state));
        } else {
            sender.sendMessage(messages.get("info-no-zone"));
        }
        ThroneTask throne = plugin.getThroneTask();
        Pos point = throne == null ? null : throne.point();
        if (point != null) {
            sender.sendMessage(messages.get("info-point", "%pos%", describe(point),
                    "%ticks%", String.valueOf(plugin.getConfig().getInt("prise.verification-ticks", 5))));
        } else {
            sender.sendMessage(messages.get("info-capture",
                    "%seconds%", String.valueOf(plugin.getConfig().getDouble("prise.secondes", 2)),
                    "%ticks%", String.valueOf(plugin.getConfig().getInt("prise.verification-ticks", 5))));
        }
        if (throne != null && throne.passes() > 0) {
            sender.sendMessage(messages.get("info-pass",
                    "%average%", String.format(Locale.ROOT, "%.1f", throne.averageMicros()),
                    "%max%", String.format(Locale.ROOT, "%.0f", throne.maxMicros()),
                    "%players%", String.valueOf(throne.lastWorldPlayers()),
                    "%inzone%", String.valueOf(throne.lastInZone())));
        }

        Player king = plugin.getKingManager().getCurrentKing();
        if (king == null) {
            sender.sendMessage(messages.get("info-no-king"));
            return;
        }
        long reigning = System.currentTimeMillis() - plugin.getKingManager().getKingStartTime();
        sender.sendMessage(messages.get("info-king", "%king%", king.getName(), "%time%", duration(reigning)));
        int interval = plugin.getConfig().getInt("rewards.interval", 60);
        long remaining = plugin.getLastRewardTimeMillis() + interval * 1000L - System.currentTimeMillis();
        sender.sendMessage(messages.get("info-reward", "%time%", duration(Math.max(0, remaining)), "%interval%", String.valueOf(interval)));
    }

    private static String describe(Pos pos) {
        return pos.x() + ", " + pos.y() + ", " + pos.z();
    }

    private static String duration(long millis) {
        long seconds = millis / 1000;
        return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            completions.addAll(allowedSubcommands(sender));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("show") && sender.hasPermission(PERMISSION_SHOW)) {
            completions.addAll(List.of("10", "30", "60"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("expand") && sender.hasPermission(PERMISSION_EXPAND)) {
            completions.addAll(List.of("1", "-1", "2", "-2"));
        }
        completions.removeIf(name -> !name.toLowerCase(Locale.ROOT).startsWith(typed));
        return completions;
    }
}
