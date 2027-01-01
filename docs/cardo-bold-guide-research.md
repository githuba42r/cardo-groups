# PACKTALK BOLD: device guide research

Source material for the in-app Device Guide (Bold). The app text in `BoldGuide.kt` is written in our own words, with our
own diagram (the device photo plus drawn markers). No Cardo artwork is copied except the product photo (see below).

## Sources

| Document | URL | Used for |
|----------|-----|----------|
| Bold Pocket Guide EN (2-page poster) | https://cardosystems.com/cdn/shop/files/packtalkBold_Pocket-Guide_EN.pdf | Which button does what: circled buttons, tap counts, hold times, LED colours. Read from the rendered diagrams (its text layer is empty). |
| PACKTALK BOLD Manual EN (31 pp., titled "Cardo Systems Packtalk Bold") | ManualsLib text pages, https://manualslib.com/manual/2309786/Cardo-Systems-Packtalk-Bold.html?page=N | Wording, LED meanings, hold times, intercom mode, resets. Its button icons are stripped, so it names no button where the diagram does; those were taken from the pocket guide. |
| Product photo | https://cardosystems.com/cdn/shop/files/PacktalkBold_01.png | `device_bold.png`. 2000 x 2000 transparent PNG, cropped to the unit and resized to 800 px wide. |

Not found: Cardo's own full manual PDF. `packtalkBold_Full-Manual_EN.pdf` (CDN) and `/wp-content/uploads/guides/manual/en/packtalkBold.pdf`
are both the same 1-page stub, and `packtalk-bold.pdf` returns 404. The ManualsLib copy was used instead (title checked: PACKTALK BOLD).

## The controls

| Control | Where | Icon |
|---------|-------|------|
| **Media** | left end of the face | `>` triangle |
| **Intercom** | top button | radio waves |
| **Mobile** | bottom button | phone handset |
| **Control Wheel** | right end; roll or press | ribbed wheel |
| USB charging | underside | |

The Bold has no separate volume buttons. Wheel rolled to the left (inward) = volume up; to the right (outward) = volume down.
Unlike the Edge, the pocket guide does not show an LED strip position, so the LED has no marker on the photo.

## Functions

### Power and charging
| Function | How |
|----------|-----|
| Switch on / off | Hold **Media + Mobile** for 1 s (pocket guide). On: LED blue three times, then green (manual). Off: LED red three times, "Goodbye". |
| Charge | USB cable. Red LED on while charging, off when full. Charge 4 h before first use. Charging switches the unit off; hold Media + Mobile 1 s to use it while charging. |
| Battery | "Hey Cardo, battery status". |

### Pairing
| Function | How |
|----------|-----|
| Pair phone | Hold **Mobile** 5 s, LED flashes red/blue. Pick PACKTALK BOLD on the phone, PIN 0000. Purple 2 s when paired. Times out after 2 min. |
| Cancel pairing | Hold Mobile 5 s (pocket guide). The manual says 2 s; see conflicts. |
| Second phone / GPS | Hold Mobile 5 s, then tap Mobile x2 (LED red/green). GPS: roll the wheel inward (the LED flashes slower), then search on the GPS. Phone: search on the phone. |

### Volume, mute, calls
| Function | How |
|----------|-----|
| Volume up / down | Roll the wheel left / right. |
| Mute audio | Roll the wheel right then left (mic muted, speaker minimum). Roll either way to unmute (manual). |
| Answer | Tap any of Media, Intercom, Mobile, or the wheel. |
| Ignore | Roll the wheel. |
| Reject | Hold any of the three buttons 2 s. |
| End | Tap any of the three buttons or the wheel. |
| Voice dial | Tap Mobile x1. |
| Redial | Tap Mobile x2. |
| Speed dial | Hold Mobile 2 s (number set in the app). |

### Music and FM radio
| Function | How |
|----------|-----|
| Music on / off | Media x1 / wheel x1. |
| Next / previous track | Media x1 / Media x2. |
| Radio on / off | Media x2 / wheel x1. |
| Next / previous preset | Media x1 / Media x2. |
| Auto scan | Press the wheel and roll it (inward, per manual). Stop scan: Media x1. |
| Save station | Manual: tap Media within 20 s of stopping a scan to store it in the active preset. Presets are managed in the app. |
| FM / music toggle | Hold Media 2 s. |
| Share audio | Bluetooth mode only: hold Intercom 2 s to start or stop. |

