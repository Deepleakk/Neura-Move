package com.neuraproduction.app

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.DeviceProbe
import com.neuraproduction.app.core.ExportPlan
import com.neuraproduction.app.core.ExportSettings
import com.neuraproduction.app.effect.ActiveEffect
import com.neuraproduction.app.effect.EffectSpec
import com.neuraproduction.app.export.EncodeReport
import com.neuraproduction.app.export.ExportTarget
import com.neuraproduction.app.export.VideoExporter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Runs the timed test and shows what it measured.
 *
 * Why a separate screen: the test takes seconds, writes a file, and can fail in
 * ways that need explaining. A silent spinner on the settings screen would hide
 * which of those happened.
 *
 * Why the numbers are shown next to their own limits: a speed figure without the
 * scene it was measured on invites the wrong conclusion, and this screen is the
 * only place that result is read.
 */
class StressTestActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var planLine: TextView
    private lateinit var headline: TextView
    private lateinit var detail: TextView
    private lateinit var run: Button

    private var plan: ExportPlan? = null
    private var target: ExportTarget? = null
    private var effects: List<ActiveEffect> = emptyList()
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.white))
            setPadding(dp(24), dp(24), dp(24), dp(16))
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.speed_title)
            textSize = 22f
            setTextColor(getColor(R.color.burgundy_700))
        })

        root.addView(TextView(this).apply {
            text = getString(R.string.speed_intro)
            textSize = 12f
            setTextColor(getColor(R.color.burgundy_600))
            setPadding(0, dp(6), 0, dp(12))
        })

        planLine = TextView(this).apply {
            textSize = 14f
            setTextColor(getColor(R.color.ink))
            setPadding(0, 0, 0, dp(6))
            text = getString(R.string.no_plan)
        }
        root.addView(planLine)

        status = TextView(this).apply {
            textSize = 14f
            setTextColor(getColor(R.color.burgundy_500))
            setPadding(0, 0, 0, dp(6))
        }
        root.addView(status)

        run = Button(this).apply {
            text = getString(R.string.speed_run)
            isEnabled = false
            setOnClickListener { startTest() }
        }
        root.addView(run)

        headline = TextView(this).apply {
            textSize = 22f
            setTextColor(getColor(R.color.burgundy_700))
            setPadding(0, dp(14), 0, dp(4))
        }
        root.addView(headline)

        detail = TextView(this).apply {
            textSize = 12f
            setTextColor(getColor(R.color.ink))
        }
        root.addView(ScrollView(this).apply { addView(detail) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)

        EncodeReport.cached(this)?.let {
            status.text = getString(R.string.speed_last)
            detail.text = it
        }
        loadPlan()
    }

    /** The plan is read again instead of restored: the saved profile keeps the
     * text, and building the target from a stale copy is how a test ends up
     * measuring settings the sliders no longer show. */
    private fun loadPlan() {
        setState(State.LOADING, getString(R.string.profile_running))
        Thread {
            val profile = runCatching { DeviceProbe.run(this) }
                .getOrElse {
                    DeviceProfile(emptyList(), emptyList(), emptyList(), null, it.message ?: "failed")
                }
            // The test runs the scene with the effects the user switched on, so the
            // number follows those settings instead of describing a bare pipeline
            // the app never actually uses.
            val active = runCatching {
                ActiveEffect.enabledOf(this, EffectSpec.loadAll(this))
            }.getOrElse {
                Log.e(TAG, "effects could not be loaded, the test runs without them: " + it.message)
                emptyList()
            }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                plan = profile.plan
                effects = active
                val p = profile.plan
                if (p == null) {
                    planLine.text = getString(R.string.no_plan)
                    setState(State.ERROR, getString(R.string.state_failed) + ": " + (profile.failure ?: ""))
                    return@runOnUiThread
                }
                val settings = ExportSettings.load(this, p)
                val t = ExportTarget.from(p, settings)
                target = t
                planLine.text = getString(
                    R.string.speed_plan, t.codecName, t.width, t.height, t.frameRate,
                    t.bitrate / 1_000_000
                )
                setState(State.READY, "")
                run.isEnabled = true
            }
        }.start()
    }

    private fun startTest() {
        val t = target ?: return
        if (running) return
        running = true
        run.isEnabled = false
        headline.text = ""
        detail.text = ""
        setState(State.RUNNING, getString(R.string.speed_running, 0, t.frameRate * TEST_DURATION_MS / 1000))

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
                        setState(State.DONE, "")
                        showResult(report)
                    }
                    .onFailure { error ->
                        setState(
                            State.ERROR,
                            getString(R.string.speed_error, error.message ?: error.javaClass.simpleName)
                        )
                    }
            }
        }.start()
    }

    private fun showResult(report: EncodeReport) {
        headline.text = report.headline()
        detail.text = buildString {
            append(
                getString(
                    R.string.speed_result_target, report.codecName, report.width, report.height,
                    report.frameRate, report.bitrate / 1_000_000
                )
            )
            append('\n')
            append(getString(R.string.speed_result_frames, report.framesSent, report.framesEncoded))
            append('\n')
            append(
                getString(
                    R.string.speed_result_time, report.totalMs, report.firstFrameMs, report.finishMs
                )
            )
            append('\n')
            append(getString(R.string.speed_result_dropped, report.droppedFrames))
            append('\n')
            append(
                getString(
                    R.string.speed_result_file, report.outputPath,
                    String.format(Locale.US, "%.1f", report.outputBytes / 1_048_576.0)
                )
            )
            append("\n\n")
            append(getString(R.string.speed_note_scene))
            append("\n\n")
            append(getString(R.string.speed_note_heat))
        }
    }

    /**
     * Where the test video goes.
     *
     * Why the media dir and not the app's own files: on Android 11 and later
     * Android/data is closed to file managers, so a file there could not be
     * opened by the user at all. Android/media/<package> needs no permission and
     * stays visible, which is what makes the result checkable by hand.
     */
    private fun outputFile(): File {
        val base = getExternalMediaDirs()?.firstOrNull() ?: filesDir
        val dir = File(base, EXPORT_DIR)
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        return File(dir, "speed-$stamp.mp4")
    }

    private fun setState(state: State, text: String) {
        status.text = when (state) {
            State.LOADING -> getString(R.string.state_checking)
            State.READY -> ""
            State.RUNNING -> text
            State.DONE -> getString(R.string.state_done)
            State.ERROR -> text
        }
        status.visibility = if (status.text.isEmpty()) View.GONE else View.VISIBLE
    }

    private enum class State { LOADING, READY, RUNNING, DONE, ERROR }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val TAG = "NeuraStress"
        const val TEST_DURATION_MS = 3_000
        const val PROGRESS_EVERY = 5
        const val EXPORT_DIR = "exports"
    }
}
