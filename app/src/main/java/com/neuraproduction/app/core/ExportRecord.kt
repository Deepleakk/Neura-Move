package com.neuraproduction.app.core

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The last file this app actually wrote from a project.
 *
 * Why it is stored: the home screen needs one true fact about what happened last, and
 * "last export" is the only one the app can prove. Reaching into the folder and listing
 * files would also pick up test files and anything a person copied there.
 */
data class ExportRecord(
    val path: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val atMillis: Long,
) {

    fun toLine(): String = listOf(path, sizeBytes.toString(), durationMs.toString(), atMillis.toString())
        .joinToString(SEPARATOR)

    companion object {
        private const val FILE = "last-export.txt"
        private const val SEPARATOR = "|"

        fun save(context: Context, record: ExportRecord) {
            runCatching { File(context.filesDir, FILE).writeText(record.toLine()) }
        }

        fun cached(context: Context): ExportRecord? = runCatching {
            val f = File(context.filesDir, FILE)
            if (!f.exists()) return@runCatching null
            fromLine(f.readText())
        }.getOrNull()

        fun clear(context: Context) {
            runCatching { File(context.filesDir, FILE).delete() }
        }

        fun fromLine(text: String): ExportRecord? {
            val parts = text.trim().split(SEPARATOR)
            if (parts.size != 4) return null
            return runCatching {
                ExportRecord(
                    path = parts[0],
                    sizeBytes = parts[1].toLong(),
                    durationMs = parts[2].toLong(),
                    atMillis = parts[3].toLong(),
                )
            }.getOrNull()
        }

        fun sizeMb(bytes: Long): String =
            String.format(Locale.US, "%.1f", bytes / 1_048_576.0)

        fun whenText(atMillis: Long): String =
            SimpleDateFormat("d MMM HH:mm", Locale.US).format(Date(atMillis))
    }
}
