package com.neuraproduction.app.core

import android.content.Context

/**
 * Penanda bahwa setup awal sudah pernah dijalankan.
 *
 * Tanpa ini, layar greeting dan evaluasi muncul setiap kali aplikasi dibuka, dan itu
 * salah: greeting adalah penjelasan sekali, bukan gerbang harian.
 */
object SetupState {

    private const val PREFS = "setup"
    private const val KEY_DONE = "done"

    fun isDone(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DONE, false)

    fun markDone(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_DONE, true)
            .apply()
    }
}
