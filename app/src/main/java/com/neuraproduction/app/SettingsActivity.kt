package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.neuraproduction.app.core.CrashLog
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.DeviceProbe
import com.neuraproduction.app.core.ExportPlan
import com.neuraproduction.app.core.ExportSettings
import com.neuraproduction.app.core.ScoreSummary
import com.neuraproduction.app.ui.ControlRow
import com.neuraproduction.app.ui.Tone
import com.neuraproduction.app.ui.appVersion
import com.neuraproduction.app.ui.controlRow
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.fill
import com.neuraproduction.app.ui.hint
import com.neuraproduction.app.ui.masthead
import com.neuraproduction.app.ui.panel
import com.neuraproduction.app.ui.reportRows
import com.neuraproduction.app.ui.secondaryButton
import com.neuraproduction.app.ui.sectionMark
import com.neuraproduction.app.ui.stateWord
import java.util.Locale

/**
 * Settings: the export numbers, then what the device reports.
 *
 * Why the sliders are free and there is no "force" switch: the app does not hold the
 * brake. The person using it decides the frame rate and the bitrate, and what the
 * device reports is written next to the slider so the choice is informed. Anything an
 * encoder truly cannot do will refuse at the start of an export, and the speed test
 * shows that before a project is at risk.
 *
 * Why the report is read again on open instead of restored from the saved text: a
 * screen that shows values from a probe needs the values themselves, and the saved copy
 * is prose. The probe is a codec list read, not an encode, so it is cheap.
 */
class SettingsActivity : Activity() {

    private lateinit var fpsRow: ControlRow
    private lateinit var bitrateRow: ControlRow
    private lateinit var freeNote: TextView
    private lateinit var reportedNote: TextView
    private lateinit var beyondNote: TextView
    private lateinit var measuredNote: TextView
    private lateinit var measuredWarn: TextView
    private lateinit var fpsBar: SeekBar
    private lateinit var bitrateBar: SeekBar
    private lateinit var status: TextView
    private lateinit var report: LinearLayout
    private lateinit var rerun: Button
    private lateinit var speed: Button
    private lateinit var useReported: Button
    private lateinit var crashPanel: LinearLayout

