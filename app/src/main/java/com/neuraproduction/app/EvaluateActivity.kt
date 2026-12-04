package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.DeviceProbe
import com.neuraproduction.app.core.SetupState

/**
 * Evaluation step: read what the device reports, show it, then let the user move on.
 *
 * Why it is its own screen: it is a process with a real result, and a splash screen
 * with a spinner would hide which part failed.
 */
class EvaluateActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var summary: TextView
    private lateinit var report: TextView
    private lateinit var open: Button
    private lateinit var retry: Button
    private lateinit var speed: Button
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.white))
            setPadding(dp(24), dp(48), dp(24), dp(20))
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.evaluate_title)
            textSize = 22f
            setTextColor(getColor(R.color.burgundy_700))
        })

        status = TextView(this).apply {
            textSize = 14f
            setTextColor(getColor(R.color.burgundy_500))
            setPadding(0, dp(6), 0, dp(10))
        }
        root.addView(status)

        summary = TextView(this).apply {
            textSize = 15f
            setTextColor(getColor(R.color.ink))
            setPadding(0, 0, 0, dp(12))
        }
        root.addView(summary)

        root.addView(TextView(this).apply {
            text = getString(R.string.evaluate_note)
            textSize = 12f
            setTextColor(getColor(R.color.burgundy_600))
            setPadding(0, 0, 0, dp(16))
        })

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        open = Button(this).apply {
            text = getString(R.string.evaluate_continue)
            isEnabled = false
            setOnClickListener {
                SetupState.markDone(this@EvaluateActivity)
                startActivity(Intent(this@EvaluateActivity, HomeActivity::class.java))
                finish()
            }
        }
        actions.addView(open)
        retry = Button(this).apply {
            text = getString(R.string.evaluate_retry)
            setOnClickListener { startProbe() }
        }
        actions.addView(retry)
        root.addView(actions)

        // Its own row: three buttons side by side do not fit a phone width, and a
        // squashed tap target is worse than an extra line.
        speed = Button(this).apply {
            text = getString(R.string.speed_open)
            isEnabled = false
            setOnClickListener {
                startActivity(Intent(this@EvaluateActivity, StressTestActivity::class.java))
            }
        }
        root.addView(speed)

        report = TextView(this).apply {
            textSize = 12f
            setTextColor(getColor(R.color.ink))
            setPadding(0, dp(16), 0, 0)
        }
        root.addView(ScrollView(this).apply { addView(report) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
        startProbe()
    }

    private fun startProbe() {
        if (running) return
        running = true
        setState(State.LOADING, getString(R.string.profile_running))

        Thread {
            val profile = runCatching { DeviceProbe.run(this) }
                .getOrElse { DeviceProfile(emptyList(), emptyList(), emptyList(), null, it.message ?: "failed") }
            runOnUiThread {
                running = false
                val plan = profile.plan
                if (plan == null) {
                    setState(
                        State.ERROR,
                        getString(R.string.state_failed) + ": " + (profile.failure ?: "") + "\n\n" + profile.toReport()
                    )
                } else {
                    summary.text = getString(
                        R.string.evaluate_plan, plan.codecName, plan.width, plan.height,
                        plan.frameRate, plan.bitrate / 1_000_000
                    )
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
        open.isEnabled = state == State.DONE
        retry.isEnabled = state != State.LOADING
        speed.isEnabled = state == State.DONE
    }

    private enum class State { LOADING, DONE, ERROR }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
