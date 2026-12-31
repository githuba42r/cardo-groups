# Cardo Groups

A one-screen Android app for managing groups on a Cardo PACKTALK EDGE headset. The stock Cardo Connect app takes too many
taps to start a group or add a rider. This one has four square icon buttons.

**Download:** [latest release](https://github.com/githuba42r/cardo-groups/releases/latest) (signed APK, sideload it on
Android 8.0 or newer).

| Button | Action |
|---|---|
| Start group | Make this headset the group leader and open pairing |
| Add riders | Reopen pairing on an existing group (leader only, greyed otherwise) |
| Join group | Make this headset a member and join a nearby leader |
| Switch group | List remembered groups and switch back to one (experimental, see Status) |

Under the buttons, two wide buttons mute the microphone and mute the group (the icon crosses out while muted).

While the headset is pairing, all four buttons are disabled and a modal says what is happening ("New group created,
waiting for riders to join" or "Joining a group"). The modal has a Stop button that cancels pairing.

## Features

- **Title and status.** The title shows the headset model and name, for example "PT Edge: PhilG". The model is read from
  the headset's serial number. The status line shows the connection and the group, for example
  "Connected (BLE) · Group leader of 3", or "Waiting for PhilG" / "Auto connect off" when there is no link.
- **Battery.** The level, and whether it is charging, is shown on the main screen and in the notification.
- **Members.** The group's members are listed under the buttons, you first and then the leader. Riders the headset has
  not named show as "Unknown" (greyed). Tap a rider to give them a name; it is remembered against their Bluetooth
  address and used in later groups.
- **Groups.** Complete groups (group info and all members) are remembered. Tap the group heading to name or rename the
  current group. Switch group lists the remembered groups, and long-pressing one renames or forgets it.
- **Mute alerts** (Settings). The app speaks "Microphone muted", "Group on" and so on when a mute changes, including when
  you use the headset's own button. An optional beep every 30 seconds while muted (one beep for the microphone, two for
  the group). They play on the phone, so you hear them in the headset only when it is the phone's audio device.
- **Keep phone media** (Settings, Edge only, off by default). Watches what the headset is playing; if it goes to the radio
  the app sends "radio off" and, if that does not work, the media/radio toggle, and says "Back to phone media".
- **Notification.** Shown only while the headset is connected: the headset title, the connection mode, the group (its
  name, or "Group member of N") and the battery.
- **Menu** (top left): Change headset, an Auto reconnect switch, Settings, How to use and About (version, build date, author and links to GitHub and the releases page).
- **Auto reconnect.** On by default. A foreground service passively watches for the headset's BLE advertisement (a
  hardware-filtered low-power scan) and connects only when it is seen, so there is no polling of connection attempts. It
  also starts after a reboot. Turning it off disconnects from the headset and stops scanning, so Cardo Connect can use
  the headset; the buttons still connect on demand.
- **Settings.** Rename the headset (15 characters), and back up or restore its settings. A backup reads the headset's
  configuration blocks (user config, volumes, ASR threshold, accessories and equalizer profiles) into the app, up to five
  kept. Restore writes the newest backup back. Backups live in the app's data, so uninstalling the app deletes them.
- **Bluetooth log.** Every packet sent and received. The screen is still in the app but its menu entry is hidden for now; the same lines go to logcat under the tag `CardoGroups`.
- If no headset is saved, the app shows a list of nearby and paired devices to choose from (Cardo devices first).

## How the app talks to the headset

The app picks the transport each time it connects:

- **Classic RFCOMM, over the headset's existing link to the phone.** If the headset is already connected to the phone
  (for audio or hands-free), the app opens a classic Bluetooth RFCOMM socket on that paired connection. It connects in
  about half a second and carries the same frames as BLE.
- **BLE, when the headset is connected to another device.** If the headset is not connected to the phone, for example
  because it is paired to a helmet unit such as a MotoEye for calls and audio, the app uses BLE only. It never opens call
  or media profiles, so it does not take audio away from the other device. Pairing happens automatically on the first
  control write and creates an LE-only bond.

## Supported headsets

| Headset | Support |
|---|---|
| PACKTALK EDGE (CAIP64) | Tested: connect, groups, battery, rename, backup |
| PACKTALK SLIM, PACKTALK BOLD | **Implemented from the Cardo app's code, never run on a real headset.** They use the older CAIP9 protocol over classic RFCOMM (UUID `CD007F85`, then channel 12). Start, Join, Add riders, Stop, group state, member names, battery (coarse, no charging flag), model and group mute are written; remembered groups and Switch use the headset's group-write packets. Not available: renaming, settings backup and the microphone mute. The headset must be paired in Android Settings first, and it reconnects when its classic link comes up (no BLE presence scan). See [docs/cardo-caip9-findings.md](docs/cardo-caip9-findings.md). |
| FREECOM, SPIRIT and other older headsets | Not supported |

