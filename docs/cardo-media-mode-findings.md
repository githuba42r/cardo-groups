# Cardo Connect 9.1: audio source / media mode (phone media vs FM radio)

Source: decompiled Cardo Connect 9.1, `.../sources/com/cardo/` (abbreviated `C/`). Hex = decimal in code converted by me.

## 1. How Cardo Connect models the current source

| Concept | Where | Detail |
|---|---|---|
| CAIP64 top-level state | `C/caip64_bluetooth/packet/messeges/settings/structures/State.java` | START=0, STAND_BY=1, PAIRING=2, MOBILE_CALL=3, **MUSIC_ACTIVE=4**, **FM_ACTIVE=5**, EMERGENCY=6 |
| CAIP64 FM sub-state | `.../settings/structures/FMState.java` | IDLE=0, ACTIVE=1, SCANNING_FORWARD=2, SCANNING_BACKWARD=3, AUTOTUNE_FORWARD=4, AUTOTUNE_BACKWARD=5 |
| App-side flags | `C/smartset/device/CAIP64MessageListeners.java:665`, `C/smartset/device/services/FMService.java`, `MusicService.java` | `musicPlaying = (state == State.MUSIC_ACTIVE)`; `isFMPlayingEveryMode() = scan or ACTIVE or autotune`; `isMusicActive() = isMusicPlaying or incomingSharing` |
| UI | `C/smartset/mvp/quick_access/audio/{music,fm}/`, `mvp/radio/RadioPresenter` | Music/FM screens switch on the above flags |
| Module ids (CAIP9 and CAIP64 `ModuleType`) | `C/caip64_bluetooth/packet/messeges/services/ModuleType.java` | HFP=1, GPS=2, IC=3, A2DP=4, AUX=5, MUSIC_SHARING=6, FM=7, DMC=8, ... FM_SHARING=11 |
| CAIP9 state types | `C/bluetooth/packet/messeges/services/StateType.java` | headsetA2DPStreaming=12, A2DPSharingPsgnr=13, **fmStateActive=22**, **auxStateActive=23**, voiceMenuState=24 |

Notes: there is no explicit "AUX" value in the CAIP64 `State` enum (only MUSIC_ACTIVE and FM_ACTIVE). AUX is not exposed by any CAIP64 class I found.

## 2. CAIP64 inbound: which frame reports the source

| Item | Value | File |
|---|---|---|
| Opcode `CAIP_SRVC_STATE` | **80 = 0x50** | `C/caip64_bluetooth/packet/Opcode.java:36` |
| Parser | `UpdateStateService` (needs >= 7 bytes incl. opcode; reads index 6) | `.../messeges/services/UpdateStateService.java` |
| Layout (index 0 = opcode) | `[0]=0x50`, `[1]=State` (4 music, 5 FM), `[2]` call bitfield (low 6 bits call state, bits7:6 direction), `[3]` FM byte: high nibble (mask 0xF0) = FMState, low nibble (0x0F) = preset index, `[4]`,`[5]` = station integer / fractional (BCD-like via `FMStationParser.twoDecToHexAndThenToDouble`), `[6]` bits7:6 = DMC group state | same |
| Subscription | Service flag `CAIP_SRVC_STATE` = mask 0x80, offset 7 (`AgnosticsServiceFlags.java:23`); sent by opcode `CAIP_SERVICE_SET` (your `22 F1 FF 80` already includes it) | `C/caip64_bluetooth/packet/AgnosticsServiceFlags.java` |
| Dispatch | `CAIP64MessagesHandler.handleReadMessages` -> `handleStateServiceUpdate` -> listeners; pushed on every change | `C/caip64_bluetooth/CAIP64MessagesHandler.java:621` |

DISCREPANCY with your notes: you said opcode 0x5F (5 bytes) is the service-state report. In this code 0x5F (95) is `CAIP_SRVC_DMC_BT_IC_BRIDGE` (`UpdateDMCICBridgeService`, handler line ~729), not the state frame. The real state frame is 0x50 and is 7+ bytes. Check on hardware which one you are seeing; 0x5F should not carry FM/A2DP.

