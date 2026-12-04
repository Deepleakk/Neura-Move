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
 * Profil perangkat: layar diagnostik yang menjelaskan codec mana yang dipilih dan mengapa.
 *
 * Kenapa layar terpisah dan bukan panel di canvas: canvas adalah area kerja, dan
 * informasi diagnostik tidak boleh ikut memakan ruangnya.
 * Kenapa tombol probe ulang ada: hasil probe bisa berubah (update sistem, thermal,
 * codec baru dari vendor). Tombol tanpa fungsi dilarang, jadi tombol ini benar-benar
 * menjalankan ulang probe.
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
            text = "Profil perangkat"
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
            text = "Probe ulang"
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
        setState(State.LOADING, "Memeriksa codec dan kemampuan perangkat...")

        Thread {
            val profile = runCatching { DeviceProbe.run(this) }
                .getOrElse { DeviceProfile(emptyList(), emptyList(), null, it.message ?: "gagal") }
            runOnUiThread {
                running = false
                if (profile.plan == null && profile.failure != null) {
                    setState(State.ERROR, "Gagal: " + profile.failure + "\n\n" + profile.toReport())
                } else {
                    setState(State.DONE, profile.toReport())
                }
            }
        }.start()
    }

    private fun setState(state: State, text: String) {
        status.text = when (state) {
            State.LOADING -> "Memeriksa..."
            State.DONE -> "Selesai"
            State.ERROR -> "Gagal"
        }
        report.text = text
        rerun.isEnabled = state != State.LOADING
    }

    private enum class State { LOADING, DONE, ERROR }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
