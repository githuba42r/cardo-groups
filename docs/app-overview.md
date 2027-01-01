# Cardo Groups: app overview (for an AI agent)

## What it is
A simplified Android companion app for Cardo PACKTALK motorcycle headsets. The stock Cardo Connect app is too complicated and needs too many taps, so this app does only the everyday job: managing intercom groups and muting, with as few taps as possible. Package `com.a42r.cardogroups`, Kotlin, View-based UI (Material 3), minSdk 26, target 36.

## Who uses it, and how
A rider, often wearing gloves, glancing at the phone. Large touch targets and one-tap actions matter more than decoration. The app stays connected to one remembered headset and reconnects on its own.

## Main screen
- Title: headset model and name, for example "PT Edge: PhilG". The battery level and charging state sit in the header.
- Status line: "Connected", "Waiting for <name>", "Auto connect off" or "Not connected". Tapping it connects once when the headset is not connected.
- Four square icon buttons: **Start group**, **Add riders** (leader only), **Join group**, **Switch group** (pick a remembered group).
- Two wide buttons: **Mute mic** and **Mute group**.
- Optional media row (off by default): previous, play/pause, next. Play/pause shows the current state. Long press opens the playing media app.
- Member list for the current group. Unknown riders are greyed out. Tap a rider to name them. The group can be named.
- Group, mute, rename and backup controls are greyed out while the headset is not connected. Media controls always work, because they talk to the phone.
- Hamburger menu: "Update available" (only when a newer release exists), Change headset, Auto reconnect switch, Settings, How to use, About.

## Settings
- Rename the headset (closes the screen on success).
- Back up and restore the headset settings.
- Mute alerts: voice prompts when muting or unmuting, and an optional 30-second beep while muted.
- Media: show the media controls on the main screen, and "Keep phone media".
- The rename and backup options need a connected Edge. They are unavailable on Bold and Slim.

## About
Version, build date, author, links to the GitHub page and releases, and a disclaimer.

## How it works
- A foreground service (`CardoService`) owns the headset connection and all state. The activities bind to it and show what it reports.
- **Protocols:** the PACKTALK Edge uses CAIP64. Bold and Slim use CAIP9 (implemented from Cardo's decompiled code, untested on hardware). The app picks the protocol from the headset model. It reads the model from the serial number (Edge) or the headset type setting (Bold and Slim).
- **Transport:** Edge uses BLE presence-scan plus connect. It uses classic RFCOMM when the headset already has a classic link to the phone. Bold and Slim use classic RFCOMM only.
- **Auto reconnect:** it remembers the last headset. Switching it off disconnects and stops scanning, so the Cardo Connect app can use the headset.
- **Keep phone media:** if the headset switches to radio, the app sends it back to phone audio and presses play on the phone. This is Edge only.
- **Notification:** shown only while connected (it is the foreground-service notification). It shows the model and name, connection mode, group and battery. It also has an Update button when a newer release exists.
- **Updates:** the app checks the latest GitHub release at startup and every 6 hours. From the menu or the notification it downloads the APK and opens Android's installer.
- **Persistence:** SharedPreferences "cardo" holds the remembered headset, groups, rider names and settings.

## Repository
`github.com/githuba42r/cardo-groups`. Conventional commits drive the releases: `feat:` bumps the minor version, `fix:` the patch version, and `ci:` or `docs:` release nothing. A GitHub Actions workflow builds a signed APK and publishes it. More detail is in `README.md` and the `docs/cardo-*-findings.md` files.

## Not possible
- Muting a single rider: the protocol only has own-mic mute and whole-group mute.
- Copying Cardo's icons or branding.
