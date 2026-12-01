package io.github.lrosa2.speedbeep.engine

import java.util.Locale

/**
 * "Read tyre candidates" (spec §4.7, D20): asks for the values the car scan found that might be
 * the tyre pressures, and shows each raw value with what it would mean. Nothing here is a
 * confirmed pressure: the owner checks by changing one tyre and reading again.
 *
 * The owner's adapter ignores ATSH, so the requests go to every unit (7DF) and each answer is
 * taken only from the unit it belongs to, told apart by the reply headers (ATH1).
 * Read-only: every command must pass [CarScan.isAllowed].
 */
class TyreCandidates(private val link: ObdLink) {
    /** How a raw byte might be a pressure: ×4 kPa (that also fits −40 °C temperatures), or ¼ psi. */
    enum class Decoding { KPA_X4, PSI_X4 }

    /** [count] values from the first data byte of the answer [responder] gives to [request]. */
    data class Candidate(
        val name: String,
        val unit: String,
        val responder: String,
        val request: String,
        val count: Int,
        val decoding: Decoding,
    )

    companion object {
        val ALL = listOf(
            Candidate("A", "hybrid unit", "7EA", "21 74", 4, Decoding.KPA_X4),
            Candidate("B", "engine unit", "7E8", "21 55", 5, Decoding.PSI_X4),
        )

        private const val RESET_TIMEOUT_MS = 5_000L
        private const val COMMAND_TIMEOUT_MS = 2_000L
        private const val SEARCH_TIMEOUT_MS = 15_000L
        private const val KPA_PER_PSI = 6.894757
        private val SETUP = listOf("ATE0", "ATL0", "ATS1", "ATH1", "ATSP0")

        /**
         * The bytes [responder] sent, put together from its single frame or its first and
         * consecutive frames (ISO-TP) and cut to the stated length. Null if it sent nothing.
         */
        fun payload(reply: String, responder: String): List<Int>? {
            var length = -1
            val data = mutableListOf<Int>()
            for (line in reply.uppercase().split('\r', '\n')) {
                val hex = line.filter { it > ' ' }
                if (!hex.startsWith(responder)) continue
                val bytes = hex.drop(responder.length).chunked(2).mapNotNull { if (it.length == 2) it.toIntOrNull(16) else null }
                if (bytes.isEmpty()) continue
                when (bytes[0] shr 4) {
                    0 -> return bytes.drop(1).take(bytes[0] and 0x0F)
                    1 -> if (bytes.size >= 2) {
                        length = ((bytes[0] and 0x0F) shl 8) or bytes[1]
                        data.clear()
                        data += bytes.drop(2)
                    }
                    2 -> if (length >= 0) data += bytes.drop(1)
                }
                if (length >= 0 && data.size >= length) return data.take(length)
            }
            return if (length >= 0) data else null
        }

        /** One line for the screen and the event log. */
        fun describe(c: Candidate, reply: String): String {
            val head = "${c.name} · ${c.unit} (${c.request})"
            val p = payload(reply, c.responder) ?: return "$head: no answer"
            val req = c.request.split(' ').map { it.toInt(16) }
            return when {
                p.size >= 2 && p[0] == 0x7F -> "$head: refused (${hex(p)})"
                p.size >= 2 && p[0] == req[0] + 0x40 && p.drop(1).take(req.size - 1) == req.drop(1) -> {
                    val values = p.drop(req.size)
                    if (values.size < c.count) "$head: answer too short (${hex(p)})" else "$head: ${decode(c, values.take(c.count))}"
                }
                else -> "$head: unexpected answer (${hex(p)})"
            }
        }

        private fun decode(c: Candidate, v: List<Int>): String = when (c.decoding) {
            Decoding.KPA_X4 ->
                "${hex(v)} → as pressure ${v.joinToString(" · ") { psi(it * 4 / KPA_PER_PSI) }} psi; " +
                    "as temperature ${v.joinToString(" · ") { "${it - 40}" }} °C"
            Decoding.PSI_X4 -> "${hex(v)} → as pressure ${v.joinToString(" · ") { psi(it / 4.0) }} psi"
        }

        private fun psi(x: Double) = String.format(Locale.ROOT, "%.1f", x)

        private fun hex(bytes: List<Int>) = bytes.joinToString(" ") { "%02X".format(it) }
    }

    /** Sets up the adapter, then one line per candidate. Throws [ObdException] when the car does not answer. */
    fun read(): List<String> {
        command("ATZ", RESET_TIMEOUT_MS)
        for (c in SETUP) command(c)
        val first = command("01 00", SEARCH_TIMEOUT_MS)
        if (CarScan.classify(first, "01 00") == CarScan.Answer.NONE) {
            throw ObdException("the car does not answer; is the power on?")
        }
        return ALL.map { c ->
            val reply = try {
                command(c.request)
            } catch (e: ObdException) {
                ""
            }
            describe(c, reply)
        }
    }

    private fun command(c: String, timeoutMs: Long = COMMAND_TIMEOUT_MS): String {
        check(CarScan.isAllowed(c)) { "not a read-only command: $c" }
        link.send(c)
        return link.readReply(timeoutMs)
    }
}
