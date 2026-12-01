<p align="center">
  <img src="packaging/brand/panelx-1024.png" width="112" alt="Icône de PanelX">
</p>

<h1 align="center">PanelX</h1>

<p align="center"><b>La télécommande de votre Mac, sur la tablette posée sur votre bureau.</b></p>

<p align="center"><sub>PanelX s’appelait Kumanda jusqu’à la version 0.18.0.</sub></p>

<p align="center">
  <a href="README.md">English</a> · <a href="README.tr.md">Türkçe</a> · <a href="README.de.md">Deutsch</a> · <b>Français</b> · <a href="README.es.md">Español</a>
</p>

<p align="center">
  <a href="https://github.com/taarruzdark/panelX/releases/latest"><img src="https://img.shields.io/github/v/release/taarruzdark/panelX?label=version" alt="Dernière version"></a>
  <img src="https://img.shields.io/badge/macOS-11%2B-black" alt="macOS 11+">
  <img src="https://img.shields.io/badge/Android-7%2B-3ddc84" alt="Android 7+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/licence-MIT-blue" alt="Licence MIT"></a>
</p>

PanelX transforme une vieille tablette Android en panneau tactile pour votre Mac : jauges système en direct, une
Touch Bar qui suit l’app que vous utilisez, vos sessions Claude Code et Codex avec leur quota restant, touches
multimédia, raccourcis, horloges, minuteurs et plus encore. Tout reste sur votre propre réseau : la tablette ne parle
qu’au Mac auquel elle est associée, par une connexion chiffrée.

![Accueil : horloge, jauges, quotas IA, raccourcis et Touch Bar](docs/images/home.png)

## ✨ La Touch Bar, de retour sur votre bureau

Vous vous souvenez de la Touch Bar des anciens MacBook Pro ? PanelX la ramène sous forme de large bande sur la
tablette, et elle fonctionne de la même manière : **les touches changent d’elles-mêmes selon l’app au premier plan
sur votre Mac.** Dans Safari, vous avez Précédent, Suivant, Actualiser et Nouvel onglet ; dans Terminal, Effacer,
^C et la commande précédente ; dans Musique, la bande devient une télécommande multimédia. Les touches de volume
restent à droite, comme sur l’original.

| App au premier plan | Touches sur la tablette |
| --- | --- |
| Safari, Chrome, Firefox, Edge, Brave, Arc, Opera | ![Touches du navigateur](docs/images/touchbar-safari.png) |
| Finder | ![Touches du Finder](docs/images/touchbar-finder.png) |
| VS Code, Cursor, Zed, Windsurf | ![Touches de l’éditeur de code](docs/images/touchbar-code.png) |
| Terminal, iTerm2, Ghostty, Warp | ![Touches du terminal](docs/images/touchbar-terminal.png) |
| Claude, ChatGPT, Codex | ![Touches de discussion](docs/images/touchbar-claude.png) |
| Musique, Spotify | ![Touches multimédia](docs/images/touchbar-music.png) |
| Keynote, PowerPoint | ![Touches de présentation](docs/images/touchbar-keynote.png) |
| Toute autre app | ![Touches système](docs/images/touchbar-system.png) |

- **Instantané :** la bande change dès que vous changez d’app, sans aucun réglage par app.
- **Sûr par conception :** la tablette n’envoie jamais de codes de touche bruts ni de scripts. Elle choisit une
  touche dans la liste fournie par le Mac, et la touche n’agit que si la même app est toujours au premier plan.
- **Sur n’importe quelle page :** la Touch Bar est un widget ; placez-la en pleine largeur en bas de n’importe
  quelle page.

## 🤖 Vos sessions IA sous les yeux et à portée de main

![Page IA : une demande d’autorisation traitée depuis la tablette](docs/images/ai.png)

- **Sessions :** chaque session Claude Code et Codex ouverte, marquée *en cours* ou *attend une réponse*. Quand
  l’une se met à attendre, la tablette émet un son et affiche une bannière.
- **Répondre depuis la tablette :** quand vous quittez le Mac, les demandes d’autorisation de Claude Code
  apparaissent sur la tablette sous forme **Autoriser / Refuser**, et les tours terminés sous forme de carte de
  réponse où vous choisissez une réponse ou écrivez la vôtre. Dès que vous revenez au clavier, le terminal reprend
  la main.
- **Quota restant :** l’utilisation restante de Claude et Codex sur les fenêtres de 5 heures et hebdomadaire,
  actualisée chaque minute, avec le temps avant chaque réinitialisation. PanelX lit les valeurs fournies par les
  outils eux-mêmes et ne consomme aucun jeton.

## 🧩 Pages et widgets

Balayez entre les pages. Chaque page est une grille de 12 × 6 que vous organisez directement sur la tablette :
glissez pour déplacer, tirez le coin pour redimensionner, choisissez parmi 46 widgets ou des modèles prêts à
l’emploi.

<table>
  <tr>
    <td><img src="docs/images/system.png" alt="Page Système"></td>
    <td><img src="docs/images/mac.png" alt="Page Mac"></td>
  </tr>
  <tr>
    <td align="center">Système : processeur, réseau, mémoire et matériel</td>
    <td align="center">Mac : processus, Docker, volumes, volume sonore et médias</td>
  </tr>
  <tr>
    <td><img src="docs/images/time.png" alt="Page Temps"></td>
    <td><img src="docs/images/editor.png" alt="Éditeur de pages"></td>
  </tr>
  <tr>
    <td align="center">Temps : horloge en mots, horloges mondiales, calendrier, compte à rebours, minuteur</td>
    <td align="center">Organisez pages et widgets directement sur la tablette</td>
  </tr>
  <tr>
    <td><img src="docs/images/weather.png" alt="Page Météo"></td>
    <td><img src="docs/images/nowplaying.png" alt="Carte En cours de lecture"></td>
  </tr>
  <tr>
    <td align="center">Météo : maintenant, les prochaines heures et la semaine, avec lever et coucher du soleil</td>
    <td align="center">En cours de lecture : pochette, progression et commandes pour Musique et Spotify sur le Mac</td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/images/controls.png" alt="Page Centre de contrôle"></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Centre de contrôle : raccourcis rapides, batterie du Mac, en cours de lecture, volume, soleil et lune</td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/images/developer.png" alt="Page Développeur"></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Développeur : utilisation de l’IA sur la semaine, dépôts Git, apps ouvertes et quota restant</td>
  </tr>
