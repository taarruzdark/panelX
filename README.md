<p align="center">
  <img src="packaging/brand/panelx-1024.png" width="112" alt="PanelX icon">
</p>

<h1 align="center">PanelX</h1>

<p align="center"><b>Your Mac’s remote, on the tablet on your desk.</b></p>

<p align="center"><sub>PanelX was called Kumanda until version 0.18.0.</sub></p>

<p align="center">
  <b>English</b> · <a href="README.tr.md">Türkçe</a> · <a href="README.de.md">Deutsch</a> · <a href="README.fr.md">Français</a> · <a href="README.es.md">Español</a>
</p>

<p align="center">
  <a href="https://github.com/taarruzdark/panelX/releases/latest"><img src="https://img.shields.io/github/v/release/taarruzdark/panelX?label=release" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/macOS-11%2B-black" alt="macOS 11+">
  <img src="https://img.shields.io/badge/Android-7%2B-3ddc84" alt="Android 7+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT license"></a>
</p>

PanelX turns an old Android tablet into a touch panel for your Mac: live system gauges, a Touch Bar that follows
the app you are using, your Claude Code and Codex sessions with their remaining quota, media keys, shortcuts,
clocks, timers and more. Everything stays on your own network: the tablet talks only to the Mac it is paired with,
over an encrypted connection.

![Home page: clock, gauges, AI quotas, shortcuts and the Touch Bar](docs/images/home.png)

## ✨ The Touch Bar, back on your desk

Remember the Touch Bar on older MacBook Pros? PanelX brings it back, as a wide strip on the tablet, and it works
the same way: **the keys change by themselves with the app in front on your Mac.** Switch to Safari and you get
Back, Forward, Reload and New tab; switch to Terminal and you get Clear, ^C and the previous command; open Music
and it becomes a media remote. Volume keys stay on the right, just like the original.

| App in front | Keys on the tablet |
| --- | --- |
| Safari, Chrome, Firefox, Edge, Brave, Arc, Opera | ![Browser keys](docs/images/touchbar-safari.png) |
| Finder | ![Finder keys](docs/images/touchbar-finder.png) |
| VS Code, Cursor, Zed, Windsurf | ![Code editor keys](docs/images/touchbar-code.png) |
| Terminal, iTerm2, Ghostty, Warp | ![Terminal keys](docs/images/touchbar-terminal.png) |
| Claude, ChatGPT, Codex | ![Chat keys](docs/images/touchbar-claude.png) |
| Music, Spotify | ![Media keys](docs/images/touchbar-music.png) |
| Keynote, PowerPoint | ![Presentation keys](docs/images/touchbar-keynote.png) |
| Any other app | ![System keys](docs/images/touchbar-system.png) |

- **Instant:** the strip switches as soon as you change apps, with no setup per app.
- **Safe by design:** the tablet never sends raw key codes or scripts. It picks a key from the list the Mac gave
  it, and the key only fires if the same app is still in front.
- **Anywhere on your pages:** the Touch Bar is a widget, so you can place it full-width at the bottom of any page.

## 🤖 Your AI sessions at a glance and in reach

![AI page: a permission request answered from the tablet](docs/images/ai.png)

- **Sessions:** every open Claude Code and Codex session, marked *working* or *waiting for a reply*. When one
  starts waiting, the tablet chimes and shows a banner.
- **Answer from the tablet:** when you step away from the Mac, Claude Code’s permission questions appear on the
  tablet as **Allow / Deny**, and finished turns as a reply card where you can pick an answer or type your own.
  The moment you are back at the keyboard, the terminal takes over again.
- **Quota left:** remaining Claude and Codex usage for the 5-hour and weekly windows, refreshed every minute,
  with the time until each one resets. It reads the numbers the tools themselves report and spends no tokens.

## 🧩 Pages and widgets

Swipe between pages. Each page is a 12 × 6 grid you arrange on the tablet itself: drag to move, pull the corner to
resize, and pick from 46 widgets or a ready-made template.

