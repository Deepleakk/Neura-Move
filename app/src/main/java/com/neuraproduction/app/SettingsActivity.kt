package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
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
    private lateinit var speed: Button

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
            setOnSeekBarChangeListener(onChange { progress ->
                val p = plan
                val floor = (p?.fpsMin ?: 1).coerceAtLeast(1)
                val allowed = if (settings.force) (p?.fpsCeiling ?: 120) else (p?.fpsMax ?: 60)
                val value = (floor + progress).coerceAtMost(allowed)
                settings = settings.copy(fps = value)
                settings.save(this@SettingsActivity)
            })
        }
        root.addView(fpsBar)

        bitrateLabel = body("", R.color.ink)
        root.addView(bitrateLabel)
        bitrateBar = SeekBar(this).apply {
            setOnSeekBarChangeListener(onChange { progress ->
                val p = plan
                val floor = ((p?.bitrateMin ?: 1_000_000) / 1_000_000).coerceAtLeast(1)
                val allowed = if (settings.force) (p?.bitrateCeiling ?: 50_000_000) else (p?.bitrateMax ?: 50_000_000)
                val value = (floor + progress) * 1_000_000
                settings = settings.copy(bitrate = value.coerceAtMost(allowed))
                settings.save(this@SettingsActivity)
            })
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

        speed = Button(this).apply {
            text = getString(R.string.speed_open)
            isEnabled = false
            setOnClickListener {
                startActivity(Intent(this@SettingsActivity, StressTestActivity::class.java))
            }
        }
        root.addView(speed)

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
            speed.isEnabled = false
            fpsLabel.text = getString(R.string.no_plan)
            bitrateLabel.text = ""
            rangeHint.text = ""
            forceNote.visibility = android.view.View.GONE
            return
        }

        forceSwitch.isEnabled = true
        forceNote.visibility = if (settings.force) android.view.View.VISIBLE else android.view.View.GONE

        // Skala slider selalu penuh sampai batas aplikasi, bukan berhenti di batas
        // perangkat. Batas perangkat jadi POSISI di trek, bukan ujung trek, supaya
        // terlihat seberapa jauh perangkat ini dari plafon aplikasi.
        val fpsFloor = p.fpsMin.coerceAtLeast(1)
        val fpsCeil = p.fpsCeiling.coerceAtLeast(fpsFloor + 1)
        val mbFloor = (p.bitrateMin / 1_000_000).coerceAtLeast(1)
        val mbCeil = (p.bitrateCeiling / 1_000_000).coerceAtLeast(mbFloor + 1)

        fpsBar.max = fpsCeil - fpsFloor
        bitrateBar.max = mbCeil - mbFloor

        rangeHint.text = getString(
            R.string.range_hint, p.fpsMin, p.fpsMax, mbFloor, p.bitrateMax / 1_000_000,
            p.width, p.height, fpsCeil, mbCeil
        )

        // Batas geser: mode auto berhenti di batas perangkat, mode paksa sampai plafon aplikasi.
        val fpsAllowedMax = if (settings.force) fpsCeil else p.fpsMax.coerceIn(fpsFloor, fpsCeil)
        val mbAllowedMax = if (settings.force) mbCeil else (p.bitrateMax / 1_000_000).coerceIn(mbFloor, mbCeil)

        val fpsWanted = when {
            settings.force -> settings.fps
            settings.fps == 0 -> p.frameRate
            else -> settings.fps
        }.coerceIn(fpsFloor, fpsAllowedMax)
        val mbWanted = (settings.bitrate / 1_000_000).coerceIn(mbFloor, mbAllowedMax)

        settings = settings.copy(fps = fpsWanted, bitrate = mbWanted * 1_000_000)
        fpsBar.progress = fpsWanted - fpsFloor
        bitrateBar.progress = mbWanted - mbFloor
        fpsBar.isEnabled = true
        bitrateBar.isEnabled = true
        speed.isEnabled = true

        fpsLabel.text = when {
            fpsWanted > p.fpsMax -> getString(R.string.fps_beyond, fpsWanted, p.fpsMax)
            fpsWanted == p.fpsMax -> getString(R.string.fps_device_max, fpsWanted)
            else -> getString(R.string.fps_within, fpsWanted)
        }
        bitrateLabel.text = if (settings.force && mbWanted > p.bitrateMax / 1_000_000) {
            getString(R.string.bitrate_beyond, mbWanted)
        } else {
            getString(R.string.bitrate_locked, mbWanted)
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
