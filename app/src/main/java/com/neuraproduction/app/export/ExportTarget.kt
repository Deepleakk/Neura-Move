package com.neuraproduction.app.export

import com.neuraproduction.app.core.ExportPlan
import com.neuraproduction.app.core.ExportSettings

/**
 * The exact numbers an export will run with, after the user's choices have been
 * applied to what the device reported.
 *
 * Why it exists: the speed test and the real export must not disagree. If the
 * test measured one set of numbers and the export used another, the score would
 * be a promise the app breaks on the first real render.
 *
 * Why the clamp is repeated here: the sliders already clamp to the device's
 * reported range, but a stored preference can outlive a probe (the user changes
 * the value, then the device reports a different range). Clamping at the point
 * of use is what stops a stale number from reaching the encoder.
 */
data class ExportTarget(
    val codecName: String,
    val mime: String,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val bitrate: Int,
) {

    companion object {

        fun from(plan: ExportPlan, settings: ExportSettings): ExportTarget {
            val fpsMax = if (settings.force) plan.fpsCeiling else plan.fpsMax
            val bitrateMax = if (settings.force) plan.bitrateCeiling else plan.bitrateMax
            return ExportTarget(
                codecName = plan.codecName,
                mime = plan.mime,
                width = plan.width,
                height = plan.height,
                frameRate = settings.fps.coerceIn(1, fpsMax.coerceAtLeast(1)),
                bitrate = settings.bitrate.coerceIn(100_000, bitrateMax.coerceAtLeast(100_000)),
            )
        }
    }
}
