package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.neuraproduction.app.core.CrashLog
import com.neuraproduction.app.core.SetupState
import com.neuraproduction.app.ui.appVersion
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.hint
import com.neuraproduction.app.ui.ctaBox
import com.neuraproduction.app.ui.masthead
import com.neuraproduction.app.ui.sectionMark
import com.neuraproduction.app.ui.body

/**
 * First screen. What the app is, and one action.
 *
 * Why the name sits in the folio instead of being the headline: the headline is the
 * sentence about the product, and a title page that repeats the name in two sizes
 * says nothing about which line to read first.
 *
 * Why the action sits at the bottom: on a phone the bottom of the screen is where a
 * thumb reaches, and this is the only thing to press.
 */
class GreetingActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.screen("Greeting")

        // Setup runs once. After that the app opens on home.
        if (SetupState.isDone(this)) {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
        }
        root.addView(
            masthead(
                kicker = getString(R.string.app_name) + " / v" + appVersion(),
                statement = getString(R.string.greeting_title),
                deck = getString(R.string.greeting_deck),
            )
        )

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(18), dp(24), dp(24))
        }

        // Three steps that are real: the app measures the device, the numbers are the
        // user's to set, and the frames go straight into the hardware encoder. This is
        // what the empty middle of the page was missing.
        page.addView(sectionMark("01", getString(R.string.step_measure)))
        page.addView(body(getString(R.string.step_measure_line)))
        page.addView(sectionMark("02", getString(R.string.step_set)))
        page.addView(body(getString(R.string.step_set_line)))
        page.addView(sectionMark("03", getString(R.string.step_export)))
        page.addView(body(getString(R.string.step_export_line)))

        page.addView(View(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        page.addView(hint(getString(R.string.greeting_note)))

        // The action is a box, not a stock button: there is room to say what pressing it
        // does, and it gives the page a second block to look at under the colour field.
        page.addView(
            ctaBox(
                title = getString(R.string.greeting_continue),
                line = getString(R.string.greeting_cta_line),
            ) { startActivity(Intent(this, EvaluateActivity::class.java)) },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        )

        root.addView(page, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }
}