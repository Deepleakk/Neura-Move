package com.neuraproduction.app

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.DeviceProbe

/**
 * Device profile: a diagnostic screen that explains which codec was chosen and why.
 *
 * Why its own screen instead of a panel on the canvas: the canvas is the work area,
 * and diagnostics must not take space from it.
 * Why the re-run button exists: the result can change after a system update, and a
 * button without a function is forbidden, so this one really re-runs the probe.
 */
class DeviceProfileActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var report: TextView
    private lateinit var rerun: Button
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.white))
            setPadding(dp(24), dp(18), dp(24), dp(18))
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.profile_title)
            textSize = 20f
            setTextColor(getColor(R.color.burgundy_700))
        })

        status = TextView(this).apply {
            textSize = 14f
            setTextColor(getColor(R.color.burgundy_500))
            setPadding(0, dp(6), 0, dp(14))
        }
        root.addView(status)

        rerun = Button(this).apply {
            text = getString(R.string.probe_again)
            setOnClickListener { startProbe() }
        }
        root.addView(rerun, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        report = TextView(this).apply {
            textSize = 12f
            setTextColor(getColor(R.color.ink))
            setPadding(0, dp(16), 0, dp(16))
        }
        root.addView(ScrollView(this).apply {
            addView(report)
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        setContentView(root)

        val cached = DeviceProfile.cachedReport(this)
        if (cached != null) {
            setState(State.DONE, cached)
        } else {
            startProbe()
        }
    }

    private fun startProbe() {
        if (running) return
        running = true
        setState(State.LOADING, getString(R.string.profile_running))

        Thread {
            val profile = runCatching { DeviceProbe.run(this) }
                .getOrElse { DeviceProfile(emptyList(), emptyList(), null, it.message ?: "failed") }
            runOnUiThread {
                running = false
                if (profile.plan == null && profile.failure != null) {
                    setState(
                        State.ERROR,
                        getString(R.string.state_failed) + ": " + profile.failure + "\n\n" + profile.toReport()
                    )
                } else {
                    setState(State.DONE, profile.toReport())
                }
            }
        }.start()
    }

    private fun setState(state: State, text: String) {
        status.text = when (state) {
            State.LOADING -> getString(R.string.state_checking)
            State.DONE -> getString(R.string.state_done)
            State.ERROR -> getString(R.string.state_failed)
        }
        report.text = text
        rerun.isEnabled = state != State.LOADING
    }

    private enum class State { LOADING, DONE, ERROR }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
