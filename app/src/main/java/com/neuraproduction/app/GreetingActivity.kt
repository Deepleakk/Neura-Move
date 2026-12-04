package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.neuraproduction.app.core.SetupState
import com.neuraproduction.app.ui.body
import com.neuraproduction.app.ui.dp
import com.neuraproduction.app.ui.hint
import com.neuraproduction.app.ui.primaryButton
import com.neuraproduction.app.ui.rule
import com.neuraproduction.app.ui.screenTitle
import com.neuraproduction.app.ui.sectionLabel

/**
 * First screen. What the app is, and one action.
 *
 * Why the app name is a small label and not a heading: the name identifies the
 * instrument, the sentence under it is the heading. Two headings of equal weight
 * would say nothing about which one to read first.
 *
 * Why the action sits at the bottom: on a phone the bottom of the screen is where
 * a thumb reaches, and this is the only thing to press.
 */
class GreetingActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Setup runs once. After that the app opens on home.
        if (SetupState.isDone(this)) {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.paper))
            setPadding(dp(24), dp(64), dp(24), dp(24))
        }

        root.addView(sectionLabel(getString(R.string.app_name)))
        root.addView(rule())

        root.addView(screenTitle(getString(R.string.greeting_title)), topMargin(dp(28)))
        root.addView(body(getString(R.string.greeting_body)))

        // Space between the statement and the action, so the screen reads as one
        // page instead of a stack at the top with an empty bottom.
        root.addView(View(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        root.addView(rule())
        root.addView(hint(getString(R.string.greeting_note)))
        root.addView(
            primaryButton(getString(R.string.greeting_continue)) {
                startActivity(Intent(this, EvaluateActivity::class.java))
            },
            topMargin(dp(14))
        )

        setContentView(root)
    }

    private fun topMargin(value: Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = value }
}
