package org.Cry_Legende.sHMiniKOTH;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Lit un fichier YAML du dossier du plugin et le tient à jour avec celui du jar.
 * <p>
 * Au chargement, chaque option présente dans le fichier du jar mais absente du fichier du serveur y est
 * ajoutée telle qu'elle est écrite dans le jar, avec ses commentaires, à côté des options voisines. Rien
 * d'autre n'est touché : valeurs, commentaires, ordre et mise en page du fichier du serveur restent tels
 * quels. Une nouvelle version du plugin apporte donc ses nouvelles options toute seule.
 * <p>
 * Les sections de contenu (listes de caisses, de récompenses, de menus…) se passent dans {@code contenus} :
 * les entrées d'exemple du jar n'y sont jamais recopiées. Un segment {@code *} vaut n'importe quelle clé
 * ({@code caisses.*.recompenses}). Le travail sur le texte est fait par {@link FusionYaml}.
 * <p>
 * Le fichier rendu a les valeurs du jar en valeurs par défaut : une option qui manque encore (fichier en
 * lecture seule, section écrite autrement) prend la valeur du jar.
 */
public final class FichierConfig {

    private FichierConfig() {
    }

    /**
     * Charge {@code nom} depuis le dossier du plugin, le crée depuis le jar s'il manque et y ajoute les options
     * nouvelles du jar.
     *
     * @throws InvalidConfigurationException si le fichier du serveur n'est pas du YAML valide (le message
     *                                       nomme le fichier et la ligne)
     */
    public static YamlConfiguration charger(JavaPlugin plugin, String nom, String... contenus)
            throws IOException, InvalidConfigurationException {
        File fichier = new File(plugin.getDataFolder(), nom);
        String jar = lireJar(plugin, nom);
        if (!fichier.exists() && jar != null) {
            plugin.saveResource(nom, false);
        }
        String texte = fichier.exists() ? Files.readString(fichier.toPath(), StandardCharsets.UTF_8) : "";
        if (!texte.isEmpty() && texte.charAt(0) == '﻿') {
            texte = texte.substring(1);
        }

        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(texte);
        } catch (InvalidConfigurationException e) {
            throw new InvalidConfigurationException(nom + " : " + e.getMessage(), e);
        }
        if (jar == null) {
            return config;
        }

        FusionYaml.Resultat fusion = FusionYaml.completer(texte, jar, Arrays.asList(contenus));
        if (fusion.erreur != null) {
            plugin.getLogger().warning(nom + " : options nouvelles non ajoutées (" + fusion.erreur
                    + "), leurs valeurs du jar s'appliquent.");
        } else if (!fusion.ajouts.isEmpty()) {
            try {
                Files.writeString(fichier.toPath(), fusion.texte, StandardCharsets.UTF_8,
                        StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
                config = new YamlConfiguration();
                config.loadFromString(fusion.texte);
                plugin.getLogger().info(nom + " : " + fusion.ajouts.size() + " option(s) ajoutée(s) : "
                        + String.join(", ", fusion.ajouts));
            } catch (IOException e) {
                plugin.getLogger().warning(nom + " : écriture impossible (" + e.getMessage()
                        + "), les valeurs du jar s'appliquent aux options nouvelles.");
            }
        }

        YamlConfiguration defauts = new YamlConfiguration();
        defauts.loadFromString(jar);
        config.setDefaults(defauts);
        return config;
    }

    /**
     * Change la valeur de quelques clés d'une section du fichier du serveur, ligne par ligne : commentaires, ordre
     * et mise en page du reste du fichier restent tels quels. Une clé absente de la section y est ajoutée.
     *
     * @param section nom de la section de premier niveau (par exemple {@code zone})
     * @param valeurs clé de la section et valeur à écrire telle quelle
     */
    public static void ecrireValeurs(JavaPlugin plugin, String nom, String section, Map<String, String> valeurs)
            throws IOException {
        Path fichier = new File(plugin.getDataFolder(), nom).toPath();
        String texte = Files.readString(fichier, StandardCharsets.UTF_8);
        List<String> lignes = new ArrayList<>(Arrays.asList(texte.split("\n", -1)));

        int debut = -1;
        for (int i = 0; i < lignes.size(); i++) {
            if (lignes.get(i).stripTrailing().equals(section + ":")) {
                debut = i;
                break;
            }
        }
        if (debut < 0) {
            while (lignes.size() > 1 && lignes.get(lignes.size() - 1).isEmpty()) {
                lignes.remove(lignes.size() - 1);
            }
            lignes.add("");
            lignes.add(section + ":");
            debut = lignes.size() - 1;
            lignes.add("");
        }

        for (Map.Entry<String, String> valeur : valeurs.entrySet()) {
            int fin = debut;
            for (int i = debut + 1; i < lignes.size(); i++) {
                String ligne = lignes.get(i);
                if (!ligne.isBlank() && !ligne.startsWith(" ") && !ligne.startsWith("\t") && !ligne.startsWith("#")) {
                    break;
                }
                if (!ligne.isBlank() && !ligne.stripLeading().startsWith("#")) {
                    fin = i;
                }
            }
            int trouvee = -1;
            String indentation = "  ";
            for (int i = debut + 1; i <= fin; i++) {
                String ligne = lignes.get(i);
                String nue = ligne.stripLeading();
                if (nue.startsWith(valeur.getKey() + ":") && ligne.length() - nue.length() == indentation.length()) {
                    trouvee = i;
                    break;
                }
            }
            String ecrite = indentation + valeur.getKey() + ": " + valeur.getValue();
            if (trouvee >= 0) {
                lignes.set(trouvee, ecrite);
            } else {
                lignes.add(fin + 1, ecrite);
            }
        }
        Files.writeString(fichier, String.join("\n", lignes), StandardCharsets.UTF_8,
                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    private static String lireJar(JavaPlugin plugin, String nom) throws IOException {
        try (InputStream in = plugin.getResource(nom)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
