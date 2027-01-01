# PACKTALK SLIM: device guide research

Source material for the in-app Device Guide (Slim). Everything here comes from Cardo's own documents; the app text in
`SlimGuide.kt` is written in our own words from it, with our own diagram (the device photo plus drawn markers). No
Cardo artwork is copied.

## Sources

| Document | URL | Used for |
|----------|-----|----------|
| Slim Pocket Guide EN (2 pp. poster) | https://cardosystems.com/cdn/shop/files/Slim_Pocket-Guide_EN.pdf | Which button does what. The diagrams circle the buttons and show tap counts, hold times and LED colours. |
| PACKTALK SLIM Manual EN v2.0 (30 pp.) | https://cardosystems.com/cdn/shop/files/Slim_Full-Manual_EN.pdf | Wording, LED table, intercom modes, reset steps. Title page confirms "PACKTALK SLIM". |

Note: the `Slim_Full-Manual_EN.pdf` on the CDN is the real 30-page manual (not a stub). Its text layer has the button icons stripped, so
each step's button was read from the rendered page (the icons are present in the render) and cross-checked with the
pocket guide diagrams.

## The controls

Face of the unit (pocket guide page 1 and manual p. 5):

| Control | Where | Icon |
|---------|-------|------|
| **Intercom** | top row, left | radio waves |
| **Media** | top row, middle | triangle (play) |
| **Mobile** | top row, right | phone handset |
| **Volume +** | bottom row, left | plus |
| **Volume -** | bottom row, middle | minus |
| USB charging | right end | |

There is no control wheel. Gestures: **tap xN** and **hold N seconds**. Two buttons named together are pressed together.

## Functions

### Power and charging
| Function | How |
|----------|-----|
| Switch on / off | Hold **Media + Mobile** 1 s (pocket guide "1 Sec."; the manual says "press both"). On: LED blue three times then green; charging: red and purple three times. Off: LED red three times, "Goodbye". |
| Charging | USB. Red LED on while charging, off when done. At least 4 h before first use. Charging switches the unit off; switch on again to use it while plugged in. |
| Battery | "Hey Cardo, battery status". |

### Pairing
| Function | How |
|----------|-----|
| Pair a phone | Hold **Mobile** 5 s. LED red and blue. Pick PACKTALK SLIM on the phone. PIN 0000. LED purple 2 s. |
| Second phone / GPS | Hold **Mobile** 5 s (red/blue), tap **Mobile** x2 (red/green). GPS: tap **Volume +** once (LED slower); second phone: go straight to the phone. Select the Slim on the device. |
| Cancel pairing | Hold **Mobile**: manual says 2 s, pocket guide says 5 s. |
| Reset all pairing | Hold **Mobile** 5 s, then **Intercom + Mobile** 2 s. LED purple x5. Also resets Bluetooth intercom pairing. |
| Notes | Two Bluetooth channels; channel 1 phone is the default for outgoing calls. Pairing times out after 2 min. |

### Audio and calls
| Function | How |
|----------|-----|
| Volume up / down | Tap **Volume +** / **Volume -**. |
| Mute / unmute everything | Tap **Volume + and Volume -** together (mutes mic, speaker to minimum). |
| Mute / unmute the mic | Tap **Intercom + Volume -** together (manual: software 5.10 or later; pocket guide shows it under DMC "Mute Microphone"). |
| Voice dial | Tap **Mobile** once (or "Hey Siri" / "OK Google"). |
| Redial | Tap **Mobile** x2. |
| Speed dial | Tap **Mobile** x3 (number set in the Cardo app). |
| Answer | Tap any of **Intercom, Media, Mobile** (pocket guide: "press any of these 3 buttons"). |
| Ignore | Tap **Volume + and Volume -** together, or say "Ignore". |
| Reject | Hold **Mobile** 2 s. |
| End | Tap **Mobile**. |
| Toggle two calls on two phones | Tap **Mobile** x2. Tap **Mobile** once to end the current call and switch. |

### Music and FM radio (the Slim has a built-in FM radio)
| Function | How |
|----------|-----|
| Music on | Tap **Media**. Off: hold **Media** 2 s. Next: tap **Media**. Previous: tap **Media** x2. |
| Radio on | Tap **Media** x2. Off: hold **Media** 2 s. Next / previous preset: tap **Media** x1 / x2. |
| Scan | Hold **Volume +** 2 s. Stop on a station: tap **Media**. |
| Store a scanned station | Manual: tap a button within 20 s of stopping the scan (icon not identifiable), so left out; presets are set in the app (six presets). |
| Music sources | With two A2DP sources, the one last played is used. No separate music/radio switch button. |

