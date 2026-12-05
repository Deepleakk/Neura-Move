package com.neuraproduction.app.ui

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.neuraproduction.app.R
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.ExportPlan
import com.neuraproduction.app.core.PlanSummary

/**
 * The device report, laid out as rows instead of a wall of text.
 *
 * Why rows: this screen answers "what can this phone do", and the answer is a list
 * of measured values. A row puts a value where the eye can find it again, and the
 * same content still fits a narrow phone without shrinking the text.
 */
fun Activity.reportRows(profile: DeviceProfile, firstIndex: Int = 1): View {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    column.addView(sectionMark(index(firstIndex), getString(R.string.section_device)))
    column.fill(panel().apply { fill(linesToRows(profile.deviceLines)) })

    column.addView(sectionMark(index(firstIndex + 1), getString(R.string.section_codecs)))
    column.fill(panel().apply { fill(linesToRows(profile.codecLines)) })

    column.addView(sectionMark(index(firstIndex + 2), getString(R.string.section_options)))
    column.fill(panel().apply { fill(linesToRows(profile.sizeLines)) })

    column.addView(sectionMark(index(firstIndex + 3), getString(R.string.section_plan)))
    val plan = profile.plan
    column.fill(
        panel().apply {
            if (plan == null) {
                fill(body(profile.failure ?: getString(R.string.no_plan)))
            } else {
                // The frame rate is the number this whole screen exists to find, so it is
                // set as the headline and the details follow it.
                fill(statBlock(plan.frameRate.toString(), "fps").view)
                fill(planRows(plan))
            }
        }
    )
    return column
}

fun Activity.planRows(plan: ExportPlan): View = planRows(
    codec = plan.codecName,
    mime = plan.mime,
    width = plan.width,
    height = plan.height,
    frameRate = plan.frameRate,
    bitrate = plan.bitrate,
)

fun Activity.planRows(plan: PlanSummary): View = planRows(
    codec = plan.codecName,
    mime = plan.mime,
    width = plan.width,
    height = plan.height,
    frameRate = plan.frameRate,
    bitrate = plan.bitrate,
)

private fun Activity.planRows(
    codec: String,
    mime: String,
    width: Int,
    height: Int,
    frameRate: Int,
    bitrate: Int,
): View {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    column.addView(measureRow(getString(R.string.label_encoder), codec))
    column.addView(measureRow(getString(R.string.label_format), mime))
    column.addView(
        measureRow(getString(R.string.label_frame), getString(R.string.unit_frame, width, height))
    )
    column.addView(
        measureRow(getString(R.string.label_fps), getString(R.string.unit_fps, frameRate))
    )
    column.addView(
        measureRow(
            getString(R.string.label_bitrate),
            getString(R.string.unit_mbps, bitrate / 1_000_000)
        )
    )
    return column
}

/**
 * A line the probe wrote as "key      : value" becomes a label and a value. A line
 * without a separator stays a plain sentence, because not every fact has two parts.
 */
fun Activity.linesToRows(lines: List<String>): View {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
    if (lines.isEmpty()) {
        column.addView(body(getString(R.string.value_none)))
        return column
    }
    for (line in lines) {
        val trimmed = line.trim()
        val cut = trimmed.indexOf(':')
        if (cut > 0 && cut < trimmed.length - 1) {
            val label = trimmed.substring(0, cut).trim().replaceFirstChar { it.uppercaseChar() }
            column.addView(measureRow(label, trimmed.substring(cut + 1).trim()))
        } else {
            column.addView(body(trimmed))
        }
    }
    return column
}

private fun index(number: Int): String = String.format(java.util.Locale.US, "%02d", number)
