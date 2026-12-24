package org.Cry_Legende.sHMiniKOTH;

import net.kyori.adventure.text.Component;
import net.milkbowl.vault.economy.Economy;
import org.Cry_Legende.socle.FichierConfig;
import org.Cry_Legende.socle.Socle;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SHMiniKOTH extends JavaPlugin {

    private KingManager kingManager;
    private ZoneManager zoneManager;
    private ZoneOutline zoneOutline;
    private volatile ThroneTask throneTask;
    private BukkitTask throneBukkitTask;
    private BukkitTask rewardTask;
    private BukkitTask countdownSoundTask;
    private BukkitTask reignTask;
    private volatile long lastRewardTimeMillis;
    private KingPlaceholderExpansion expansion;
    private Messages messages;
    private EventListener eventListener;
    private boolean missingEconomyWarned;
    // Récapitulatif d'un roi parti en se déconnectant, lu à son retour (perdu au redémarrage)
    private final Map<UUID, Component> pendingSummaries = new ConcurrentHashMap<>();
    // config.yml, complété par les options nouvelles du jar ; remplacé d'un bloc par /shminikoth reload
    private volatile YamlConfiguration config;

    // Sections propres au serveur : jamais complétées par les exemples du jar
    private static final String[] CONTENT = {"rewards.commands", "reign.commands"};

    /** Fichier de SHLogs où sont écrites les récompenses du roi. */
    private static final String LOG_FILE = "recompenses";

    @Override
    public void onEnable() {
        Socle.demarrer(this);
        // Les options nouvelles du jar sont ajoutées aux fichiers du serveur ; un fichier illisible n'est pas touché
        try {
            config = FichierConfig.charger(this, "config.yml", CONTENT);
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("config.yml illisible, valeurs du jar utilisées : " + e.getMessage());
            config = new YamlConfiguration();
            config.setDefaults(jarFile("config.yml"));
        }
        YamlConfiguration texts;
        try {
            texts = FichierConfig.charger(this, "messages.yml");
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("messages.yml illisible, textes du jar utilisés : " + e.getMessage());
            texts = jarFile("messages.yml");
        }
        messages = new Messages(texts);
        kingManager = new KingManager(this);
        zoneManager = new ZoneManager(this);
        zoneOutline = new ZoneOutline(this);

        eventListener = new EventListener(this, kingManager, zoneManager);
        getServer().getPluginManager().registerEvents(eventListener, this);
        CommandSHMiniKOTH command = new CommandSHMiniKOTH(this, zoneManager, zoneOutline);
        PluginCommand shminikoth = getCommand("shminikoth");
        shminikoth.setExecutor(command);
        shminikoth.setTabCompleter(command);

        startTasks();

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            expansion = new KingPlaceholderExpansion(this, kingManager);
            expansion.register();
        } else {
            getLogger().warning("PlaceholderAPI non trouvé. Les placeholders ne fonctionneront pas.");
        }
    }

    @Override
    public void onDisable() {
        cancelTasks();
        if (kingManager != null) {
            kingManager.end();
        }
        if (zoneOutline != null) {
            zoneOutline.stopAll();
        }
        // L'expansion persiste chez PlaceholderAPI : on la retire pour ne pas garder l'ancienne instance du plugin
        if (expansion != null) {
            expansion.unregister();
            expansion = null;
        }
    }

    private void startTasks() {
        startThroneTask();
        startRewardTask();
        startCountdownSoundTask();
        startReignTask();
    }

    private void cancelTasks() {
        for (BukkitTask task : new BukkitTask[]{throneBukkitTask, rewardTask, countdownSoundTask, reignTask}) {
            if (task != null) {
                task.cancel();
            }
        }
        throneBukkitTask = null;
        throneTask = null;
        rewardTask = null;
        countdownSoundTask = null;
        reignTask = null;
    }

    /**
     * Relit config.yml et messages.yml, puis réapplique ce qui en dépend : zone, règles de la zone et les tâches
     * (prise de la couronne, récompense, son du décompte, règne). Si l'un des fichiers est invalide, rien n'est
     * appliqué : l'ancienne configuration reste en place et l'expéditeur reçoit le fichier et l'erreur. Le roi en
     * cours n'est pas touché ; le décompte de la prochaine récompense repart de zéro.
     *
     * @return vrai si tout a été rechargé
     */
    public boolean reload(CommandSender sender) {
        YamlConfiguration newMessages = parse(sender, "messages.yml");
        YamlConfiguration newConfig = parse(sender, "config.yml", CONTENT);
        if (newMessages == null || newConfig == null) {
            return false;
        }
        config = newConfig;
        messages.apply(newMessages);
        zoneManager.loadZone();
        eventListener.reload(this);
        cancelTasks();
        startTasks();
        return true;
    }

    private YamlConfiguration parse(CommandSender sender, String name, String... content) {
        try {
            return FichierConfig.charger(this, name, content);
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("Rechargement annulé, " + name + " est invalide : " + e.getMessage());
            String text = String.valueOf(e.getMessage()).strip();
            if (text.startsWith(name + " : ")) {
                text = text.substring(name.length() + 3);
            }
            int end = text.indexOf('\n');
            String error = end < 0 ? text : text.substring(0, end).strip();
            messages.send(sender, "reload-failed",
                    "%file%", name, "%error%", error.length() > 160 ? error.substring(0, 160) + "..." : error);
            return null;
        }
    }

    private YamlConfiguration jarFile(String name) {
        try (InputStream in = getResource(name)) {
            if (in != null) {
                return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            getLogger().warning(name + " du jar illisible : " + e.getMessage());
        }
        return new YamlConfiguration();
    }

    /** config.yml du serveur lu par {@link FichierConfig} (valeurs du jar pour les options absentes). */
    @Override
    public FileConfiguration getConfig() {
        return config;
    }

    public KingManager getKingManager() {
        return kingManager;
    }

    public ZoneManager getZoneManager() {
        return zoneManager;
    }

    public Messages getMessages() {
        return messages;
    }

    /** Dernier passage de la récompense, avec ou sans roi. */
    public long getLastRewardTimeMillis() {
        return lastRewardTimeMillis;
    }

    /** Le trône en cours (coût mesuré de ses passages), ou null quand le plugin s'arrête. */
    ThroneTask getThroneTask() {
        return throneTask;
    }

    /**
     * Pose le point de prise ({@code prise.point}) sur ce bloc, l'écrit dans config.yml sans toucher au reste du fichier et
     * relance le seul minuteur de la prise (le roi, les récompenses et leur décompte ne bougent pas).
     */
    void setCapturePoint(ZoneManager.Pos pos) {
        getConfig().set("prise.point", pos.serialize());
        try {
            FichierConfig.ecrireValeurs(this, "config.yml", "prise", Map.of("point", '"' + pos.serialize() + '"'));
        } catch (IOException e) {
            getLogger().warning("config.yml : point de prise non enregistré (" + e.getMessage() + ")");
        }
        if (throneBukkitTask != null) {
            throneBukkitTask.cancel();
        }
        startThroneTask();
    }

    /** Le minuteur de la prise de couronne : un passage tous les {@code prise.verification-ticks} ticks. */
    private void startThroneTask() {
        int ticks = Math.max(1, Math.min(100, getConfig().getInt("prise.verification-ticks", 5)));
        throneTask = new ThroneTask(this);
        throneBukkitTask = Bukkit.getScheduler().runTaskTimer(this, throneTask, ticks, ticks);
    }

    private void startRewardTask() {
        int intervalSeconds = getConfig().getInt("rewards.interval", 60);
        int intervalTicks = Math.max(1, intervalSeconds) * 20;
        this.lastRewardTimeMillis = System.currentTimeMillis();

        rewardTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            // Noté à chaque passage, même sans roi : un roi couronné ensuite voit le temps qui le sépare du suivant
            this.lastRewardTimeMillis = System.currentTimeMillis();
            Player king = kingManager.getCurrentKing();
            if (king != null) {
                boolean paid = payMoney(king);
                boolean given = paid;
                for (String cmd : getConfig().getStringList("rewards.commands")) {
                    if (Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("%player%", king.getName()))) {
                        given = true;
                    }
                }
                if (given) {
                    kingManager.rewarded(king, paid ? getConfig().getDouble("rewards.money", 0) : 0);
                    ActionLog.write(this, LOG_FILE, getConfig()
                            .getString("rewards.log_format", "%player% -> récompense du roi du spawn")
                            .replace("%player%", king.getName()));
                }
            }
        }, intervalTicks, intervalTicks);
    }

    /**
     * Fin d'un règne : le roi lit sa durée et le total touché. Rien à dire quand le règne n'a rien rapporté en SHCoins.
     * {@code leaving} : il se déconnecte, il le lira à son retour.
     */
    void reignEnded(KingManager.Reign reign, boolean leaving) {
        double money = reign.money().sum();
        if (money <= 0 || messages.raw("reign-summary").isEmpty()) {
            return;
        }
        Component summary = messages.get("reign-summary",
                "%duration%", ReignSummary.duration(System.currentTimeMillis() - reign.since()),
                "%money%", ReignSummary.money(money),
                "%rewards%", String.valueOf(reign.rewards().get()));
        if (leaving) {
            pendingSummaries.put(reign.king().getUniqueId(), summary);
        } else if (reign.king().isOnline()) {
            reign.king().sendMessage(summary);
        }
    }

    /** À la connexion : le récapitulatif laissé par un règne coupé par la déconnexion. */
    void sendPendingSummary(Player player) {
        Component summary = pendingSummaries.remove(player.getUniqueId());
        if (summary != null) {
            Bukkit.getScheduler().runTaskLater(this, () -> player.sendMessage(summary), 60L);
        }
    }

    /**
     * rewards.money versé par Vault, sans passer par une commande console (une par minute tant qu'il y a un roi).
     * true si quelque chose a été versé.
     */
    private boolean payMoney(Player king) {
        double money = getConfig().getDouble("rewards.money", 0);
        if (money <= 0) {
            return false;
        }
        RegisteredServiceProvider<Economy> provider = Bukkit.getPluginManager().isPluginEnabled("Vault")
                ? Bukkit.getServicesManager().getRegistration(Economy.class) : null;
        if (provider == null) {
            if (!missingEconomyWarned) {
                missingEconomyWarned = true;
                getLogger().warning("rewards.money vaut " + money + " mais aucune économie Vault n'est disponible : rien n'est versé.");
            }
            return false;
        }
        return provider.getProvider().depositPlayer(king, money).transactionSuccess();
    }

    /**
     * Commandes console exécutées à chaque seconde de règne (section {@code reign}), par exemple pour compter
     * les secondes du mini-tournoi « Roi du spawn ». Avec {@code require-in-zone}, une seconde ne compte que si
     * le roi est dans la zone : il garde la couronne en partant, pas le compteur.
     */
    private void startReignTask() {
        List<String> commands = getConfig().getStringList("reign.commands");
        if (commands.isEmpty()) {
            return;
        }
        boolean requireInZone = getConfig().getBoolean("reign.require-in-zone", true);
        reignTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            Player king = kingManager.getCurrentKing();
            if (king == null || !king.isOnline()) {
                return;
            }
            if (requireInZone && !zoneManager.isInZone(king)) {
                return;
            }
            for (String cmd : commands) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("%player%", king.getName()));
            }
        }, 20L, 20L);
    }

    /** Joue un son au centre de la zone pendant les dernières secondes avant la récompense. */
    private void startCountdownSoundTask() {
        if (!getConfig().getBoolean("rewards.countdown_sound.enabled", false)) {
            return;
        }
        // Son lu une fois : un nom invalide était signalé à chaque seconde du compte à rebours
        Son sound = Son.lire(getConfig().getConfigurationSection("rewards.countdown_sound"), getLogger(), "rewards.countdown_sound");
        if (sound == null) {
            return; // Son vide, none ou inconnu : compte à rebours sans son
        }
        long intervalMillis = getConfig().getInt("rewards.interval", 60) * 1000L;
        int triggerSeconds = getConfig().getInt("rewards.countdown_sound.seconds_trigger", 3);

        countdownSoundTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (kingManager.getCurrentKing() == null) {
                return;
            }
            long remainingSeconds = (lastRewardTimeMillis + intervalMillis - System.currentTimeMillis()) / 1000;
            if (remainingSeconds <= triggerSeconds && remainingSeconds > 0) {
                Location center = zoneManager.getCenterLocation();
                if (center != null) {
                    // Les joueurs proches l'entendent selon la distance d'audition du son
                    sound.jouer(center);
                }
            }
        }, 0L, 20L);
    }
}
