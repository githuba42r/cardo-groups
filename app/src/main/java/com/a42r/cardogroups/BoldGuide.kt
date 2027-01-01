package com.a42r.cardogroups

/**
 * The PACKTALK BOLD guide, from Cardo's Bold pocket guide diagrams and the Bold manual (see
 * docs/cardo-bold-guide-research.md). The button for each step comes from the pocket guide diagrams. Written in our
 * own words.
 */
object BoldGuide {
    /** Control positions on `device_bold.png` (800 x 438), worked out by eye from a grid laid over the photo. */
    private val layout = DeviceLayout(
        R.drawable.device_bold,
        mapOf(
            Control.MEDIA to ControlPoint(0.24f, 0.53f, 0.16f, 1.06f),
            Control.INTERCOM to ControlPoint(0.54f, 0.33f, 0.42f, -0.08f),
            Control.MOBILE to ControlPoint(0.56f, 0.72f, 0.48f, 1.06f),
            Control.WHEEL to ControlPoint(0.80f, 0.55f, 0.90f, -0.08f),
            Control.USB to ControlPoint(0.65f, 0.975f, 0.84f, 1.06f),
        ),
    )

    val device: GuideDevice get() = GuideDevice("bold", "PACKTALK BOLD", "Control Wheel, Media, Intercom and Mobile buttons", layout, sections)

    private fun tap(n: Int) = if (n == 1) "Tap" else "Tap ×$n"
    private fun hold(seconds: Int) = "Hold $seconds s"

