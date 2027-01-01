package com.a42r.cardogroups

import androidx.annotation.DrawableRes

/** A button, wheel or light on a headset. Where each one is on the photo comes from the device's [DeviceLayout]. */
enum class Control(val label: String) {
    MEDIA("Media"),
    INTERCOM("Intercom"),
    MOBILE("Mobile"),
    WHEEL("Control wheel"),
    LED("LED"),
    USB("USB charging"),
    VOLUME_UP("Volume +"),
    VOLUME_DOWN("Volume -"),
}

/** Where a control sits on the device photo, and where its name tag goes, as fractions of the photo. */
data class ControlPoint(val x: Float, val y: Float, val labelX: Float, val labelY: Float)

/** The photo of a headset and where each of its controls is. A control missing here is not drawn. */
data class DeviceLayout(@DrawableRes val photo: Int, val points: Map<Control, ControlPoint>)

/** Which way the wheel is rolled, drawn as an arrow on the wheel. */
enum class WheelRoll { LEFT, RIGHT }

/** What the status LED is doing: its colours and what that means. */
data class Led(val colors: List<Int>, val text: String) {
    companion object {
        const val RED = 0xFFE53935.toInt()
        const val BLUE = 0xFF1E88E5.toInt()
        const val GREEN = 0xFF43A047.toInt()
        const val PURPLE = 0xFF8E24AA.toInt()
        const val YELLOW = 0xFFFDD835.toInt()
    }
}

/** One thing to do on the unit: which controls, how (tap / hold / roll), and what happens. */
data class GuideAction(
    val title: String,
    val text: String,
    val controls: Set<Control> = emptySet(),
    /** "Hold 2 s", "Tap ×2" and so on, shown on the picture. */
    val badge: String? = null,
    val roll: WheelRoll? = null,
    val led: Led? = null,
)

data class GuideTopic(val title: String, val summary: String, val actions: List<GuideAction>)

data class GuideSection(val title: String, val summary: String, @DrawableRes val icon: Int, val topics: List<GuideTopic>)


/** One headset's whole guide: how it appears in the chooser, its photo layout, and its sections. */
data class GuideDevice(
    /** "edge", "bold" or "slim". */
    val key: String,
    val name: String,
    val summary: String,
    val layout: DeviceLayout,
    val sections: List<GuideSection>,
)
