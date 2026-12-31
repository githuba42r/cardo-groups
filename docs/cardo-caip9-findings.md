# Cardo Connect 9.1: CAIP9 (PACKTALK BOLD / SLIM) findings

Source: decompiled `cardo_decompiled/sources/com/cardo/...` only. Paths below are relative to `com/cardo/`.
Tags: **[code]** read directly, **[infer]** inferred from code structure, **[guess]** not verifiable from the decompile.

## 1. CAIP9 vs CAIP64 selection, transport

**No per-model switch exists. [code]** The type is decided by which transport connects first.

- `bluetooth/CAIPConnectionHandler.java`: `onConnectedDeviceListeners()` creates *both* a BLE service and a classic service, then `connect()` starts BLE immediately and classic after `delay(1000)`.
  - Classic `ConnectThread.run()` additionally `sleep(5000)` before `socket.connect()` (`caip64_bluetooth/BluetoothService.java`).
  - Default `caipType = CAIPType.CAIP9`.
- Handler messages decide:
  - `HandlerType.BLUETOOTH_BLE` (sent by `BLEService.onConnectionReceived`): type = `CAIP64`, `CAIP64MessagesHandler` installed, classic socket stopped.
  - `HandlerType.BLUETOOTH_CLASSIC` (sent by classic `connected()`): type = `CAIP9`, `CAIP9MessagesHandler` installed, BLE stopped.
- `CachedDevice.supportsOnlyBleConnection` is set when GATT service `CD007F83-8B0B-11E6-AE22-56B6B6499611` is found (`caip64_bluetooth/ble/BLEService.updateCachedDeviceByUUID`). It only controls whether the BLE link is kept after a drop.
- `smartset/utils/device/DeviceSupportUtils.java` and `CardoDeviceSupportUtils.java` only branch on `Device.caipType` (e.g. `isPhase1Device()` returns false for CAIP9).
  - They do not decide the transport.
  - `DeviceTypeCardo.packtalkBold("PACKTALK BOLD")`, `packtalkSlim("PACKTALK SLIM")` and `packtalkBoldDucati` are plain name/folder entries.
- Device model comes from the `hsType` setting (see section 4), not from the CAIP type.

**Bold/Slim [infer]:** their HS-type IDs (28, 29) live in the legacy CAIP9 `HSTypeConfig` table and in `VersionChecker.packtalkFamily` (min public version 5.0). The CAIP64 path has no Bold/Slim-specific code. So they run CAIP9 over classic RFCOMM. A BLE-capable Bold would hypothetically win the race and be treated as CAIP64, but nothing in the code suggests they expose `CD007F83`. **[guess]** that they don't advertise it.

### CAIP9 transport (classic RFCOMM)

Class `caip64_bluetooth/BluetoothService.java` (the `bluetooth/BluetoothService.java` copy is the older duplicate, same logic).

| Item | Value |
|---|---|
| Primary open method | Reflection `BluetoothDevice.createRfcommSocket(int)` with **fixed RFCOMM channel 12** (no SDP) |
| Fallback (only if the reflective method is missing) | `createInsecureRfcommSocketToServiceRecord(PRO1_UUID)`, `PRO1_UUID = CD007F85-8B0B-11E6-AE22-56B6B6499611` |
| Other UUIDs in `caip64_bluetooth/ble/UUIDService.java` | `CD007F80-...` (also named `CAIP64_RFCOMM_UUID`), `CD007F83-...` (BLE-only service), write `cd007f81-...`, notify `cd007f82-...`, `CAIP9_UUID_ENDING = -0000-1000-8000-00805F9B34FB` |
| Whitelist | `DeviceConnection.allowedAddresses` prefix list on the MAC (OUI); device must be bonded (headset profile listener) |

Whether channel 12 is what an SDP lookup of `CD007F85` returns on the Bold/Slim is **[guess]**. If a client can do SDP, try UUID `CD007F85` first and fall back to channel 12.

## 2. CAIP9 framing **[code]**

`bluetooth/packet/BluetoothPacket.java`:

```
TX:  [ver=0x09][len = payload length][opcode][payload ...]     (no checksum, no terminator)
```

