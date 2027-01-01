package com.a42r.cardogroups

/**
 * Works out a Cardo model from a headset name. Headsets ship named after their model ("PT EDGE", "PT SLIM"), but the
 * name can be changed, so a model once recognised is remembered per headset (see [CardoDevices.model]).
 */
object CardoModel {
    private val FAMILY = Regex("^(PT|PACKTALK|FREECOM|SPIRIT)\\s+(.+)$", RegexOption.IGNORE_CASE)

    /** Model by the first two letters of the serial number; read from Cardo Connect, which lists only these. */
    private val SERIAL_PREFIX = mapOf(
        "PT" to "PT Edge", "PH" to "PT Edge Honda", "PD" to "PT Edge Ducati", "KP" to "PT Edge KTM",
        "SI" to "PT Edge Simpson", "OR" to "PT ORV", "LC" to "UCS Lite", "DD" to "Flow Lite",
    )

    fun fromSerial(serial: String?): String? = serial?.take(2)?.uppercase()?.let(SERIAL_PREFIX::get)

    /** "PT EDGE" gives "PT Edge", "PACKTALK BOLD" gives "PT Bold", "FREECOM 4X" gives "Freecom 4X"; null if not a model name. */
    fun parse(name: String?): String? {
        val match = FAMILY.matchEntire(name?.trim() ?: return null) ?: return null
        val family = when (match.groupValues[1].uppercase()) {
            "PT", "PACKTALK" -> "PT"
            else -> match.groupValues[1].lowercase().replaceFirstChar { it.uppercase() }
        }
        val rest = match.groupValues[2].split(Regex("\\s+")).joinToString(" ") { word ->
            if (word.any { it.isDigit() }) word.uppercase() else word.lowercase().replaceFirstChar { it.uppercase() }
        }
        return "$family $rest"
    }

    /** "PT Edge: PhilG", or just the model when the headset still carries its factory name. */
    fun title(model: String?, name: String?): String? = when {
        name.isNullOrEmpty() -> model
        model == null -> name
        parse(name) == model -> model
        else -> "$model: $name"
    }

    /**
     * What a device in the headset picker is. The Bluetooth address only says "Cardo" (its vendor prefix); the model
     * comes from one remembered for that address from an earlier connection, or else from a factory name such as
     * "PT EDGE". Anything else Cardo-looking is a Cardo of unknown type.
     */
    fun identify(model: String?, name: String?, cardoAddress: Boolean): Identified? {
        val known = model ?: parse(name)
        if (known == null && !cardoAddress) return null
        return Identified(known)
    }

    data class Identified(val model: String?)

    /** The photo for a model, or null if there is none yet (the picker then shows the generic headset icon). */
    fun photo(model: String?): Int? = when {
        model == null -> null
        model.contains("edge", ignoreCase = true) -> R.drawable.device_edge
        else -> null
    }
}