### Intercom and DMC
| Function | How |
|----------|-----|
| Intercom mode switch | **Tap Intercom + Media together, once.** LED green flash about every 4 s = DMC; blue about every 4 s = Bluetooth. A voice announces the mode. Also in the Cardo app. (Manual 4.4; pocket guide shows the same two buttons under "Change Intercom Mode".) |
| Create / join a DMC group | In DMC mode all riders hold **Intercom** 5 s (LED green, rapid). Then only the creator taps **Intercom** once (red/green). Others join within 2 min. Purple = joined, yellow = full, red = failed. Up to 15 riders, within 3 m. |
| Cancel grouping | Hold **Intercom** 5 s (pocket guide; LED rapid green). |
| Delete a group | Hold **Intercom** 5 s, then **Volume +** 2 s (manual 4.1.1.3 only). |
| Mute / unmute the group | Hold **Intercom** 2 s. |
| Private chat | Choose the rider in the Cardo app, tap **Intercom** x2 to start/stop. |
| Bridge a non-DMC passenger | Pair them by Bluetooth first, tap **Intercom** once to start/stop. |
| Share a phone call with the group | Tap **Intercom** once (pocket guide "Share call with DMC group"). |
| Bluetooth intercom pairing (Cardo) | In Bluetooth mode: rider A: hold **Intercom** 5 s (red); rider B: hold **Intercom** 5 s, tap **Intercom** x2 (blue). Other unit starts pairing too. |
| Bluetooth intercom (other brands) | Hold **Intercom** 5 s (red), tap **Mobile** once (red/blue); other headset in phone pairing mode. Third rider: hold **Intercom** 5 s, tap **Intercom** x2, tap **Mobile**. |
| Bluetooth calls | Tap **Intercom** once = rider A, twice = rider B. "Hey Cardo, call intercom". |
| Share music / radio | Bluetooth mode only: hold **Volume -** 2 s to start / stop. One passenger only. |

### Voice commands
answer, ignore, speed dial, redial number, music on / off, next / previous track, radio on / off, next / previous
station, volume up / down, mute / unmute audio, battery status, call intercom, "Hey Siri", "OK Google".
(No "end call", "share music" or microphone-mute voice commands in the Slim manual.)

### Troubleshooting
| Function | How |
|----------|-----|
| Reboot | No button combination. Switch off and on, or connect USB for 30 s. |
| Factory reset | In standby hold **Intercom + Media + Mobile** 5 s. Pocket guide LED: purple x5. |

## Photo

No official Cardo photo exists: Cardo's shop no longer lists the Slim (its product sitemap has no Slim) and the product
pages are rate-limited. `device_slim.png` is cut from the retailer image of the Slim Duo at
https://imageflow.rad.eu/1/7O8RyiQGpUL5fRSzBdnkhk1W1/intercom-systems-cardo-packtalk-slim-jbl-duo.jpg (from
https://www.rad.eu/en/c/p/60360-cardo-packtalk-slim-jbl-duo.htm). It shows two units overlapped; the front unit was
cut out with a hand-drawn outline. It is a three-quarter view (not straight on), and all five buttons and the USB port
are visible. The LED cannot be seen on any photo, so it has no marker. Copyright in the photo belongs to Cardo/the
retailer; replace with an official asset before any public release.

## Conflicts and gaps

* **Cancel pairing**: manual says hold Mobile 2 s, pocket guide says 5 s. App text says hold until the light stops.
* **Power on/off time**: pocket guide says 1 s on both; the manual gives 1 s for on and no time for off.
* **Mic mute** (Intercom + Volume -) needs software 5.10 or later, per the manual. The pocket guide (2021) lists it too.
* **Mode LED timing**: manual 4.4 says green / blue flashes about every 4 s; the LED table says blue slow every 3 s
  for standby. App uses the 4 s wording.
* **Delete a DMC group** (Intercom 5 s, then Volume + 2 s) is in the manual only; the pocket guide's "Cancel Grouping"
  is only Intercom 5 s.
* **4-way Bluetooth conference** (pocket guide Intercom panel): one button is circled inconsistently (Media rather than
  Intercom for the x2 step). Left out.
* Manual 6.1 "set the default phone" (hold a button 5 s during a call) and "store a scanned station": icon not legible, left out.
* The manual's factory reset gives no LED; the purple x5 comes from the pocket guide.
* The Slim has no Control Wheel. The LED location is not shown in the photo (the pocket guide points to the unit at the helmet).
* No "end call" or "share music" voice command exists on the Slim.