The app picks the protocol from the model, which it learns from the factory name ("PT BOLD", "PACKTALK SLIM"). A Slim or
Bold that was renamed before this app first saw it is treated as an Edge and will not connect. If you try one, the
logcat (tag `CardoGroups`) shows what it answers; please report what you see.

## Status

Tested live on a PACKTALK EDGE with a Samsung S25: connect over BLE and RFCOMM, Start group, Stop, group state decoding,
member lists, remembered groups, renaming the headset, battery and settings backup. Join, Add riders, Switch group and
settings restore are implemented but not yet tested live, because they need a second headset or write to the headset.

## Requirements

- Android 8.0 (API 26) or newer. Built against API 36.
- A Cardo PACKTALK EDGE (or another CAIP64 headset that advertises over BLE).
- Permissions requested at first launch: Bluetooth connect, Bluetooth scan (not used for location) and notifications.

## Build

Prerequisites:

- JDK 17. `gradle.properties` points `org.gradle.java.home` at `/usr/lib/jvm/java-17-openjdk` (Arch Linux). Change that
  line, or remove it and set `JAVA_HOME`, on other systems.
- Android SDK with platform 36 and build tools. Create `local.properties` (it is git-ignored):

  ```
  sdk.dir=/path/to/Android/Sdk
  ```

Toolchain: Android Gradle Plugin 8.9.1, Kotlin 2.0.21, Gradle 8.11.1 (via the wrapper).

```
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # unit tests (packet encoding, device detection, frame decoder)
```

Install on a connected device (USB or wireless adb):

```
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or open the folder in Android Studio and run the `app` configuration.

## Releases

Pushing to `master` runs `.github/workflows/release.yml`: it picks the next version from conventional commits (`feat` is
minor, `fix`/`perf` is patch, `!` is major), tags it and publishes a signed APK as a GitHub Release. It can also be run
by hand from the Actions tab. Signing uses the repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and
`KEY_PASSWORD`; `scripts/setup-gh-secrets.sh` creates them from the local keystore. A signed local build:
`./gradlew assembleRelease -PkeystoreProperties=/path/to/keystore.properties`.

## First run

1. Put the headset in range and turn it on. If the headset is used with another device for audio, do **not** pair it in
   Android Settings; that creates a dual-mode bond that connects call and media audio, and the app then uses RFCOMM
   instead of BLE.
2. Open the app and grant the permissions. Pick the headset from the list if it is not found automatically.
3. The first control command makes Android show a pairing prompt. Accept it.
4. Tap a button.

## Project layout

```
app/src/main/java/com/a42r/cardogroups/
  MainActivity.kt        single screen, button state, pairing modal, headset chooser
  CardoService.kt        foreground service: connection, retry, BLE presence scan, bond handling
  CardoConnection.kt     tries transports, sends the subscribe packet, logs traffic
  BleTransport.kt        BLE GATT transport (write CD007F81, notify CD007F82)
  RfcommTransport.kt     classic RFCOMM transport, used when the headset already has a classic link to the phone
  BlePresenceScanner.kt  low-power scan to detect the saved headset
  CardoDiscovery.kt      one-shot scan used by the chooser
  CaipPackets.kt         outbound control packets
  CaipDecoder.kt         inbound frame splitter and group-state decoder
  CardoDevices.kt        Cardo MAC-prefix detection, saved headset
  BootReceiver.kt        restarts the service after boot
docs/cardo-protocol-findings.md   protocol and reverse-engineering notes
```

## Protocol

See [docs/cardo-protocol-findings.md](docs/cardo-protocol-findings.md) for the packets, reply formats and BLE behaviour.
The notes come from reading Cardo Connect 9.1 and from live tests. The decompiled Cardo source is not part of this
repository.

## Troubleshooting

- **Nothing connects:** the Edge appears to advertise only while it has a free connection slot. Disconnect another
  device from it, or restart the headset.
- **Pairing declined:** tap any button to try again and accept the prompt.
- **Audio jumps to the headset:** the headset is bonded in Android Settings. Forget it there and let the app re-pair it.
- **Add riders greyed out:** this headset is not the group leader. Only the leader can add riders.
- logcat (tag `CardoGroups`) shows every packet sent and received. The same lines go to logcat under the tag
  `CardoGroups`.

## Disclaimer

Unofficial and not affiliated with Cardo Systems. Use at your own risk.
