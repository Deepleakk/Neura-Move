package com.neuraproduction.app.export

import com.neuraproduction.app.core.DeviceProbe
import com.neuraproduction.app.core.ExportPlan
import com.neuraproduction.app.core.ExportSettings
import com.neuraproduction.app.core.PlanSummary

/**
 * The numbers an export will run with.
 *
 * Why it exists: the speed test and the real export must not disagree. If the test
 * measured one set of numbers and the export used another, the score would be a
 * promise the app breaks on the first real render.
 *
 * Why the clamp is only to the slider range and never to what the device reports: the
 * device's own list is information, not a limit. A phone is not always right about
 * itself, and an encoder sometimes accepts more than its own list claims. The only
 * values refused here are ones the interface cannot even express.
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

        /** From the saved summary, so the editor can export without probing again. */
        fun from(plan: PlanSummary, settings: ExportSettings): ExportTarget = ExportTarget(
            codecName = plan.codecName,
            mime = plan.mime,
            width = plan.width,
            height = plan.height,
            frameRate = settings.fps.coerceIn(1, DeviceProbe.SLIDER_MAX_FPS),
            bitrate = settings.bitrate.coerceIn(100_000, DeviceProbe.SLIDER_MAX_BITRATE),
        )

        fun from(plan: ExportPlan, settings: ExportSettings): ExportTarget = ExportTarget(
            codecName = plan.codecName,
            mime = plan.mime,
            width = plan.width,
            height = plan.height,
            frameRate = settings.fps.coerceIn(1, DeviceProbe.SLIDER_MAX_FPS),
            bitrate = settings.bitrate.coerceIn(100_000, DeviceProbe.SLIDER_MAX_BITRATE),
        )
    }
}
