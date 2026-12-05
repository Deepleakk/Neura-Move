package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import com.neuraproduction.app.core.CrashLog
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.DeviceProbe
import com.neuraproduction.app.core.ExportRecord
import com.neuraproduction.app.core.ExportSettings
import com.neuraproduction.app.core.PlanSummary
import com.neuraproduction.app.core.Project
import com.neuraproduction.app.core.ProjectStore
import com.neuraproduction.app.effect.ActiveEffect
import com.neuraproduction.app.effect.EffectChoice
import com.neuraproduction.app.effect.EffectSpec
import com.neuraproduction.app.export.EncodeReport
import com.neuraproduction.app.export.ExportSink
import com.neuraproduction.app.export.ExportTarget
import com.neuraproduction.app.export.VideoExporter
import com.neuraproduction.app.render.NeuraSurfaceView
import com.neuraproduction.app.ui.ControlRow
import com.neuraproduction.app.ui.Tone
import com.neuraproduction.app.ui.appVersion
import com.neuraproduction.app.ui.body
import com.neuraproduction.app.ui.controlRow
import com.neuraproduction.app.ui.ctaBox
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.fill
import com.neuraproduction.app.ui.hint
import com.neuraproduction.app.ui.masthead
import com.neuraproduction.app.ui.measureRow
import com.neuraproduction.app.ui.panel
import com.neuraproduction.app.ui.readoutRow
import com.neuraproduction.app.ui.secondaryButton
import com.neuraproduction.app.ui.sectionMark
import com.neuraproduction.app.ui.stateWord
import com.neuraproduction.app.ui.toggleRow
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The work area: the picture, a timeline that decides how long it runs, and the controls
 * that change it.
 *
 * Why the timeline is real data rather than decoration: its one clip is the scene the
 * exporter actually renders, and its duration is the number the export uses. A timeline
 * that looked right but changed nothing would be the most expensive kind of fake.
 *
 * Why the playhead drives the picture: scrubbing is how a person checks a moment, so the
 * editor owns the time and the renderer is told where to draw, instead of the picture
 * running on a clock of its own.
 *
 * Why the controls are built from the effect manifests: an effect is added as a file, so
 * its sliders have to appear without anyone editing this screen.
 */
class EditorActivity : Activity() {

    private lateinit var surface: NeuraSurfaceView
    private lateinit var effectStrip: LinearLayout
    private lateinit var track: FrameLayout
    private lateinit var clipBlock: View
    private lateinit var playhead: View
    private lateinit var ruler: LinearLayout
    private lateinit var tickRow: LinearLayout
    private lateinit var durationRow: ControlRow
    private lateinit var framesRow: ControlRow
    private lateinit var readout: ControlRow
    private lateinit var transportBox: LinearLayout
    private lateinit var exportStatus: TextView
    private lateinit var exportResults: LinearLayout

    private var specs: List<EffectSpec> = emptyList()
    private val choices = LinkedHashMap<String, EffectChoice>()

    private var project: Project = Project(0L, "Project", System.currentTimeMillis())
    private var saved = false
    private var timeMs = 0L
    private var playing = true
    private var exporting = false

    private val ticker = Handler(Looper.getMainLooper())
    private val advance = object : Runnable {
        override fun run() {
            if (playing) {
                timeMs += TICK_MS
                if (timeMs > project.durationMs) timeMs = project.durationMs
                pushTime()
                ticker.postDelayed(this, TICK_MS)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.screen("Editor")
        Log.i(TAG, "Neura Move editor started")

        loadProject()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }
        root.addView(
            masthead(
                kicker = project.name + " / v" + appVersion(),
                statement = getString(R.string.editor_title),
                deck = getString(R.string.editor_deck),
            )
        )

        surface = NeuraSurfaceView(this).apply { minimumHeight = dp(MIN_CANVAS_DP) }
        root.addView(surface, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val picture = PlanSummary.cached(this)
        surface.setPicture(
            picture?.width ?: DEFAULT_PICTURE_WIDTH,
            picture?.height ?: DEFAULT_PICTURE_HEIGHT
        )

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), dp(20))
        }
        page.addView(buildTimeline())
        page.addView(sectionMark("02", getString(R.string.section_transport)))
        transportBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(transportBox)
        page.addView(sectionMark("03", getString(R.string.effect_title)))
        effectStrip = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.fill(effectStrip)