Other inbound hints (secondary): `CAIP_VOIP_MUSIC_CTRL` 0xC3 (`VoipMusicControl`, `[1]` action: STOP=0, START=1, PAUSE=2, RESUME=3, NEXT=4, PREV=5) is a VoIP-app music request from the headset, not the source indicator. `Event_music_on/off_by_app_data_collection` (0x4048/0x4049) are outbound ride-data hints.

So: state frame 0x50 with `[1]==5` (or `([3]>>4)!=0`) means radio; `[1]==4` means phone music playing. When music is paused/idle the state is probably STAND_BY(1)/connected, so "phone media mode" is not distinguishable from "idle" without a playing stream (inferred).

## 3. CAIP64 outbound: switching

All control packets: `[0x30][eventHi][eventLo][extraLen][extra...]` (`BluetoothPacketControl.java`, `CAIP_CONTROL`=0x30). Events from `C/caip64_bluetooth/packet/CAIPCommands.java`.

| Action | Event (dec / hex) | Extra | Toggle or set | Class |
|---|---|---|---|---|
| **A2DP <-> FM toggle** | `Event_A2DP_Fm_Toggle` 9072 / **0x2370** | none (`30 23 70 00`) | **Toggle** | `messeges/music/A2DPtoFMToggle.java` |
| FM on | `Event_Fm_On` 8192 / 0x2000 | none, or 1 byte preset index, or 2 bytes freq | Explicit set (on) | `messeges/fm/FMTurnOn.java` |
| FM off | `Event_Fm_Off` 8193 / **0x2001** | none (`30 20 01 00`) | Explicit set (off) | `messeges/fm/FMTurnOff.java` |
| Seek down/up, scan, autotune, play preset, set freq, stop scan | 8194..8201 (0x2002..0x2009) | varies | n/a | `messeges/fm/*` |
| AVRCP play/pause | `Event_Avrcp_Play_Pause` 16448 / 0x4040 | none | Toggle | `messeges/music/PlayPauseMusic.java` |
| AVRCP stop / next / prev | 16449..16451 (0x4041..0x4043) | none | n/a | `CAIPCommands.java` |
| FF/rewind press/release | 16452..16455 | none | n/a | same |

How the official app switches back to phone media:
- `MusicPresenter.isFastSwitchingFromFm()` (`C/smartset/mvp/quick_access/audio/music/MusicPresenter.java:657`): if FM is playing, queues `FMA2DPSwitchToogleOperation` (sends `A2DPtoFMToggle`). The operation completes when FMState changes.
- `QuickAccessFMPresenter.startFMToggle()` (`.../audio/fm/QuickAccessFMPresenter.java:197`): if music active -> `FMA2DPSwitchToogleOperation`; else `FMToggleOperation` (FM On when off, FM Off when on).
- `FMToggleOperation` picks `FMTurnOff` if `isFMPlayingEveryMode()` else `FMTurnOn`.
- Cardo Connect itself sends no Android-side media-key / AudioManager call on this path (none found in these presenters). Whether the headset resumes the phone stream after FM off/toggle, or the phone must be playing/resumed, cannot be told from code. Likely: headset signals AVRCP/A2DP and the phone player must already be in a playing state, or send AVRCP Play (0x4040, or an Android media key) after the switch. Verify on hardware.

Recommended for the app: when state frame shows FM (`[1]==5` or FMState != 0), send `FM Off` (30 20 01 00) as the explicit command (safer than the toggle, which could flip the wrong way if the state is stale), then if `[1]` does not become 4 within ~1-2 s and the phone was playing, fall back to the toggle `30 23 70 00` and/or an AVRCP play (`30 40 40 00`) or an Android media key.

## 4. CAIP9 (BOLD/SLIM), brief

