package org.Cry_Legende.sHMiniKOTH;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.file.FileConfiguration;

/** Textes envoyés aux joueurs, lus dans messages.yml (texte du jar pour une clé absente du fichier du serveur). */
public final class Messages {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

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
        return LEGACY.deserialize(replace(raw(key), replacements));
    }

    private static String replace(String text, String... replacements) {
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        return text;
    }
}
