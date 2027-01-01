package com.a42r.cardogroups

/**
 * The PACKTALK EDGE guide, from Cardo's Edge pocket guide and manual (see docs/cardo-edge-guide-research.md). The
 * button for each step comes from the pocket guide diagrams. Written in our own words.
 */
object EdgeGuide {
    /** Control positions on `device_edge.png` (320 x 236), worked out by eye from a grid laid over the photo. */
    private val layout = DeviceLayout(
        R.drawable.device_edge,
        mapOf(
            Control.MEDIA to ControlPoint(0.288f, 0.36f, 0.16f, 1.04f),
            Control.INTERCOM to ControlPoint(0.744f, 0.31f, 0.60f, -0.06f),
            Control.MOBILE to ControlPoint(0.706f, 0.67f, 0.50f, 1.04f),
            Control.WHEEL to ControlPoint(0.875f, 0.563f, 0.90f, 0.12f),
            Control.LED to ControlPoint(0.766f, 0.542f, 0.56f, 0.46f),
            Control.USB to ControlPoint(0.955f, 0.70f, 0.95f, 1.04f),
        ),
    )

    val device: GuideDevice get() = GuideDevice("edge", "PACKTALK EDGE", "Control Wheel, Media, Intercom and Mobile buttons", layout, sections)

    private fun tap(n: Int) = if (n == 1) "Tap" else "Tap ×$n"
    private fun hold(seconds: Int) = "Hold $seconds\u00A0s"