| Item | Value | File |
|---|---|---|
| State | opcode 0x82 services; state service id 0 with module records; FM record (module 7): payload `[0]` station id, `[1]` stored flag, `[2]`,`[3]` frequency, `[4]` FMActiveMode: 0 not active, 1 active, 2 scan up, 3 scan down, 4 autotune up, 5 autotune down. A2DP record (module 4): `[0]` primary, `[1]` secondary channel 0 idle / 1 active | `C/bluetooth/packet/messeges/services/modules/FMRecord.java`, `A2DPRecord.java`, `ModuleType.java` |
| Also | `StateType` headsetA2DPStreaming=12, fmStateActive=22, auxStateActive=23 | `.../services/StateType.java` |
| Toggle A2DP<->FM | opcode 0x20 (32), payload `00 0B 00` (event 11) | `C/bluetooth/packet/messeges/fm/FMA2DPSwitchToogle.java` |
| FM power | opcode 0x20, payload `00 02 00` = on, `00 03 00` = off (`FMPower(bool)`) | `.../fm/FMPower.java` |
| App logic | same `FMToggleOperation` / `FMA2DPSwitchToogleOperation`, CAIP9 variants via `getPacketToSendCAIP9()` | `C/smartset/operations/fm/` |

Notification: subscribing to the state service pushes updates (same pattern as CAIP64; confirmed for CAIP9 by the existing app per your notes).

## 5. Headset settings that could reduce spurious radio switches

Config types (`ConfigType.java`, GetParam opcode 0x00, SetParam 0x10, update 0x40):

| Type | Id | Relevance |
|---|---|---|
| `CAIP_CFG_PARAM_USER_CONFIG` | 0x00 | Byte after the type id (payload index 1): **bit3 = ASR enable** (voice command recognition), **bit2 = voice prompts enable**, bit1 FM region, bit0 FM RDS, bits7:4 language. Byte2: bit7 HFP mixing, bits6:5 mic sensitivity, bits4:1 AGC, bit0 noise gate. Byte3: bit7 eco, bit6 DMC, bits5:0 EQ profile (`UserConfigParam.java`) |
| `CAIP_CFG_PARAM_ASR_THRESHOLD` | 0x81 (-127) | 5-byte record `81 [hi][lo] 00 00`: 16-bit ASR (voice-command) sensitivity threshold (`ASRThresholdConfigParam.java`; set by `SetASRThresholdParamOperation`; UI in `AudioActivityPresenter`, firmware-gated by `checkFirmwareSupportASR()`) |
| `CAIP_CFG_PARAM_FM_SINGLE_STATION` | 0x80 | FM preset record, not a source policy |
| Others | 0x01 HW, 0x02 volumes, 0x03 HS type, 0x04 SW ver, 0x05 languages, 0x06 user config 2, 0x07 protocol, 0x82 device capabilities, 0x83 accessories, 0x84 EQ, 0x85 PT mode, 0x86 paid features, 0x87 cap 2 | no source-lock option found |

Findings: no "FM auto switch" or "lock to A2DP" setting exists in these classes. The only plausible mitigation is to lower ASR sensitivity (0x81) or disable ASR (USER_CONFIG byte1 bit3) to stop voice-command mishears. Disabling ASR also removes legitimate voice commands. Read-modify-write the whole USER_CONFIG record (`UserConfigParam.dataToSend` writes all three bytes together; do not send partial values). The threshold's numeric scale is app-mapped (`ASRSensValue.convertToAsrSensValue`) and I did not decode the direction; test on hardware.

## 6. Confidence

| Claim | Status |
|---|---|
| State opcode 0x50, State values 4/5, FMState nibble, byte layout | Read directly from code (high). Not hardware-verified. |
| Opcode 0x5F is the state report | Contradicted by code (0x5F = DMC BT/IC bridge). Check logs. |
| Subscription via service flag 0x80 | From code (flag value); your `22 F1 FF 80` presumably covers it. Inferred that state frames are pushed on every change. |
| Toggle 0x2370, FM off 0x2001, FM on 0x2000 | Read from code (high). Whether toggle FM->A2DP resumes audio needs hardware. |
| Android-side need to start playback | Not required by Cardo Connect's code path; actual headset/phone behaviour unknown. Hardware test. |
| Idle phone media vs STAND_BY distinction | Inferred. Log frames: play/pause music, press the radio button, voice command "radio", and compare `[1]` and `[3]`. |
| AUX reporting on Edge | Not found for CAIP64. |
| ASR settings stopping misfires | Plausible, not proven. |

Hardware test plan: log all 0x50 frames while (a) playing phone music, (b) pausing, (c) pressing the radio button, (d) saying a voice command, (e) sending `30 20 01 00` and `30 23 70 00` from FM; note the resulting `[1]`/`[3]` and whether music resumes without a phone-side play.
