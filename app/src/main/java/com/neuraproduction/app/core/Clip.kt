package com.neuraproduction.app.core

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * A piece of footage in a project.
 *
 * Why the duration and the size are stored and not read again every time: the timeline
 * length, the picture shape, and the export size all come from them, and reading a
 * container on every redraw would make the editor stutter for facts that never change.
 */
data class Clip(
    val projectId: Long,
    val uri: String,
    val name: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
) {

    fun toLine(): String = listOf(
        projectId.toString(), uri, name, durationMs.toString(), width.toString(), height.toString()
    ).joinToString(SEPARATOR)

    companion object {
        private const val FILE = "clips.txt"
        private const val SEPARATOR = "|"

        /** One clip per project for now: the timeline has a single track. */
        fun load(context: Context, projectId: Long): Clip? = all(context).firstOrNull {
            it.projectId == projectId
        }

        fun save(context: Context, clip: Clip) {
            val others = all(context).filterNot { it.projectId == clip.projectId }
            val text = (others + clip).joinToString("") { it.toLine() + "\n" }
            runCatching { File(context.filesDir, FILE).writeText(text) }
        }

        fun remove(context: Context, projectId: Long) {
            val text = all(context).filterNot { it.projectId == projectId }
                .joinToString("") { it.toLine() + "\n" }
            runCatching { File(context.filesDir, FILE).writeText(text) }
        }

        fun all(context: Context): List<Clip> {
            val f = File(context.filesDir, FILE)
            if (!f.exists()) return emptyList()
            return runCatching {
                f.readLines().mapNotNull { fromLine(it) }
            }.getOrDefault(emptyList())
        }

        fun fromLine(line: String): Clip? {
            val parts = line.split(SEPARATOR)
            if (parts.size != 6) return null
            return runCatching {
                Clip(
                    projectId = parts[0].toLong(),
                    uri = parts[1],
                    name = parts[2],
                    durationMs = parts[3].toLong(),
                    width = parts[4].toInt(),
                    height = parts[5].toInt(),
                )
            }.getOrNull()
        }

        /** A clip drawn on a track needs a name short enough not to eat the row. */
        fun shortName(clip: Clip): String = if (clip.name.length <= 22) {
            clip.name
        } else {
            clip.name.take(19) + "..."
        }

        fun uri(clip: Clip): Uri = Uri.parse(clip.uri)
    }
}
