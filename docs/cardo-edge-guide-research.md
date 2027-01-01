# PACKTALK EDGE: device guide research

Source material for the in-app Device Guide (Edge first). Everything here comes from Cardo's own documents; the app
text in `EdgeGuide.kt` is written in our own words from it, with our own diagram (the device photo plus drawn markers).
No Cardo artwork is copied.

## Sources

| Document | URL | Used for |
|----------|-----|----------|
| Edge Pocket Guide EN (21 pp.) | https://cardosystems.com/cdn/shop/files/Edge_Pocket-Guide_EN.pdf | Which button does what. The diagrams show the circled buttons, tap counts, hold times and LED colours. |
| PACKTALK EDGE Manual EN (34 pp.) | https://cardosystems.com/cdn/shop/files/Edge_Manual_EN.pdf | The wording, pairing detail, intercom modes, radio, reset. |

Not used: `SC-EDGE_FULL-MANUAL-EN.pdf`. It is the manual for a different product (the SC EDGE, with a separate power
button and a remote control). Its steps do not match the PACKTALK EDGE.

The manual's text has its button icons stripped out, so the button for each step was read from the pocket guide
diagrams (rendered from the PDF and checked at 250 dpi).

## The controls

Face of the unit, left to right (pocket guide page 4):

| Control | Where | Icon |
|---------|-------|------|
| **Media** | left end of the face | `>` |
| **Intercom** | top button, next to the wheel | radio waves |
| **Mobile** | bottom button, next to the wheel | phone handset |
| **Control Wheel** | right end; roll it, or press it | ribbed wheel |
| LED indicator | green strip beside the wheel | |
| USB charging | far right end | |

Gestures: **tap ×N**, **press and hold N seconds**, **roll the wheel** (volume, ignore a call, pairing choices).

## Functions

### Power and charging
| Function | How |
|----------|-----|
| Switch on / off | Hold **Media + Mobile** for 2 s. On: LED blue once, then green (low battery: blue three times). Off: LED red three times, then "Battery status X%". |
| Charging | USB-C. Red LED on while charging, off when done. 20 min gives 2 h talk time. Up to 13 h talk time. |
| Battery | "Hey Cardo, battery status", or the Cardo Connect app. |

### Pairing
| Function | How |
|----------|-----|
| Pair a phone | Unit in standby: hold **Mobile** 5 s. LED red and blue. Pick PACKTALK EDGE in the phone's Bluetooth list. PIN 0000 if asked. LED purple for 2 s and "Phone connected". |
| Pair a second device | Hold **Mobile** 5 s (LED red and blue quickly), then: **GPS** tap Mobile once; **TFT / bike** roll the wheel backward; **second phone** roll the wheel forward. Then select PACKTALK EDGE on that device. |
| GPS (pocket guide) | Step 1 hold Mobile 5 s (LED red and blue). Step 2 tap Mobile once (LED red and green). Step 3 choose PACKTALK EDGE on the GPS. |
| Notes | Two Bluetooth channels. The phone on channel 1 is the default for outgoing calls. Pairing times out after 2 minutes. Not every GPS accepts a Bluetooth audio device. |

### Audio and calls
| Function | How |
|----------|-----|
| Volume up / down | Roll the wheel (up = roll left, down = roll right, as worded in the manual). |
| Mute / unmute mic | Tap **Media + Intercom** together, once. |
| Voice assistant | Tap **Mobile** once, or "Hey Siri" / "OK Google". |
| Answer a call | Tap **Mobile** or tap the **wheel**. |
| Ignore a call | Roll the wheel backward. |
| End a call | Tap **Mobile** or the **wheel**. |
| Redial | Hold **Mobile** 2 s. |
| Speed dial | Tap **Mobile** twice. The number is set in the Cardo Connect app (Phone, Set+). |

### Music
| Function | How |
|----------|-----|
| Start | Tap **Media** once. |
| Stop | Tap the **wheel**. |
| Next / previous | Tap **Media** once / twice. |
| Share music | Hold **Intercom** 2 s (set the sharing partner in the Cardo Connect app first). Same again to stop. |
| Switch between music and FM radio | Hold **Media** 2 s. |

### FM radio
| Function | How |
|----------|-----|
| On | Tap **Media** twice. The station you last listened to resumes. |
| Off | Tap the **wheel**. |
| Next / previous preset | Tap **Media** once / twice. |
| Scan | Tap **Media** 3 times. Tap **Media** again on a station you like. |
| Store a scanned station | Use the Cardo Connect app (six presets). |

### Intercom and DMC
| Function | How |
|----------|-----|
| Create / join a DMC group | Every rider holds **Intercom** 5 s. LED red and green quickly. Purple = joined; yellow = group full; red = failed. Up to 15 riders. To add a rider later, the group admin chooses "Add a rider" in the Cardo Connect app, then the new rider holds Intercom 5 s. |
| Mute / unmute the group | Hold the **wheel** 2 s. Your mic and speaker stop for the group only; calls and music continue. |
| Private chat | Pick the rider in the Cardo Connect app, then tap **Intercom** twice to start or stop. |
| Non-DMC passenger (bridge) | Add them in the Cardo Connect app. Tap **Intercom** 3 times to start or stop. |
| Share a phone call with the group | Hold **Intercom** 2 s. |
| Leave a group | In the Cardo Connect app, or by a factory reset. Joining a new group leaves the old one. |
| **Intercom modes** | The unit is in **one** mode at a time: **DMC** (LED flashes green about every 4 s) or **Bluetooth** (LED flashes blue about every 4 s). Switching is done **only in the Cardo Connect app** (Intercom, Bluetooth Mode). The unit has no button combination for it. |
| Bluetooth intercom (non-DMC, up to 4 riders) | Unit in Bluetooth standby (LED blue slowly). Start pairing from the Cardo Connect app (Intercom, Bluetooth Mode, choose rider A or B); the other unit is put in phone pairing mode. Then **Intercom** tap once = call rider A, tap twice = call rider B. "Hey Cardo, call intercom" / "end intercom". |

### Voice commands ("Hey Cardo ...")
answer, ignore, end call, speed dial, redial number, music on / off, next / previous track, share music, radio on / off,
next / previous station, call intercom, end intercom (Bluetooth intercom), volume up / down, mute / unmute audio,
mute / unmute microphone, battery status. "Hey Siri" (iPhone) and "OK Google" (Android).

### Troubleshooting
| Function | How |
|----------|-----|
| Reboot | Hold **Media + Intercom** for 10 s. |
| Factory reset | In standby, hold **Media + Intercom + Mobile** for 10 s. LED flashes red 5 times. Deletes all pairings and settings. Also possible from the Cardo Connect app. |

## Conflicts and gaps

* The manual says a second-device pairing LED is "red and blue"; the pocket guide shows "red and green" for GPS step 2.
  The app quotes the pocket guide for the GPS steps.
* Volume direction is given in the manual as "roll left = up"; the pocket guide shows arrows. The app uses the
  manual's wording.
* The pocket guide's "switch two calls between two phones" button combination is not legible from the icons, so it is
  left out.
* **DMC / Bluetooth mode switching has no unit button sequence.** The app could offer it in future if the CAIP
  command for it can be found in the decompiled Cardo app (not looked at yet).
