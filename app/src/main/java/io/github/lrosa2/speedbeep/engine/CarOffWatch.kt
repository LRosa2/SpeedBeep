package io.github.lrosa2.speedbeep.engine

/**
 * Tells when the car was switched off with the OBD adapter still plugged in (spec §4.5, D21):
 * the car's last speed was 0 km/h, then no speed came for [silenceMs], and the adapter itself
 * still answered in that time ("NO DATA" or an error reply). Silence while moving is an adapter
 * hiccup; silence without any answer means the adapter was unplugged or is out of reach.
 * Once per stop: driving again arms it for the next one.
 */
class CarOffWatch(private val silenceMs: Long = SILENCE_MS) {
    companion object {
        const val SILENCE_MS = 5_000L
    }

    private var lastKmh: Int? = null
    private var lastMs = 0L

    /** The adapter answered without a speed since the last speed reading. */
    private var adapterAlive = false

    /** The switch-off was reported and the car has not moved since. */
    var reminded = false
        private set

    fun onSpeed(kmh: Int, nowMs: Long) {
        lastKmh = kmh
        lastMs = nowMs
        adapterAlive = false
        if (kmh > 0) reminded = false
    }

    /** A request reached the adapter and it replied, but with no speed. */
    fun onAnswerWithoutSpeed() {
        if (lastKmh != null) adapterAlive = true
    }

    /** The Bluetooth link to the adapter failed: the silence that follows says nothing about the car. */
    fun onLinkLost() {
        lastKmh = null
        adapterAlive = false
    }

    /** True once, at the moment the car counts as switched off. */
    fun carSwitchedOff(nowMs: Long): Boolean {
        if (reminded || lastKmh != 0 || !adapterAlive || nowMs - lastMs < silenceMs) return false
        reminded = true
        return true
    }
}
