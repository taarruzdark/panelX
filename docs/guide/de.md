# PanelX — Installations- und Benutzerhandbuch

[English](en.md) · [Türkçe](tr.md) · **Deutsch** · [Français](fr.md) · [Español](es.md)

PanelX macht aus einem Android-Tablet ein Touch-Panel für deinen Mac. Es besteht aus zwei Teilen: **PanelX für Mac**
(eine App, die einen kleinen Hintergrunddienst ausführt) und **PanelX für Android** (das Panel selbst). Beide
sprechen direkt über dein lokales Netzwerk oder ein USB-Kabel miteinander.

## Inhalt

1. [Was du brauchst](#1-was-du-brauchst)
2. [PanelX auf dem Mac installieren](#2-panelx-auf-dem-mac-installieren)
3. [macOS-Berechtigungen erteilen](#3-macos-berechtigungen-erteilen)
4. [Die Tablet-App installieren](#4-die-tablet-app-installieren)
5. [Das Tablet koppeln](#5-das-tablet-koppeln)
6. [Seiten und Widgets](#6-seiten-und-widgets)
7. [Die Widgets im Detail](#7-die-widgets-im-detail)
8. [Videos und An das Tablet senden](#8-videos-und-an-das-tablet-senden)
9. [KI-Sitzungen, Kontingente und Antworten vom Tablet](#9-ki-sitzungen-kontingente-und-antworten-vom-tablet)
10. [Die Verwaltungsseite](#10-die-verwaltungsseite)
11. [Updates](#11-updates)
12. [Sprachen](#12-sprachen)
13. [Fehlerbehebung](#13-fehlerbehebung)
14. [Deinstallation](#14-deinstallation)
15. [Datenschutz](#15-datenschutz)

## 1. Was du brauchst

- Einen Mac mit macOS 11 Big Sur oder neuer (Apple Silicon oder Intel). Sonst nichts: PanelX bringt sein eigenes
  Python mit.
- Ein Android-Tablet mit Android 7 oder neuer. Große Bildschirme (ab 10") sind am besten; Hoch- und Querformat gehen.
- Beide im selben WLAN oder ein USB-Kabel für eine kabelgebundene Verbindung.

Windows-Unterstützung ist geplant; derzeit ist die Mac-App die unterstützte Computerseite.

## 2. PanelX auf dem Mac installieren

1. Öffne die [neueste Version](https://github.com/taarruzdark/panelX/releases/latest) und lade
   **PanelX-x.y.z.dmg** herunter.
2. Öffne das Disk-Image und ziehe **PanelX** in **Programme**.
3. Öffne PanelX aus dem Ordner Programme. PanelX ist noch nicht von Apple notarisiert, daher verweigert macOS beim
   ersten Mal eventuell das Öffnen: Klicke mit der rechten Maustaste (oder bei gedrückter Ctrl-Taste) auf die App,
   wähle **Öffnen** und dann erneut **Öffnen**. Bei neueren macOS-Versionen musst du stattdessen eventuell
   **Systemeinstellungen › Datenschutz & Sicherheit › Trotzdem öffnen** verwenden.
4. Beim ersten Start installiert PanelX seinen Hintergrunddienst und öffnet die **Verwaltungsseite** im Browser
   (`http://127.0.0.1:8766`). Der Dienst startet bei jeder Anmeldung von selbst.

PanelX hat kein Fenster und kein Dock-Symbol. Um zur Verwaltungsseite zurückzukehren, öffne die App erneut.

## 3. macOS-Berechtigungen erteilen

Die Verwaltungsseite beginnt mit einer kurzen **Einrichtung**. Jeder Schritt hat eine Taste, die die macOS-Anfrage
auslöst; sobald du sie erlaubst, geht die Seite von selbst weiter.

| Berechtigung | Angezeigt als | Wofür |
| --- | --- | --- |
| **Bedienungshilfen** | PanelX | Touch-Bar-Tasten und **Sperren** senden Tastaturkurzbefehle an die App im Vordergrund. |
| **Automation › System Events** | PanelX | Touch-Bar-Tasten und **Dunkelmodus**. |
| **Automation › Musik / Spotify** | PanelX | Wird beim ersten Abspielen gefragt: zeigt und steuert den Titel. |
| **Lokales Netzwerk** | PanelX | Damit Tablets den Mac über WLAN finden und erreichen. |

Falls du versehentlich **Nicht erlauben** geklickt hast: Öffne **Systemeinstellungen › Datenschutz & Sicherheit**,
suche die Liste (Bedienungshilfen, Automation, Lokales Netzwerk) und schalte **PanelX** ein.

## 4. Die Tablet-App installieren

1. Öffne auf dem Tablet die Release-Seite und lade **PanelX-x.y.z.apk** herunter (oder kopiere sie vom Mac; das DMG
   enthält sie auch als `PanelX.apk`).
2. Öffne die Datei. Android fragt, ob Installationen aus dieser Quelle (Browser oder Dateimanager) erlaubt sind:
   Erlaube es einmal und tippe auf **Installieren**.
3. Öffne **PanelX**. Es läuft im Vollbild und hält den Bildschirm an, solange es geöffnet ist.

Wenn du zuvor eine Entwicklerversion mit einem anderen Schlüssel installiert hast, lehnt Android das Update ab;
deinstalliere das alte PanelX einmal und installiere die Release-APK.

## 5. Das Tablet koppeln

Beim Koppeln erhält das Tablet einen eigenen Schlüssel für diesen Mac. Codes laufen nach zwei Minuten ab und
funktionieren nur einmal.

**Mit der Kamera (WLAN):**
1. Klicke auf der Verwaltungsseite des Mac unter **Geräte** auf **Code erstellen**. Ein QR-Code erscheint.
2. Tippe auf dem Tablet auf die Einstellungstaste (unten rechts) oder halte die Uhr gedrückt, öffne **Computer** und
   wähle **QR-Code scannen**. Richte die Kamera auf den Mac-Bildschirm und tippe auf **Koppeln**.

**Ohne Kamera:** Kopiere den **WLAN-Kopplungsschlüssel** unter dem QR-Code und füge ihn auf dem Tablet im Bildschirm
**Computer** in das Feld ein.

**Über USB:** Verbinde das Tablet, führe auf dem Mac `adb reverse tcp:8767 tcp:8767` aus und gib dann den
achtstelligen Code auf dem Tablet ein.

Du kannst mehrere Computer koppeln und im Bildschirm **Computer** oder mit dem Widget **Computer** zwischen ihnen
wechseln. Um ein Tablet zu entfernen, nutze auf der Verwaltungsseite **Entfernen** daneben.

## 6. Seiten und Widgets

- **Wische** nach links und rechts, um die Seite zu wechseln; die Punkte unten zeigen, wo du bist.
- Öffne **Einstellungen › Seiten** (Einstellungstaste unten rechts oder Uhr gedrückt halten), um zu bearbeiten:
  - Ein Widget **ziehen**, um es zu verschieben, **an der unteren rechten Ecke ziehen**, um die Größe zu ändern.
    Jede Seite ist ein 12 × 6-Raster, Widgets überlappen nie. Änderungen werden sofort gespeichert.
  - **Widget hinzufügen** zeigt den Katalog; tippe auf eines, um es zu platzieren.
  - Tippe auf ein Widget, um seine **Einstellungen** zu sehen (Städte für Weltuhren, Ort für Wetter und
    Luftqualität, ein Datum für den Countdown).
  - **Neue Seite** beginnt leer oder mit einer Vorlage: Startseite, System, Schreibtisch, Medien, Smart Home, KI,
    Steuerung, Zeit, Mac, Wetter, Kontrollzentrum, Entwickler. **Umbenennen**, **Nach vorn / Ans Ende**,
    **Vorlage anwenden** und **Seite löschen** verwalten die Seiten.
- Im Hochformat werden die Widgets in Lesereihenfolge untereinander angeordnet.

## 7. Die Widgets im Detail

**Zeit:** Uhr (mit dem Akku des Computers darunter), Analoguhr, Wortuhr, Weltuhren, Kalender, Sonne und Mond
(Tagesbogen, Sonnenauf-/-untergang, Mondphase; auf dem Tablet berechnet), Zeitfortschritt, Countdown, Schnelltimer,
Pomodoro, Stoppuhr.

**Computer:**
- Anzeigen für **CPU, GPU, Speicher, Volume**, CPU- und Netzwerkdiagramme, **Hardware** (Auslastungsbalken mit
  Verlauf, Speicherdruck, Akku, Laufzeit), Prozesse, Volumes, Docker-Container, Gerätebatterien (Apple-Tastaturen,
  -Mäuse, AirPods).
- **Mac-Batterie:** Ladung, Restzeit oder Zeit bis voll, Leistung, Netzteil, Zyklen und Zustand.
- **Touch Bar:** Tasten, die der App im Vordergrund auf dem Mac folgen (Browser, Finder, Code-Editoren, Terminals,
  Chat-Apps, Musik, Spotify, Keynote; Systemtasten für den Rest), rechts die Lautstärketasten.
- **Schnellschalter:** Dunkelmodus, Mikrofon ein/aus, wach halten, Bildschirm aus, sperren.
- **Läuft gerade:** der Titel in Musik oder Spotify mit Cover, verschiebbarem Fortschritt, zurück/abspielen/weiter
  und Lautstärke.
- **Geöffnete Apps:** die geöffneten Apps des Mac mit ihren Symbolen; antippen holt eine nach vorne.
- **Kurzbefehle:** Apps, die du auf der Verwaltungsseite aktivierst. **Lautstärke:** Schieberegler für den Mac.
- **Git-Repositorys:** Branch, Änderungen, Konflikte, voraus/zurück und letzter Commit der Ordner, die du auf der
  Verwaltungsseite hinzufügst.

**KI:** Sitzungen, verbleibendes Kontingent, Nutzung heute und in der Woche.

**Persönlich:** Notiz, Checkliste, Zähler, Atemübung, Tablet-Akku, Überschrift.

**Wetter, Daten und Zuhause:** Wetter (jetzt, stündlich, 7 Tage), Luftqualität, Webhook-Werte, Home Assistant.

## 8. Videos und An das Tablet senden

Das Widget **Video** spielt ab:
- Videos auf dem Tablet (**Vom Tablet wählen**),
- Videos im PanelX-Videoordner des Mac (`~/Movies/PanelX`), gestreamt ohne Kopie,
- YouTube-Videos, -Playlists, Shorts und `youtu.be`-Links direkt im Widget,
- direkte Videoadressen (MP4, HLS …); andere Webseiten öffnen sich im Browser.

**An das Tablet senden** (Verwaltungsseite › Videoquellen) spielt sofort etwas auf dem Tablet ab:
- füge ein YouTube-Video, eine YouTube-Playlist oder eine Videoadresse ein und klicke auf **Auf dem Tablet
  abspielen**, oder
- wähle eine Videodatei auf dem Mac und klicke auf **Hochladen und abspielen** (sie wird in den Videoordner
  kopiert), oder
- klicke neben einem gespeicherten Link oder einem Ordnervideo auf **Auf dem Tablet abspielen**.

Das Tablet wechselt zur Seite mit dem Video-Widget. Hat keine Seite eines, öffnet sich ein Vollbild-Player; schließe
ihn mit ✕.

## 9. KI-Sitzungen, Kontingente und Antworten vom Tablet

- **KI-Sitzungen** listet offene Claude-Code- und Codex-Sitzungen: **Arbeitet**, **Wartet auf Antwort** (sie braucht
  dich: eine Berechtigung oder eine Frage) oder **Fertig**. Wenn eine zu warten beginnt, gibt das Tablet einen Ton
  aus und zeigt ein Banner; die Uhrzeile zeigt, wie viele warten.
- **Verbleibendes Kontingent** zeigt die verbleibende Nutzung von Claude und Codex im 5-Stunden- und Wochenfenster
  mit Rücksetzzeiten; aktualisiert sich jede Minute und verbraucht keine Tokens.
- **KI-Nutzung** zählt die Tokens von heute und den letzten sieben Tagen aus den lokalen Protokollen der Tools.
- **Antworten vom Tablet** (Claude Code): Klicke auf der Verwaltungsseite unter **Claude Code vom Tablet aus
  antworten** auf **Installieren**. Ist der Mac seit einer Minute unbenutzt, erscheinen Berechtigungsfragen auf dem
  Tablet als **Erlauben / Ablehnen** und beendete Runden als Antwortkarte. Sobald du den Mac wieder benutzt,
  übernimmt das Terminal. Starte offene Claude-Code-Sitzungen nach der Installation neu. **Entfernen** nimmt die
  Hooks wieder heraus.

## 10. Die Verwaltungsseite

Öffne PanelX (oder `http://127.0.0.1:8766`). Abschnitte: **Einrichtung** (Berechtigungen), **Computer** und
**Geräte** (Kopplung, Tablets entfernen), **Kurzbefehle**, **Videoquellen** (An das Tablet senden, gespeicherte
Links), **Webhook-Karten**, **Updates**, **Git-Repositorys**, **Claude Code vom Tablet aus antworten**,
**Home Assistant**. Das Sprachmenü ist in der Seitenleiste.

## 11. Updates

PanelX prüft die Releases dieses Projekts eine Minute nach dem Start und alle sechs Stunden. Es installiert nur
Releases, deren Signatur es prüfen kann, im Hintergrund. Das Tablet erhält sein Update vom Mac: In der
Einstellungsleiste des Tablets erscheint **Tablet aktualisieren**, und Android fragt nach einer Bestätigung. Unter
**Updates** auf der Verwaltungsseite kannst du **Jetzt prüfen** oder das automatische Prüfen und Installieren
abschalten.

## 12. Sprachen

PanelX spricht English, Türkçe, Deutsch, Français und Español. Standardmäßig folgt jede Seite der Sprache ihres
Geräts. Ändere sie auf dem Tablet unter **Einstellungen › Sprache** und auf dem Mac in der Seitenleiste der
Verwaltungsseite.

## 13. Fehlerbehebung

| Problem | Was du tun kannst |
| --- | --- |
| macOS öffnet PanelX nicht | Rechtsklick › **Öffnen** oder **Systemeinstellungen › Datenschutz & Sicherheit › Trotzdem öffnen**. |
| Das Tablet findet den Mac nicht | Selbes WLAN? **Lokales Netzwerk** für PanelX erlauben; Gast- oder „Client-Isolation“-Netze verhindern, dass sich Geräte sehen. USB versuchen. |
| Kopplungscode abgelehnt | Codes gelten zwei Minuten und nur einmal: neuen erstellen. |
| Touch-Bar-Tasten oder Sperren tun nichts | **Bedienungshilfen** und **Automation › System Events** für PanelX erlauben. |
| Läuft gerade bleibt leer | Nur Musik und Spotify werden unterstützt; **Automation** erlauben, wenn gefragt. |
| Kontingent zeigt keine Daten | Claude Code / Codex muss auf diesem Mac installiert und angemeldet sein. |
| Tablet-Update meldet „mit einem anderen Schlüssel signiert“ | PanelX auf dem Tablet einmal deinstallieren, Release-APK installieren, neu koppeln. |
| Die Verwaltungsseite öffnet sich nicht | PanelX erneut öffnen. Protokolle: `~/Library/Logs/PanelX/`. |

## 14. Deinstallation

Führe **PanelX Kaldır.command** („PanelX deinstallieren“) aus dem Disk-Image aus; es fragt auf Türkisch: Tippe `e`
für Ja. Es entfernt die Claude-Code-Hooks, den Hintergrunddienst, die App-Dateien und Protokolle und fragt, ob die
Kopplungen (`~/.yerel-panel`) bleiben sollen. Ziehe PanelX danach in den Papierkorb. Auf dem Tablet deinstallierst du
die App wie gewohnt.

## 15. Datenschutz

Kein Konto, keine Cloud, keine Analyse. Das Tablet spricht nur mit den gekoppelten Computern, über TLS mit fest
hinterlegtem Zertifikat oder über USB. Der Mac geht nur online, um auf GitHub nach Updates zu suchen, und – wenn du
sie hinzufügst – für die Widgets Wetter und Luftqualität (Open-Meteo) sowie für Spotify-Cover. Drittanbieter-
Komponenten und ihre Lizenzen stehen in [THIRD_PARTY_NOTICES.md](../../THIRD_PARTY_NOTICES.md).
