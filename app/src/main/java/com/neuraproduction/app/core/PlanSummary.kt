package com.neuraproduction.app.core

import android.content.Context
import java.io.File

/**
 * The part of an export plan the home screen shows.
 *
 * Why it is saved on its own: the home screen shows a few numbers from the plan,
 * and the alternative was parsing them back out of a text report, which breaks the
 * day the report wording changes. Data that is shown as a value is stored as a
 * value.
 */
data class PlanSummary(
    val codecName: String,
    val mime: String,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val bitrate: Int,
) {

    fun toLine(): String = listOf(
        codecName, mime, width.toString(), height.toString(),
        frameRate.toString(), bitrate.toString()
    ).joinToString(SEPARATOR)

    companion object {
        private const val FILE = "export-plan.txt"
        private const val SEPARATOR = "|"

        fun of(plan: ExportPlan) = PlanSummary(
            codecName = plan.codecName,
            mime = plan.mime,
            width = plan.width,
            height = plan.height,
            frameRate = plan.frameRate,
            bitrate = plan.bitrate,
        )

        fun save(context: Context, summary: PlanSummary) {
            runCatching { File(context.filesDir, FILE).writeText(summary.toLine()) }
        }

        fun cached(context: Context): PlanSummary? = runCatching {
            val f = File(context.filesDir, FILE)
            if (!f.exists()) return@runCatching null
            fromLine(f.readText())
        }.getOrNull()

        fun fromLine(text: String): PlanSummary? {
            val parts = text.trim().split(SEPARATOR)
            if (parts.size != 6) return null
            return runCatching {
                PlanSummary(
                    codecName = parts[0],
                    mime = parts[1],
                    width = parts[2].toInt(),
                    height = parts[3].toInt(),
                    frameRate = parts[4].toInt(),
                    bitrate = parts[5].toInt(),
                )
            }.getOrNull()
        }
    }
}
