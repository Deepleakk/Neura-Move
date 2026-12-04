package com.neuraproduction.app.core

import android.content.Context

/**
 * Pilihan export milik user.
 *
 * Kenapa tidak ada mode "paksa" lagi: memaksa menyiratkan aplikasi memegang rem, dan
 * itu keliru. User yang memutuskan berapa fps dan berapa bitrate, aplikasi cuma
 * menunjukkan apa yang dilaporkan perangkat di sebelah slider-nya. Angka yang di luar
 * kemampuan encoder akan ditolak saat export dimulai, dan speed test memperlihatkan
 * apa yang terjadi sebelum satu project pun di-export.
 */
data class ExportSettings(
    val fps: Int,
    val bitrate: Int,
) {

    fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_FPS, fps)
            .putInt(KEY_BITRATE, bitrate)
            .apply()
    }

    companion object {
        private const val PREFS = "export-settings"
        private const val KEY_FPS = "fps"
        private const val KEY_BITRATE = "bitrate"

        const val DEFAULT_FPS = 30
        const val DEFAULT_BITRATE = 12_000_000

        fun load(context: Context, plan: ExportPlan?): ExportSettings {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return ExportSettings(
                fps = p.getInt(KEY_FPS, plan?.frameRate ?: DEFAULT_FPS),
                bitrate = p.getInt(KEY_BITRATE, plan?.bitrate ?: DEFAULT_BITRATE),
            )
        }

        /** What the device reports, ready to be used as a starting point again. */
        fun reported(plan: ExportPlan): ExportSettings =
            ExportSettings(fps = plan.frameRate, bitrate = plan.bitrate)
    }
}