    private val sections: List<GuideSection> = listOf(
        GuideSection(
            "Know your Edge", "The buttons, the wheel and the light", R.drawable.ic_headset,
            listOf(
                GuideTopic(
                    "Buttons, wheel and light", "What each part of the unit is called",
                    listOf(
                        GuideAction(
                            "The controls",
                            "Media is the left button. Intercom is the top button and Mobile is the bottom button, beside the " +
                                "wheel. The Control Wheel is on the right and can be rolled or pressed. The LED sits next to " +
                                "it, and the USB charging port is at the right end.",
                            controls = setOf(Control.MEDIA, Control.INTERCOM, Control.MOBILE, Control.WHEEL, Control.LED, Control.USB),
                        ),
                        GuideAction(
                            "Tap and hold",
                            "“Tap ×2” means two quick taps. “Hold 2\u00A0s” means press and keep pressing for two seconds. " +
                                "When two buttons are shown, press them together.",
                        ),
                        GuideAction(
                            "What the light means",
                            "Blue then green: switched on. Red and blue flashing: pairing to a phone or device. " +
                                "Red and green flashing: looking for a group to join or create. Purple: joined, or paired. " +
                                "Green about every 4 seconds: DMC group mode. Blue about every 4 seconds: Bluetooth intercom mode.",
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
                            "Hold Media and Mobile together for 2 seconds. You hear a start-up sound.",
                            setOf(Control.MEDIA, Control.MOBILE), hold(2),
                            led = Led(listOf(Led.BLUE, Led.GREEN), "Blue once, then green. Blue three times if the battery is low."),
                        ),
                        GuideAction(
                            "Switch off",
                            "Hold Media and Mobile together for 2 seconds. A voice tells you the battery level.",
                            setOf(Control.MEDIA, Control.MOBILE), hold(2),
                            led = Led(listOf(Led.RED), "Red three times."),
                        ),
                    ),
                ),
                GuideTopic(
                    "Charging and battery", "USB-C, and how to check the level",
                    listOf(
                        GuideAction(
                            "Charge",
                            "Plug a USB cable into the port at the right end. Twenty minutes gives about 2 hours of talk time. " +
                                "You can keep riding while it charges. A full battery lasts up to 13 hours of talk time.",
                            setOf(Control.USB),
                            led = Led(listOf(Led.RED), "Red while charging. The red light goes out when it is full."),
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
            "Pair to phone, GPS or bike", "Connect a phone, a second phone, a GPS or a bike display", R.drawable.ic_join_group,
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
                            "Open the phone’s Bluetooth list and pick PACKTALK EDGE. If it asks for a PIN, enter 0000. " +
                                "Allow pairing if the phone asks.",
                        ),
                        GuideAction(
                            "3. Done",
                            "You hear “Phone connected”. Pairing stops by itself after 2 minutes if it is not finished.",
                            led = Led(listOf(Led.PURPLE), "Purple for 2 seconds."),
                        ),
                    ),
                ),
                GuideTopic(
                    "Pair a second device", "Second phone, GPS or bike display",
                    listOf(
                        GuideAction(
                            "1. Start pairing",
                            "Hold Mobile for 5 seconds with the unit idle. Turn Bluetooth on in the device you are adding.",
                            setOf(Control.MOBILE), hold(5),
                            led = Led(listOf(Led.RED, Led.BLUE), "Red and blue flashing quickly."),
                        ),
                        GuideAction(
                            "2a. For a GPS",
                            "Tap Mobile once.",
                            setOf(Control.MOBILE), tap(1),
                            led = Led(listOf(Led.RED, Led.GREEN), "Red and green."),
                        ),
                        GuideAction(
                            "2b. For a bike display (TFT)",
                            "Roll the Control Wheel backward.",
                            setOf(Control.WHEEL), roll = WheelRoll.RIGHT,
                        ),
                        GuideAction(
                            "2c. For a second phone",
                            "Roll the Control Wheel forward.",
                            setOf(Control.WHEEL), roll = WheelRoll.LEFT,
                        ),
                        GuideAction(
                            "3. Choose it on the device",
                            "Pick PACKTALK EDGE in the device’s Bluetooth list. Enter 0000 if it asks for a PIN. " +
                                "Not every GPS accepts a Bluetooth audio device, so check the GPS manual if it will not pair. " +
                                "The Edge has two Bluetooth channels, and the phone on channel 1 is used for outgoing calls.",
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Calls and volume", "Volume, mute, answering and dialling", R.drawable.ic_mic,
            listOf(
                GuideTopic(
                    "Volume and mute", "Roll the wheel; mute with two buttons",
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
                            "Mute or unmute the microphone",
                            "Tap Media and Intercom together. This app’s Mute Mic button does the same thing.",
                            setOf(Control.MEDIA, Control.INTERCOM), tap(1),
                        ),
                    ),
                ),
                GuideTopic(
                    "Phone calls", "Answer, ignore, end, redial",
                    listOf(
                        GuideAction(
                            "Answer", "Tap Mobile, or tap the Control Wheel. Or say “Answer”.",
                            setOf(Control.MOBILE), tap(1),
                        ),
                        GuideAction(
                            "Ignore", "Roll the Control Wheel backward. Or say “Ignore”.",
                            setOf(Control.WHEEL), roll = WheelRoll.RIGHT,
                        ),
                        GuideAction(
                            "End a call", "Tap Mobile, or tap the Control Wheel. Or say “Hey Cardo, end call”.",
                            setOf(Control.MOBILE), tap(1),
                        ),
                        GuideAction(
                            "Redial the last number", "Hold Mobile for 2 seconds. Or say “Hey Cardo, redial number”.",
                            setOf(Control.MOBILE), hold(2),
                        ),
                        GuideAction(
                            "Call your speed dial",
                            "Tap Mobile twice. Set the number first in the Cardo Connect app (Phone, Set+).",
                            setOf(Control.MOBILE), tap(2),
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
                            "Share music with your passenger",
                            "Hold Intercom for 2 seconds, and again to stop. Pick the sharing partner in the Cardo Connect app " +
                                "first. Only one passenger can share.",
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
                            "Tap Media 3 times. The radio plays each station it finds for a few seconds. When you hear one you " +
                                "like, tap Media once to stop on it.",
                            setOf(Control.MEDIA), tap(3),
                        ),
                        GuideAction(
                            "Save a station",
                            "Presets are saved in the Cardo Connect app (FM Radio). The unit has six presets. Tuning to a " +
                                "station you choose needs the Cardo Connect app too.",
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
                        GuideAction(
                            "Radio keeps coming on?",
                            "In this app, Settings has “Keep phone media”, which switches the headset back to your phone’s music " +
                                "if it jumps to the radio by itself.",
                        ),
                    ),
                ),
            ),
        ),
        GuideSection(
            "Group intercom (DMC)", "Groups, mesh, Bluetooth intercom and modes", R.drawable.ic_start_group,
            listOf(
                GuideTopic(
                    "Create or join a group", "DMC mesh, up to 15 riders",
                    listOf(
                        GuideAction(
                            "Create a group",
                            "All riders hold Intercom for 5 seconds, close together (within 5 metres). " +
                                "When each rider joins, their light turns purple and the conversation starts by itself.",
                            setOf(Control.INTERCOM), hold(5),
                            led = Led(listOf(Led.RED, Led.GREEN), "Red and green flashing quickly. Purple when joined."),
                        ),
                        GuideAction(
                            "Add a rider later",
                            "The group leader taps Add Riders in this app. The new rider then holds Intercom for 5 seconds.",
                            setOf(Control.INTERCOM), hold(5),
                            led = Led(listOf(Led.PURPLE), "Purple: joined. Yellow: the group is full. Red: could not join."),
                        ),
                        GuideAction(
                            "Good to know",
                            "Anyone can start a group. Joining a new group leaves your old one. If you ride out of range you " +
                                "stay in the group and reconnect by yourself when you are near any member again.",
                        ),
                    ),
                ),
                GuideTopic(
                    "During the ride", "Mute the group, private chat, passenger",
                    listOf(
                        GuideAction(
                            "Mute or unmute the group",
                            "Hold the Control Wheel for 2 seconds. Your mic and speaker stop for the group only; calls and music " +
                                "carry on. This app’s Mute Group button does the same.",
                            setOf(Control.WHEEL), hold(2),
                        ),
                        GuideAction(
                            "Private chat with one rider",
                            "Choose the rider in the Cardo Connect app first. Then tap Intercom twice to start or stop the chat.",
                            setOf(Control.INTERCOM), tap(2),
                        ),
                        GuideAction(
                            "Add a passenger with a non-DMC headset",
                            "Add them in the Cardo Connect app, then tap Intercom three times to start or stop the link.",
                            setOf(Control.INTERCOM), tap(3),
                        ),
                        GuideAction(
                            "Share a phone call with the group",
                            "Hold Intercom for 2 seconds. Everyone in the group joins the call. Do it again to stop.",
                            setOf(Control.INTERCOM), hold(2),
                        ),
                    ),
                ),
                GuideTopic(
                    "DMC or Bluetooth mode", "How to put the unit in each mode",
                    listOf(
                        GuideAction(
                            "Which mode am I in?",
                            "The unit works in one intercom mode at a time. Watch the light.",
                            setOf(Control.LED),
                            led = Led(listOf(Led.GREEN, Led.BLUE), "Green about every 4 seconds: DMC. Blue about every 4 seconds: Bluetooth."),
                        ),
                        GuideAction(
                            "Switch mode",
                            "There is no button combination for this. Use the Cardo Connect app: open Intercom, then choose " +
                                "DMC or Bluetooth mode. The light colour changes and a voice says the new mode. This app does " +
                                "not switch intercom mode yet.",
                        ),
                    ),
                ),
                GuideTopic(
                    "Bluetooth intercom (non-DMC)", "Riding with other brands, up to 4 riders",
                    listOf(
                        GuideAction(
                            "1. Get ready",
                            "Put the unit in Bluetooth mode (light flashes blue slowly) using the Cardo Connect app. " +
                                "A headset that is not a Cardo must be in its phone pairing mode.",
                            setOf(Control.LED),
                            led = Led(listOf(Led.BLUE), "Blue flashing slowly."),
                        ),
                        GuideAction(
                            "2. Pair",
                            "In the Cardo Connect app choose Intercom, Bluetooth mode, then the rider you are pairing. " +
                                "Pairing must be started from the other rider’s unit too. Repeat for a third rider; a fourth " +
                                "connects to one of the first two.",
                        ),
                        GuideAction(
                            "Call rider A", "Tap Intercom once to start or stop. Or say “Hey Cardo, call intercom”.",
                            setOf(Control.INTERCOM), tap(1),
                        ),
                        GuideAction(
                            "Call rider B", "Tap Intercom twice to start or stop. Or say “Hey Cardo, end intercom” to finish.",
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
                        GuideAction("Calls", "“Answer”, “Ignore”, “Hey Cardo, end call”, “Hey Cardo, speed dial”, “Hey Cardo, redial number”."),
                        GuideAction(
                            "Music", "“Hey Cardo, music on / off”, “next track”, “previous track”, “share music”.",
                        ),
                        GuideAction("Radio", "“Hey Cardo, radio on / off”, “next station”, “previous station”."),
                        GuideAction(
                            "Sound", "“Hey Cardo, volume up / down”, “mute audio”, “unmute audio”, “mute microphone”, " +
                                "“unmute microphone”, “battery status”.",
                        ),
                        GuideAction("Bluetooth intercom", "“Hey Cardo, call intercom”, “Hey Cardo, end intercom”."),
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
                            "Reboot the unit", "Hold Media and Intercom together for 10 seconds.",
                            setOf(Control.MEDIA, Control.INTERCOM), hold(10),
                        ),
                    ),
                ),
                GuideTopic(
                    "Factory reset", "Deletes everything",
                    listOf(
                        GuideAction(
                            "Reset to factory settings",
                            "With the unit idle, hold Media, Intercom and Mobile together for 10 seconds. This deletes all " +
                                "pairings, groups and settings. You can also reset from the Cardo Connect app.",
                            setOf(Control.MEDIA, Control.INTERCOM, Control.MOBILE), hold(10),
                            led = Led(listOf(Led.RED), "Red five times."),
                        ),
                    ),
                ),
            ),
        ),
    )
}
