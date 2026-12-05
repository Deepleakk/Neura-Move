package com.neuraproduction.app

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.neuraproduction.app.core.CrashLog
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.DeviceProbe
import com.neuraproduction.app.core.ExportPlan
import com.neuraproduction.app.core.ExportSettings
import com.neuraproduction.app.core.ScoreSummary
import com.neuraproduction.app.effect.ActiveEffect
import com.neuraproduction.app.effect.EffectSpec
import com.neuraproduction.app.export.EncodeReport
import com.neuraproduction.app.export.ExportTarget
import com.neuraproduction.app.export.VideoExporter
import com.neuraproduction.app.ui.StatBlock
import com.neuraproduction.app.ui.Tone
import com.neuraproduction.app.ui.appVersion
import com.neuraproduction.app.ui.body
import com.neuraproduction.app.ui.fill
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.hint
import com.neuraproduction.app.ui.masthead
import com.neuraproduction.app.ui.measureRow
import com.neuraproduction.app.ui.panel
import com.neuraproduction.app.ui.ctaBox
import com.neuraproduction.app.ui.sectionMark
import com.neuraproduction.app.ui.statBlock
import com.neuraproduction.app.ui.stateWord
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Runs the timed test and shows what it measured.
 *
 * Why its own screen: the test takes seconds, writes a file and can fail in ways that
 * need explaining. A silent spinner on the settings screen would hide which of those
 * happened.
 *
 * Why the limits are printed next to the number: a speed figure without the scene it
 * was measured on invites the wrong conclusion, and this screen is the only place that
 * result is read.
 */
class StressTestActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var planRows: LinearLayout
    private lateinit var stat: StatBlock
    private lateinit var resultRows: LinearLayout
    private lateinit var resultBox: LinearLayout
    private lateinit var run: View

    private var target: ExportTarget? = null
    private var effects: List<ActiveEffect> = emptyList()
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.screen("SpeedTest")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }
        root.addView(
            masthead(
                kicker = getString(R.string.app_name) + " / v" + appVersion(),
                statement = getString(R.string.speed_title),
                deck = getString(R.string.speed_deck),
            )
        )

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), dp(8))
        }

        page.addView(sectionMark("01", getString(R.string.section_plan)))
        planRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.fill(panel().apply { fill(planRows) })

        status = stateWord("", Tone.NEUTRAL)
        page.addView(status)

        page.addView(sectionMark("02", getString(R.string.speed_result_speed)))
        stat = statBlock("", "fps")
        resultRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        resultBox = panel()
        resultBox.fill(stat.view)
        resultBox.fill(resultRows)
        page.fill(resultBox)

        root.addView(
            ScrollView(this).apply { addView(page) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(16))
        }
        run = ctaBox(
            title = getString(R.string.speed_run),
            line = getString(R.string.speed_run_line),
        ) { startTest() }
        run.isEnabled = false
        actions.addView(run)
        root.addView(actions)

        setContentView(root)

        // Before a run the result box would be an empty rectangle, so it either shows the
        // last saved result or says what it is waiting for.
        stat.number.text = "--"
        val cached = EncodeReport.cached(this)
        if (cached == null) {
            resultRows.addView(body(getString(R.string.speed_waiting)))
        } else {
            status.text = getString(R.string.speed_last)
            resultRows.addView(body(cached))
        }
        loadPlan()
    }

    /**
     * The plan is read again instead of restored: the saved profile keeps prose, and
     * building the target from a stale copy is how a test ends up measuring settings the
     * sliders no longer show.
     */
    private fun loadPlan() {
        setState(Tone.NEUTRAL, getString(R.string.profile_running))
        Thread {
            val profile = runCatching { DeviceProbe.run(this) }
                .getOrElse {
                    DeviceProfile(emptyList(), emptyList(), emptyList(), null, it.message ?: "failed")
                }
            // The test runs the picture with the effects the user switched on, so the
            // number follows those settings instead of describing a bare pipeline the app
            // never actually uses.
            val active = runCatching {
                ActiveEffect.enabledOf(this, EffectSpec.loadAll(this))
            }.getOrElse {
                Log.e(TAG, "effects could not be loaded, the test runs without them: " + it.message)
                emptyList()
            }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                effects = active
                val p = profile.plan
                planRows.removeAllViews()
                if (p == null) {
                    planRows.addView(body(getString(R.string.no_plan)))
                    setState(Tone.BAD, getString(R.string.state_failed))
                    run.isEnabled = false
                    return@runOnUiThread
                }
                val settings = ExportSettings.load(this, p)
                val t = ExportTarget.from(p, settings)
                target = t
                planRows.addView(measureRow(getString(R.string.label_encoder), t.codecName))
                planRows.addView(measureRow(getString(R.string.label_format), t.mime))
                planRows.addView(
                    measureRow(
                        getString(R.string.label_frame),
                        getString(R.string.unit_frame, t.width, t.height)
                    )
                )
                planRows.addView(
                    measureRow(getString(R.string.label_fps), getString(R.string.unit_fps, t.frameRate))
                )
                planRows.addView(
                    measureRow(
                        getString(R.string.label_bitrate),
                        getString(R.string.unit_mbps, t.bitrate / 1_000_000)
                    )
                )
                setState(Tone.NEUTRAL, "")
                run.isEnabled = true
            }
        }.start()
    }

    private fun startTest() {
        val t = target ?: return
        if (running) return
        running = true
        run.isEnabled = false
        stat.number.text = ""
        resultRows.removeAllViews()
        val totalFrames = t.frameRate * TEST_DURATION_MS / 1000
        setState(Tone.NEUTRAL, getString(R.string.speed_running, 0, totalFrames))

        val output = outputFile()
        Thread {
            val result = runCatching {
                VideoExporter(t, TEST_DURATION_MS, effects).run(output) { sent, total ->
                    if (sent % PROGRESS_EVERY == 0 || sent == total) {
                        runOnUiThread {
                            if (!isFinishing) {
                                status.text = getString(R.string.speed_running, sent, total)
                            }
                        }
                    }
                }
            }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                running = false
                run.isEnabled = true
                result
                    .onSuccess { report ->
                        report.save(this)
                        ScoreSummary.save(this, ScoreSummary.of(report))
                        setState(Tone.GOOD, getString(R.string.state_done))
                        showResult(report)
                    }
                    .onFailure { error ->
                        setState(
                            Tone.BAD,
                            getString(R.string.speed_error, error.message ?: error.javaClass.simpleName)
                        )
                    }
            }
        }.start()
    }

    private fun showResult(report: EncodeReport) {
        stat.number.text = String.format(Locale.US, "%.1f", report.achievedFps)
        resultRows.addView(
            body(
                getString(
                    R.string.speed_realtime,
                    String.format(Locale.US, "%.2f", report.realtimeFactor)
                )
            )
        )
        resultRows.addView(measureRow(getString(R.string.label_encoder), report.codecName))
        resultRows.addView(
            measureRow(
                getString(R.string.label_frame),
                getString(R.string.unit_frame, report.width, report.height)
            )
        )
        resultRows.addView(measureRow(getString(R.string.label_sent), report.framesSent.toString()))
        resultRows.addView(
            measureRow(
                getString(R.string.label_encoded),
                report.framesEncoded.toString() + "  " +
                    getString(
                        R.string.value_percent,
                        String.format(Locale.US, "%.0f", report.keptRatio * 100)
                    )
            )
        )
        resultRows.addView(
            measureRow(getString(R.string.label_total_time), getString(R.string.unit_ms, report.totalMs))
        )
        resultRows.addView(
            measureRow(
                getString(R.string.label_first_frame),
                getString(R.string.unit_ms, report.firstFrameMs)
            )
        )
        resultRows.addView(
            measureRow(getString(R.string.label_finish), getString(R.string.unit_ms, report.finishMs))
        )
        resultRows.addView(
            measureRow(getString(R.string.label_dropped), report.droppedFrames.toString())
        )
        resultRows.addView(
            measureRow(
                getString(R.string.label_file_size),
                getString(
                    R.string.unit_mb,
                    String.format(Locale.US, "%.1f", report.outputBytes / 1_048_576.0)
                )
            )
        )
        resultRows.addView(measureRow(getString(R.string.label_file), report.outputPath))
        resultRows.addView(hint(getString(R.string.speed_note_scene)))
        resultRows.addView(hint(getString(R.string.speed_note_heat)))
    }

    /**
     * Where the test video goes.
     *
     * Why the media folder and not the app's own files: from Android 11 on, Android/data
     * is closed to file managers, so a file there could not be opened by the user at
     * all. Android/media/<package> needs no permission and stays visible, which is what
     * makes the result checkable by hand.
     */
    private fun outputFile(): File {
        val base = getExternalMediaDirs()?.firstOrNull() ?: filesDir
        val dir = File(base, EXPORT_DIR)
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        return File(dir, "speed-$stamp.mp4")
    }

    private fun setState(tone: Tone, text: String) {
        status.text = text
        status.setTextColor(
            getColor(
                when (tone) {
                    Tone.NEUTRAL -> R.color.ink_soft
                    Tone.GOOD -> R.color.signal
                    Tone.BAD -> R.color.danger
                }
            )
        )
        status.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
    }

    private companion object {
        const val TAG = "NeuraStress"
        const val TEST_DURATION_MS = 3_000
        const val PROGRESS_EVERY = 5
        const val EXPORT_DIR = "exports"
    }
}