    private val sections: List<GuideSection> = listOf(
        GuideSection(
            "Know your Bold", "The buttons, the wheel and the light", R.drawable.ic_headset,
            listOf(
                GuideTopic(
                    "Buttons, wheel and light", "What each part of the unit is called",
                    listOf(
                        GuideAction(
                            "The controls",
                            "Media is the left button, marked with a small triangle. Intercom is the top button and Mobile is " +
                                "the bottom button. The Control Wheel is on the right and can be rolled or pressed. The USB " +
                                "charging port is on the underside.",
                            controls = setOf(Control.MEDIA, Control.INTERCOM, Control.MOBILE, Control.WHEEL, Control.USB),
                        ),
                        GuideAction(
                            "Tap and hold",
                            "“Tap ×2” means two quick taps. “Hold 2 s” means press and keep pressing for two seconds. " +
                                "When two buttons are shown, press them together.",
                        ),
                        GuideAction(
                            "What the light means",
                            "Blue then green: switched on. Red and blue flashing: pairing to a phone. Red and green flashing: " +
                                "pairing a second phone or GPS, or setting up a DMC group. Purple: paired, or joined a group. " +
                                "Green every few seconds: DMC group mode. Blue every few seconds: Bluetooth intercom mode.",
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
                            "Hold Media and Mobile together for 1 second. You hear a start-up sound.",
                            setOf(Control.MEDIA, Control.MOBILE), hold(1),
                            led = Led(listOf(Led.BLUE, Led.GREEN), "Blue three times, then green."),
                        ),
                        GuideAction(
                            "Switch off",
                            "Hold Media and Mobile together for 1 second. You hear a goodbye message.",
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
                            "Plug a USB cable into the port. Charge for at least 4 hours before first use. A wall charger is " +
                                "faster than a computer.",
                            setOf(Control.USB),
                            led = Led(listOf(Led.RED), "Red while charging. The red light goes out when it is full."),
                        ),
                        GuideAction(
                            "Use it while charging",
                            "Charging switches the unit off. To ride while it charges, hold Media and Mobile together for 1 second.",
                            setOf(Control.MEDIA, Control.MOBILE), hold(1),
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
                            "With the unit switched on and idle, hold Mobile for 5 seconds. Turn Bluetooth on in your phone first.",
                            setOf(Control.MOBILE), hold(5),
                            led = Led(listOf(Led.RED, Led.BLUE), "Red and blue flashing."),
                        ),
                        GuideAction(
                            "2. Choose it on the phone",
                            "Open the phone’s Bluetooth list and pick PACKTALK BOLD. If it asks for a PIN, enter 0000.",
                        ),
                        GuideAction(
                            "3. Done",
                            "Pairing stops by itself after 2 minutes if it is not finished. To cancel sooner, hold Mobile for 5 seconds.",
                            led = Led(listOf(Led.PURPLE), "Purple for 2 seconds."),
                        ),
                    ),
                ),
                GuideTopic(
                    "Pair a second phone or GPS", "Two devices at once",
                    listOf(
                        GuideAction(
                            "1. Start pairing",
                            "Hold Mobile for 5 seconds with the unit idle. Turn Bluetooth on in the device you are adding.",
                            setOf(Control.MOBILE), hold(5),
                            led = Led(listOf(Led.RED, Led.BLUE), "Red and blue flashing."),
                        ),
                        GuideAction(
                            "2. Choose the second device",
                            "Tap Mobile twice.",
                            setOf(Control.MOBILE), tap(2),
                            led = Led(listOf(Led.RED, Led.GREEN), "Red and green flashing."),
                        ),
                        GuideAction(
                            "3a. For a second phone",
                            "Pick PACKTALK BOLD in the phone’s Bluetooth list. Enter 0000 if it asks for a PIN.",
                        ),
                        GuideAction(
                            "3b. For a GPS",
                            "Roll the Control Wheel toward the front of the unit (the same way as volume up). The light flashes " +
                                "more slowly. Then search for Bluetooth devices on the GPS and pick PACKTALK BOLD. Not every " +
                                "GPS accepts a Bluetooth audio device, so check the GPS manual if it will not pair.",
                            setOf(Control.WHEEL), roll = WheelRoll.LEFT,
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Calls and volume", "Volume, mute, answering and dialling", R.drawable.ic_mic,
            listOf(
                GuideTopic(
                    "Volume and mute", "Roll the wheel",
                    listOf(
                        GuideAction(
                            "Volume up", "Roll the Control Wheel to the left. The tones get louder until the maximum.",
                            setOf(Control.WHEEL), roll = WheelRoll.LEFT,
                        ),
                        GuideAction(
                            "Volume down", "Roll the Control Wheel to the right.",
                            setOf(Control.WHEEL), roll = WheelRoll.RIGHT,
                        ),
                        GuideAction(
                            "Mute all audio",
                            "Roll the Control Wheel right, then straight back left. The speaker drops to minimum and the " +
                                "microphone is muted. Roll the wheel either way to unmute.",
                            setOf(Control.WHEEL), roll = WheelRoll.RIGHT,
                        ),
                    ),
                ),
                GuideTopic(
                    "Phone calls", "Answer, ignore, reject, end, redial",
                    listOf(
                        GuideAction(
                            "Answer",
                            "Tap Media, Intercom or Mobile, or tap the Control Wheel. Or say “Answer”.",
                            setOf(Control.MEDIA, Control.INTERCOM, Control.MOBILE, Control.WHEEL), tap(1),
                        ),
                        GuideAction(
                            "Ignore", "Roll the Control Wheel either way. Or say “Ignore”.",
                            setOf(Control.WHEEL), roll = WheelRoll.RIGHT,
                        ),
                        GuideAction(
                            "Reject",
                            "Hold Media, Intercom or Mobile for 2 seconds.",
                            setOf(Control.MEDIA, Control.INTERCOM, Control.MOBILE), hold(2),
                        ),
                        GuideAction(
                            "End a call",
                            "Tap Media, Intercom or Mobile, or tap the Control Wheel.",
                            setOf(Control.MEDIA, Control.INTERCOM, Control.MOBILE, Control.WHEEL), tap(1),
                        ),
                        GuideAction(
                            "Redial the last number", "Tap Mobile twice. Or say “Hey Cardo, redial number”.",
                            setOf(Control.MOBILE), tap(2),
                        ),
                        GuideAction(
                            "Call your speed dial",
                            "Hold Mobile for 2 seconds. Set the number first in the Cardo Connect app. Or say “Hey Cardo, speed dial”.",
                            setOf(Control.MOBILE), hold(2),
                        ),
                        GuideAction(
                            "Voice dial or voice assistant",
                            "Tap Mobile once, or say “Hey Siri” (iPhone) or “OK Google” (Android), then speak your request.",
                            setOf(Control.MOBILE), tap(1),
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Music and radio", "Play, skip, FM radio, scan, switch", R.drawable.ic_play_pause,
            listOf(
                GuideTopic(
                    "Music from your phone", "Play, stop, skip, share",
                    listOf(
                        GuideAction("Play", "Tap Media once. Or say “Hey Cardo, music on”.", setOf(Control.MEDIA), tap(1)),
                        GuideAction("Stop", "Tap the Control Wheel. Or say “Hey Cardo, music off”.", setOf(Control.WHEEL), tap(1)),
                        GuideAction("Next track", "Tap Media once. Or say “Hey Cardo, next track”.", setOf(Control.MEDIA), tap(1)),
                        GuideAction(
                            "Previous track", "Tap Media twice. Or say “Hey Cardo, previous track”.",
                            setOf(Control.MEDIA), tap(2),
                        ),
                        GuideAction(
                            "Share music with a rider",
                            "In Bluetooth intercom mode, hold Intercom for 2 seconds to start sharing, and again to stop. " +
                                "See Group intercom for how to switch modes.",
                            setOf(Control.INTERCOM), hold(2),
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
                            "Radio off", "Tap the Control Wheel. Or say “Hey Cardo, radio off”.",
                            setOf(Control.WHEEL), tap(1),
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
                            "Press the Control Wheel in and roll it to the left at the same time. The radio plays each station " +
                                "it finds for a few seconds. When you hear one you like, tap Media once to stop on it.",
                            setOf(Control.WHEEL), roll = WheelRoll.LEFT,
                        ),
                        GuideAction(
                            "Save a station",
                            "Presets are saved in the Cardo Connect app (FM Radio). Tuning to a station you choose needs the " +
                                "Cardo Connect app too.",
                        ),
                    ),
                ),
                GuideTopic(
                    "Switch between music and radio", "One long press",
                    listOf(
                        GuideAction(
                            "Switch source", "Hold Media for 2 seconds to switch from music to radio, or from radio back to music.",
                            setOf(Control.MEDIA), hold(2),
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Group intercom (DMC)", "Groups, Bluetooth intercom and modes", R.drawable.ic_start_group,
            listOf(
                GuideTopic(
                    "DMC or Bluetooth mode", "Switch with two buttons",
                    listOf(
                        GuideAction(
                            "Which mode am I in?",
                            "The unit works in one intercom mode at a time. Watch the light.",
                            setOf(Control.LED),
                            led = Led(listOf(Led.GREEN, Led.BLUE), "Green every few seconds: DMC. Blue every few seconds: Bluetooth."),
                        ),
                        GuideAction(
                            "Switch mode",
                            "Tap Intercom and Mobile together. The light changes colour and a voice says the new mode. " +
                                "Do this first if you are not in the mode you need.",
                            setOf(Control.INTERCOM, Control.MOBILE), tap(1),
                        ),
                    ),
                ),
                GuideTopic(
                    "Create or join a group", "DMC mesh, up to 15 riders",
                    listOf(
                        GuideAction(
                            "1. Get ready",
                            "Check the unit is in DMC mode (green flash). The whole group should be close together.",
                            setOf(Control.LED),
                            led = Led(listOf(Led.GREEN), "Green flashing slowly."),
                        ),
                        GuideAction(
                            "2. Everyone starts grouping",
                            "The group leader and every rider who is joining hold Intercom for 5 seconds.",
                            setOf(Control.INTERCOM), hold(5),
                            led = Led(listOf(Led.GREEN), "Green flashing quickly."),
                        ),
                        GuideAction(
                            "3. Only the leader confirms",
                            "Only one rider, the group leader, taps Intercom once. Riders have about 2 minutes to join.",
                            setOf(Control.INTERCOM), tap(1),
                            led = Led(listOf(Led.RED, Led.GREEN), "Red and green flashing. Purple when joined. Yellow: the group is full. Red: could not join."),
                        ),
                        GuideAction(
                            "Cancel grouping",
                            "Hold Intercom for 5 seconds while the light is flashing green quickly.",
                            setOf(Control.INTERCOM), hold(5),
                        ),
                        GuideAction(
                            "Good to know",
                            "Anyone can start a group, and it keeps working if the leader leaves. If you ride out of range you " +
                                "stay in the group and reconnect by yourself when you are near any member again.",
                        ),
                    ),
                ),
                GuideTopic(
                    "During the ride", "Mute, private chat, passenger",
                    listOf(
                        GuideAction(
                            "Mute or unmute the group",
                            "Hold the Control Wheel for 2 seconds. Your mic and speaker stop for the group only. " +
                                "This app’s Mute Group button does the same.",
                            setOf(Control.WHEEL), hold(2),
                        ),
                        GuideAction(
                            "Mute or unmute your mic",
                            "Tap Media and Intercom together. This app’s Mute Mic button does the same.",
                            setOf(Control.MEDIA, Control.INTERCOM), tap(1),
                        ),
                        GuideAction(
                            "Private chat with one rider",
                            "Choose the rider in the Cardo Connect app first. Then tap Intercom twice to start or stop the chat.",
                            setOf(Control.INTERCOM), tap(2),
                        ),
                        GuideAction(
                            "Add a passenger with a non-DMC headset",
                            "Pair the passenger by Bluetooth intercom first (see below). Then tap Intercom once to start or stop the link.",
                            setOf(Control.INTERCOM), tap(1),
                        ),
                        GuideAction(
                            "Share a phone call with the group",
                            "During a call, tap Intercom once to share it with the group. Tap once more to stop.",
                            setOf(Control.INTERCOM), tap(1),
                        ),
                    ),
                ),
                GuideTopic(
                    "Bluetooth intercom (non-DMC)", "Riding with other brands, up to 4 riders",
                    listOf(
                        GuideAction(
                            "1. Get ready",
                            "Switch to Bluetooth mode (blue flash) by tapping Intercom and Mobile together. A headset that is " +
                                "not a Cardo must be in its phone pairing mode.",
                            setOf(Control.INTERCOM, Control.MOBILE), tap(1),
                            led = Led(listOf(Led.BLUE), "Blue flashing slowly."),
                        ),
                        GuideAction(
                            "2. Pair with a Cardo rider",
                            "Hold Intercom for 5 seconds, and start pairing on the other rider’s unit too. " +
                                "The light flashes red until you are paired.",
                            setOf(Control.INTERCOM), hold(5),
                            led = Led(listOf(Led.RED), "Red flashing."),
                        ),
                        GuideAction(
                            "2b. Pair with a non-Cardo headset",
                            "Hold Intercom for 5 seconds, then tap Mobile once. Start phone pairing on the other headset.",
                            setOf(Control.INTERCOM, Control.MOBILE), hold(5),
                            led = Led(listOf(Led.RED, Led.BLUE), "Red and blue flashing."),
                        ),
                        GuideAction(
                            "3. Add a third rider",
                            "Hold Intercom for 5 seconds, tap Intercom twice, then start pairing on the new rider’s unit. " +
                                "A fourth rider connects to one of the first two riders’ free channel.",
                            setOf(Control.INTERCOM), hold(5),
                        ),
                        GuideAction(
                            "Call Rider 1", "Tap Intercom once to start or stop. Or say “Hey Cardo, call intercom”.",
                            setOf(Control.INTERCOM), tap(1),
                        ),
                        GuideAction(
                            "Call Rider 2", "Tap Intercom twice to start or stop.",
                            setOf(Control.INTERCOM), tap(2),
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
                        GuideAction("Sound", "“Hey Cardo, volume up / down”, “mute audio”, “unmute audio”, “battery status”."),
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
                            "Restart the unit",
                            "Switch it off and on again. If it still does not respond, connect it to a charger for 30 seconds.",
                            setOf(Control.MEDIA, Control.MOBILE), hold(1),
                        ),
                    ),
                ),
                GuideTopic(
                    "Factory reset", "Deletes everything",
                    listOf(
                        GuideAction(
                            "Reset to factory settings",
                            "With the unit idle, hold Media, Intercom and Mobile together for 5 seconds. This deletes all " +
                                "pairings, groups and settings.",
                            setOf(Control.MEDIA, Control.INTERCOM, Control.MOBILE), hold(5),
                            led = Led(listOf(Led.PURPLE), "Purple five times."),
                        ),
                    ),
                ),
            ),
        ),
    )
}
