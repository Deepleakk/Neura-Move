package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Gravity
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
import com.neuraproduction.app.effect.ActiveEffect
import com.neuraproduction.app.effect.EffectChoice
import com.neuraproduction.app.effect.EffectSpec
import com.neuraproduction.app.render.NeuraSurfaceView
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The work area: the canvas, and the controls that change what it shows.
 *
 * Why the controls are built from the effect manifests instead of being written
 * out by hand: an effect is added as a file, so its sliders have to appear without
 * anyone editing this screen. If a switch or slider here were hard coded, the
 * "effects are data" decision would only be true on paper.
 *
 * Why the canvas is full bleed with the controls under it: the picture is the
 * product, and a control that covers it cannot be judged.
 */
class EditorActivity : Activity() {

    private lateinit var surface: NeuraSurfaceView
    private lateinit var effectStrip: LinearLayout

    private var specs: List<EffectSpec> = emptyList()
    private val choices = LinkedHashMap<String, EffectChoice>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "Neura Move editor started")

        val theme = resolveTheme()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.canvas)
        }

        root.addView(buildHeader(theme))

        surface = NeuraSurfaceView(this).apply {
            // The picture keeps at least a usable slice of the screen even when
            // every effect is switched on and their controls are showing.
            minimumHeight = dp(MIN_CANVAS_DP)
        }
        root.addView(surface, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        effectStrip = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(16))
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

    private fun buildHeader(theme: Theme): View {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(24), dp(12), dp(16), dp(10))
            gravity = Gravity.CENTER_VERTICAL
        }

        header.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 17f
            setTextColor(theme.inkStrong)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        header.addView(Button(this).apply {
            text = getString(R.string.settings_button)
            setOnClickListener {
                startActivity(Intent(this@EditorActivity, SettingsActivity::class.java))
            }
        })
        return header
    }

    private fun buildEffectControls() {
        effectStrip.removeAllViews()

        if (specs.isEmpty()) {
            // Honest empty state: nothing was found to show, and saying so beats an
            // empty panel that looks broken.
            effectStrip.addView(body(getString(R.string.effect_none), R.color.ink))
            return
        }

        effectStrip.addView(heading(getString(R.string.effect_title), 14f, R.color.burgundy_600))

        for (spec in specs) {
            val choice = choices.getValue(spec.id)

            val params = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                visibility = if (choice.enabled) View.VISIBLE else View.GONE
            }

            val toggle = Switch(this).apply {
                text = spec.name
                setTextColor(getColor(R.color.ink))
                isChecked = choice.enabled
                setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
                    params.visibility = if (checked) View.VISIBLE else View.GONE
                    change(spec.id) { it.copy(enabled = checked) }
                }
            }
            effectStrip.addView(toggle)

            for (param in spec.params) {
                val label = body("", R.color.ink)
                val bar = SeekBar(this).apply { max = STEPS }
                val show = {
                    val value = choices.getValue(spec.id).valueOf(param)
                    label.text = getString(R.string.effect_param, param.label, format(value))
                    bar.progress =
                        ((value - param.min) / (param.max - param.min) * STEPS).roundToInt()
                    Unit
                }
                bar.setOnSeekBarChangeListener(onChange { progress ->
                    val value = param.min + (param.max - param.min) * progress / STEPS
                    change(spec.id) {
                        it.copy(values = it.values + (param.key to param.clamp(value)))
                    }
                    show()
                })
                params.addView(label)
                params.addView(bar)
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

    private fun heading(text: String, size: Float, color: Int): TextView = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(getColor(color))
        setPadding(0, 0, 0, dp(4))
    }

    private fun body(text: String, color: Int): TextView = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(getColor(color))
        setPadding(0, dp(4), 0, 0)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun resolveTheme(): Theme = Theme(
        canvas = getColor(R.color.white),
        inkStrong = getColor(R.color.burgundy_700),
    )

    private data class Theme(val canvas: Int, val inkStrong: Int)

    private companion object {
        const val TAG = "NeuraMove"
        const val STEPS = 100
        const val MIN_CANVAS_DP = 200
    }
}
