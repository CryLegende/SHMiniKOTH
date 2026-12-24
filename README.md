<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHMiniKOTH

*Mini King of the Hill au spawn : tenir la zone du trône rapporte des récompenses à intervalle régulier.*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale-3aa655?style=for-the-badge" alt="SkyHand Opale">

</div>

---

## Présentation

Mini King of the Hill au spawn : tenir la zone du trône rapporte des récompenses à intervalle régulier.

Utilisé sur : **Opale**.

## Le trône

La zone du trône est un pavé de blocs entiers (`zone.pos1` à `zone.pos2`, bornes comprises). C'est un jeu de vol, avec deux façons de prendre la couronne :

- **par un point** (`prise.point`, le bloc de la plaque du trône) : monter dessus donne la couronne tout de suite, même si le roi y est ; il faut en descendre et y remonter pour la reprendre ;
- **par la zone** (`prise.point` vide) : un joueur éligible qui reste `prise.secondes` d'affilée dans la zone sans être roi (2 s par défaut) devient roi. Le roi qui est dans la zone ne bloque personne, on peut le détrôner de la même façon, et il peut reprendre sa place ainsi.

Quand plusieurs joueurs prétendent à la couronne, le premier arrivé passe d'abord ; les autres repartent de zéro contre le nouveau roi.

