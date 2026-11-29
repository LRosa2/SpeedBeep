package io.github.lrosa2.speedbeep.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class BeepRouteTest {
    private val earpiece = 1
    private val speaker = 2
    private val bluetoothA2dp = 8

    @Test
    fun `phone speaker forces the built-in speaker even with the car's Bluetooth connected`() {
        assertEquals(speaker, BeepRoute.preferredType(Output.PHONE_SPEAKER, listOf(earpiece, speaker, bluetoothA2dp)))
    }

    @Test
    fun `car speakers keep Android's own routing`() {
        assertNull(BeepRoute.preferredType(Output.CAR_SPEAKERS, listOf(earpiece, speaker, bluetoothA2dp)))
    }

    @Test
    fun `no built-in speaker keeps Android's own routing`() {
        assertNull(BeepRoute.preferredType(Output.PHONE_SPEAKER, listOf(earpiece, bluetoothA2dp)))
    }

    @Test
    fun `outputs have plain names for the event log`() {
        assertEquals("phone speaker", BeepRoute.describe(speaker))
        assertEquals("Bluetooth audio (car or headphones)", BeepRoute.describe(bluetoothA2dp))
        assertEquals("not known yet", BeepRoute.describe(null))
        assertEquals("output type 99", BeepRoute.describe(99))
    }
}
