package com.a42r.cardogroups

/** The headsets that have a guide, in the order the chooser shows them. */
object GuideDevices {
    val all: List<GuideDevice> get() = listOf(EdgeGuide.device, BoldGuide.device, SlimGuide.device)

    /** The guide device for a connected headset's model name such as "PT Edge", or null if there is no guide for it. */
    fun forModel(model: String?): GuideDevice? = when {
        model == null -> null
        model.contains("edge", ignoreCase = true) -> EdgeGuide.device
        model.contains("bold", ignoreCase = true) -> BoldGuide.device
        model.contains("slim", ignoreCase = true) -> SlimGuide.device
        else -> null
    }
}
