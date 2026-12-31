# Cardo Connect 9.1: group-control protocol findings

Source: `Cardo Connect.apk` (`com.cardo.smartset`, versionName 9.1, build 1833), decompiled with jadx 1.5.7
to `~/src/AndroidStudioProjects/cardo_decompiled/` (outside this repo; derived from Cardo's code, do not commit).

Caveat: the APK is signed with the generic AOSP test certificate, so it was probably re-signed by a mirror.
Fine for reading the code; do not install it as the "real" app.

**Status:** code reading plus live tests against a PACKTALK EDGE (`PT EDGE`, `00:0A:9B:99:54:33`) from a Samsung S25.
Verified live: BLE connect and LE-only bonding, subscribe, Start group, Stop, and the group-info / member-list replies.
Not yet tested live: Join, Add riders, a rider actually joining (needs a second headset).

## Two kinds of group in the stock app

- **Bluetooth DMC grouping**: headset-to-headset mesh set up by the headset itself. The app only sends a few control
  packets to your own headset. No account needed. **This app uses it.**
- **Cloud intercom groups**: account-based (`IntercomGroupsApi`, `v1.1/groups/...`), VoIP. Not used.

## Transport: classic RFCOMM when the phone already has a classic link, otherwise BLE

If the headset already has an A2DP or hands-free link to the phone, the app opens an RFCOMM socket by service UUID
`CD007F80` and uses that (**verified live**: connected in about 0.5 s, same frames as BLE, no extra audio connection). When
there is no classic link, as when the headset is on another device, it uses BLE and never opens call or media profiles.

## BLE details

The app deliberately avoids classic Bluetooth so it never touches the call/media profiles (the headset is paired to a
separate MotoEye for calls and audio).

- Service `CD007F83-8B0B-11E6-AE22-56B6B6499611` (advertised), write characteristic `CD007F81` (props 0x08),
  notify characteristic `CD007F82` (props 0x30). Enable notifications via the CCCD. MTU 64.
- The Edge advertises connectable, public address, name `PT EDGE`, manufacturer data 0xA106. It was seen advertising only
  while not connected to the phone's audio; it may advertise only when it has a free connection slot (unconfirmed).
- Control writes need an encrypted link. Android pairs automatically on the ATT insufficient-authentication error
  (GATT status 5 or 15). The app does not call `createBond`. Pairing this way gives an **LE-only bond**: no A2DP/HFP, and
  the Edge does not become the active audio device. Pairing from Android Settings creates a dual-mode bond that does.
- RFCOMM was tried and dropped. Channel 12 on the Edge is the hands-free profile (`AT+BRSF`), not CAIP, and SDP UUIDs
  `CD007F80`/`CD007F83` are not needed over BLE. `RfcommTransport` is kept but unwired.
- Cardo devices are recognised by MAC prefix, as the stock app does: `00:0A:9B`, `00:02:5B`, `F8:23:87`.

## Outbound packets (CAIP64)

Control packet: `[0x30][eventHi][eventLo][extraLen][extra...]`. After connecting send the subscribe packet `22 F1 FF 80`.

| Action | Event | Bytes |
|---|---|---|
| Join a group (become member) | 0x2100 | `30 21 00 00` |
| Start a group (become leader) | 0x2101 | `30 21 01 00` |
| Delete group | 0x2102 | `30 21 02 00` |
| Cancel/close grouping | 0x2103 | `30 21 03 00` |
| Add riders (leader only) | 0x2104 | `30 21 04 00` |

Rename the headset: `12 <len> <UTF-8 name>` (SetFriendlyName, 15 characters max in the stock UI); read it with `04`. The
headset reports its name in a `42 <len> <name>` frame (UpdateFriendlyName). **Read from the stock code only, not yet
tested against the headset.**

Older CAIP9 headsets use opcode `0x20` with payload `00 D1 00` (start) / `00 D0 00` (join). Not supported.

## Inbound frames

Frames are `[opcode][payload]` with **no length byte**, and several can arrive in one notification. The app splits them
with a per-opcode length table (see `CaipDecoder.FRAME_LENGTHS`). Opcodes seen: 0x22 subscribe response, 0x50 (source state: `[1]` 4 phone music / 5 radio, high nibble of `[3]` radio state; 7 bytes), 0x51, 0x5F (DMC/IC bridge), 0x60
group header, 0x63 group event, 0x64, 0x65, 0x67, 0x68, 0x69, 0xC1, 0xD5 group info, 0xD7 member list, 0xD8 member
info, 0xD9 remote member state, 0xDA.

- **0x63 group event**: one byte. Role = `(b & 0xC0) >> 6` (0 idle, 1 member, 2 leader); event = `b & 0x3F`
  (0 idle, 1 start, 2 pass, 3 new member, 4 rejected, 5 full).
  - `63 81` = leader, start (reply to Start group).
  - `63 80` = leader role with idle event (reply to Stop). Pairing is over; treat it as not pairing.
  - `63 00` = idle.
- **0xD5 group info** (19 bytes): `[1..4]` call id, `[5..8]` capabilities, `[9..14]` creator address (LSB first),
  `[15]` 3x channel, `[16]` 2x channel, `[17]` this headset's node id, `[18]` group size.
- **Role from the stored group**: node 0 is the creator, so it is the leader; other nodes are members; size <= 1 is no group.
- **0xD7 member list**: `[1]` seq, `[2]` total, `[3]` count in this packet, then 7 bytes per member (6-byte address
  LSB first plus an id). Only the first 7 of 9 members have been seen so far.
- **0xD8 member info**: `[5..10]` address, `[11]` name length, `[12..]` name. Only the headset's own name has been seen.

## Acknowledgements and switching groups (read from the stock code, not yet tested live)

- The headset holds **one** group. Cardo Connect keeps its own history and writes a group back to switch.
- The headset sends member-list (0xD7) sequences one at a time and waits for an acknowledgement before sending the next,
  which is why only the first 7 members were ever seen. Acknowledge with `D1 D7 00 01 <seq>`.
- The app sends the same frames back to switch: the group info (`D5 ...`, as received) and then each `D7` sequence. The
  headset acknowledges each with `D1 <opcode> 00` (plus `01 <seq>` for member lists).

## Battery and settings backup (verified live, read-only)

- Battery service `51 <b>`: bit 7 is charging, bits 0..6 the percentage. While charging the headset cycles levels once a
  second (0, 50, 100, then 0, 25, 75, 100), so the app shows the peak over the last few seconds.
- Config blocks are read with `00 01 <type>` and reported as `40 <len> <type> <payload>`; they are written back with
  `10 <len> <type> <payload>`. Types read on the Edge: `00` user config, `02` volumes, `06` user config 2, `81` ASR threshold,
  `83` accessories, `84` equalizer profiles, plus `03` headset type and `04` software version (not written back).
  Writing back is **not yet tested**.
- Do **not** request type `85` (PackTalk mode): the Edge replies `40 00` and then streams empty `40 00` frames until the link
  is dropped.

## Behaviour notes

- Add riders succeeds only on the leader (confirmed from the stock code's `AddMoreRidersDMCOperation`).
- Starting a group and stopping before anyone joins leaves the stored group unchanged.
- The pairing between headsets happens over the radio; riders must be near each other.

## App behaviour

Single screen, three icon-only buttons (Start, Add riders, Join). Add riders is greyed unless the stored role is leader.
While the headset is pairing all three are disabled and a modal explains what is happening (leader: new group created,
waiting for riders; member: trying to join). The modal has a Stop button that sends the cancel packet. A foreground
service remembers the last headset, watches for its BLE advertisement with a low-power filtered scan and connects when it is seen (timed 3 s to 30 s retries only if scan permission is missing).

## Open items

- Test Join and Add riders with a second headset; see whether the stored group changes when a rider really joins.
- Confirm that acknowledging member-list sequences brings in the remaining members, and that replaying a remembered group switches it.
- Resolve member names (only pushed member-info frames carry them).
- Confirm the Edge does not reconnect classic audio to the phone over time.
- Confirm whether the Edge advertises only when it has a free slot.
