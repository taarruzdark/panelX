<p align="center">
  <img src="packaging/brand/panelx-1024.png" width="112" alt="PanelX-Symbol">
</p>

<h1 align="center">PanelX</h1>

<p align="center"><b>Die Fernbedienung deines Mac, auf dem Tablet auf deinem Schreibtisch.</b></p>

<p align="center"><sub>PanelX hieß bis Version 0.18.0 Kumanda.</sub></p>

<p align="center">
  <a href="README.md">English</a> · <a href="README.tr.md">Türkçe</a> · <b>Deutsch</b> · <a href="README.fr.md">Français</a> · <a href="README.es.md">Español</a>
</p>

<p align="center">
  <a href="https://github.com/taarruzdark/panelX/releases/latest"><img src="https://img.shields.io/github/v/release/taarruzdark/panelX?label=Version" alt="Neueste Version"></a>
  <img src="https://img.shields.io/badge/macOS-11%2B-black" alt="macOS 11+">
  <img src="https://img.shields.io/badge/Android-7%2B-3ddc84" alt="Android 7+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/Lizenz-MIT-blue" alt="MIT-Lizenz"></a>
</p>

PanelX macht aus einem alten Android-Tablet ein Touch-Panel für deinen Mac: Live-Systemanzeigen, eine Touch Bar,
die sich nach der gerade benutzten App richtet, deine Claude-Code- und Codex-Sitzungen samt verbleibendem
Kontingent, Medientasten, Kurzbefehle, Uhren, Timer und mehr. Alles bleibt in deinem eigenen Netzwerk: Das Tablet
spricht nur mit dem gekoppelten Mac, über eine verschlüsselte Verbindung.

![Startseite: Uhr, Anzeigen, KI-Kontingente, Kurzbefehle und die Touch Bar](docs/images/home.png)

## ✨ Die Touch Bar ist zurück auf deinem Schreibtisch

Erinnerst du dich an die Touch Bar älterer MacBook Pros? PanelX bringt sie als breite Leiste auf dem Tablet
zurück, und sie funktioniert genauso: **Die Tasten wechseln von selbst mit der App, die auf dem Mac im Vordergrund
ist.** In Safari bekommst du Zurück, Vor, Neu laden und Neuer Tab; im Terminal Löschen, ^C und den vorigen Befehl;
in Musik wird die Leiste zur Medienfernbedienung. Die Lautstärketasten bleiben rechts, wie beim Original.

| App im Vordergrund | Tasten auf dem Tablet |
| --- | --- |
| Safari, Chrome, Firefox, Edge, Brave, Arc, Opera | ![Browser-Tasten](docs/images/touchbar-safari.png) |
| Finder | ![Finder-Tasten](docs/images/touchbar-finder.png) |
| VS Code, Cursor, Zed, Windsurf | ![Code-Editor-Tasten](docs/images/touchbar-code.png) |
| Terminal, iTerm2, Ghostty, Warp | ![Terminal-Tasten](docs/images/touchbar-terminal.png) |
| Claude, ChatGPT, Codex | ![Chat-Tasten](docs/images/touchbar-claude.png) |
| Musik, Spotify | ![Medientasten](docs/images/touchbar-music.png) |
| Keynote, PowerPoint | ![Präsentationstasten](docs/images/touchbar-keynote.png) |
| Jede andere App | ![Systemtasten](docs/images/touchbar-system.png) |

- **Sofort:** Die Leiste wechselt, sobald du die App wechselst, ohne Einrichtung pro App.
- **Sicher gebaut:** Das Tablet sendet nie rohe Tastencodes oder Skripte. Es wählt eine Taste aus der Liste, die
  der Mac ihm gegeben hat, und die Taste wirkt nur, solange dieselbe App noch vorne ist.
- **Auf jeder Seite:** Die Touch Bar ist ein Widget und lässt sich in voller Breite unten auf jeder Seite platzieren.

## 🤖 Deine KI-Sitzungen im Blick und in Reichweite

![KI-Seite: eine Berechtigungsanfrage, beantwortet auf dem Tablet](docs/images/ai.png)

