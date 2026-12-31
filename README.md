# Cardo Groups

A one-screen Android app for managing groups on a Cardo PACKTALK EDGE headset. The stock Cardo Connect app takes too many
taps to start a group or add a rider. This one has three square icon buttons.

| Button | Action |
|---|---|
| Start group | Make this headset the group leader and open pairing |
| Add riders | Reopen pairing on an existing group (leader only, greyed otherwise) |
| Join group | Make this headset a member and join a nearby leader |
| Switch group | List remembered groups and switch back to one (experimental, see Status) |

While the headset is pairing, all three buttons are disabled and a modal says what is happening ("New group created,
waiting for riders to join" or "Joining a group"). The modal has a Stop button that cancels pairing.

## Features

- Remembers the last headset and reconnects automatically. A foreground service passively watches for its BLE
  advertisement (a hardware-filtered low-power scan) and connects only when it is seen, so there is no polling of
  connection attempts. It also starts after a reboot.
- Settings (menu): rename the headset, set its model, and back up or restore its settings.
- Battery level (and charging) is shown on the main screen and in the notification, which also shows the connection mode and the group.
- The Bluetooth log (every packet sent and received) is under the menu at the top left.
- If no headset is saved, shows a list of nearby and paired devices to choose from (Cardo devices first).
- Status line shows the connection and the headset's role, for example "Connected (BLE) · Group leader of 3".
- **BLE, or the existing classic link.** If the headset is already connected to the phone for audio, the app uses that link. Otherwise it uses BLE only and never opens classic call or media profiles, so it does not compete with another device (such as a
  helmet unit) that the headset uses for calls and audio. Pairing happens automatically on the first control write and
  creates an LE-only bond.

## Status

Tested live on a PACKTALK EDGE with a Samsung S25: connect and bond, Start group, Stop, and decoding of the group state.
Join, Add riders and Switch group are implemented but not yet tested live, because they need a second headset. Only the Edge is
supported (CAIP64 protocol). Older CAIP9 headsets are not.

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

1. Put the headset in range and turn it on. Do **not** pair it in Android Settings; that creates a dual-mode bond that
   connects call and media audio.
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
  RfcommTransport.kt     classic RFCOMM transport (kept, currently unused)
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
- The log at the bottom of the screen shows every packet sent and received. The same lines go to logcat under the tag
  `CardoGroups`.

## Disclaimer

Unofficial and not affiliated with Cardo Systems. Use at your own risk.
