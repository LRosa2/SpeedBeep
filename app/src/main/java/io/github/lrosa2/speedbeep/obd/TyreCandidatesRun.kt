package io.github.lrosa2.speedbeep.obd

import android.content.Context
import android.os.Handler
import android.os.Looper
import io.github.lrosa2.speedbeep.engine.EventLog
import io.github.lrosa2.speedbeep.engine.TyreCandidates

/** "Read tyre candidates" in settings (spec §4.7): connect, read once, log each line. [onDone] runs on the main thread. */
object TyreCandidatesRun {
    fun run(context: Context, address: String, events: EventLog, onDone: (String) -> Unit) {
        val app = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        Thread({
            val lines = try {
                val link = ObdLinks.open(app, address)
                try {
                    TyreCandidates(link).read()
                } finally {
                    link.close()
                }
            } catch (e: Exception) {
                listOf("Reading failed: ${e.message ?: e.javaClass.simpleName}")
            }
            main.post {
                lines.forEach { events.log("tyre candidates: $it") }
                onDone(lines.joinToString("\n"))
            }
        }, "SpeedBeep-tyres").apply { isDaemon = true }.start()
    }
}
