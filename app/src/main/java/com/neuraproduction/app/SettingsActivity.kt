package com.neuraproduction.app

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.DeviceProbe
import com.neuraproduction.app.core.ExportSettings

/**
 * Settings: export choice plus the device report.
 *
 * Why one screen with two sections instead of two header buttons: two long buttons
 * do not fit a phone header next to the app name, and one destination with two
 * labelled sections stays readable.
 *
 * Why the sliders are disabled until Force render is on: the automatic values are
 * what the device reports, not a suggestion. Letting the user drag them while the
 * toggle is off would silently change nothing.
 */
class SettingsActivity : Activity() {

    private lateinit var forceSwitch: Switch
    private lateinit var forceNote: TextView
    private lateinit var fpsLabel: TextView
    private lateinit var bitrateLabel: TextView
    private lateinit var rangeHint: TextView
    private lateinit var fpsBar: SeekBar
    private lateinit var bitrateBar: SeekBar
    private lateinit var status: TextView
    private lateinit var report: TextView
    private lateinit var rerun: Button

    private var plan: com.neuraproduction.app.core.ExportPlan? = null
    private var settings = ExportSettings(false, 30, 12_000_000)
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = ExportSettings.load(this, null)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.white))
            setPadding(dp(24), dp(18), dp(24), dp(12))
        }

        root.addView(heading(getString(R.string.settings_title), 20f, R.color.burgundy_700))
        root.addView(heading(getString(R.string.section_export), 14f, R.color.burgundy_600))

        forceSwitch = Switch(this).apply {
            text = getString(R.string.force_render)
            setTextColor(getColor(R.color.ink))
            setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
                settings = settings.copy(force = checked)
                settings.save(this@SettingsActivity)
                applyMode()
            }
        }
        root.addView(forceSwitch)

        forceNote = body(getString(R.string.force_render_note), R.color.burgundy_700)
        root.addView(forceNote)

        rangeHint = body("", R.color.burgundy_600)
        root.addView(rangeHint)

        fpsLabel = body("", R.color.ink)
        root.addView(fpsLabel)
        fpsBar = SeekBar(this).apply {
            setOnSeekBarChangeListener(onChange { progress -> settings = settings.copy(fps = progress); settings.save(this@SettingsActivity) })
        }
        root.addView(fpsBar)

        bitrateLabel = body("", R.color.ink)
        root.addView(bitrateLabel)
        bitrateBar = SeekBar(this).apply {
            setOnSeekBarChangeListener(onChange { progress -> settings = settings.copy(bitrate = progress * 1_000_000); settings.save(this@SettingsActivity) })
        }
        root.addView(bitrateBar)

        root.addView(heading(getString(R.string.section_device), 14f, R.color.burgundy_600))

        status = body("", R.color.burgundy_500)
        root.addView(status)

        rerun = Button(this).apply {
            text = getString(R.string.probe_again)
            setOnClickListener { startProbe() }
        }
        root.addView(rerun)

        report = body("", R.color.ink)
        root.addView(ScrollView(this).apply { addView(report) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)

        val cached = DeviceProfile.cachedReport(this)
        if (cached != null) {
            setProbeState(State.DONE, cached)
        } else {
            startProbe()
        }
    }

    private fun onChange(apply: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
            if (!fromUser) return
            apply(progress)
            applyMode()
        }
        override fun onStartTrackingTouch(bar: SeekBar) = Unit
        override fun onStopTrackingTouch(bar: SeekBar) = Unit
    }

    private fun startProbe() {
        if (running) return
        running = true
        setProbeState(State.LOADING, getString(R.string.profile_running))

        Thread {
            val profile = runCatching { DeviceProbe.run(this) }
                .getOrElse { DeviceProfile(emptyList(), emptyList(), emptyList(), null, it.message ?: "failed") }
            runOnUiThread {
                running = false
                plan = profile.plan
                settings = ExportSettings.load(this, plan)
                if (profile.plan == null && profile.failure != null) {
                    setProbeState(
                        State.ERROR,
                        getString(R.string.state_failed) + ": " + profile.failure + "\n\n" + profile.toReport()
                    )
                } else {
                    setProbeState(State.DONE, profile.toReport())
                }
                applyMode()
            }
        }.start()
    }

    private fun setProbeState(state: State, text: String) {
        status.text = when (state) {
            State.LOADING -> getString(R.string.state_checking)
            State.DONE -> getString(R.string.state_done)
            State.ERROR -> getString(R.string.state_failed)
        }
        report.text = text
        rerun.isEnabled = state != State.LOADING
    }

    /**
     * Menyusun ulang kontrol sesuai mode. Rentang slider selalu berasal dari angka
     * yang dilaporkan codec, jadi slider tidak pernah menawarkan nilai yang mustahil.
     */
    private fun applyMode() {
        val p = plan
        forceSwitch.isChecked = settings.force

        if (p == null) {
            forceSwitch.isEnabled = false
            fpsBar.isEnabled = false
            bitrateBar.isEnabled = false
            fpsLabel.text = getString(R.string.no_plan)
            bitrateLabel.text = ""
            rangeHint.text = ""
            forceNote.visibility = android.view.View.GONE
            return
        }

        forceSwitch.isEnabled = true
        forceNote.visibility = if (settings.force) android.view.View.VISIBLE else android.view.View.GONE

        val fpsMin = p.fpsMin
        val fpsMax = maxOf(p.fpsMax, fpsMin + 1)
        val mbMin = p.bitrateMin / 1_000_000
        val mbMax = maxOf(p.bitrateMax / 1_000_000, mbMin + 1)

        fpsBar.max = fpsMax - fpsMin
        bitrateBar.max = mbMax - mbMin
        rangeHint.text = getString(R.string.range_hint, fpsMin, fpsMax, mbMin, mbMax, p.width, p.height)

        if (settings.force) {
            val fps = settings.fps.coerceIn(fpsMin, fpsMax)
            val mb = (settings.bitrate / 1_000_000).coerceIn(mbMin, mbMax)
            settings = settings.copy(fps = fps, bitrate = mb * 1_000_000)
            fpsBar.progress = fps - fpsMin
            bitrateBar.progress = mb - mbMin
            fpsLabel.text = getString(R.string.forced_fps, fps)
            bitrateLabel.text = getString(R.string.forced_bitrate, mb)
            fpsBar.isEnabled = true
            bitrateBar.isEnabled = true
        } else {
            settings = settings.copy(fps = p.frameRate, bitrate = p.bitrate)
            fpsBar.progress = p.frameRate.coerceIn(fpsMin, fpsMax) - fpsMin
            bitrateBar.progress = (p.bitrate / 1_000_000).coerceIn(mbMin, mbMax) - mbMin
            fpsLabel.text = getString(R.string.auto_fps, p.frameRate)
            bitrateLabel.text = getString(R.string.auto_bitrate, p.bitrate / 1_000_000)
            fpsBar.isEnabled = false
            bitrateBar.isEnabled = false
        }
    }

    private fun heading(text: String, size: Float, color: Int): TextView = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(getColor(color))
        setPadding(0, dp(14), 0, dp(6))
    }

    private fun body(text: String, color: Int): TextView = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(getColor(color))
        setPadding(0, dp(6), 0, dp(6))
    }

    private enum class State { LOADING, DONE, ERROR }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
