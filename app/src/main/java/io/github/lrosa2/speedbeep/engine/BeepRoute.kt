package io.github.lrosa2.speedbeep.engine

/**
 * Where a beep goes (spec §7.1, D19). Types are Android's `AudioDeviceInfo.TYPE_*` values.
 * Android sends alarm sounds to a connected Bluetooth device (the car), which stays silent
 * when the radio is not on its Bluetooth source, so "Phone speaker" names the speaker itself.
 */
object BeepRoute {
    private const val BUILTIN_EARPIECE = 1
    private const val BUILTIN_SPEAKER = 2
    private const val WIRED_HEADSET = 3
    private const val WIRED_HEADPHONES = 4
    private const val BLUETOOTH_SCO = 7
    private const val BLUETOOTH_A2DP = 8
    private const val BLE_HEADSET = 26
    private const val BLE_SPEAKER = 27

    /** The output to ask Android for, or null to keep Android's own routing. */
    fun preferredType(output: Output, available: List<Int>): Int? =
        if (output == Output.PHONE_SPEAKER && BUILTIN_SPEAKER in available) BUILTIN_SPEAKER else null

    /** A plain name for the event log. */
    fun describe(type: Int?): String = when (type) {
        null -> "not known yet"
        BUILTIN_SPEAKER -> "phone speaker"
        BUILTIN_EARPIECE -> "phone earpiece"
        BLUETOOTH_A2DP -> "Bluetooth audio (car or headphones)"
        BLUETOOTH_SCO -> "Bluetooth call audio"
        BLE_HEADSET, BLE_SPEAKER -> "Bluetooth LE audio"
        WIRED_HEADSET, WIRED_HEADPHONES -> "wired headphones"
        else -> "output type $type"
    }
}