### DMC intercom
| Function | How |
|----------|-----|
| Switch DMC / Bluetooth mode | **Tap Intercom + Mobile together x1** (pocket guide pages E1, G and H show both buttons circled with "x1"). The manual says "press one button, then a second" without naming them. LED: green every ~4 s = DMC, blue every ~4 s = Bluetooth. A voice announces the mode. |
| Create / join a group | Everyone hold Intercom 5 s (LED green, quick flash); then only one admin taps Intercom x1 (LED red/green). Purple = grouped. Yellow = group full, red = failed (manual). Up to 15 riders. |
| Cancel grouping | Hold Intercom 5 s while green quick flash. |
| Mute / unmute group | Hold wheel 2 s. |
| Mute / unmute mic | Tap Media + Intercom together (manual: needs firmware 5.10 or later). |
| Private chat | Choose rider in the app, Intercom x2 to start or stop. |
| Bridge a non-DMC passenger | Pair the passenger by Bluetooth intercom first, then Intercom x1. |
| Share a phone call with the group | Intercom x1 to start or stop. |

### Bluetooth intercom
| Function | How |
|----------|-----|
| Be in Bluetooth mode | Tap Intercom + Mobile together (blue slow flash). |
| 2-way pairing (Cardo) | Hold Intercom 5 s (LED red), start pairing on the other unit. |
| 2-way pairing (non-Cardo) | Hold Intercom 5 s (red), tap Mobile x1 (red/blue), start phone pairing on the other headset. |
| 3rd rider | Hold Intercom 5 s (red), tap Intercom x2 (blue), then start pairing on the new unit (for a non-Cardo headset, as above, then tap Mobile x1). |
| 4th rider | Rider 2 connects to Rider 3 on Rider 2's free channel. |
| Rider 1 / Rider 2 call | Intercom x1 / x2, start or stop. 4-way conference: see the diagram (each rider taps to connect to their neighbour). |

### Voice commands
From the manual table: radio on/off, next/previous station, music on/off, next/previous track, volume up/down, mute/unmute audio,
speed dial, redial number, Answer, Ignore, Hey Siri / OK Google, battery status, call intercom. (No "mute microphone" or "end intercom" commands appear in the Bold table.)

### Reset
| Function | How |
|----------|-----|
| Soft reset | Switch off and on, or connect a charger for 30 s (manual). |
| Factory reset | Hold **Media + Intercom + Mobile** 5 s; LED purple x5 (pocket guide and manual). |
| Reset pairings | Manual: pairing resets use a hold of 5 s then two buttons for 2 s (purple x5); button names not readable. Left out of the app. |

## Conflicts and gaps

- **Cancel pairing:** pocket guide shows Mobile held 5 s; manual text says 2 s. The app says 5 s.
- **Switch on/off time:** pocket guide says "1 Sec." The Edge needs 2 s. Used 1 s.
- **Intercom mode switch:** the manual names no buttons. The two buttons circled in the diagrams are Intercom and Mobile; this is a reading of the diagram, not confirmed in text.
- **Mute / ignore wheel directions:** the diagram shows arrows both ways for mute and ignore; the manual gives "outward then inward" for mute. Ignore is shown as a roll with no direction; the app says "either way".
- **Auto scan direction:** the diagram arrow points left (inward); the manual only says "inward".
- **GPS pairing wheel direction:** manual says "inward"; same as volume up (left). Mapped to `WheelRoll.LEFT`.
- **3rd rider:** the diagram for Cardo units shows hold 5 s then x2 on Intercom; the manual text is fragmented. The app keeps it short. The "Rider 2 connects to Rider 3" 4th-rider wording comes from the diagram.
- **Reset pairing (DMC / Bluetooth / mobile):** button names unreadable; omitted.
- **Manual LED appendix (pp. 28-29):** the text extraction was scrambled, so only the LEDs that also appear in the pocket guide or in the running text were used. Power-on LED "blue three times, then green" is from the manual text; the Edge guide says "blue once".
- **Media button and the photo:** the buttons are not visible on the product photo, so the marker positions are estimates from the printed icons (triangle, waves, handset) and the wheel; check on a device.
- **LED and battery level:** no LED marker is drawn on the photo.
- **Not covered:** switching between two calls on two phones (manual p. 9, button name lost), default-phone setting, parallel audio streaming.