- `getVersion()` defaults to 9. `GetVersion` overrides the version byte to **3**, giving `03 00 00`.
- Inbound reader (`BluetoothService.ConnectedThread.checkForMultipleMessages`): split a read buffer into frames of `(buf[i+1] + 3)` bytes (`ver, len, opcode, payload`). Stops on `len==0`. It reads up to 1024 bytes per `read()`, with no cross-read reassembly.
- Inbound index conventions in the handlers use whole-frame indices: `d[0]=ver, d[1]=len, d[2]=opcode`.

### Opcodes seen

| Dir | Opcode | Meaning |
|---|---|---|
| TX | `0x00` (ver 3) | GetVersion: `03 00 00` |
| TX/RX | `0x01` | GetSettings. TX payload is pairs `[settingType][0]`, empty = all. RX reply has the same opcode. |
| TX/RX | `0x02` | SetSettings, payload is `[type][len][data]...`. RX is the ack, `d[3]` = setting type. |
| TX | `0x03` | GetDeviceName (payload `0x26`). Legacy; name actually arrives via service 21. |
| TX | `0x10` | RegisterServices (subscribe), payload = list of service IDs |
| RX | `0x81` | SettingsUpdate (unsolicited settings change) |
| RX | `0x82` | ServicesUpdate, `d[3]` = serviceId |
| RX | `0x2A` | SwitchModeReady. App clears group cache and re-subscribes after a short delay. |
| TX | `0x20` | Command event: payload `[00][cmd][00]` (see section 3) |
| TX | `0x23` | SetDeviceName (decimal char array) |
| TX | `0x25` | Grouping set/get: payload `[subCmd][len][params]` (see section 3) |
| TX | `0x26` | DMC unicast (private chat) |
| TX | `0x27` | DMCBridge, payload `06` |
| TX | (value not resolved) ConnectivityAckReq | opcode alias `UPGRADE_EARBUDS_IN_CASE_CFM`, payload `03 <channelIdx>` (IC) or `01 00` (HFP) |

Opcode names in the code are aliases borrowed from OTA `OpCodes` (e.g. `UPGRADE_COMPLETE_IND_WITH_STATUS = 37 = 0x25`, `UPGRADE_PUT_EARBUDS_IN_CASE_REQ = 35 = 0x23`). Treat the numeric values as authoritative.

### Connect handshake in `CAIP9MessagesHandler` **[code]**