- **Sitzungen:** jede offene Claude-Code- und Codex-Sitzung, markiert als *arbeitet* oder *wartet auf Antwort*.
  Wartet eine, gibt das Tablet einen Ton aus und zeigt ein Banner.
- **Antworten vom Tablet:** Wenn du nicht am Mac bist, erscheinen die Berechtigungsfragen von Claude Code auf dem
  Tablet als **Erlauben / Ablehnen** und beendete Runden als Antwortkarte, auf der du eine Antwort wählst oder
  selbst schreibst. Sobald du wieder an der Tastatur bist, übernimmt das Terminal.
- **Verbleibendes Kontingent:** die verbleibende Nutzung von Claude und Codex im 5-Stunden- und Wochenfenster,
  jede Minute aktualisiert, mit der Zeit bis zum Zurücksetzen. Es werden die Werte der Tools selbst gelesen, ohne
  Tokens zu verbrauchen.

## 🧩 Seiten und Widgets

Wische zwischen den Seiten. Jede Seite ist ein 12 × 6-Raster, das du direkt auf dem Tablet anordnest: ziehen zum
Verschieben, an der Ecke ziehen zum Ändern der Größe, aus 46 Widgets oder fertigen Vorlagen wählen.

<table>
  <tr>
    <td><img src="docs/images/system.png" alt="System-Seite"></td>
    <td><img src="docs/images/mac.png" alt="Mac-Seite"></td>
  </tr>
  <tr>
    <td align="center">System: CPU, Netzwerk, Speicher und Hardware</td>
    <td align="center">Mac: Prozesse, Docker, Volumes, Lautstärke und Medien</td>
  </tr>
  <tr>
    <td><img src="docs/images/time.png" alt="Zeit-Seite"></td>
    <td><img src="docs/images/editor.png" alt="Seiteneditor"></td>
  </tr>
  <tr>
    <td align="center">Zeit: Wortuhr, Weltuhren, Kalender, Countdown, Timer</td>
    <td align="center">Seiten und Widgets direkt auf dem Tablet anordnen</td>
  </tr>
  <tr>
    <td><img src="docs/images/weather.png" alt="Wetter-Seite"></td>
    <td><img src="docs/images/nowplaying.png" alt="Karte „Läuft gerade“"></td>
  </tr>
  <tr>
    <td align="center">Wetter: jetzt, die nächsten Stunden und die Woche, mit Sonnenauf- und -untergang</td>
    <td align="center">Läuft gerade: Cover, Fortschritt und Steuerung für Musik und Spotify auf dem Mac</td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/images/controls.png" alt="Seite Kontrollzentrum"></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Kontrollzentrum: Schnellschalter, Mac-Batterie, läuft gerade, Lautstärke, Sonne und Mond</td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/images/developer.png" alt="Seite Entwickler"></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Entwickler: KI-Nutzung der Woche, Git-Repositorys, geöffnete Apps und verbleibendes Kontingent</td>
  </tr>
</table>

| Gruppe | Widgets |
| --- | --- |
| Zeit | Uhr, Analoguhr, Wortuhr, Weltuhren, Kalender, Sonne und Mond, Zeitfortschritt, Countdown, Schnelltimer, Pomodoro, Stoppuhr |
| Computer | Ringanzeigen (CPU, GPU, Speicher, Volume), CPU- und Netzwerkdiagramme, Speicher und Volumes, Hardware, Prozesse, Lautstärke, Docker-Container, Gerätebatterien, Mac-Batterie, Schnellschalter (Dunkelmodus, Mikrofon, wach halten, Bildschirm aus, sperren), Computer, Kurzbefehle, geöffnete Apps (mit ihren eigenen Symbolen), Git-Repositorys, läuft gerade, Video, Touch Bar |
| KI | Claude-Code- und Codex-Sitzungen, verbleibendes Kontingent, Nutzung heute und in der Woche |
| Persönlich | Notiz, Checkliste, Zähler, Atemübung, Tablet-Akku, Überschrift |
| Wetter, Daten und Zuhause | Wetter (jetzt, stündlich, 7 Tage, Sonnenauf- und -untergang), Luftqualität, Webhook-Werte, Home Assistant |

