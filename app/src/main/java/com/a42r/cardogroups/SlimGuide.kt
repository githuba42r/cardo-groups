package com.a42r.cardogroups

/**
 * The PACKTALK SLIM guide, from Cardo's Slim pocket guide and manual (see docs/cardo-slim-guide-research.md). The
 * button for each step comes from the pocket guide diagrams and the manual's button icons. Written in our own words.
 */
object SlimGuide {
    /**
     * Control positions on `device_slim.png` (641 x 488, a three-quarter view from a retailer photo), worked out by eye
     * from a grid laid over the photo. The LED is not drawn: no light can be seen on the photo.
     */
    private val layout = DeviceLayout(
        R.drawable.device_slim,
        mapOf(
            Control.INTERCOM to ControlPoint(0.172f, 0.66f, 0.12f, 0.30f),
            Control.MEDIA to ControlPoint(0.413f, 0.588f, 0.40f, -0.06f),
            Control.MOBILE to ControlPoint(0.651f, 0.547f, 0.70f, -0.06f),
            Control.VOLUME_UP to ControlPoint(0.304f, 0.896f, 0.28f, 1.06f),
            Control.VOLUME_DOWN to ControlPoint(0.523f, 0.875f, 0.58f, 1.06f),
            Control.USB to ControlPoint(0.92f, 0.695f, 0.95f, 1.06f),
        ),
    )

    val device: GuideDevice get() = GuideDevice(
        "slim", "PACKTALK SLIM", "Intercom, Media and Mobile buttons with Volume + and −", layout, sections,
    )

    private fun tap(n: Int) = if (n == 1) "Tap" else "Tap ×$n"
    private fun hold(seconds: Int) = "Hold $seconds s"