1. `CAIPConnectionHandler.stateConnected()` sends `GetVersion` (`03 00 00`).
2. Reply `d[0]` (the frame's version byte) must be `>= 8` (`VersionChecker.checkDeviceVersion(int)`), otherwise NOT_SUPPORTED.
3. Send `GetSettings` (all). The reply opcode `0x01` populates `HeadsetConfigsHelper` (hsType, serial, public version, PPF...).
4. Send `GetSettings` again for `ADDITIONAL_NEEDED_PARAMETERS`.
5. After the supported check, call `registerAllServices()`. After 500 ms send `RegisterServices` payload (**subscribe**):

```
09 09 10  02 00 15 03 01 05 06 12 07
          CONNECTIVITY, STATE, FRIENDLY_NAME, DISCONNECT, BATTERY, GROUPING_V2, UPDATE(topology), FM_SHARING, UNICAST
```

Service ids (from `serviceDescription`/`serviceMessageHandler`):

| id | name | id | name |
|---|---|---|---|
| 0 | STATE | 6 | UPDATE (topology / in-range) |
| 1 | BATTERY | 7 | UNICAST |
| 2 | CONNECTIVITY | 8 | BRIDGE (listed, not handled) |
| 3 | DISCONNECT | 18 (0x12) | FM_SHARING |
| 5 | GROUPING_V2 | 21 (0x15) | FRIENDLY_NAME |

`ConnectionState.CONNECTED` is posted only after the first FRIENDLY_NAME (service 21) notification arrives.

## 3. Grouping (DMC) over CAIP9

Classes in `bluetooth/packet/messeges/dmc/`, wiring in `smartset/operations/dmc/**` (each Operation has `getPacketToSendCAIP9()` and `getPacketToSendCAIP64()`).

### Commands **[code]**

All are opcode `0x20`, payload `00 <cmd> 00`, so the frame is `09 03 20 00 <cmd> 00`.

| Action | Class | cmd | Full frame |
|---|---|---|---|
| Start group (become leader / master pairing) | `DMCStartMaster` | `0xD1` | `09 03 20 00 D1 00` |
| Add more riders (same as start, already leader) | `AddMoreRidersDMCOperation` -> `DMCStartMaster` | `0xD1` | same |
| Join group (member pairing) | `DMCJoinGroup` | `0xD0` | `09 03 20 00 D0 00` |
| Cancel / stop pairing, leave | `DMCEndGroup` (used by `DMCStopPairing`) | `0xD7` | `09 03 20 00 D7 00` |
| Delete group | `DMCDeleteGroup` | `0xD4` | `09 03 20 00 D4 00` |
| Mute group toggle | `DMCMuteGroup` | `0xF2` | `... F2 00` |
| Talk toggle | `DMCTalkToggle` | `0xF1` | `... F1 00` |
| DMC to IC switch | `DMCtoICSwitch` | `0xCB` | `... CB 00` |
| Bridge toggle | `DMCBridge` | opcode `0x27`, payload `06` | `09 01 27 06` |

`DMCPairOperation(type)`: `MASTER` sends StartMaster (success when grouping status becomes MASTER), `MEMBER` sends JoinGroup (success on MEMBER). `DMCStopPairing` succeeds when status is IDLE. There is also a 180000 ms (3 min) pairing timeout in `DMCGroupingService`, after which the app sends `DMCStopPairing`.

### Inbound state **[code]**

State service (id 0, `HeadsetStateHelper`): `d[5]` = `StateType`. Examples: `0 limbo, 1 connectable, 2 discoverable, 3 connected, 12 A2DP streaming, 15 icStatePairing, 16 icStateConnecting, 17 icStateActive, 22 FM, 23 AUX, 24 voiceMenu`.

From `d[7]` the frame is a list of module records `[moduleType][len][len bytes]`:

| moduleType | module | moduleType | module |
|---|---|---|---|
| 1 | HFP | 8 | DMC (`[mode 0=legacy,1=DMC][state 0=ready,1=talk,2=MUTE]`) |
| 2 | GPS | 9 | DMC_UNICAST |
| 3 | IC | 10 | BRIDGE |
| 4 | A2DP | 11 | FM_SHARING |
| 5 | AUX | 12 | **DMC_ACTIVE_GROUPING** (`[0=IDLE, 1=MEMBER, 2=MASTER]`) |
| 6 | MUSIC_SHARING | 13 | EQUALIZER |
| 7 | FM | | |

- **Pairing in progress vs idle, and role:** `DMC_ACTIVE_GROUPING` record. IDLE=0, MEMBER=1, MASTER=2.
  - Operations treat MASTER/MEMBER reached after a command as "pairing started / paired".
  - It is not clear from the code whether MASTER/MEMBER also means "pairing window open" or only "in a group". The app uses it for both. **[infer]**
- **No group present:** `GroupingRecord.isNoGroupAvailable()` is true when the header name (hex of maskMSB+maskLSB) is all `F` or all `0`.
- **Role from header:** `GroupingRecord.getGropeRole()` returns MEMBER if `memberID != 0`, else CREATOR (`GroupRole.CREATOR=1, MEMBER=0`).
- **Group-event strings:** GROUPING_V2 sub-service 5 with a zero BD address (`00 00 00`) and name `"joined"`, `"rejected"` or `"full"` is a status notification (`GroupNotificationType`), not a rider.

### GROUPING_V2 service (id 5), RX `09 .. 82 05 ..` **[code]**

`d[5]` is the sub-service, with its payload at `d[7 .. 7+d[6])`:

| d[5] | meaning | payload |
|---|---|---|
| 2 | group header | `GroupHeader`: `[0]memberID, [1]numUnits, [2]maxNumber, [3]maskMSB, [4]maskLSB, [5..6]riders bitmask (MSB,LSB), [7..8]unicast bitmask` |
| 3 | rider record response (reply to GetRider) | `[0..2]BD addr high/mid/low, [3]riderId, [4..6]capabilities, [7]nameLen, [8..]name UTF-8` |
| 4 | ack of a set (group header / rider write) | the app waits for `d[5]==4` before sending the next `SetRider` |
| 5 | rider name update (unsolicited) | rider record layout; the two bytes at `d[3..4]` are stripped before parsing |

- Group id/name = `HEX(maskMSB)+HEX(maskLSB)`.
- Member list = bit positions set in the riders bitmask (`IntegerExtension.getMembers`, bits 0..15).
- Names: on receiving the header, the app sends **GetRider(id)** for each id: `09 03 25 04 01 <id>`. Each reply (sub 3) carries one rider and name. `rider.isRiderOnRange` comes from the UPDATE service.
- **UPDATE service (id 6)** with `d[5]==0` is the topology: in-range bitmask at `d[8]` (MSB) / `d[7]` (LSB), DMC version at `d[9]`.
- **Group size:** `numUnits` is `d`-payload byte 1; `maxNumber` is byte 2 (`DMCService.maximumNumberOfUnits`). `IntercomActiveGroupPresenter.MAX_POSSIBLE_RIDERS = 15`.

### Restoring / switching a stored group ("replay") **[code]**

Yes, it is supported. `DMCSendGroupToDeviceOperation.getPacketToSendCAIP9()` writes the saved group:

1. `DMCSetGroupHeader`: opcode `0x25`, payload `[02][09][memberID][numUnits-1 or size][maxNumber][maskMSB][maskLSB][ridersMSB][ridersLSB][unicastMSB][unicastLSB]`.
   - Derived field: `size` = ridersCount-1 when riders non-empty.
   - The riders/unicast bitmasks are built with `IntegerExtension.arrayToByte(...)`, which returns a **byte**. Only rider ids 0..7 survive and the MSB is sign-extended. This looks like a decompiler or app bug, so verify on hardware.
2. On the ack (`d[5]==4`), for each rider send `DMCSetRider`: opcode `0x25`, payload `[03][len][BDhigh][BDmid][BDlow][riderId][cap bytes (BigInteger.toByteArray of capabilities)][nameLen][name bytes]`. It sends them one by one, each after the previous ack.

Group delete is `D4`. Group leave/end is `D7`.

Unicast (private chat), opcode `0x26`, payload `[BDhigh][BDmid][BDlow][riderId MSB][riderId LSB][req 0=SET,1=START,2=STOP]`. Status arrives in the state module 9 or service 7.

### CAIP64 vs CAIP9 note

Alongside the legacy `0x20 D1` command there is a distinct CAIP64 `DMCStartMember`/`DMCAddMoreRiders`/`DMCCancelGrouping` set. That is the Edge protocol you already know. It is not used on CAIP9.

## 4. Battery, name, model/serial/version, settings **[code]**

| Feature | Detail |
|---|---|
| Battery | Subscribed service id 1 (`BatteryStatusService`). `d[5]` raw level: `0->0%, 1->20%, 3->50%, 5->75%, 7->80%, 9->100%` (values 2,4,6,8 are not mapped). **No charging flag is parsed.** |
| Friendly name read | Service 21 (0x15) notification, name = `d[6..]` as UTF-8 (`d[5]` is a "default" byte, unused). Arrives right after `RegisterServices`. |
| Friendly name write | `SetDeviceName`: opcode `0x23`, payload = name chars as bytes (`HotDialConfig.convertStringToDecimalArray`, padded to even length). Exact termination/encoding is not fully visible. **[guess]** |
| Model | Setting `hsType` (type 16 = 0x10). First payload byte maps: **28 = PACKTALK BOLD, 29 = PACKTALK SLIM** (also 16 = PACKTALK, 19 SMARTPACK, 24 SMARTH, 39 INSYDE). `packtalkBoldDucati` is detected by serial number prefix `444A`. |
| Serial | Setting `hsSerial` (type 17 = 0x11), ASCII string (control chars stripped). Prefixes for sub-models: Black `504B`/`504E`, Ski `5047`/`504D`, Louis `424C`/`424D`, Ducati `444A`. |
| Firmware | Setting `publicHSVersion` (type 23 = 0x17): major = payload[1], minor = payload[3]. `hsSW` = 18 is the internal SW version. Packtalk family must be >= 5.0. |
| Capabilities | Setting `ppf` (type 22 = 0x16). Byte0 bit4 = unicast, bit3 = bridge. Byte2 bits 5/4/3 = IC channels A/B/C, bit7 FM, bit6 FM sharing, bit2 music sharing. Byte3 bit4 = **hasDMC**, bit5 speechless ASR, bit6 voice menu, bit7 CTL, bits0..2 EQ profiles. |
| Get settings | `09 len 01 [type 00]...` (empty payload = all). Reply opcode `0x01`, records `[type][len][data]`. |
| Set settings | `09 len 02 [type][len][data]...`. Ack opcode `0x02` with `d[3]`=type, after which the app re-reads. |

Setting type ids (`SettingsType`): `0 VCM, 1 CTL, 2 AGC, 3 VOXSens, 4 VOXAct, 5 RDS, 6 ICToPhone, 7 language, 8 FMregion, 9 VOXOpenIC, 10 VOXPriority, 11 A2DPOverIC, 12 hotDial, 13 FMStation, 14 FMTempStation, 15 volumes, 16 hsType, 17 hsSerial, 18 hsSW, 19 packtalkToggle, 20 parallelAudio, 21 languageList, 22 ppf, 23 publicHSVersion, 24 cfpMixing, 25 cfpSWVersion, 26 asrConfidence, 27 cfpSpeechlessASR, 28 fm_props, 32 hfp_mix, 33 lr_speakers, 34 noise_gate, 35 frequency_range`.

For a settings backup/restore feature: read all (`GetSettings` empty payload), store each `[type][len][data]` record raw, and replay with `SetSettings`. Read-only types such as hsType, hsSerial, hsSW, publicHSVersion, ppf should be skipped on restore. **[infer]**

## 5. Bold vs Slim differences **[code]**

- Both share the same code path and appear together in the same lists (`VersionChecker.packtalkFamily`, `HSTypeConfig`).
- The only separate UI treatment found is `NotifyMicMuteActivity.isSlimDeviceType` (a mic-mute notification wording difference, `newFeatureNotificationMuteMicrophoneFeaturePtBold/SlimSubtitle`).
- Feature flags are not per-model constants. They come from the device's own `ppf` setting (hasDMC, channels, FM, ...).
  - `DeviceCapabilitiesService.updateCapabilities(HeadsetConfigsHelper)` is used for CAIP9. It sets `isDMCSupport = PPF.hasDMC` and `isBluetoothICSupport` from channels.
  - It hard-codes `isPrivateChatSupport` and `isDMCICBridgeSupport` to true for everything except the PACKTALK SKI family.
- Max group size is **per-device**: `GroupHeader.maxNumber` (payload byte 2). Per-rider `Capabilities` bits give `maxGroupMembers`, `dmcVersion`, and so on. No Bold/Slim constant is present. App-wide cap is 15 riders.

## 6. Confidence summary

| Area | Confidence |
|---|---|
| Frame format `[ver 9][len][opcode][payload]`, splitting by `len+3`, no checksum | High. Read from `BluetoothPacket.java` and `checkForMultipleMessages`. |
| Group command bytes (D1/D0/D7/D4, opcode 0x20) | High. Read from `dmc/*.java`. |
| Service/subscribe list, battery/name/state parsing | High. |
| RFCOMM channel 12 is what real Bold/Slim use | Medium. Code opens channel 12 by reflection; UUID `CD007F85` is only the fallback. Not seen in SDP. |
| Bold/Slim never expose BLE `CD007F83` | Medium-low. Inferred from absence of Bold/Slim special-casing in CAIP64 code. The race (BLE-first) means a BLE-capable unit would silently become CAIP64. |
| "Leader/member" semantics of `DMC_ACTIVE_GROUPING` and pairing-in-progress | Medium. `IDLE/MEMBER/MASTER` is read, but meaning (pairing window vs group membership) is inferred from usage. |
| SetGroupHeader bitmask bug (`byte` truncation) | Medium. Seen in decompiled code; may be decompiler noise. Verify on hardware. |
| SetDeviceName encoding/termination, GetDeviceName (opcode 3) | Low. |
| Charging state over CAIP9 | Not found in code. |
| Firmware behaviour on `SwitchModeReady` (0x2A) | Low. Only that the app clears its group cache and re-subscribes. |

## Blockers / caveats for a RideMesh implementation

- Group control **is** available over CAIP9, but it needs a classic RFCOMM client. A BLE-only or "RFCOMM by UUID" client will not connect unless it can use channel 12 or find the SDP record for `CD007F85`.
- Group creation by command only puts the headset into pairing mode. Group identity (mask), the rider bitmask and rider records are then read through GROUPING_V2. Restoring a stored group needs `SetGroupHeader` followed by per-rider `SetRider`, serialized on acks.
- No battery charging flag was found.
