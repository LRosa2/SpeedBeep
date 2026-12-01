package io.github.lrosa2.speedbeep.engine

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CarOffWatchTest {
    @Test
    fun `standing still, then 5 s without a speed while the adapter still answers, means the car was switched off`() {
        val w = CarOffWatch()
        w.onSpeed(0, 1_000)
        w.onAnswerWithoutSpeed()
        assertFalse(w.carSwitchedOff(5_999))
        assertTrue(w.carSwitchedOff(6_000))
    }

    @Test
    fun `silence with no answer from the adapter is a lost link, not a switch-off`() {
        val w = CarOffWatch()
        w.onSpeed(0, 0)
        assertFalse(w.carSwitchedOff(10_000))
        assertFalse(w.reminded)
    }

    @Test
    fun `it says so once per stop`() {
        val w = CarOffWatch()
        w.onSpeed(0, 0)
        w.onAnswerWithoutSpeed()
        assertTrue(w.carSwitchedOff(5_000))
        assertTrue(w.reminded)
        assertFalse(w.carSwitchedOff(60_000))
    }

    @Test
    fun `a new reading starts the silence again`() {
        val w = CarOffWatch()
        w.onSpeed(0, 0)
        w.onAnswerWithoutSpeed()
        w.onSpeed(0, 4_000)
        w.onAnswerWithoutSpeed()
        assertFalse(w.carSwitchedOff(8_999))
        assertTrue(w.carSwitchedOff(9_000))
    }

    @Test
    fun `an answer counts only when it came after the last speed`() {
        val w = CarOffWatch()
        w.onSpeed(20, 0)
        w.onAnswerWithoutSpeed()
        w.onSpeed(0, 1_000)
        assertFalse(w.carSwitchedOff(10_000))
    }

    @Test
    fun `silence while moving is an adapter hiccup, not a switch-off`() {
        val w = CarOffWatch()
        w.onSpeed(30, 0)
        w.onAnswerWithoutSpeed()
        assertFalse(w.carSwitchedOff(60_000))
    }

    @Test
    fun `no reading at all in this watch is not a switch-off`() {
        val w = CarOffWatch()
        w.onAnswerWithoutSpeed()
        assertFalse(w.carSwitchedOff(60_000))
    }

    @Test
    fun `a lost Bluetooth link means unplugged or out of reach, not a switch-off`() {
        val w = CarOffWatch()
        w.onSpeed(0, 0)
        w.onAnswerWithoutSpeed()
        w.onLinkLost()
        assertFalse(w.carSwitchedOff(10_000))
        assertFalse(w.reminded)
    }

    @Test
    fun `driving again arms it for the next stop`() {
        val w = CarOffWatch()
        w.onSpeed(0, 0)
        w.onAnswerWithoutSpeed()
        assertTrue(w.carSwitchedOff(5_000))
        w.onSpeed(20, 6_000)
        assertFalse(w.reminded)
        w.onSpeed(0, 7_000)
        w.onAnswerWithoutSpeed()
        assertTrue(w.carSwitchedOff(12_000))
    }

    @Test
    fun `standing still again without driving does not repeat it`() {
        val w = CarOffWatch()
        w.onSpeed(0, 0)
        w.onAnswerWithoutSpeed()
        assertTrue(w.carSwitchedOff(5_000))
        w.onSpeed(0, 20_000)
        w.onAnswerWithoutSpeed()
        assertFalse(w.carSwitchedOff(30_000))
    }
}
