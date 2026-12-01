# PanelX — installation and user guide

**English** · [Türkçe](tr.md) · [Deutsch](de.md) · [Français](fr.md) · [Español](es.md)

PanelX turns an Android tablet into a touch panel for your Mac. It has two parts: **PanelX for Mac** (an app that
runs a small background service) and **PanelX for Android** (the panel itself). They talk directly over your local
network or a USB cable.

## Contents

1. [What you need](#1-what-you-need)
2. [Install PanelX on the Mac](#2-install-panelx-on-the-mac)
3. [Grant the macOS permissions](#3-grant-the-macos-permissions)
4. [Install the tablet app](#4-install-the-tablet-app)
5. [Pair the tablet](#5-pair-the-tablet)
6. [Pages and widgets](#6-pages-and-widgets)
7. [Widgets in detail](#7-widgets-in-detail)
8. [Videos and Send to tablet](#8-videos-and-send-to-tablet)
9. [AI sessions, quotas and answering from the tablet](#9-ai-sessions-quotas-and-answering-from-the-tablet)
10. [The management page](#10-the-management-page)
11. [Updates](#11-updates)
12. [Languages](#12-languages)
13. [Troubleshooting](#13-troubleshooting)
14. [Uninstall](#14-uninstall)
15. [Privacy](#15-privacy)

## 1. What you need

- A Mac with macOS 11 Big Sur or later (Apple Silicon or Intel). Nothing else: PanelX brings its own Python.
- An Android tablet with Android 7 or later. Larger screens (10" and up) work best; any orientation works.
- Both on the same Wi-Fi network, or a USB cable for a wired connection.

Windows support is planned; today the Mac app is the supported computer side.

## 2. Install PanelX on the Mac

1. Open the [latest release](https://github.com/taarruzdark/panelX/releases/latest) and download
   **PanelX-x.y.z.dmg**.
2. Open the disk image and drag **PanelX** onto **Applications**.
3. Open PanelX from Applications. PanelX isn’t notarized by Apple yet, so the first time macOS may refuse to open
   it: right-click (or Control-click) the app, choose **Open**, then **Open** again. On recent macOS versions you
   may instead need **System Settings › Privacy & Security › Open Anyway**.
4. On first launch PanelX installs its background service and opens the **management page** in your browser
   (`http://127.0.0.1:8766`). The service starts by itself every time you log in.

PanelX has no window or Dock icon. To get back to the management page, open the app again.

## 3. Grant the macOS permissions

The management page starts with a short setup. Each step has a button that triggers the macOS request; once you
allow it, the page moves on by itself.

| Permission | Shown as | Used for |
| --- | --- | --- |
| **Accessibility** | PanelX | Touch Bar keys and **Lock** send keyboard shortcuts to the app in front. |
| **Automation › System Events** | PanelX | Touch Bar keys and **Dark mode**. |
| **Automation › Music / Spotify** | PanelX | Asked the first time something plays: shows and controls the track. |
| **Local Network** | PanelX | Lets tablets find and reach the Mac over Wi-Fi. |

If you clicked **Don’t Allow** by mistake, open **System Settings › Privacy & Security**, find the list
(Accessibility, Automation, Local Network) and switch **PanelX** on.

## 4. Install the tablet app

1. On the tablet, open the release page and download **PanelX-x.y.z.apk** (or copy it from the Mac; the DMG also
   contains it as `PanelX.apk`).
2. Open the file. Android asks to allow installs from this source (your browser or file manager): allow it once,
   then tap **Install**.
3. Open **PanelX**. It runs full screen and keeps the screen on while it is open.

If you previously installed a development build signed with a different key, Android refuses the update; uninstall
the old PanelX once and install the release APK.

## 5. Pair the tablet

Pairing gives the tablet its own key for this Mac. Codes expire after two minutes and work once.

**With the camera (Wi-Fi):**
1. On the Mac’s management page, under **Devices**, click **Create code**. A QR code appears.
2. On the tablet, tap the settings button (bottom right) or long-press the clock, open **Computers** and choose
   **Scan QR code**. Point the camera at the Mac screen and tap **Pair**.

**Without the camera:** copy the **Wi-Fi pairing key** shown under the QR code and paste it into the field on the
tablet’s **Computers** screen.

**Over USB:** connect the tablet, run `adb reverse tcp:8767 tcp:8767` on the Mac, then type the eight-digit code on
the tablet.

Pair several computers if you like and switch between them on the **Computers** screen or with the **Computers**
widget. To remove a tablet, use **Remove** next to it on the management page.

## 6. Pages and widgets

- **Swipe** left and right to change pages; the dots at the bottom show where you are.
- Open **Settings › Pages** (settings button bottom right, or long-press the clock) to edit:
  - **Drag** a widget to move it, **drag its lower-right corner** to resize it. Each page is a 12 × 6 grid and
    widgets never overlap. Changes save immediately.
  - **Add widget** shows the catalog; tap one to place it.
  - Tap a widget to see its **Settings** (cities for world clocks, place for weather and air quality, a date for the
    countdown).
  - **New page** starts empty or from a template: Home, System, Desk, Media, Smart home, AI, Control, Time, Mac,
    Weather, Control center, Developer. **Rename**, **Move**, **Apply template** and **Delete page** manage pages.
- Holding the tablet upright stacks widgets in reading order.

## 7. Widgets in detail

**Time:** clock (with the computer’s battery underneath), analog clock, word clock, world clocks, calendar, sun and
moon (day arc, sunrise/sunset, moon phase; worked out on the tablet), time progress, countdown, quick timer,
Pomodoro, stopwatch.

**Computer:**
- **CPU, GPU, Memory, Disk** gauges, CPU and network charts, **Hardware** (usage bars with history, memory pressure,
  battery, uptime), processes, disks, Docker containers, device batteries (Apple keyboards, mice, AirPods).
- **Mac battery:** charge, time left or to full, power, adapter, cycles and health.
- **Touch Bar:** keys that follow the app in front on the Mac (browsers, Finder, code editors, terminals, chat apps,
  Music, Spotify, Keynote; system keys for others) with volume keys on the right.
- **Quick toggles:** dark mode, microphone on/off, keep awake, display sleep, lock.
- **Now playing:** the track in Music or Spotify with cover, seekable progress, previous/play/next and volume.
- **Open apps:** the Mac’s open apps with their icons; tap to bring one forward.
- **Shortcuts:** apps you enable on the management page. **Volume:** slider for the Mac’s output.
- **Git repositories:** branch, changes, conflicts, ahead/behind and last commit of folders you add on the
  management page.

**AI:** sessions, quota left, usage today and this week.

**Personal:** note, checklist, counter, breathing exercise, tablet battery, heading.

**Weather, data and home:** weather (now, hourly, 7 days), air quality, webhook values, Home Assistant.

## 8. Videos and Send to tablet

The **Video** widget plays:
- videos on the tablet (**Pick on tablet**),
- videos in the Mac’s PanelX videos folder (`~/Movies/PanelX`), streamed without copying,
- YouTube videos, playlists, Shorts and `youtu.be` links, inside the widget,
- direct video addresses (MP4, HLS…), and other web pages in the browser.

**Send to tablet** (management page › Video sources) plays something on the tablet right away:
- paste a YouTube video, a YouTube playlist or a video address and click **Play on tablet**, or
- pick a video file on the Mac and click **Upload and play** (it is copied into the videos folder), or
- click **Play on tablet** next to a saved link or a folder video.

The tablet switches to the page with the Video widget. If no page has one, a full-screen player opens; close it
with ✕.

## 9. AI sessions, quotas and answering from the tablet

- **AI sessions** lists open Claude Code and Codex sessions: **Working**, **Waiting for reply** (it needs you: a
  permission or a question) or **Done**. When one starts waiting, the tablet chimes and shows a banner; the clock
  line shows how many are waiting.
- **Quota left** shows Claude and Codex usage left for the 5-hour and weekly windows, with reset times; it
  refreshes every minute and spends no tokens.
- **AI usage** adds up today’s and the last seven days’ tokens from the tools’ local logs.
- **Answer from the tablet** (Claude Code): on the management page, under **Answer Claude Code from the tablet**,
  click **Install**. While the Mac has been idle for a minute, permission questions appear on the tablet as
  **Allow / Deny**, and finished turns as a reply card. As soon as you use the Mac again, the terminal takes over.
  Restart open Claude Code sessions after installing. **Remove** takes the hooks out again.

## 10. The management page

Open PanelX (or `http://127.0.0.1:8766`) to reach it. Sections:
**Setup** (permissions), **Computer** and **Devices** (pairing, removing tablets), **Shortcuts**, **Video sources**
(Send to tablet, saved links), **Webhook cards**, **Updates**, **Git repositories**, **Answer Claude Code from the
tablet**, **Home Assistant**. The language menu is in the sidebar.

## 11. Updates

PanelX checks this project’s releases one minute after start and every six hours. It installs only releases whose
signature it can verify, in the background. The tablet gets its update from the Mac: a **Update tablet** button
appears in the tablet’s settings bar, and Android asks you to confirm. Under **Updates** on the management page you
can **Check now** or turn automatic checking and installing off.

## 12. Languages

PanelX speaks English, Türkçe, Deutsch, Français and Español. By default each side follows its device’s language.
Change it on the tablet under **Settings › Language** and on the Mac in the management page’s sidebar.

## 13. Troubleshooting

| Problem | What to try |
| --- | --- |
| macOS won’t open PanelX | Right-click › **Open**, or **System Settings › Privacy & Security › Open Anyway**. |
| The tablet can’t find the Mac | Same Wi-Fi network? Allow **Local Network** for PanelX; guest or “client isolation” networks block devices from seeing each other. Try USB. |
| Pairing code rejected | Codes last two minutes and work once: create a new one. |
| Touch Bar keys or Lock do nothing | Allow **Accessibility** and **Automation › System Events** for PanelX. |
| Now playing stays empty | Only Music and Spotify are supported; allow **Automation** for them when asked. |
| Quota shows no data | Claude Code / Codex must be installed and signed in on this Mac. |
| Tablet update fails with “signed with another key” | Uninstall PanelX on the tablet once, install the release APK, pair again. |
| The management page doesn’t open | Open PanelX again. Logs: `~/Library/Logs/PanelX/`. |

## 14. Uninstall

Run **PanelX Kaldır.command** (“PanelX Uninstall”) from the disk image; it asks its questions in Turkish: type `e` for yes. It removes the Claude Code hooks, the background service,
app files and logs, and asks whether to keep pairings (`~/.yerel-panel`). Then move PanelX to the Trash. On the
tablet, uninstall the app as usual.

## 15. Privacy

No account, cloud or analytics. The tablet talks only to the computers it is paired with, over TLS with a pinned
certificate or USB. The Mac goes online only to check for updates on GitHub and, if you add them, for the weather
and air-quality widgets (Open-Meteo) and Spotify cover images. Third-party components and their licenses are listed
in [THIRD_PARTY_NOTICES.md](../../THIRD_PARTY_NOTICES.md).
