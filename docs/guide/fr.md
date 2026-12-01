# PanelX — guide d’installation et d’utilisation

[English](en.md) · [Türkçe](tr.md) · [Deutsch](de.md) · **Français** · [Español](es.md)

PanelX transforme une tablette Android en panneau tactile pour votre Mac. Il se compose de deux parties :
**PanelX pour Mac** (une app qui fait tourner un petit service en arrière-plan) et **PanelX pour Android** (le panneau
lui-même). Elles communiquent directement par votre réseau local ou par un câble USB.

## Sommaire

1. [Ce qu’il faut](#1-ce-quil-faut)
2. [Installer PanelX sur le Mac](#2-installer-panelx-sur-le-mac)
3. [Accorder les autorisations macOS](#3-accorder-les-autorisations-macos)
4. [Installer l’app de la tablette](#4-installer-lapp-de-la-tablette)
5. [Associer la tablette](#5-associer-la-tablette)
6. [Pages et widgets](#6-pages-et-widgets)
7. [Les widgets en détail](#7-les-widgets-en-détail)
8. [Vidéos et Envoyer à la tablette](#8-vidéos-et-envoyer-à-la-tablette)
9. [Sessions d’IA, quotas et réponses depuis la tablette](#9-sessions-dia-quotas-et-réponses-depuis-la-tablette)
10. [La page de gestion](#10-la-page-de-gestion)
11. [Mises à jour](#11-mises-à-jour)
12. [Langues](#12-langues)
13. [Dépannage](#13-dépannage)
14. [Désinstallation](#14-désinstallation)
15. [Confidentialité](#15-confidentialité)

## 1. Ce qu’il faut

- Un Mac sous macOS 11 Big Sur ou plus récent (Apple Silicon ou Intel). Rien d’autre : PanelX embarque son propre
  Python.
- Une tablette sous Android 7 ou plus récent. Les grands écrans (10" et plus) conviennent le mieux ; les deux
  orientations fonctionnent.
- Les deux sur le même réseau Wi-Fi, ou un câble USB pour une connexion filaire.

La prise en charge de Windows est prévue ; aujourd’hui, l’app Mac est le côté ordinateur pris en charge.

## 2. Installer PanelX sur le Mac

1. Ouvrez la [dernière version](https://github.com/taarruzdark/panelX/releases/latest) et téléchargez
   **PanelX-x.y.z.dmg**.
2. Ouvrez l’image disque et faites glisser **PanelX** dans **Applications**.
3. Ouvrez PanelX depuis Applications. PanelX n’est pas encore notarisé par Apple : la première fois, macOS peut
   refuser de l’ouvrir. Faites un clic droit (ou Ctrl-clic) sur l’app, choisissez **Ouvrir**, puis **Ouvrir** à
   nouveau. Sur les versions récentes de macOS, passez plutôt par **Réglages Système › Confidentialité et sécurité ›
   Ouvrir quand même**.
4. Au premier lancement, PanelX installe son service d’arrière-plan et ouvre la **page de gestion** dans votre
   navigateur (`http://127.0.0.1:8766`). Le service démarre seul à chaque ouverture de session.

PanelX n’a ni fenêtre ni icône dans le Dock. Pour revenir à la page de gestion, rouvrez l’app.

## 3. Accorder les autorisations macOS

La page de gestion commence par une courte **Configuration**. Chaque étape a un bouton qui déclenche la demande de
macOS ; dès que vous l’autorisez, la page passe d’elle-même à la suite.

| Autorisation | Affichée sous | À quoi elle sert |
| --- | --- | --- |
| **Accessibilité** | PanelX | Les touches Touch Bar et **Verrouiller** envoient des raccourcis clavier à l’app au premier plan. |
| **Automatisation › System Events** | PanelX | Touches Touch Bar et **Mode sombre**. |
| **Automatisation › Musique / Spotify** | PanelX | Demandée à la première lecture : affiche et pilote le morceau. |
| **Réseau local** | PanelX | Permet aux tablettes de trouver et joindre le Mac en Wi-Fi. |

Si vous avez cliqué sur **Ne pas autoriser** par erreur, ouvrez **Réglages Système › Confidentialité et sécurité**,
trouvez la liste (Accessibilité, Automatisation, Réseau local) et activez **PanelX**.

## 4. Installer l’app de la tablette

1. Sur la tablette, ouvrez la page des versions et téléchargez **PanelX-x.y.z.apk** (ou copiez-la depuis le Mac ; le
   DMG la contient aussi sous le nom `PanelX.apk`).
2. Ouvrez le fichier. Android demande d’autoriser les installations depuis cette source (navigateur ou gestionnaire de
   fichiers) : autorisez-le une fois, puis touchez **Installer**.
3. Ouvrez **PanelX**. Il s’affiche en plein écran et garde l’écran allumé tant qu’il est ouvert.

Si vous aviez installé une version de développement signée avec une autre clé, Android refuse la mise à jour :
désinstallez une fois l’ancien PanelX et installez l’APK de la version.

## 5. Associer la tablette

L’association donne à la tablette sa propre clé pour ce Mac. Les codes expirent au bout de deux minutes et ne servent
qu’une fois.

**Avec la caméra (Wi-Fi) :**
1. Sur la page de gestion du Mac, dans **Appareils**, cliquez sur **Créer un code**. Un code QR apparaît.
2. Sur la tablette, touchez le bouton de réglages (en bas à droite) ou maintenez l’horloge, ouvrez **Ordinateurs** et
   choisissez **Scanner le code QR**. Visez l’écran du Mac et touchez **Associer**.

**Sans caméra :** copiez la **Clé d’association Wi-Fi** affichée sous le code QR et collez-la dans le champ de l’écran
**Ordinateurs** de la tablette.

**En USB :** branchez la tablette, lancez `adb reverse tcp:8767 tcp:8767` sur le Mac, puis saisissez le code à huit
chiffres sur la tablette.

Associez plusieurs ordinateurs si vous voulez et passez de l’un à l’autre dans l’écran **Ordinateurs** ou avec le
widget **Ordinateurs**. Pour retirer une tablette, utilisez **Supprimer** à côté d’elle sur la page de gestion.

## 6. Pages et widgets

- **Balayez** vers la gauche ou la droite pour changer de page ; les points en bas indiquent où vous êtes.
- Ouvrez **Réglages › Pages** (bouton de réglages en bas à droite, ou appui long sur l’horloge) pour modifier :
  - **Faites glisser** un widget pour le déplacer, **tirez son coin inférieur droit** pour le redimensionner. Chaque
    page est une grille de 12 × 6 ; les widgets ne se chevauchent jamais. Les changements sont enregistrés aussitôt.
  - **Ajouter un widget** affiche le catalogue ; touchez-en un pour le placer.
  - Touchez un widget pour voir ses **Réglages** (villes des horloges mondiales, lieu pour la météo et la qualité de
    l’air, date du compte à rebours).
  - **Nouvelle page** démarre vide ou depuis un modèle : Accueil, Système, Bureau, Médias, Maison connectée, IA,
    Contrôle, Temps, Mac, Météo, Centre de contrôle, Développeur. **Renommer**, **Avancer / Mettre à la fin**,
    **Appliquer un modèle** et **Supprimer la page** gèrent les pages.
- En tenant la tablette verticalement, les widgets s’empilent dans l’ordre de lecture.

## 7. Les widgets en détail

**Temps :** horloge (avec la batterie de l’ordinateur dessous), horloge analogique, horloge en mots, horloges
mondiales, calendrier, soleil et lune (arc du jour, lever/coucher, phase de la lune ; calculés sur la tablette),
progression du temps, compte à rebours, minuteur rapide, Pomodoro, chronomètre.

**Ordinateur :**
- Jauges **processeur, GPU, mémoire, disque**, graphiques processeur et réseau, **Matériel** (barres d’utilisation
  avec historique, pression mémoire, batterie, temps de fonctionnement), processus, volumes, conteneurs Docker,
  batteries des appareils (claviers, souris Apple, AirPods).
- **Batterie du Mac :** charge, autonomie ou temps jusqu’à la pleine charge, puissance, adaptateur, cycles et santé.
- **Touch Bar :** des touches qui suivent l’app au premier plan sur le Mac (navigateurs, Finder, éditeurs de code,
  terminaux, apps de discussion, Musique, Spotify, Keynote ; touches système pour le reste), avec le volume à droite.
- **Raccourcis rapides :** mode sombre, micro activé/coupé, empêcher la veille, éteindre l’écran, verrouiller.
- **En cours de lecture :** le morceau dans Musique ou Spotify, avec pochette, progression déplaçable,
  précédent/lecture/suivant et volume.
- **Apps ouvertes :** les apps ouvertes du Mac avec leurs icônes ; touchez-en une pour l’afficher.
- **Raccourcis :** les apps activées sur la page de gestion. **Volume :** curseur pour le son du Mac.
- **Dépôts Git :** branche, modifications, conflits, avance/retard et dernier commit des dossiers ajoutés sur la page
  de gestion.

**IA :** sessions, quota restant, utilisation du jour et de la semaine.

**Personnel :** note, liste de contrôle, compteur, exercice de respiration, batterie de la tablette, titre.

**Météo, données et maison :** météo (maintenant, heure par heure, 7 jours), qualité de l’air, valeurs de webhook,
Home Assistant.

## 8. Vidéos et Envoyer à la tablette

Le widget **Vidéo** lit :
- les vidéos de la tablette (**Choisir sur la tablette**),
- les vidéos du dossier PanelX du Mac (`~/Movies/PanelX`), en streaming sans copie,
- les vidéos, playlists, Shorts YouTube et liens `youtu.be`, directement dans le widget,
- les adresses vidéo directes (MP4, HLS…) ; les autres pages web s’ouvrent dans le navigateur.

**Envoyer à la tablette** (page de gestion › Sources vidéo) lance aussitôt une lecture sur la tablette :
- collez une vidéo YouTube, une playlist YouTube ou une adresse vidéo et cliquez sur **Lire sur la tablette**, ou
- choisissez un fichier vidéo sur le Mac et cliquez sur **Envoyer et lire** (il est copié dans le dossier vidéo), ou
- cliquez sur **Lire sur la tablette** à côté d’un lien enregistré ou d’une vidéo du dossier.

La tablette passe à la page qui contient le widget Vidéo. Si aucune page n’en a, un lecteur plein écran s’ouvre ;
fermez-le avec ✕.

## 9. Sessions d’IA, quotas et réponses depuis la tablette

- **Sessions d’IA** liste les sessions Claude Code et Codex ouvertes : **Au travail**, **En attente de réponse**
  (elle a besoin de vous : une autorisation ou une question) ou **Terminé**. Quand l’une se met à attendre, la
  tablette émet un son et affiche une bannière ; la ligne de l’horloge indique combien attendent.
- **Quota restant** affiche l’utilisation restante de Claude et Codex sur les fenêtres de 5 heures et hebdomadaire,
  avec les heures de réinitialisation ; actualisé chaque minute, sans consommer de jetons.
- **Utilisation de l’IA** additionne les jetons du jour et des sept derniers jours à partir des journaux locaux des
  outils.
- **Répondre depuis la tablette** (Claude Code) : sur la page de gestion, dans **Répondre à Claude Code depuis la
  tablette**, cliquez sur **Installer**. Quand le Mac est inactif depuis une minute, les demandes d’autorisation
  apparaissent sur la tablette en **Autoriser / Refuser**, et les tours terminés sous forme de carte de réponse. Dès
  que vous reprenez le Mac, le terminal reprend la main. Redémarrez les sessions Claude Code ouvertes après
  l’installation. **Supprimer** retire les hooks.

## 10. La page de gestion

Ouvrez PanelX (ou `http://127.0.0.1:8766`). Sections : **Configuration** (autorisations), **Ordinateur** et
**Appareils** (association, retrait des tablettes), **Raccourcis**, **Sources vidéo** (Envoyer à la tablette, liens
enregistrés), **Cartes webhook**, **Mises à jour**, **Dépôts Git**, **Répondre à Claude Code depuis la tablette**,
**Home Assistant**. Le menu des langues se trouve dans la barre latérale.

## 11. Mises à jour

PanelX vérifie les versions de ce projet une minute après le démarrage puis toutes les six heures. Il n’installe que
les versions dont il peut vérifier la signature, en arrière-plan. La tablette reçoit sa mise à jour du Mac : un bouton
**Mettre à jour la tablette** apparaît dans la barre de réglages de la tablette et Android demande confirmation. Dans
**Mises à jour** sur la page de gestion, vous pouvez **Vérifier maintenant** ou désactiver la vérification et
l’installation automatiques.

## 12. Langues

PanelX parle English, Türkçe, Deutsch, Français et Español. Par défaut, chaque côté suit la langue de son appareil.
Changez-la sur la tablette dans **Réglages › Langue** et sur le Mac dans la barre latérale de la page de gestion.

## 13. Dépannage

| Problème | À essayer |
| --- | --- |
| macOS n’ouvre pas PanelX | Clic droit › **Ouvrir**, ou **Réglages Système › Confidentialité et sécurité › Ouvrir quand même**. |
| La tablette ne trouve pas le Mac | Même réseau Wi-Fi ? Autorisez **Réseau local** pour PanelX ; les réseaux invités ou avec « isolation des clients » empêchent les appareils de se voir. Essayez l’USB. |
| Code d’association refusé | Les codes durent deux minutes et ne servent qu’une fois : créez-en un nouveau. |
| Les touches Touch Bar ou Verrouiller ne font rien | Autorisez **Accessibilité** et **Automatisation › System Events** pour PanelX. |
| En cours de lecture reste vide | Seuls Musique et Spotify sont pris en charge ; autorisez **Automatisation** quand c’est demandé. |
| Le quota n’affiche rien | Claude Code / Codex doivent être installés et connectés sur ce Mac. |
| La mise à jour de la tablette indique « signée avec une autre clé » | Désinstallez une fois PanelX sur la tablette, installez l’APK de la version, associez à nouveau. |
| La page de gestion ne s’ouvre pas | Rouvrez PanelX. Journaux : `~/Library/Logs/PanelX/`. |

## 14. Désinstallation

Lancez **PanelX Kaldır.command** (« Désinstaller PanelX ») depuis l’image disque ; il pose ses questions en turc :
tapez `e` pour oui. Il retire les hooks Claude Code, le service d’arrière-plan, les fichiers de l’app et les journaux,
et demande s’il faut garder les associations (`~/.yerel-panel`). Placez ensuite PanelX dans la Corbeille. Sur la
tablette, désinstallez l’app comme d’habitude.

## 15. Confidentialité

Pas de compte, pas de cloud, pas de statistiques. La tablette ne parle qu’aux ordinateurs auxquels elle est associée,
en TLS avec certificat épinglé ou en USB. Le Mac ne va sur Internet que pour vérifier les mises à jour sur GitHub et,
si vous les ajoutez, pour les widgets météo et qualité de l’air (Open-Meteo) et les pochettes Spotify. Les composants
tiers et leurs licences figurent dans [THIRD_PARTY_NOTICES.md](../../THIRD_PARTY_NOTICES.md).