Außerdem: Videos vom Tablet, aus einem Ordner auf dem Mac (gestreamt, nie kopiert), YouTube-Videos und -Playlists
direkt im Widget oder jede Videoadresse. **An das Tablet senden** auf der Verwaltungsseite des Mac spielt einen Link,
eine Playlist oder eine dort gewählte Datei sofort auf dem Tablet ab; mehrere gekoppelte Computer zum Umschalten; und fünf Sprachen (English, Türkçe, Deutsch, Français,
Español).

## 🚀 Installation

📖 **Ausführliches Installations- und Benutzerhandbuch:** [docs/guide/de.md](docs/guide/de.md) (Kopplung, alle Widgets, An das Tablet senden, Fehlerbehebung, Deinstallation).


1. Lade **PanelX-x.y.z.dmg** aus der [neuesten Version](https://github.com/taarruzdark/panelX/releases/latest),
   ziehe **PanelX** in den Ordner Programme und öffne es. Es bringt sein eigenes Python mit, sonst wird nichts
   benötigt.
2. Die Einrichtungsseite führt dich durch die macOS-Berechtigungen (Bedienungshilfen und Automation, angezeigt als
   **PanelX**) und geht von selbst weiter, sobald jede erteilt ist.
3. Installiere **PanelX-x.y.z.apk** auf dem Tablet (Android 7 oder neuer) und kopple es, indem du den QR-Code auf
   der Einrichtungsseite scannst.

PanelX läuft im Hintergrund und startet bei der Anmeldung. Öffne die App erneut, wenn du die Verwaltungsseite
brauchst.

> PanelX ist noch nicht von Apple notarisiert. Wenn macOS das Öffnen beim ersten Mal verweigert, klicke mit der
> rechten Maustaste auf die App, wähle **Öffnen** und bestätige.

## 🔄 Automatische Updates

PanelX folgt den Releases dieses Repositorys. Der Mac prüft eine Minute nach dem Start und alle sechs Stunden,
überprüft die Ed25519-Signatur und die Datei-Prüfsummen jedes Releases und aktualisiert sich im Hintergrund. Das
Tablet geht nie online: Es erhält die neue APK vom Mac und installiert sie, nachdem du bestätigt hast. Prüfen und
Installieren lassen sich unter **Updates** auf der Verwaltungsseite abschalten.

## 🔒 Datenschutz

- Kein Konto, keine Cloud, keine Analyse. Tablet und Mac sprechen direkt über dein lokales Netzwerk (TLS mit
  fest hinterlegtem Zertifikat) oder USB.
- Der Mac geht nur für die Update-Prüfung bei GitHub online und, wenn du ein Wetter-Widget hinzufügst, für die
  Vorhersage der gewählten Stadt bei [Open-Meteo](https://open-meteo.com) (ohne Konto oder Schlüssel).
  Spotify-Cover kommen von Spotifys eigenem Bildserver. Keine dieser Anfragen enthält Daten über dich.
- Die Kopplung nutzt einen Einmalcode oder QR-Code, der nach zwei Minuten abläuft; jedes Tablet lässt sich
  jederzeit entfernen.

## 🛠️ Aus dem Quellcode bauen

Der Entwicklerleitfaden (auf Türkisch) behandelt den Agenten, den Android-Build ohne Gradle, das Packen und den
Release-Workflow: [docs/GELISTIRME.md](docs/GELISTIRME.md). Kurz:

```bash
packaging/macos/build.sh   # PanelX.app, DMG und ZIP in dist/
android/build.sh           # Tablet-APK (benötigt JDK, Android-35-SDK und ZXing core)
```

Releases werden von GitHub Actions gebaut, wenn ein `v*`-Tag gepusht wird.

## Lizenz

[MIT](LICENSE). Die Mac-App enthält eine Python-Laufzeit und einige Python-Pakete, die Tablet-App enthält ZXing;
jedes behält seine eigene Lizenz. Die vollständige Liste mit Lizenzen und Quellen steht in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Mac, Touch Bar und andere Apple-Produktnamen sind Marken von Apple Inc.; Claude ist eine Marke von Anthropic;
Codex und ChatGPT sind Marken von OpenAI. PanelX ist ein unabhängiges Projekt und mit keinem dieser Unternehmen
verbunden.