<table>
  <tr>
    <td><img src="docs/images/system.png" alt="System page"></td>
    <td><img src="docs/images/mac.png" alt="Mac page"></td>
  </tr>
  <tr>
    <td align="center">System: CPU, network, memory and hardware</td>
    <td align="center">Mac: processes, Docker, disks, volume and media</td>
  </tr>
  <tr>
    <td><img src="docs/images/time.png" alt="Time page"></td>
    <td><img src="docs/images/editor.png" alt="Page editor"></td>
  </tr>
  <tr>
    <td align="center">Time: word clock, world clocks, calendar, countdown, timer</td>
    <td align="center">Arrange pages and widgets right on the tablet</td>
  </tr>
  <tr>
    <td><img src="docs/images/weather.png" alt="Weather page"></td>
    <td><img src="docs/images/nowplaying.png" alt="Now playing card"></td>
  </tr>
  <tr>
    <td align="center">Weather: now, the next hours and the week, with sunrise and sunset</td>
    <td align="center">Now playing: cover, progress and controls for Music and Spotify on the Mac</td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/images/controls.png" alt="Control center page"></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Control center: quick toggles, Mac battery, now playing, volume, sun and moon</td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/images/developer.png" alt="Developer page"></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Developer: AI usage over the week, Git repositories, open apps and quota left</td>
  </tr>
</table>

| Group | Widgets |
| --- | --- |
| Time | Clock, analog clock, word clock, world clocks, calendar, sun and moon, time progress, countdown, quick timer, Pomodoro, stopwatch |
| Computer | Ring gauges (CPU, GPU, memory, disk), CPU and network charts, memory and disks, hardware, processes, volume, Docker containers, device batteries, Mac battery, quick toggles (dark mode, microphone, keep awake, display sleep, lock), computers, shortcuts, open apps (with their own icons), Git repositories, now playing, video, Touch Bar |
| AI | Claude Code and Codex sessions, quota left, usage today and over the week |
| Personal | Note, checklist, counter, breathing exercise, tablet battery, heading |
| Weather, data and home | Weather (now, hourly, 7 days, sunrise and sunset), air quality, webhook values, Home Assistant |

Also included: video from the tablet, from a folder on your Mac (streamed, never copied), YouTube videos and playlists played right in the widget, or any video address. **Send to tablet** on the Mac’s management page plays a link, a playlist or a file you pick there on the tablet at once;
several paired computers you can switch between; and five languages (English, Türkçe, Deutsch, Français, Español).

## 🚀 Install

📖 **Full installation and user guide:** [docs/guide/en.md](docs/guide/en.md) (pairing, every widget, Send to tablet, troubleshooting, uninstall).


1. Download **PanelX-x.y.z.dmg** from the [latest release](https://github.com/taarruzdark/panelX/releases/latest),
   drag **PanelX** to Applications and open it. It carries its own Python, so nothing else is needed.
2. The setup page walks you through the macOS permissions (Accessibility and Automation, shown as **PanelX**) and
   moves on by itself once each is granted.
3. Install **PanelX-x.y.z.apk** on the tablet (Android 7 or later), then pair it by scanning the QR code on the
   setup page.

PanelX runs in the background and starts when you log in. Open the app again whenever you want the management page.

> PanelX is not notarized by Apple yet. If macOS refuses to open it the first time, right-click the app,
> choose **Open**, then confirm.

## 🔄 Automatic updates

PanelX follows this repository’s releases. The Mac checks one minute after start-up and every six hours,
verifies each release’s Ed25519 signature and file digests, and updates itself in the background. The tablet
never goes online: it receives the new APK from the Mac and installs it after you confirm. Checking and installing
can be switched off under **Updates** on the management page.

## 🔒 Privacy

- No account, no cloud, no analytics. The tablet and the Mac talk directly over your local network (TLS with a
  pinned certificate) or USB.
- The Mac goes online only for the update check on GitHub and, if you add a weather widget, the forecast for the
  city you chose from [Open-Meteo](https://open-meteo.com) (no account or key). Spotify covers come from Spotify’s
  own image server. None of these requests carries data about you.
- Pairing uses a one-time code or QR that expires after two minutes, and each tablet can be removed at any time.

## 🛠️ Build from source

The developer guide (in Turkish) covers the agent, the Android build without Gradle, packaging and the release
workflow: [docs/GELISTIRME.md](docs/GELISTIRME.md). In short:

```bash
packaging/macos/build.sh   # PanelX.app, DMG and ZIP in dist/
android/build.sh           # tablet APK (needs JDK, Android 35 SDK and ZXing core)
```

Releases are built by GitHub Actions when a `v*` tag is pushed.

## License

[MIT](LICENSE). The Mac app ships a Python runtime and a few Python packages, and the tablet app ships ZXing;
each keeps its own license. The full list with licenses and sources is in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Mac, Touch Bar and other Apple product names are trademarks of Apple Inc.; Claude is a trademark of Anthropic;
Codex and ChatGPT are trademarks of OpenAI. PanelX is an independent project, not affiliated with any of them.
