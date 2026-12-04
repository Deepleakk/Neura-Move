package com.neuraproduction.app.core

import android.content.Context
import java.io.File
import java.util.Locale

/**
 * The headline result of the last speed test, kept as values.
 *
 * Why this exists next to the full report: the full report is prose written for a
 * person to read once. Home shows the one number that answers "how fast is this
 * phone", and reading that back out of prose breaks the day the prose changes.
 */
data class ScoreSummary(
    val achievedFps: Double,
    val realtimeFactor: Double,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val atMillis: Long,
) {

    fun toLine(): String = listOf(
        number(achievedFps), number(realtimeFactor), width.toString(), height.toString(),
        frameRate.toString(), atMillis.toString()
    ).joinToString(SEPARATOR)

    companion object {
        private const val FILE = "speed-score.txt"
        private const val SEPARATOR = "|"

        private fun number(value: Double): String = String.format(Locale.US, "%.4f", value)

        fun of(report: com.neuraproduction.app.export.EncodeReport) = ScoreSummary(
            achievedFps = report.achievedFps,
            realtimeFactor = report.realtimeFactor,
            width = report.width,
            height = report.height,
            frameRate = report.frameRate,
            atMillis = System.currentTimeMillis(),
        )

        fun save(context: Context, summary: ScoreSummary) {
            runCatching { File(context.filesDir, FILE).writeText(summary.toLine()) }
        }

        fun cached(context: Context): ScoreSummary? = runCatching {
            val f = File(context.filesDir, FILE)
            if (!f.exists()) return@runCatching null
            fromLine(f.readText())
        }.getOrNull()

        fun fromLine(text: String): ScoreSummary? {
            val parts = text.trim().split(SEPARATOR)
            if (parts.size != 6) return null
            return runCatching {
                ScoreSummary(
                    achievedFps = parts[0].toDouble(),
                    realtimeFactor = parts[1].toDouble(),
                    width = parts[2].toInt(),
                    height = parts[3].toInt(),
                    frameRate = parts[4].toInt(),
                    atMillis = parts[5].toLong(),
                )
            }.getOrNull()
        }
    }
}
