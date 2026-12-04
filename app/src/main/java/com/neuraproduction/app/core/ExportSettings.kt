package com.neuraproduction.app.core

import android.content.Context

/**
 * Pilihan export milik user.
 *
 * Kenapa dipisah dari DeviceProfile: profil adalah hasil pengukuran perangkat,
 * sedangkan ini keputusan user. Menggabungkan keduanya membuat probe ulang
 * menimpa pilihan user tanpa izin.
 *
 * force = false berarti aplikasi memakai angka yang dilaporkan perangkat.
 * force = true berarti user memaksa angka sendiri, dan itu risiko user.
 */
data class ExportSettings(
    val force: Boolean,
    val fps: Int,
    val bitrate: Int,
) {

    fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_FORCE, force)
            .putInt(KEY_FPS, fps)
            .putInt(KEY_BITRATE, bitrate)
            .apply()
    }

    companion object {
        private const val PREFS = "export-settings"
        private const val KEY_FORCE = "force"
        private const val KEY_FPS = "fps"
        private const val KEY_BITRATE = "bitrate"

        fun load(context: Context, plan: ExportPlan?): ExportSettings {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val autoFps = plan?.frameRate ?: 30
            val autoBitrate = plan?.bitrate ?: 12_000_000
            return ExportSettings(
                force = p.getBoolean(KEY_FORCE, false),
                fps = p.getInt(KEY_FPS, autoFps),
                bitrate = p.getInt(KEY_BITRATE, autoBitrate),
            )
        }
    }
}
