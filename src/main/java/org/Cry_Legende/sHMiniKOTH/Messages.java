package org.Cry_Legende.sHMiniKOTH;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.socle.Couleurs;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;

/** Textes envoyés aux joueurs, lus dans messages.yml (texte du jar pour une clé absente du fichier du serveur). */
public final class Messages {

    private volatile FileConfiguration config;

    public Messages(FileConfiguration loaded) {
        this.config = loaded;
    }

    /** Remplace les textes par ceux d'un messages.yml déjà lu et validé (rechargement). */
    void apply(FileConfiguration loaded) {
        this.config = loaded;
    }

    /** Texte brut (codes & non appliqués) d'une clé, par exemple un mot inséré dans un autre message. */
    public String raw(String key) {
        String text = config.getString(key);
        return text == null ? key : text;
    }

    /**
     * @param key          clé dans messages.yml
     * @param replacements paires variable / valeur, par exemple "%player%", "Nina"
     */
    public Component get(String key, String... replacements) {
        return Couleurs.composant(replace(raw(key), replacements));
    }

    /** Envoie le message ; un texte vidé dans messages.yml ne part pas. */
    public void send(CommandSender to, String key, String... replacements) {
        if (!raw(key).isEmpty()) {
            to.sendMessage(get(key, replacements));
        }
    }

    private static String replace(String text, String... replacements) {
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        return text;
    }
}
