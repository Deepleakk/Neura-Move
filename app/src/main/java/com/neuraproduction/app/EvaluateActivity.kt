package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.neuraproduction.app.core.CrashLog
import com.neuraproduction.app.core.DeviceProfile
import com.neuraproduction.app.core.DeviceProbe
import com.neuraproduction.app.core.SetupState
import com.neuraproduction.app.ui.Tone
import com.neuraproduction.app.ui.appVersion
import com.neuraproduction.app.ui.body
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.masthead
import com.neuraproduction.app.ui.primaryButton
import com.neuraproduction.app.ui.reportRows
import com.neuraproduction.app.ui.secondaryButton
import com.neuraproduction.app.ui.stateWord

/**
 * The device check. It reads what this phone reports and shows it as rows.
 *
 * Why its own screen rather than a splash with a spinner: the check can fail, and
 * when it does the user needs to see which part failed. A spinner that becomes an
 * error toast hides exactly the information worth having.
 */
class EvaluateActivity : Activity() {

    private lateinit var stateText: TextView
    private lateinit var report: LinearLayout
    private lateinit var open: Button
    private lateinit var retry: Button
    private lateinit var speed: Button
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.screen("Evaluate")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }
        root.addView(
            masthead(
                kicker = getString(R.string.app_name) + " / v" + appVersion(),
                statement = getString(R.string.evaluate_title),
                deck = getString(R.string.evaluate_deck),
            )
        )

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), dp(8))
        }
        stateText = stateWord("", Tone.NEUTRAL)
        page.addView(stateText)

        report = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(report)

        root.addView(
            ScrollView(this).apply { addView(page) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        // Actions stay put while the report scrolls: the report can be long, and an
        // action that scrolls away is an action the user has to hunt for.
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(16))
        }
        speed = secondaryButton(getString(R.string.speed_open)) {
            startActivity(Intent(this, StressTestActivity::class.java))
        }
        actions.addView(speed)

        val pair = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        retry = secondaryButton(getString(R.string.evaluate_retry)) { startProbe() }
        open = primaryButton(getString(R.string.evaluate_continue)) {
            SetupState.markDone(this)
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }
        pair.addView(retry, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        pair.addView(
            open,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { leftMargin = dp(10) }
        )
        actions.addView(
            pair,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        )

        root.addView(actions)
        setContentView(root)

        startProbe()
    }

    private fun startProbe() {
        if (running) return
        running = true
        setState(Tone.NEUTRAL, getString(R.string.state_checking))
        retry.isEnabled = false
        speed.isEnabled = false
        open.isEnabled = false
        report.removeAllViews()
        report.addView(body(getString(R.string.profile_running)))

        Thread {
            val profile = runCatching { DeviceProbe.run(this) }
                .getOrElse {
                    DeviceProfile(emptyList(), emptyList(), emptyList(), null, it.message ?: "failed")
                }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                running = false
                report.removeAllViews()
                report.addView(reportRows(profile))
                if (profile.plan == null) {
                    setState(Tone.BAD, getString(R.string.state_failed))
                    open.isEnabled = false
                    speed.isEnabled = false
                } else {
                    setState(Tone.GOOD, getString(R.string.state_done))
                    open.isEnabled = true
                    speed.isEnabled = true
                }
                retry.isEnabled = true
            }
        }.start()
    }

    private fun setState(tone: Tone, text: String) {
        stateText.text = text
        stateText.setTextColor(
            getColor(
                when (tone) {
                    Tone.NEUTRAL -> R.color.ink_soft
                    Tone.GOOD -> R.color.signal
                    Tone.BAD -> R.color.danger
                }
            )
        )
    }
}