    private val sections: List<GuideSection> = listOf(
        GuideSection(
            "Know your Slim", "The buttons and the light", R.drawable.ic_headset,
            listOf(
                GuideTopic(
                    "Buttons and light", "What each part of the unit is called",
                    listOf(
                        GuideAction(
                            "The controls",
                            "Three buttons run across the top of the face: Intercom on the left, Media in the middle (the " +
                                "triangle) and Mobile on the right (the phone). Volume + and Volume − are the two buttons " +
                                "below them. There is no wheel. The USB charging port is at the right end.",
                            controls = setOf(
                                Control.INTERCOM, Control.MEDIA, Control.MOBILE,
                                Control.VOLUME_UP, Control.VOLUME_DOWN, Control.USB,
                            ),
                        ),
                        GuideAction(
                            "Tap and hold",
                            "“Tap ×2” means two quick taps. “Hold 2 s” means press and keep pressing for two seconds. " +
                                "When two buttons are shown, press them together.",
                        ),
                        GuideAction(
                            "What the light means",
                            "Blue three times, then green: switched on. Red and blue flashing: pairing to a phone. " +
                                "Red and green flashing: adding a second phone or GPS, or forming a DMC group. " +
                                "Purple for 2 seconds: connected or paired. Green about every 4 seconds: DMC group mode. " +
                                "Blue about every 4 seconds: Bluetooth intercom mode. Red for 2 seconds: could not join a group.",
                            controls = setOf(Control.LED),
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Power and charging", "Switch on and off, battery", R.drawable.ic_volume_up,
            listOf(
                GuideTopic(
                    "Switch on and off", "Media and Mobile together",
                    listOf(
                        GuideAction(
                            "Switch on",
                            "Hold Media and Mobile together for 1 second. You hear a rising tone and a greeting.",
                            setOf(Control.MEDIA, Control.MOBILE), hold(1),
                            led = Led(listOf(Led.BLUE, Led.GREEN), "Blue three times, then green."),
                        ),
                        GuideAction(
                            "Switch off",
                            "Hold Media and Mobile together again. You hear a falling tone and “Goodbye”.",
                            setOf(Control.MEDIA, Control.MOBILE), hold(1),
                            led = Led(listOf(Led.RED), "Red three times."),
                        ),
                    ),
                ),
                GuideTopic(
                    "Charging and battery", "USB, and how to check the level",
                    listOf(
                        GuideAction(
                            "Charge",
                            "Plug the USB cable into the port at the right end. Give it at least 4 hours before first use. " +
                                "A wall charger is faster than a computer. Charging switches the unit off.",
                            setOf(Control.USB),
                            led = Led(listOf(Led.RED), "Red while charging. The red light goes out when it is full."),
                        ),
                        GuideAction(
                            "Use it while charging",
                            "Leave the cable plugged in and switch the unit on: hold Media and Mobile together for 1 second.",
                            setOf(Control.MEDIA, Control.MOBILE), hold(1),
                            led = Led(listOf(Led.RED, Led.PURPLE), "Red and purple three times when switched on while charging."),
                        ),
                        GuideAction(
                            "Check the battery",
                            "Say “Hey Cardo, battery status”. The battery level is also shown at the top of this app.",
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Pair to phone or GPS", "Connect a phone, a second phone or a GPS", R.drawable.ic_join_group,
            listOf(
                GuideTopic(
                    "Pair your phone", "The first time, or a new phone",
                    listOf(
                        GuideAction(
                            "1. Start pairing",
                            "With the unit switched on, hold Mobile for 5 seconds. Turn Bluetooth on in your phone first.",
                            setOf(Control.MOBILE), hold(5),
                            led = Led(listOf(Led.RED, Led.BLUE), "Red and blue flashing."),
                        ),
                        GuideAction(
                            "2. Choose it on the phone",
                            "Open the phone’s Bluetooth list and pick PACKTALK SLIM. If it asks for a PIN, enter 0000.",
                        ),
                        GuideAction(
                            "3. Done",
                            "The phone confirms the pairing. Pairing stops by itself after 2 minutes if it is not finished.",
                            led = Led(listOf(Led.PURPLE), "Purple for 2 seconds."),
                        ),
                        GuideAction(
                            "Cancel pairing",
                            "Hold Mobile until the red and blue flashing stops. Cardo’s manual says 2 seconds and its pocket " +
                                "guide says 5 seconds, so hold it a little longer if the light keeps flashing.",
                            setOf(Control.MOBILE), hold(2),
                        ),
                    ),
                ),
                GuideTopic(
                    "Pair a second phone or GPS", "The second Bluetooth channel",
                    listOf(
                        GuideAction(
                            "1. Start pairing",
                            "Hold Mobile for 5 seconds. Turn Bluetooth on in the device you are adding.",
                            setOf(Control.MOBILE), hold(5),
                            led = Led(listOf(Led.RED, Led.BLUE), "Red and blue flashing."),
                        ),
                        GuideAction(
                            "2. Choose the second channel",
                            "Tap Mobile twice.",
                            setOf(Control.MOBILE), tap(2),
                            led = Led(listOf(Led.RED, Led.GREEN), "Red and green flashing."),
                        ),
                        GuideAction(
                            "3a. For a GPS",
                            "Tap Volume +. The light flashes more slowly. Then look for the Slim in the GPS’s Bluetooth list.",
                            setOf(Control.VOLUME_UP), tap(1),
                        ),
                        GuideAction(
                            "3b. For a second phone",
                            "Go straight to the phone’s Bluetooth list and pick PACKTALK SLIM. Enter 0000 if it asks for a PIN.",
                        ),
                        GuideAction(
                            "Good to know",
                            "The light flashes purple for 2 seconds when it works. The phone on channel 1 is used for outgoing " +
                                "calls unless you change it in the Cardo app. Not every GPS accepts a Bluetooth audio device, " +
                                "so check the GPS manual if it will not pair.",
                        ),
                    ),
                ),
                GuideTopic(
                    "Clear all pairings", "Phones, GPS and Bluetooth intercom riders",
                    listOf(
                        GuideAction(
                            "1. Get ready",
                            "Hold Mobile for 5 seconds.",
                            setOf(Control.MOBILE), hold(5),
                        ),
                        GuideAction(
                            "2. Clear them",
                            "Now hold Intercom and Mobile together for 2 seconds. This also clears your Bluetooth intercom " +
                                "pairings.",
                            setOf(Control.INTERCOM, Control.MOBILE), hold(2),
                            led = Led(listOf(Led.PURPLE), "Purple five times."),
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Calls and volume", "Volume, mute, answering and dialling", R.drawable.ic_mic,
            listOf(
                GuideTopic(
                    "Volume and mute", "Two volume buttons",
                    listOf(
                        GuideAction(
                            "Volume up", "Tap Volume +. Each tap makes the tones louder until the maximum tone sounds.",
                            setOf(Control.VOLUME_UP), tap(1),
                        ),
                        GuideAction(
                            "Volume down", "Tap Volume −. Each tap makes it quieter until the minimum tone sounds.",
                            setOf(Control.VOLUME_DOWN), tap(1),
                        ),
                        GuideAction(
                            "Mute everything or unmute",
                            "Tap Volume + and Volume − together. This mutes your microphone and drops the speaker to " +
                                "minimum. Do the same again to bring it back.",
                            setOf(Control.VOLUME_UP, Control.VOLUME_DOWN), tap(1),
                        ),
                        GuideAction(
                            "Mute only the microphone",
                            "Tap Intercom and Volume − together. A beep confirms it. Do it again to unmute. This needs " +
                                "software 5.10 or newer, and this app’s Mute Mic button does the same thing.",
                            setOf(Control.INTERCOM, Control.VOLUME_DOWN), tap(1),
                        ),
                    ),
                ),
                GuideTopic(
                    "Phone calls", "Answer, ignore, reject, end, dial",
                    listOf(
                        GuideAction(
                            "Answer",
                            "Tap any of Intercom, Media or Mobile. Or say “Answer”.",
                            setOf(Control.INTERCOM, Control.MEDIA, Control.MOBILE), tap(1),
                        ),
                        GuideAction(
                            "Ignore",
                            "Tap Volume + and Volume − together. Or say “Ignore”.",
                            setOf(Control.VOLUME_UP, Control.VOLUME_DOWN), tap(1),
                        ),
                        GuideAction(
                            "Reject", "Hold Mobile for 2 seconds.",
                            setOf(Control.MOBILE), hold(2),
                        ),
                        GuideAction(
                            "End a call", "Tap Mobile.",
                            setOf(Control.MOBILE), tap(1),
                        ),
                        GuideAction(
                            "Voice dial or voice assistant",
                            "Tap Mobile once, or say “Hey Siri” (iPhone) or “OK Google” (Android), then speak your request.",
                            setOf(Control.MOBILE), tap(1),
                        ),
                        GuideAction(
                            "Redial the last number", "Tap Mobile twice. Or say “Hey Cardo, redial number”.",
                            setOf(Control.MOBILE), tap(2),
                        ),
                        GuideAction(
                            "Call your speed dial",
                            "Tap Mobile three times. Or say “Hey Cardo, speed dial”. Set the number first in the Cardo app.",
                            setOf(Control.MOBILE), tap(3),
                        ),
                    ),
                ),
                GuideTopic(
                    "Two phones", "Switch between two calls",
                    listOf(
                        GuideAction(
                            "Swap between two calls",
                            "With a call on each phone, tap Mobile twice. Neither call is dropped.",
                            setOf(Control.MOBILE), tap(2),
                        ),
                        GuideAction(
                            "End one and take the other",
                            "Tap Mobile. The current call ends and you are switched to the other one.",
                            setOf(Control.MOBILE), tap(1),
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Music and radio", "Play, skip, FM radio, scan", R.drawable.ic_play_pause,
            listOf(
                GuideTopic(
                    "Music from your phone", "Play, stop, skip",
                    listOf(
                        GuideAction("Play", "Tap Media once. Or say “Hey Cardo, music on”.", setOf(Control.MEDIA), tap(1)),
                        GuideAction("Stop", "Hold Media for 2 seconds. Or say “Hey Cardo, music off”.", setOf(Control.MEDIA), hold(2)),
                        GuideAction("Next track", "Tap Media once. Or say “Hey Cardo, next track”.", setOf(Control.MEDIA), tap(1)),
                        GuideAction(
                            "Previous track", "Tap Media twice. Or say “Hey Cardo, previous track”.",
                            setOf(Control.MEDIA), tap(2),
                        ),
                        GuideAction(
                            "Music from the other phone",
                            "With two phones paired, the Slim uses the one you last played music on. Stop music on one phone, " +
                                "then start it on the other.",
                        ),
                    ),
                ),
                GuideTopic(
                    "FM radio", "On, off, presets, scan",
                    listOf(
                        GuideAction(
                            "Radio on",
                            "Tap Media twice. The last station you listened to resumes. Or say “Hey Cardo, radio on”.",
                            setOf(Control.MEDIA), tap(2),
                        ),
                        GuideAction(
                            "Radio off", "Hold Media for 2 seconds. Or say “Hey Cardo, radio off”.",
                            setOf(Control.MEDIA), hold(2),
                        ),
                        GuideAction(
                            "Next station (preset)", "Tap Media once. Or say “Hey Cardo, next station”.",
                            setOf(Control.MEDIA), tap(1),
                        ),
                        GuideAction(
                            "Previous station (preset)", "Tap Media twice. Or say “Hey Cardo, previous station”.",
                            setOf(Control.MEDIA), tap(2),
                        ),
                        GuideAction(
                            "Scan for stations",
                            "Hold Volume + for 2 seconds. The radio plays each station it finds for a few seconds. When you " +
                                "hear one you like, tap Media once to stop on it.",
                            setOf(Control.VOLUME_UP), hold(2),
                        ),
                        GuideAction(
                            "Save a station",
                            "The unit has six presets. Set them in the Cardo app, which is the simplest way to choose " +
                                "your stations.",
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Group intercom (DMC)", "Groups, mesh, Bluetooth intercom and modes", R.drawable.ic_start_group,
            listOf(
                GuideTopic(
                    "DMC or Bluetooth mode", "Switch with two buttons",
                    listOf(
                        GuideAction(
                            "Which mode am I in?",
                            "The unit works in one intercom mode at a time. Watch the light.",
                            setOf(Control.LED),
                            led = Led(listOf(Led.GREEN, Led.BLUE), "Green about every 4 seconds: DMC. Blue about every 4 seconds: Bluetooth."),
                        ),
                        GuideAction(
                            "Switch mode",
                            "Tap Intercom and Media together, once. The light changes colour and a voice says the new mode. " +
                                "Do it again to go back. You can also change it in the Cardo app.",
                            setOf(Control.INTERCOM, Control.MEDIA), tap(1),
                        ),
                    ),
                ),
                GuideTopic(
                    "Create or join a group", "DMC mesh, up to 15 riders",
                    listOf(
                        GuideAction(
                            "1. Check the mode",
                            "Every rider’s unit must be in DMC mode (green flash about every 4 seconds). If not, tap Intercom " +
                                "and Media together.",
                            setOf(Control.INTERCOM, Control.MEDIA), tap(1),
                        ),
                        GuideAction(
                            "2. Everyone gets ready",
                            "The rider who creates the group and every rider joining: hold Intercom for 5 seconds, close " +
                                "together (within 3 metres).",
                            setOf(Control.INTERCOM), hold(5),
                            led = Led(listOf(Led.GREEN), "Green flashing quickly."),
                        ),
                        GuideAction(
                            "3. Only the creator",
                            "Only the group creator taps Intercom once. Everyone else must join within 2 minutes.",
                            setOf(Control.INTERCOM), tap(1),
                            led = Led(listOf(Led.RED, Led.GREEN), "Red and green flashing quickly."),
                        ),
                        GuideAction(
                            "4. Joined",
                            "Each joined rider’s light, and the creator’s, flashes purple. The conversation then starts by itself.",
                            led = Led(listOf(Led.PURPLE), "Purple: joined. Yellow: the group is full. Red: could not join."),
                        ),
                        GuideAction(
                            "Cancel while grouping",
                            "Hold Intercom for 5 seconds while the light is flashing green quickly.",
                            setOf(Control.INTERCOM), hold(5),
                        ),
                        GuideAction(
                            "Good to know",
                            "Anyone can create a group. Joining a new group leaves your old one. If you ride out of range you " +
                                "stay in the group and reconnect by yourself when you are near any member again.",
                        ),
                    ),
                ),
                GuideTopic(
                    "During the ride", "Mute the group, private chat, passenger",
                    listOf(
                        GuideAction(
                            "Mute or unmute the group",
                            "Hold Intercom for 2 seconds. Your mic and speaker stop for the group only. This app’s Mute Group " +
                                "button does the same.",
                            setOf(Control.INTERCOM), hold(2),
                        ),
                        GuideAction(
                            "Mute or unmute your mic",
                            "Tap Intercom and Volume − together, once.",
                            setOf(Control.INTERCOM, Control.VOLUME_DOWN), tap(1),
                        ),
                        GuideAction(
                            "Private chat with one rider",
                            "Choose the rider in the Cardo app first. Then tap Intercom twice to start or stop the chat.",
                            setOf(Control.INTERCOM), tap(2),
                        ),
                        GuideAction(
                            "Add a passenger with a non-DMC headset",
                            "Pair their headset to the Slim by Bluetooth first (see Bluetooth intercom below). Then tap " +
                                "Intercom once to start or stop the link.",
                            setOf(Control.INTERCOM), tap(1),
                        ),
                        GuideAction(
                            "Share a phone call with the group",
                            "During a phone call, tap Intercom once. Everyone in the group joins the call. Tap again to stop.",
                            setOf(Control.INTERCOM), tap(1),
                        ),
                        GuideAction(
                            "Delete the group from your unit",
                            "In DMC mode, hold Intercom for 5 seconds, then hold Volume + for 2 seconds. You must rejoin to " +
                                "come back. Cardo’s pocket guide does not show this step; it comes from the manual.",
                            setOf(Control.VOLUME_UP), hold(2),
                        ),
                    ),
                ),
                GuideTopic(
                    "Bluetooth intercom (non-DMC)", "Riding with other brands, up to 4 riders",
                    listOf(
                        GuideAction(
                            "1. Get ready",
                            "Put the unit in Bluetooth mode: tap Intercom and Media together if the light is green.",
                            setOf(Control.INTERCOM, Control.MEDIA), tap(1),
                            led = Led(listOf(Led.BLUE), "Blue flashing slowly."),
                        ),
                        GuideAction(
                            "2. Pair a Cardo rider (rider A)",
                            "Hold Intercom for 5 seconds. Start pairing on the other rider’s unit too. A voice says " +
                                "“Rider A pairing”.",
                            setOf(Control.INTERCOM), hold(5),
                            led = Led(listOf(Led.RED), "Red flashing."),
                        ),
                        GuideAction(
                            "3. Add a third rider (rider B)",
                            "Hold Intercom for 5 seconds, then tap Intercom twice. Start pairing on their unit. A fourth " +
                                "rider connects to the free channel of rider A or rider B.",
                            setOf(Control.INTERCOM), tap(2),
                            led = Led(listOf(Led.BLUE), "Blue flashing."),
                        ),
                        GuideAction(
                            "Pair a headset that is not a Cardo",
                            "Hold Intercom for 5 seconds, then tap Mobile once. Put the other headset into its phone " +
                                "pairing mode. For a third rider: hold Intercom for 5 seconds, tap Intercom twice, then tap Mobile once.",
                            setOf(Control.MOBILE), tap(1),
                            led = Led(listOf(Led.RED, Led.BLUE), "Red and blue flashing."),
                        ),
                        GuideAction(
                            "Cancel intercom pairing",
                            "Hold Intercom for 5 seconds. Pairing also stops by itself after 2 minutes.",
                            setOf(Control.INTERCOM), hold(5),
                        ),
                        GuideAction(
                            "Call rider A", "Tap Intercom once to start or stop. Or say “Hey Cardo, call intercom”.",
                            setOf(Control.INTERCOM), tap(1),
                        ),
                        GuideAction(
                            "Call rider B", "Tap Intercom twice to start or stop.",
                            setOf(Control.INTERCOM), tap(2),
                        ),
                        GuideAction(
                            "Good to know",
                            "A call from a paired rider starts by itself when you are on standby. If riders A and B are both " +
                                "paired, calling starts the conversation with both. Riders connected on both channels " +
                                "cannot receive phone calls during a 3 or 4 way call.",
                        ),
                    ),
                ),
                GuideTopic(
                    "Share music or radio", "Bluetooth intercom mode only",
                    listOf(
                        GuideAction(
                            "Start or stop sharing",
                            "Be in Bluetooth mode and start your music or the radio. Then hold Volume − for 2 seconds. " +
                                "Hold it again to stop. Only one passenger or rider can share, on channel A by default.",
                            setOf(Control.VOLUME_DOWN), hold(2),
                        ),
                        GuideAction(
                            "Good to know",
                            "Intercom calls are off while you share music. Sharing the radio opens an intercom call for you " +
                                "both, and either of you can change station. Music comes from the phone you last played on.",
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Voice commands", "Say “Hey Cardo …”", R.drawable.ic_mic,
            listOf(
                GuideTopic(
                    "Commands", "Always listening",
                    listOf(
                        GuideAction("Calls", "“Answer”, “Ignore”, “Hey Cardo, speed dial”, “Hey Cardo, redial number”."),
                        GuideAction("Music", "“Hey Cardo, music on / off”, “next track”, “previous track”."),
                        GuideAction("Radio", "“Hey Cardo, radio on / off”, “next station”, “previous station”."),
                        GuideAction(
                            "Sound", "“Hey Cardo, volume up / down”, “mute audio”, “unmute audio”, “battery status”.",
                        ),
                        GuideAction("Bluetooth intercom", "“Hey Cardo, call intercom”."),
                        GuideAction("Phone assistant", "“Hey Siri” on an iPhone, “OK Google” on Android."),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Reboot and reset", "If the unit stops responding", R.drawable.ic_cancel,
            listOf(
                GuideTopic(
                    "Reboot", "Keeps your settings and pairings",
                    listOf(
                        GuideAction(
                            "Reboot the unit",
                            "There is no button combination. Switch it off and on again with Media and Mobile, or plug in the " +
                                "USB cable for 30 seconds.",
                            setOf(Control.MEDIA, Control.MOBILE), hold(1),
                        ),
                    ),
                ),
                GuideTopic(
                    "Factory reset", "Deletes everything",
                    listOf(
                        GuideAction(
                            "Reset to factory settings",
                            "With the unit idle, hold Intercom, Media and Mobile together for 5 seconds. This deletes all " +
                                "pairings, groups and settings.",
                            setOf(Control.INTERCOM, Control.MEDIA, Control.MOBILE), hold(5),
                            led = Led(listOf(Led.PURPLE), "Purple five times."),
                        ),
                    ),
                ),
            ),
        ),
    )
}
