package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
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
import com.neuraproduction.app.core.ExportPlan
import com.neuraproduction.app.core.ExportSettings
import com.neuraproduction.app.ui.ControlRow
import com.neuraproduction.app.ui.Tone
import com.neuraproduction.app.ui.appVersion
import com.neuraproduction.app.ui.controlRow
import com.neuraproduction.app.ui.deck
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.folioLine
import com.neuraproduction.app.ui.hint
import com.neuraproduction.app.ui.reportRows
import com.neuraproduction.app.ui.secondaryButton
import com.neuraproduction.app.ui.sectionMark
import com.neuraproduction.app.ui.statement
import com.neuraproduction.app.ui.stateWord
import com.neuraproduction.app.ui.toggleRow

/**
 * Settings: the export choice, then the device report.
 *
 * Why the sliders sit under a "force" switch: the automatic values are what the device
 * reports, not a suggestion. Letting someone drag a value the app is going to ignore
 * would be a control that does nothing.
 *
 * Why the report is read again on open instead of restored from the saved text: a
 * screen that shows values from a probe needs the values themselves, and the saved copy
 * is prose. The probe is a codec list read, not an encode, so it is cheap.
 */
class SettingsActivity : Activity() {

    private lateinit var forceSwitch: Switch
    private lateinit var forceNote: TextView
    private lateinit var fpsRow: ControlRow
    private lateinit var bitrateRow: ControlRow
    private lateinit var fpsNote: TextView
    private lateinit var bitrateNote: TextView
    private lateinit var rangeHint: TextView
    private lateinit var fpsBar: SeekBar
    private lateinit var bitrateBar: SeekBar
    private lateinit var status: TextView
    private lateinit var report: LinearLayout
    private lateinit var rerun: Button
    private lateinit var speed: Button

    private var plan: ExportPlan? = null
    private var settings = ExportSettings(false, 30, 12_000_000)
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = ExportSettings.load(this, null)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }
        root.addView(folioLine(getString(R.string.app_name), "v" + appVersion()))

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), dp(8))
        }
        page.addView(statement(getString(R.string.settings_title)))
        page.addView(deck(getString(R.string.settings_deck)))

        page.addView(sectionMark("01", getString(R.string.section_export)))

        forceSwitch = Switch(this).apply {
            setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
                settings = settings.copy(force = checked)
                settings.save(this@SettingsActivity)
                applyMode()
            }
        }
        page.addView(toggleRow(getString(R.string.force_render), forceSwitch))

        forceNote = hint(getString(R.string.force_render_note))
        page.addView(forceNote)

        rangeHint = hint("")
        page.addView(rangeHint)

        fpsBar = SeekBar(this).apply {
            setOnSeekBarChangeListener(onChange { progress ->
                val p = plan
                val floor = (p?.fpsMin ?: 1).coerceAtLeast(1)
                val allowed = if (settings.force) (p?.fpsCeiling ?: 120) else (p?.fpsMax ?: 60)
                settings = settings.copy(fps = (floor + progress).coerceAtMost(allowed))
                settings.save(this@SettingsActivity)
            })
        }
        fpsRow = controlRow(getString(R.string.label_fps), "", fpsBar)
        page.addView(fpsRow.view)

        fpsNote = hint("")
        page.addView(fpsNote)

        bitrateBar = SeekBar(this).apply {
            setOnSeekBarChangeListener(onChange { progress ->
                val p = plan
                val floor = ((p?.bitrateMin ?: 1_000_000) / 1_000_000).coerceAtLeast(1)
                val allowed = if (settings.force) {
                    p?.bitrateCeiling ?: 50_000_000
                } else {
                    p?.bitrateMax ?: 50_000_000
                }
                settings =
                    settings.copy(bitrate = ((floor + progress) * 1_000_000).coerceAtMost(allowed))
                settings.save(this@SettingsActivity)
            })
        }
        bitrateRow = controlRow(getString(R.string.label_bitrate), "", bitrateBar)
        page.addView(bitrateRow.view)

        bitrateNote = hint("")
        page.addView(bitrateNote)

        page.addView(sectionMark("02", getString(R.string.section_device)))
        status = stateWord("", Tone.NEUTRAL)
        page.addView(status)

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
        startProbe()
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
                settings = ExportSettings.load(this, plan)
                report.removeAllViews()
                report.addView(reportRows(profile, firstIndex = 3))
                if (profile.plan == null && profile.failure != null) {
                    setProbeState(Tone.BAD, getString(R.string.state_failed))
                } else {
                    setProbeState(Tone.GOOD, getString(R.string.state_done))
                }
                applyMode()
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
     * Menyusun ulang kontrol sesuai mode. Rentang slider selalu berasal dari angka yang
     * dilaporkan codec, jadi slider tidak pernah menawarkan nilai yang mustahil.
     */
    private fun applyMode() {
        val p = plan
        forceSwitch.isChecked = settings.force

        if (p == null) {
            forceSwitch.isEnabled = false
            fpsBar.isEnabled = false
            bitrateBar.isEnabled = false
            fpsRow.value.text = ""
            bitrateRow.value.text = ""
            rangeHint.text = ""
            fpsNote.visibility = View.GONE
            bitrateNote.visibility = View.GONE
            forceNote.visibility = View.GONE
            return
        }

        forceSwitch.isEnabled = true
        forceNote.visibility = if (settings.force) View.VISIBLE else View.GONE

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

        val fpsAllowedMax = if (settings.force) fpsCeil else p.fpsMax.coerceIn(fpsFloor, fpsCeil)
        val mbAllowedMax = if (settings.force) {
            mbCeil
        } else {
            (p.bitrateMax / 1_000_000).coerceIn(mbFloor, mbCeil)
        }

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

        fpsRow.value.text = getString(R.string.unit_fps, fpsWanted)
        bitrateRow.value.text = getString(R.string.unit_mbps, mbWanted)

        fpsNote.text = when {
            fpsWanted > p.fpsMax -> getString(R.string.fps_beyond, fpsWanted, p.fpsMax)
            fpsWanted == p.fpsMax -> getString(R.string.fps_device_max, fpsWanted)
            else -> getString(R.string.fps_within, fpsWanted)
        }
        fpsNote.visibility = View.VISIBLE

        bitrateNote.text = if (settings.force && mbWanted > p.bitrateMax / 1_000_000) {
            getString(R.string.bitrate_beyond, mbWanted)
        } else {
            getString(R.string.bitrate_locked, mbWanted)
        }
        bitrateNote.visibility = View.VISIBLE
    }
}