</table>

| Groupe | Widgets |
| --- | --- |
| Temps | Horloge, horloge analogique, horloge en mots, horloges mondiales, calendrier, soleil et lune, progression du temps, compte à rebours, minuteur rapide, Pomodoro, chronomètre |
| Ordinateur | Jauges circulaires (processeur, GPU, mémoire, disque), graphiques processeur et réseau, mémoire et volumes, matériel, processus, volume sonore, conteneurs Docker, batteries des appareils, batterie du Mac, raccourcis rapides (mode sombre, micro, empêcher la veille, éteindre l’écran, verrouiller), ordinateurs, raccourcis, apps ouvertes (avec leurs propres icônes), dépôts Git, en cours de lecture, vidéo, Touch Bar |
| IA | Sessions Claude Code et Codex, quota restant, utilisation du jour et de la semaine |
| Personnel | Note, liste de contrôle, compteur, exercice de respiration, batterie de la tablette, titre |
| Météo, données et maison | Météo (maintenant, heure par heure, 7 jours, lever et coucher du soleil), qualité de l’air, valeurs de webhook, Home Assistant |

Également : vidéos depuis la tablette, depuis un dossier du Mac (en streaming, jamais copiées), vidéos et playlists
YouTube lues dans le widget, ou toute adresse vidéo. **Envoyer à la tablette**, sur la page de gestion du Mac, lance
aussitôt un lien, une playlist ou un fichier choisi sur la tablette ; plusieurs ordinateurs associés entre lesquels basculer ; et cinq langues (English, Türkçe, Deutsch,
Français, Español).

## 🚀 Installation

📖 **Guide complet d’installation et d’utilisation :** [docs/guide/fr.md](docs/guide/fr.md) (association, tous les widgets, Envoyer à la tablette, dépannage, désinstallation).


1. Téléchargez **PanelX-x.y.z.dmg** depuis la [dernière version](https://github.com/taarruzdark/panelX/releases/latest),
   glissez **PanelX** dans Applications et ouvrez-le. Il embarque son propre Python : rien d’autre n’est nécessaire.
2. La page de configuration vous guide pour les autorisations macOS (Accessibilité et Automatisation, affichées sous
   le nom **PanelX**) et avance d’elle-même dès que chacune est accordée.
3. Installez **PanelX-x.y.z.apk** sur la tablette (Android 7 ou plus récent), puis associez-la en scannant le code
   QR de la page de configuration.

PanelX tourne en arrière-plan et démarre à l’ouverture de session. Rouvrez l’app quand vous voulez la page de
gestion.

> PanelX n’est pas encore notarisé par Apple. Si macOS refuse de l’ouvrir la première fois, faites un clic droit
> sur l’app, choisissez **Ouvrir**, puis confirmez.

## 🔄 Mises à jour automatiques

PanelX suit les versions publiées de ce dépôt. Le Mac vérifie une minute après le démarrage puis toutes les six
heures, contrôle la signature Ed25519 et les empreintes des fichiers de chaque version, et se met à jour en
arrière-plan. La tablette ne va jamais sur Internet : elle reçoit le nouvel APK du Mac et l’installe après votre
confirmation. La vérification et l’installation se désactivent sous **Mises à jour** sur la page de gestion.

## 🔒 Confidentialité

- Pas de compte, pas de cloud, pas de statistiques. La tablette et le Mac communiquent directement par votre réseau
  local (TLS avec certificat épinglé) ou en USB.
- Le Mac ne va sur Internet que pour vérifier les mises à jour sur GitHub et, si vous ajoutez un widget météo,
  pour la prévision de la ville choisie auprès d’[Open-Meteo](https://open-meteo.com) (sans compte ni clé). Les
  pochettes Spotify viennent du serveur d’images de Spotify. Aucune de ces requêtes ne contient de données sur vous.
- L’association utilise un code ou un QR à usage unique qui expire après deux minutes ; chaque tablette peut être
  retirée à tout moment.

## 🛠️ Compiler depuis les sources

Le guide du développeur (en turc) couvre l’agent, la compilation Android sans Gradle, l’empaquetage et le flux de
publication : [docs/GELISTIRME.md](docs/GELISTIRME.md). En bref :

```bash
packaging/macos/build.sh   # PanelX.app, DMG et ZIP dans dist/
android/build.sh           # APK de la tablette (JDK, SDK Android 35 et ZXing core requis)
```

Les versions sont construites par GitHub Actions lorsqu’une étiquette `v*` est poussée.

## Licence

[MIT](LICENSE). L’app Mac embarque un environnement Python et quelques paquets Python, l’app tablette embarque
ZXing ; chacun conserve sa propre licence. La liste complète, avec licences et sources, se trouve dans
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Mac, Touch Bar et les autres noms de produits Apple sont des marques d’Apple Inc. ; Claude est une marque
d’Anthropic ; Codex et ChatGPT sont des marques d’OpenAI. PanelX est un projet indépendant, sans lien avec ces
entreprises.
