package io.github.lrosa2.speedbeep.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** A pretend adapter: [answers] maps a request to the raw reply; adapter commands get "OK". Made-up bytes only. */
private class TyreFakeAdapter(
    private val answers: Map<String, String>,
    private val carOn: Boolean = true,
    private val silent: Set<String> = emptySet(),
) : ObdLink {
    val sent = mutableListOf<String>()
    private var last = ""

    override fun send(command: String) {
        sent += command
        last = command
    }

    override fun readReply(timeoutMs: Long): String = when {
        last in silent -> throw ObdException("no reply within $timeoutMs ms")
        last == "ATZ" -> "ELM327 v1.5\r\r"
        last.startsWith("AT") -> "OK\r\r"
        last == "01 00" -> if (carOn) "7E8 06 41 00 BE 3E B8 11 \r\r" else "NO DATA\r\r"
        else -> answers[last] ?: "NO DATA\r\r"
    }

    override fun close() = Unit
}

class TyreCandidatesTest {
    private val a = TyreCandidates.ALL.single { it.name == "A" }
    private val b = TyreCandidates.ALL.single { it.name == "B" }

    private val replyA = "7E8 03 7F 21 12 \r7EA 10 0B 61 74 3C 3D 3E 3F \r7EA 21 00 00 00 00 00 \r\r"
    private val replyB = "7E8 07 61 55 84 85 86 87 88 \r7EA 03 7F 21 12 \r\r"

    @Test
    fun `a single frame is taken from the asked unit only`() {
        assertEquals(listOf(0x61, 0x55, 0x84, 0x85, 0x86, 0x87, 0x88), TyreCandidates.payload(replyB, "7E8"))
        assertEquals(listOf(0x7F, 0x21, 0x12), TyreCandidates.payload(replyB, "7EA"))
    }

    @Test
    fun `a reply in several frames is put together and cut to its length`() {
        assertEquals(
            listOf(0x61, 0x74, 0x3C, 0x3D, 0x3E, 0x3F, 0, 0, 0, 0, 0),
            TyreCandidates.payload(replyA, "7EA"),
        )
    }

    @Test
    fun `a unit that did not answer has no payload`() {
        assertNull(TyreCandidates.payload("7E8 03 7F 21 12 \r\r", "7EA"))
        assertNull(TyreCandidates.payload("NO DATA\r\r", "7EA"))
    }

    @Test
    fun `candidate A shows its raw values as pressures and as temperatures`() {
        assertEquals(
            "A · hybrid unit (21 74): 3C 3D 3E 3F → as pressure 34.8 · 35.4 · 36.0 · 36.5 psi; as temperature 20 · 21 · 22 · 23 °C",
            TyreCandidates.describe(a, replyA),
        )
    }

    @Test
    fun `a first frame alone still gives candidate A, whose values all sit in it`() {
        val firstFrameOnly = "7EA 10 0B 61 74 3C 3D 3E 3F \r\r"
        assertEquals(TyreCandidates.describe(a, replyA), TyreCandidates.describe(a, firstFrameOnly))
    }

    @Test
    fun `candidate B shows its raw values as quarter psi`() {
        assertEquals(
            "B · engine unit (21 55): 84 85 86 87 88 → as pressure 33.0 · 33.3 · 33.5 · 33.8 · 34.0 psi",
            TyreCandidates.describe(b, replyB),
        )
    }

    @Test
    fun `a refusal, silence and a short answer say so`() {
        assertEquals("A · hybrid unit (21 74): refused (7F 21 12)", TyreCandidates.describe(a, "7EA 03 7F 21 12 \r\r"))
        assertEquals("A · hybrid unit (21 74): no answer", TyreCandidates.describe(a, "NO DATA\r\r"))
        assertEquals("A · hybrid unit (21 74): answer too short (61 74 3C)", TyreCandidates.describe(a, "7EA 03 61 74 3C \r\r"))
    }

    @Test
    fun `a reading sets up the adapter, then asks both candidates, read-only and to every unit`() {
        val adapter = TyreFakeAdapter(mapOf("21 74" to replyA, "21 55" to replyB))
        val lines = TyreCandidates(adapter).read()
        assertEquals(listOf(TyreCandidates.describe(a, replyA), TyreCandidates.describe(b, replyB)), lines)
        assertTrue(adapter.sent.all { CarScan.isAllowed(it) }, adapter.sent.toString())
        assertTrue(adapter.sent.none { it.startsWith("ATSH") }, "the owner's adapter ignores headers: ask everyone")
        assertTrue("ATH1" in adapter.sent, "headers on, to tell the units apart")
        assertEquals(listOf("21 74", "21 55"), adapter.sent.takeLast(2))
    }

    @Test
    fun `a car that does not answer fails the reading`() {
        val e = assertThrows<ObdException> { TyreCandidates(TyreFakeAdapter(emptyMap(), carOn = false)).read() }
        assertTrue(e.message!!.contains("power"), e.message)
    }

    @Test
    fun `a request without reply counts as no answer and the other one is still read`() {
        val adapter = TyreFakeAdapter(mapOf("21 55" to replyB), silent = setOf("21 74"))
        val lines = TyreCandidates(adapter).read()
        assertEquals("A · hybrid unit (21 74): no answer", lines[0])
        assertEquals(TyreCandidates.describe(b, replyB), lines[1])
    }
}