        root.addView(
            ScrollView(this).apply { addView(page) },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(root)

        specs = EffectSpec.loadAll(this)
        for (spec in specs) choices[spec.id] = EffectChoice.load(this, spec)
        buildEffectControls()
        rebuildTransport()
        surface.applyEffects(activeEffects())
        surface.setTransport(timeMs, playing)

        if (DeviceProfile.cachedReport(this) == null) {
            Thread { runCatching { DeviceProbe.run(this) } }.start()
        }
    }

    private fun loadProject() {
        val id = intent.getLongExtra(EXTRA_PROJECT_ID, -1L)
        val found = ProjectStore.find(this, id) ?: ProjectStore.load(this).maxByOrNull { it.createdAt }
        if (found != null) {
            project = found
            saved = true
        }
        timeMs = 0L
    }

    // ------------------------------------------------------------------ timeline

    private fun buildTimeline(): View {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        column.addView(sectionMark("01", getString(R.string.section_timeline)))

        val box = panel()
        column.fill(box)

        ruler = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        tickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        ruler.addView(tickRow)
        box.fill(ruler)

        track = FrameLayout(this).apply {
            setBackgroundColor(getColor(R.color.paper_dim))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(TRACK_DP)
            ).apply { topMargin = dp(6) }
        }
        clipBlock = View(this).apply {
            background = getDrawable(R.drawable.clip)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
        }
        track.addView(clipBlock)
        track.addView(
            TextView(this).apply {
                text = getString(R.string.timeline_layer).uppercase(Locale.US)
                textSize = 11f
                letterSpacing = 0.12f
                setTextColor(getColor(R.color.ink))
                setPadding(dp(10), 0, 0, 0)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT
                ).apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL }
            }
        )
        playhead = View(this).apply {
            setBackgroundColor(getColor(R.color.signal))
            layoutParams = FrameLayout.LayoutParams(dp(2), ViewGroup.LayoutParams.MATCH_PARENT)
        }
        track.addView(playhead)
        track.setOnTouchListener { view, event -> onScrub(view, event) }
        track.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> positionPlayhead() }
        box.fill(track)

        box.fill(hint(getString(R.string.timeline_scrub_hint)))

        readout = readoutRow(getString(R.string.timeline_playhead), "")
        box.fill(readout.view)

        val bar = SeekBar(this).apply {
            max = MAX_DURATION_S - MIN_DURATION_S
            setOnSeekBarChangeListener(onChange { progress -> setDuration(progress + MIN_DURATION_S) })
        }
        durationRow = controlRow(getString(R.string.timeline_duration), "", bar)
        box.fill(durationRow.view)

        // Frames are what the export actually queues, so the length is shown both as time
        // and as work.
        framesRow = readoutRow(getString(R.string.label_frames), "")
        box.fill(framesRow.view)

        clearRuler()
        updateDurationViews()
        return column
    }

    private fun onScrub(view: View, event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val fraction = (event.x / view.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                timeMs = (fraction * project.durationMs).toLong()
                pushTime()
                return true
            }
        }
        return false
    }

    private fun clearRuler() {
        ruler.removeAllViews()
        tickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        ruler.addView(tickRow)
        ruler.addView(labels)

        val duration = project.durationMs / 1000.0
        val step = ((duration / RULER_LABELS).roundToInt()).coerceAtLeast(1)
        var second = 0
        while (second <= duration.toInt()) {
            // The tick is the ruler; the number is its caption.
            tickRow.addView(
                View(this).apply { setBackgroundColor(getColor(R.color.line_strong)) },
                LinearLayout.LayoutParams(dp(1), dp(6))
            )
            tickRow.addView(
                View(this),
                LinearLayout.LayoutParams(0, dp(1), 1f)
            )
            labels.addView(
                TextView(this).apply {
                    text = String.format(Locale.US, "%ds", second)
                    textSize = 10f
                    typeface = com.neuraproduction.app.ui.NeuraFonts.sans
                    fontFeatureSettings = "tnum"
                    setTextColor(getColor(R.color.ink_soft))
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            second += step
        }
    }

    private fun setDuration(seconds: Int) {
        project = project.copy(durationMs = seconds * 1000L)
        if (saved) ProjectStore.update(this, project)
        if (timeMs > project.durationMs) timeMs = project.durationMs
        clearRuler()
        updateDurationViews()
        pushTime()
    }

    private fun updateDurationViews() {
        durationRow.value.text = getString(
            R.string.unit_seconds, String.format(Locale.US, "%.0f", project.durationMs / 1000.0)
        )
        val fps = PlanSummary.cached(this)?.frameRate ?: ExportSettings.DEFAULT_FPS
        framesRow.value.text = (fps * project.durationMs / 1000L).toString()
    }

    private fun positionPlayhead() {
        val width = track.width - playhead.layoutParams.width
        if (width <= 0) return
        val fraction = timeMs.toFloat() / project.durationMs.coerceAtLeast(1L)
        playhead.translationX = (fraction * width).coerceIn(0f, width.toFloat())
    }

    private fun pushTime() {
        readout.value.text = getString(
            R.string.unit_seconds, String.format(Locale.US, "%.2f", timeMs / 1000.0)
        )
        positionPlayhead()
        surface.setTransport(timeMs, playing)
    }

    // ------------------------------------------------------------------ transport

    private fun rebuildTransport() {
        transportBox.removeAllViews()
        transportBox.fill(
            ctaBox(
                title = getString(if (playing) R.string.transport_pause else R.string.transport_play),
                line = getString(
                    if (playing) R.string.transport_pause_line else R.string.transport_play_line
                ),
            ) { togglePlayback() }
        )
        transportBox.fill(
            ctaBox(
                title = if (exporting) getString(R.string.export_done) else getString(R.string.export_action),
                line = getString(R.string.export_line),
            ) { startExport() }
        )
        exportStatus = stateWord("", Tone.NEUTRAL)
        transportBox.fill(exportStatus)
        exportResults = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        transportBox.fill(exportResults)
    }

    private fun togglePlayback() {
        playing = !playing
        if (playing) {
            timeMs = 0L
            ticker.removeCallbacks(advance)
            ticker.post(advance)
        } else {
            ticker.removeCallbacks(advance)
        }
        rebuildTransport()
        pushTime()
    }

    // ------------------------------------------------------------------ export

    /**
     * Writes the timeline out with the numbers the sliders hold.
     *
     * Why the plan is read from the saved summary: it is the same plan the settings screen
     * shows, so the file matches what the person was told would be exported.
     */
    private fun startExport() {
        if (exporting) return
        val plan = PlanSummary.cached(this)
        if (plan == null) {
            exportStatus.text = getString(R.string.export_no_plan)
            exportStatus.setTextColor(getColor(R.color.danger))
            return
        }
        exporting = true
        val target = ExportTarget.from(plan, ExportSettings.load(this, null))
        val duration = project.durationMs.toInt()
        val output = ExportSink.file(this, "export")
        // Rebuild first, then write: rebuilding replaces the views the text goes into.
        rebuildTransport()
        exportStatus.text = getString(
            R.string.export_running, 0, target.frameRate * duration / 1000
        )
        exportStatus.setTextColor(getColor(R.color.ink_soft))

        Thread {
            val result = runCatching {
                VideoExporter(target, duration, activeEffects()).run(output) { sent, total ->
                    if (sent % PROGRESS_EVERY == 0 || sent == total) {
                        runOnUiThread {
                            if (!isFinishing) {
                                exportStatus.text = getString(R.string.export_running, sent, total)
                            }
                        }
                    }
                }
            }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                exporting = false
                val done = result.getOrNull()
                val failure = result.exceptionOrNull()
                rebuildTransport()
                if (done != null) {
                    lastReport = done
                    ExportRecord.save(
                        this,
                        ExportRecord(
                            path = done.outputPath,
                            sizeBytes = done.outputBytes,
                            durationMs = project.durationMs,
                            atMillis = System.currentTimeMillis(),
                        )
                    )
                    exportStatus.text = getString(R.string.export_done)
                    exportStatus.setTextColor(getColor(R.color.signal))
                    showExportLines(exportResults)
                } else {
                    exportStatus.text = getString(
                        R.string.export_failed,
                        failure?.message ?: "unknown"
                    )
                    exportStatus.setTextColor(getColor(R.color.danger))
                }
            }
        }.start()
    }

    private var lastReport: EncodeReport? = null

    private fun showExportLines(into: LinearLayout) {
        val report = lastReport ?: return
        into.removeAllViews()
        into.fill(
            panel().apply {
                fill(
                    measureRow(
                        getString(R.string.label_total_time),
                        getString(R.string.unit_ms, report.totalMs)
                    )
                )
                fill(measureRow(getString(R.string.label_file), report.outputPath))
                fill(
                    measureRow(
                        getString(R.string.label_file_size),
                        getString(R.string.unit_mb, ExportSink.sizeMb(report.outputBytes))
                    )
                )
            }
        )
    }

    // ------------------------------------------------------------------ effects

    private fun buildEffectControls() {
        effectStrip.removeAllViews()
        if (specs.isEmpty()) {
            effectStrip.addView(body(getString(R.string.effect_none)))
            return
        }

        val box = panel()
        effectStrip.fill(box)
        effectStrip.addView(
            secondaryButton(getString(R.string.settings_button)) {
                startActivity(Intent(this, SettingsActivity::class.java))
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        )

        for (spec in specs) {
            val choice = choices.getValue(spec.id)
            val params = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                visibility = if (choice.enabled) View.VISIBLE else View.GONE
            }
            val toggle = Switch(this).apply {
                isChecked = choice.enabled
                contentDescription = spec.name
                setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
                    params.visibility = if (checked) View.VISIBLE else View.GONE
                    change(spec.id) { it.copy(enabled = checked) }
                }
            }
            box.fill(toggleRow(spec.name, toggle))

            for (param in spec.params) {
                val bar = SeekBar(this).apply { max = STEPS }
                val row = controlRow(
                    label = param.label,
                    value = format(choices.getValue(spec.id).valueOf(param)),
                    control = bar
                )
                val show = {
                    val value = choices.getValue(spec.id).valueOf(param)
                    row.value.text = format(value)
                    bar.progress = ((value - param.min) / (param.max - param.min) * STEPS).roundToInt()
                    Unit
                }
                bar.setOnSeekBarChangeListener(onChange { progress ->
                    val value = param.min + (param.max - param.min) * progress / STEPS
                    change(spec.id) {
                        it.copy(values = it.values + (param.key to param.clamp(value)))
                    }
                    show()
                })
                params.addView(row.view)
                show()
            }
            box.fill(params)
        }
    }

    private fun change(id: String, apply: (EffectChoice) -> EffectChoice) {
        val next = apply(choices.getValue(id))
        choices[id] = next
        next.save(this)
        surface.applyEffects(activeEffects())
    }

    private fun activeEffects(): List<ActiveEffect> = specs.map { spec ->
        val choice = choices.getValue(spec.id)
        ActiveEffect(spec = spec, enabled = choice.enabled, values = choice.values)
    }

    private fun onChange(apply: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
            if (fromUser) apply(progress)
        }

        override fun onStartTrackingTouch(bar: SeekBar) = Unit
        override fun onStopTrackingTouch(bar: SeekBar) = Unit
    }

    override fun onResume() {
        super.onResume()
        surface.onResume()
        ticker.removeCallbacks(advance)
        if (playing) ticker.post(advance)
    }

    override fun onPause() {
        ticker.removeCallbacks(advance)
        surface.onPause()
        super.onPause()
    }

    private fun format(value: Float): String = String.format(Locale.US, "%.2f", value)

    companion object {
        const val EXTRA_PROJECT_ID = "project-id"
        private const val TAG = "NeuraMove"
        private const val STEPS = 100
        private const val MIN_CANVAS_DP = 200
        private const val TRACK_DP = 58
        private const val MIN_DURATION_S = 1
        private const val MAX_DURATION_S = 60
        private const val RULER_LABELS = 6
        private const val TICK_MS = 16L
        private const val PROGRESS_EVERY = 5
        private const val DEFAULT_PICTURE_WIDTH = 1920
        private const val DEFAULT_PICTURE_HEIGHT = 1080
    }
}