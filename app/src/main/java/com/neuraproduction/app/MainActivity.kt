package com.neuraproduction.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Langkah 2: cangkang aplikasi yang benar-benar bisa di-build dan di-install.
 * Belum ada render 3D. Tujuannya cuma satu: pipeline build (CI -> APK -> HP) hijau.
 * Sekalian menampilkan palet tema supaya warna bisa dicek langsung di HP.
 */
class MainActivity : Activity() {

    private val ramp = listOf(
        R.color.burgundy_900, R.color.burgundy_800, R.color.burgundy_700,
        R.color.burgundy_600, R.color.burgundy_500, R.color.burgundy_400,
        R.color.burgundy_300, R.color.burgundy_200, R.color.burgundy_100,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "Neura Move shell started")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(48, 120, 48, 48)
        }

        root.addView(TextView(this).apply {
            text = "Neura Move"
            textSize = 32f
            setTextColor(getColor(R.color.burgundy_700))
        })

        root.addView(TextView(this).apply {
            text = "pipeline build OK\nberikutnya: SurfaceView + OpenGL ES"
            textSize = 16f
            setTextColor(getColor(R.color.burgundy_500))
            setPadding(0, 16, 0, 40)
        })

        root.addView(TextView(this).apply {
            text = "palet tema (gelap -> terang)"
            textSize = 13f
            setTextColor(getColor(R.color.burgundy_600))
            setPadding(0, 0, 0, 12)
        })

        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 120
            )
        }
        ramp.forEach { res ->
            strip.addView(TextView(this).apply {
                setBackgroundColor(getColor(res))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                gravity = Gravity.CENTER
                textSize = 10f
                setTextColor(Color.WHITE)
                text = resources.getResourceEntryName(res).removePrefix("burgundy_")
            })
        }
        root.addView(strip)

        setContentView(root)
    }

    companion object {
        private const val TAG = "NeuraMove"
    }
}
