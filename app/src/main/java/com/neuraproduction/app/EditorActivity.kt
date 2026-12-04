package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.neuraproduction.app.core.DeviceProbe
import com.neuraproduction.app.render.NeuraSurfaceView

/**
 * Shell: thin header plus the render canvas.
 *
 * Why a thin header: the canvas is the product, and a button without a function
 * would only be a dead control.
 * Why the canvas is full bleed: the work area must not be reduced or tinted by UI.
 */
class EditorActivity : Activity() {

    private lateinit var surface: NeuraSurfaceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "Neura Move shell started")

        val theme = resolveTheme()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.canvas)
        }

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

        root.addView(header)

        surface = NeuraSurfaceView(this, theme.canvas, theme.accent)
        root.addView(surface, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        setContentView(root)

        if (com.neuraproduction.app.core.DeviceProfile.cachedReport(this) == null) {
            Thread { runCatching { DeviceProbe.run(this) } }.start()
        }
    }

    override fun onResume() {
        super.onResume()
        surface.onResume()
    }

    override fun onPause() {
        surface.onPause()
        super.onPause()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun resolveTheme(): Theme = Theme(
        canvas = getColor(R.color.white),
        inkStrong = getColor(R.color.burgundy_700),
        accent = getColor(R.color.burgundy_500),
    )

    private data class Theme(val canvas: Int, val inkStrong: Int, val accent: Int)

    companion object {
        private const val TAG = "NeuraMove"
    }
}