    private var plan: ExportPlan? = null
    private var settings = ExportSettings(ExportSettings.DEFAULT_FPS, ExportSettings.DEFAULT_BITRATE)
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.screen("Settings")
        settings = ExportSettings.load(this, null)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }
        root.addView(
            masthead(
                kicker = getString(R.string.app_name) + " / v" + appVersion(),
                statement = getString(R.string.settings_title),
                deck = getString(R.string.settings_deck),
            )
        )

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), dp(8))
        }

        page.addView(sectionMark("01", getString(R.string.section_export)))

        fpsBar = SeekBar(this).apply {
            max = DeviceProbe.SLIDER_MAX_FPS - 1
            setOnSeekBarChangeListener(onChange { progress ->
                settings = settings.copy(fps = progress + 1)
                settings.save(this@SettingsActivity)
            })
        }
        fpsRow = controlRow(getString(R.string.label_fps), "", fpsBar)
        page.fill(fpsRow.view)

        bitrateBar = SeekBar(this).apply {
            max = DeviceProbe.SLIDER_MAX_BITRATE / 1_000_000 - 1
            setOnSeekBarChangeListener(onChange { progress ->
                settings = settings.copy(bitrate = (progress + 1) * 1_000_000)
                settings.save(this@SettingsActivity)
            })
        }
        bitrateRow = controlRow(getString(R.string.label_bitrate), "", bitrateBar)
        page.fill(bitrateRow.view)

        freeNote = hint(getString(R.string.settings_free))
        page.addView(freeNote)

        reportedNote = hint("")
        page.addView(reportedNote)

        beyondNote = hint(getString(R.string.settings_beyond))
        page.addView(beyondNote)

        // What the device reports is a list. What it measured is evidence, and evidence
        // is what should decide how heavy this export is allowed to be.
        measuredNote = hint("")
        page.addView(measuredNote)

        measuredWarn = hint(getString(R.string.settings_measured_warn))
        page.addView(measuredWarn)

        useReported = secondaryButton(getString(R.string.use_reported)) {
            plan?.let {
                settings = ExportSettings.reported(it)
                settings.save(this)
                applySettings()
            }
        }
        useReported.isEnabled = false
        page.addView(useReported)

        page.addView(sectionMark("02", getString(R.string.section_device)))
        status = stateWord("", Tone.NEUTRAL)
        page.addView(status)

        crashPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(crashPanel)

        report = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(report)

        root.addView(
            ScrollView(this).apply { addView(page) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(24), dp(8), dp(24), dp(16))
        }
        rerun = secondaryButton(getString(R.string.probe_again)) { startProbe() }
        speed = secondaryButton(getString(R.string.speed_open)) {
            startActivity(Intent(this, StressTestActivity::class.java))
        }
        actions.addView(rerun, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        actions.addView(
            speed,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { leftMargin = dp(10) }
        )
        root.addView(actions)

        setContentView(root)
        showLastCrash()
        startProbe()
    }

    /**
     * The last crash, if there was one, right where the person already goes to look for
     * settings. Without this the file exists and nobody knows.
     */
    private fun showLastCrash() {
        val summary = CrashLog.summary(this) ?: return
        crashPanel.removeAllViews()
        crashPanel.addView(sectionMark("00", getString(R.string.section_crash)))
        crashPanel.fill(panel().apply { addView(hint(summary)) })
        crashPanel.addView(hint(CrashLog.latest(this)?.absolutePath.orEmpty()))
    }

    private fun onChange(apply: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
            if (!fromUser) return
            apply(progress)
            applySettings()
        }

        override fun onStartTrackingTouch(bar: SeekBar) = Unit
        override fun onStopTrackingTouch(bar: SeekBar) = Unit
    }

    private fun startProbe() {
        if (running) return
        running = true
        setProbeState(Tone.NEUTRAL, getString(R.string.profile_running))

        Thread {
            val profile = runCatching { DeviceProbe.run(this) }
                .getOrElse {
                    DeviceProfile(emptyList(), emptyList(), emptyList(), null, it.message ?: "failed")
                }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                running = false
                plan = profile.plan
                profile.plan?.let { liveSettings ->
                    // What the user last chose, unless they never chose, in which case
                    // the reported values are the starting point.
                    settings = ExportSettings.load(this, liveSettings)
                }
                report.removeAllViews()
                report.addView(reportRows(profile, firstIndex = 3))
                if (profile.plan == null && profile.failure != null) {
                    setProbeState(Tone.BAD, getString(R.string.state_failed))
                } else {
                    setProbeState(Tone.GOOD, getString(R.string.state_done))
                }
                applySettings()
            }
        }.start()
    }

    private fun setProbeState(tone: Tone, text: String) {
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
        rerun.isEnabled = tone != Tone.NEUTRAL
        speed.isEnabled = tone == Tone.GOOD
    }

    /**
     * Menyusun ulang kontrol dari angka yang dilaporkan codec. Slider selalu selebar
     * rentang aplikasi, dan batas perangkat cuma muncul sebagai keterangan.
     */
    private fun applySettings() {
        val p = plan

        fpsBar.progress = (settings.fps - 1).coerceIn(0, fpsBar.max)
        bitrateBar.progress = (settings.bitrate / 1_000_000 - 1).coerceIn(0, bitrateBar.max)
        fpsRow.value.text = getString(R.string.unit_fps, settings.fps)
        bitrateRow.value.text = getString(R.string.unit_mbps, settings.bitrate / 1_000_000)

        val score = ScoreSummary.cached(this)
        measuredNote.text = if (score == null) {
            getString(R.string.settings_not_measured)
        } else {
            getString(
                R.string.settings_measured,
                String.format(Locale.US, "%.1f", score.achievedFps),
                score.width, score.height
            )
        }
        measuredWarn.visibility =
            if (score != null && settings.fps > score.achievedFps) View.VISIBLE else View.GONE

        if (p == null) {
            reportedNote.text = getString(R.string.no_plan)
            beyondNote.visibility = View.GONE
            useReported.isEnabled = false
            return
        }

        reportedNote.text = getString(
            R.string.settings_reported, p.fpsMin, p.fpsMax,
            p.bitrateMin / 1_000_000, p.bitrateMax / 1_000_000, p.width, p.height
        )
        useReported.isEnabled = true
        beyondNote.visibility =
            if (settings.fps > p.fpsMax || settings.bitrate > p.bitrateMax) {
                View.VISIBLE
            } else {
                View.GONE
            }
    }
}
