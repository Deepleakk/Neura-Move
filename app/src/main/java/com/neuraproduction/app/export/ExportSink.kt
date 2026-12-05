package com.neuraproduction.app.export

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Where exported video goes.
 *
 * Why the media folder and not the app's own files: from Android 11 on, Android/data is
 * closed to file managers, so a file written there could not be opened or sent by the
 * person who made it. Android/media/<package> needs no permission and stays visible.
 */
object ExportSink {

    private const val DIR = "exports"

    fun file(context: Context, prefix: String): File {
        val base = context.getExternalMediaDirs()?.firstOrNull() ?: context.filesDir
        val dir = File(base, DIR)
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        return File(dir, prefix + "-" + stamp + ".mp4")
    }

    fun sizeMb(bytes: Long): String = String.format(Locale.US, "%.1f", bytes / 1_048_576.0)
}
