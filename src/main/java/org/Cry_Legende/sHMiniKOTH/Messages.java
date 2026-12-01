package org.Cry_Legende.sHMiniKOTH;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.file.FileConfiguration;

/** Textes envoyés aux joueurs, lus dans messages.yml (texte du jar pour une clé absente du fichier). */
public class Messages {

    private volatile FileConfiguration config;

    public Messages(FileConfiguration loaded) {
        this.config = loaded;
    }

    /** Remplace les textes par ceux d'un messages.yml déjà lu et validé (rechargement). */
    void apply(FileConfiguration loaded) {
        this.config = loaded;
    }

    /**
     * @param key          clé dans messages.yml
     * @param fallback     texte utilisé si la clé manque aussi dans le jar
     * @param replacements paires variable / valeur, par exemple "%player%", "Nina"
     */
    /** Texte brut (codes & non appliqués) d'un mot inséré dans un autre message. */
    public String raw(String key, String fallback) {
        String text = config.getString(key);
        return text == null ? fallback : text;
    }

    public Component get(String key, String fallback, String... replacements) {
        String text = config.getString(key);
        if (text == null) {
            text = fallback;
        }
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }
}
