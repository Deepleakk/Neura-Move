package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.DeviceProbe
import com.neuraproduction.app.core.PlanSummary
import com.neuraproduction.app.effect.ActiveEffect
import com.neuraproduction.app.effect.EffectChoice
import com.neuraproduction.app.effect.EffectSpec
import com.neuraproduction.app.render.NeuraSurfaceView
import com.neuraproduction.app.ui.body
import com.neuraproduction.app.ui.controlRow
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.secondaryButton
import com.neuraproduction.app.ui.sectionLabel
import com.neuraproduction.app.ui.toggleRow
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The work area: the canvas, and the controls that change what it shows.
 *
 * Why the controls are built from the effect manifests instead of being written out
 * by hand: an effect is added as a file, so its sliders have to appear without
 * anyone editing this screen. If a switch or slider here were hard coded, the
 * "effects are data" decision would only be true on paper.
 *
 * Why the canvas keeps a minimum height: the picture is the product. A control
 * panel that grows until the picture is gone has taken over the app.
 */
class EditorActivity : Activity() {

    private lateinit var surface: NeuraSurfaceView
    private lateinit var effectStrip: LinearLayout

    private var specs: List<EffectSpec> = emptyList()
    private val choices = LinkedHashMap<String, EffectChoice>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "Neura Move editor started")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }

        root.addView(buildHeader())

        surface = NeuraSurfaceView(this).apply {
            // The picture keeps at least a usable slice of the screen even when every
            // effect is switched on and all of their controls are showing.
            minimumHeight = dp(MIN_CANVAS_DP)
        }
        root.addView(surface, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // The preview shows the shape of the real output. The stored plan is the only
        // place that shape is known before a project carries its own size.
        val picture = PlanSummary.cached(this)
        surface.setPicture(
            picture?.width ?: DEFAULT_PICTURE_WIDTH,
            picture?.height ?: DEFAULT_PICTURE_HEIGHT
        )

        effectStrip = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(4), dp(24), dp(16))
        }
        root.addView(
            ScrollView(this).apply { addView(effectStrip) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        setContentView(root)

        specs = EffectSpec.loadAll(this)
        for (spec in specs) choices[spec.id] = EffectChoice.load(this, spec)
        buildEffectControls()
        surface.applyEffects(activeEffects())

        if (DeviceProfile.cachedReport(this) == null) {
            Thread { runCatching { DeviceProbe.run(this) } }.start()
        }
    }

    private fun buildHeader(): View {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(24), dp(14), dp(24), dp(10))
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        header.addView(
            sectionLabel(getString(R.string.app_name)).apply { setPadding(0, 0, 0, 0) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(secondaryButton(getString(R.string.settings_button)) {
            startActivity(Intent(this, SettingsActivity::class.java))
        })
        return header
    }

    private fun buildEffectControls() {
        effectStrip.removeAllViews()

        if (specs.isEmpty()) {
            // Honest empty state: nothing was found to show, and saying so beats an
            // empty panel that looks broken.
            effectStrip.addView(sectionLabel(getString(R.string.effect_title)))
            effectStrip.addView(body(getString(R.string.effect_none)))
            return
        }

        effectStrip.addView(sectionLabel(getString(R.string.effect_title)))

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
            effectStrip.addView(toggleRow(spec.name, toggle))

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

            effectStrip.addView(params)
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
    }

    override fun onPause() {
        surface.onPause()
        super.onPause()
    }

    private fun format(value: Float): String = String.format(Locale.US, "%.2f", value)

    private companion object {
        const val TAG = "NeuraMove"
        const val STEPS = 100
        const val MIN_CANVAS_DP = 210
        const val DEFAULT_PICTURE_WIDTH = 1920
        const val DEFAULT_PICTURE_HEIGHT = 1080
    }
}
