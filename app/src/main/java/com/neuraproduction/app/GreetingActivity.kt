package com.neuraproduction.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.neuraproduction.app.core.SetupState

/**
 * First screen. One sentence about what the app is, one action.
 *
 * Why not a feature list: this is a tool, not a landing page, so no section exists
 * only because a template has one.
 */
class GreetingActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Setup hanya sekali. Setelah itu langsung ke home.
        if (SetupState.isDone(this)) {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.white))
            setPadding(dp(28), dp(96), dp(28), dp(28))
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 30f
            setTextColor(getColor(R.color.burgundy_700))
        })

        root.addView(TextView(this).apply {
            text = getString(R.string.greeting_body)
            textSize = 15f
            setTextColor(getColor(R.color.ink))
            setPadding(0, dp(14), 0, 0)
        })

        root.addView(TextView(this).apply {
            text = getString(R.string.greeting_note)
            textSize = 13f
            setTextColor(getColor(R.color.burgundy_600))
            setPadding(0, dp(28), 0, 0)
        })

        root.addView(Button(this).apply {
            text = getString(R.string.greeting_continue)
            setOnClickListener {
                startActivity(Intent(this@GreetingActivity, EvaluateActivity::class.java))
            }
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(24) })

        setContentView(root)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