La barre d'action montre la progression de la prise au prétendant, et au roi qu'on est en train de détrôner (où qu'il soit). Un son discret est joué au nouveau roi et à celui qui perd la couronne.

**Qui peut devenir roi** : un joueur en ligne, vivant, en survie ou en aventure, qui n'est pas en vanish (métadonnée « vanished » que posent les plugins de vanish). Un joueur en vanish n'est jamais compté : il ne prend rien et ne gêne personne. Le roi qui passe en vanish, en créatif ou en spectateur, ou qui se déconnecte, perd la couronne. Celui qui meurt la garde, même si le serveur le met en spectateur le temps de réapparaître.

**Récompense et règne** : le roi est récompensé à chaque intervalle (`rewards.interval`) où qu'il soit, jusqu'à ce qu'on lui vole la couronne. Les passages se suivent à heure fixe, même sans roi : un nouveau roi est payé au prochain, que donne `%shminikoth_reward_countdown%`. Les secondes de règne (`reign.commands`) ne comptent que lorsqu'il est dans la zone (`reign.require-in-zone`).

**Fin de règne** : au lieu d'une ligne à chaque récompense, le roi lit une fois la durée de son règne et le total des SHCoins touchés (`reign-summary` de `messages.yml`), quand il est détrôné, disqualifié, à l'arrêt du serveur, ou à son retour s'il s'est déconnecté. Un règne qui n'a rien rapporté ne dit rien. Le total ne compte que `rewards.money` : un gain donné par `rewards.commands` écrit sa propre ligne.

**Dégâts dans la zone** : PvP, perte de vie et durabilité des objets se règlent dans `features`.

## Ce qui le sépare de SHKoth

| | SHMiniKOTH | SHKoth |
|---|---|---|
| Quand | en permanence, au spawn | à heure fixe (planning), dans l'arène |
| Où | un seul trône | plusieurs zones ouvertes ensemble |
| Prendre | d'un pas, même si le roi est là | il faut sortir celui qui tient la zone |
| Gagner | être roi, où qu'on aille : payé à intervalle régulier | rester sur place : un point par seconde |
| Fin | jamais, la couronne change de tête | un vainqueur par zone, au meilleur score |
| Gardé | rien (le roi est en mémoire) | victoires en base, classement, record |

## Performances

Un seul minuteur, sur le fil principal, tous les `prise.verification-ticks` ticks (5 par défaut). Il ne regarde que les joueurs du monde de la zone, ne fait rien quand ce monde est vide, et ne contrôle le mode de jeu et le vanish que des joueurs qui sont dans la zone. La zone est un objet immuable lu sans verrou par les écouteurs. `/shminikoth info` donne le coût moyen et maximal d'un passage en microsecondes.

## Logs

Les SHCoins de la récompense (`rewards.money`) sont versés directement par Vault, sans commande console (rien dans la console) ; `rewards.commands` reste pour le reste (message, objets). Chaque récompense donnée au roi est écrite dans SHLogs, fichier `recompenses`. Le texte de la ligne se règle avec `rewards.log_format`. Sans SHLogs, la ligne est écrite dans la console.

## Plusieurs serveurs de jeu

La zone du roi est dans le monde du spawn (`zone.pos1` et `zone.pos2`). Quand les joueurs sont répartis sur plusieurs serveurs de jeu, ce monde n'est hébergé que par un seul d'entre eux, celui du spawn : un joueur qui y entre depuis un autre serveur est envoyé sur celui-là. Le plugin ne doit donc tourner que sur ce serveur :

- le roi est gardé en mémoire et n'existe que là où se trouve la zone : un seul roi, un seul `rewards.commands` à l'intervalle choisi, aucune récompense doublée ;
- un roi qui change de serveur perd la couronne, comme à sa déconnexion ;
- rien n'est partagé, il n'y a pas de base à configurer ;
- les placeholders `%shminikoth_king%`, `%shminikoth_isking%` (oui/non), `%shminikoth_time%` et `%shminikoth_reward_countdown%` n'existent que sur ce serveur, comme les hologrammes du spawn qui les affichent.

Si la zone était un jour placée dans un monde jouable sur plusieurs serveurs, il faudrait un mode réseau : un seul roi et un seul serveur qui paie la récompense.

## Dépendances

- Optionnelles : `PlaceholderAPI`, `SHLogs`, `Vault` (pour `rewards.money`)

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/shminikoth setpos1` | — | Définit le premier coin de la zone au bloc où vous êtes (joueur) | `shminikoth.admin.setpos1` |
| `/shminikoth setpos2` | — | Définit le second coin de la zone au bloc où vous êtes (joueur) | `shminikoth.admin.setpos2` |
| `/shminikoth setpoint` | — | Pose le point de prise (`prise.point`) sur le bloc où vous êtes (joueur) | `shminikoth.admin.setpoint` |
| `/shminikoth show [secondes]` | — | Contour de la zone en particules, vu par vous seul (joueur) | `shminikoth.admin.show` |
| `/shminikoth expand <blocs>` | — | Élargit la zone de n blocs de chaque côté en x et en z, négatif pour rétrécir (console comprise) | `shminikoth.admin.expand` |
| `/shminikoth reload` | — | Recharge `config.yml` et `messages.yml`, la zone et les tâches (prise, récompense, son, règne) | `shminikoth.admin.reload` |
| `/shminikoth info` | — | Zone, prise, roi en cours, prochaine récompense et coût du minuteur | `shminikoth.admin.info` |

`/shminikoth` sans argument donne une ligne d'usage limitée aux sous-commandes autorisées. Le reload ne change pas le roi en cours ; le décompte de la prochaine récompense repart de zéro. Si un fichier est invalide, rien n'est appliqué et le message donne le fichier et l'erreur.

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shminikoth.admin` | Toutes les sous-commandes de `/shminikoth` | `op` |
| `shminikoth.admin.setpos1` | `/shminikoth setpos1` | `op` |
| `shminikoth.admin.setpos2` | `/shminikoth setpos2` | `op` |
| `shminikoth.admin.setpoint` | `/shminikoth setpoint` | `op` |
| `shminikoth.admin.show` | `/shminikoth show` | `op` |
| `shminikoth.admin.expand` | `/shminikoth expand` | `op` |
| `shminikoth.admin.reload` | `/shminikoth reload` | `op` |
| `shminikoth.admin.info` | `/shminikoth info` | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHMiniKOTH/
├── <a href="src/main/resources/config.yml">config.yml</a>
└── <a href="src/main/resources/messages.yml">messages.yml</a>
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
