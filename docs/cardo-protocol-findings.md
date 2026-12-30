# Cardo Connect 9.1: group-creation protocol findings

Source: `Cardo Connect.apk` (`com.cardo.smartset`, versionName 9.1, build 1833), decompiled with jadx 1.5.7
to `~/src/AndroidStudioProjects/cardo_decompiled/` (outside this repo; derived from Cardo's code, do not commit).

Caveat: the APK is signed with the generic AOSP test certificate, so it was probably re-signed by a mirror.
Fine for reading the code; do not install it as the "real" app.

**Status: everything below is read from decompiled code. Nothing has been tested against a headset.**

## Two ways groups work in the app

| | Bluetooth DMC grouping | Cloud intercom groups |
|---|---|---|
| What it is | Headset-to-headset mesh group, set up by the headset itself | Account-based groups (name, image, invite links), joined over VoIP |
| App's role | Sends a few control packets to *your* headset | Calls Cardo's REST API (`IntercomGroupsApi`, `v1.1/groups/...`) |
| Auth | None | Cardo login and tokens required (not yet investigated) |
| Screens in the stock app | `mvp/quick_access/intercom/dmc/*` | `mvp/intercom_new/screen/group/create/*` (name, image, invite, done) |

**Recommendation: build the simplified app on DMC grouping.** It needs no account, no cloud and no API reverse
engineering, and it is the minimum "create group / add rider" flow. Cloud groups can come later if wanted.

## Transport

- Classic Bluetooth RFCOMM, service UUID `CD007F80-8B0B-11E6-AE22-56B6B6499611` ("CAIP64"). Older units use the generic
  SPP-style UUIDs in `com.cardo.bluetooth.BluetoothService` (`fa87c0d0-afac-11de-8a39-0800200c9a66`, `0000fd01-...`).
- BLE alternative (`caip64_bluetooth/ble/UUIDService`): service `CD007F80-...`, write characteristic `CD007F81-...`,
  read/notify characteristic `CD007F82-...`.
- Inbound framing (`ConnectedThread.checkForMultipleMessages`): `[opcode][len][payload × len][1 extra byte]`, and one read
  can hold several messages.

## Packets (CAIP64, newer headsets)

Outbound control packet: `[0x30][event_hi][event_lo][extra_len][extra...]` (`BluetoothPacketControl`; opcode `0x30` = `CAIP_CONTROL`).

| Action | Class | Event | Bytes |
|---|---|---|---|
| Start a group (this headset becomes master) | `DMCStartMaster` | 8449 = 0x2101 | `30 21 01 00` |
| Join a group (this headset becomes member) | `DMCStartMember` | 8448 = 0x2100 | `30 21 00 00` |
| Add more riders to an existing group | `DMCAddMoreRiders` | 8452 = 0x2104 | `30 21 04 00` |
| Cancel grouping mode | `DMCCancelGrouping` | 8451 = 0x2103 | `30 21 03 00` |
| Delete group | `Event_Grouping_Delete` | 8450 = 0x2102 | `30 21 02 00` |

Related opcodes: `CAIP_DMC_GROUP_INFO` (0xD5), `CAIP_DMC_GROUP_DELETE` (0xD6), `CAIP_DMC_GROUP_MEMBER_LIST`,
`CAIP_SRVC_GROUP_HEADER` (0x60) for group state pushed by the headset. The headset needs a service subscription
(`SubscribeToServices`) before it reports state.

## Packets (CAIP9, older headsets)

`DMCStartMaster`: opcode `0x20`, payload `00 D1 00`. `DMCJoinGroup`: opcode `0x20`, payload `00 D0 00`.

## What "create a group and add a member" looks like

From `DMCPairOperation` / `AddMoreRidersDMCOperation`:

1. Connect to the headset and subscribe to services.
2. Phone A: send start-master. Success is when the headset reports `GroupingStatus.MASTER`.
3. Phone B (new rider): send start-member. Success is when it reports `GroupingStatus.MEMBER`.
4. More riders: send add-riders on the master, then start-member on the new headset.

The pairing between headsets happens over the radio. The app only puts each headset into the right mode, so riders must be
physically near each other.

## Open questions

- Which headset model(s) and firmware? That decides CAIP9 vs CAIP64 and RFCOMM vs BLE.
- Does the headset require the app to have a prior bond/handshake? Not seen in the code, but untested.
- How the stock app sets the group name/header (`SendGroupHeader` / `SendGroupMember`) is not yet read; likely optional.

## Next steps

1. Confirm headset model; try the three packets from a small test app and log what the headset reports back.
2. If it works, build the one-screen app: Start group / Join group / Add riders.
