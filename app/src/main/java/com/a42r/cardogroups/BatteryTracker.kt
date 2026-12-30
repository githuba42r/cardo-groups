package com.a42r.cardogroups

/**
 * Turns the headset's battery reports into a steady reading. While charging, the headset cycles through levels
 * (seen as 0, 50, 100, 0, 25, 75, 100 once a second), so a single report is not the real level; the highest level
 * seen over the last few seconds is. When not charging, reports are used as they come.
 */
class BatteryTracker(private val windowMs: Long = WINDOW_MS) {
    private val samples = ArrayDeque<Pair<Long, Int>>()

    /** Returns the reading to show, or null if there is not yet enough to say (just after charging starts). */
    @Synchronized
    fun onReport(nowMs: Long, report: Battery): Battery? {
        if (!report.charging) {
            samples.clear()
            return report
        }
        samples.addLast(nowMs to report.percent)
        while (samples.isNotEmpty() && nowMs - samples.first().first > windowMs) samples.removeFirst()
        val peak = samples.maxOf { it.second }
        val observed = nowMs - samples.first().first
        return if (peak > 0 || observed >= MIN_OBSERVE_MS) Battery(peak, true) else null
    }

    @Synchronized
    fun reset() = samples.clear()

    private companion object {
        const val WINDOW_MS = 6_000L
        const val MIN_OBSERVE_MS = 3_000L
    }
}
