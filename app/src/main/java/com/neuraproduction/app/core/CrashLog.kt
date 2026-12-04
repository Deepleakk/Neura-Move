package com.neuraproduction.app.core

import android.app.Application
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes a crash to a file a person can actually find.
 *
 * Why this exists: the first real crash of this app cost a day of guessing because
 * the phone had no way to hand over a stack trace. A log file that survives the crash
 * is not a nice extra, it is the only feedback channel this project has.
 *
 * Why the media folder: from Android 11 on, Android/data is closed to file managers,
 * so a crash written there could not be sent anywhere. Android/media/<package> needs
 * no permission and stays visible, with the app's own folders as fallbacks.
 */
object CrashLog {

    private const val DIR_NAME = "NeuraMove"

    /** Which screen was on top. Set by every activity, because a stack trace without
     * that context still leaves the reader guessing where the person was. */
    @Volatile
    private var screen = "unknown"

    fun screen(name: String) {
        screen = name
    }

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(app, thread, error) }
            // Whatever was installed before still runs: this observes, it does not
            // replace the platform's own handling.
            previous?.uncaughtException(thread, error)
        }
    }

    fun latest(app: Application): File? = crashFiles(app).maxByOrNull { it.lastModified() }

    fun summary(app: Application): String? {
        val file = latest(app) ?: return null
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        // The header plus the exception line is enough to see what happened; the whole
        // trace is in the file for the person who wants it.
        val lines = text.lines()
        val head = lines.takeWhile { it.isNotBlank() }
        val first = lines.drop(head.size).dropWhile { it.isBlank() }.take(6)
        return (head + first).joinToString("\n")
    }

    private fun write(app: Application, thread: Thread, error: Throwable) {
        val trace = StringWriter().also { sw ->
            PrintWriter(sw).use { error.printStackTrace(it) }
        }.toString()

        val text = buildString {
            append("NEURA MOVE CRASH\n")
            append("time    : ").append(timestamp()).append('\n')
            append("version : ").append(version(app)).append('\n')
            append("screen  : ").append(screen).append('\n')
            append("thread  : ").append(thread.name).append('\n')
            append("device  : ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            append(", Android ").append(Build.VERSION.RELEASE)
            append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
            append("abi     : ").append(Build.SUPPORTED_ABIS.joinToString(", ")).append('\n')
            append('\n').append(trace)
        }

        val name = "crash-" + System.currentTimeMillis() + ".txt"
        for (dir in folders(app)) {
            val file = File(dir, name)
            val written = runCatching {
                dir.mkdirs()
                file.writeText(text)
                file.exists()
            }.getOrDefault(false)
            if (written) return
        }
    }

    private fun folders(app: Application): List<File> {
        val out = ArrayList<File>(3)
        app.getExternalMediaDirs()?.firstOrNull()?.let { out.add(File(it, DIR_NAME)) }
        app.getExternalFilesDir(null)?.let { out.add(it) }
        out.add(app.filesDir)
        return out
    }

    private fun crashFiles(app: Application): List<File> =
        folders(app).flatMap { dir ->
            runCatching { dir.listFiles { f -> f.name.startsWith("crash-") }?.toList().orEmpty() }
                .getOrDefault(emptyList())
        }

    private fun version(app: Application): String = runCatching {
        app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
    }.getOrDefault("?")

    private fun timestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
}
