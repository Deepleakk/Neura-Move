package com.neuraproduction.app.core

import android.content.Context
import java.io.File

/**
 * Daftar project, disimpan sebagai teks satu baris per project: id|nama|waktu|durasi.
 *
 * Kenapa bukan database: sampai ada model scene yang nyata, satu file teks sudah
 * cukup dan bisa dibaca manusia. Database masuk kalau sudah ada relasi yang perlu
 * dijaga, bukan sebelum itu.
 */
data class Project(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val durationMs: Long = DEFAULT_DURATION_MS,
) {

    companion object {
        /** Three seconds until someone drags the timeline: long enough to measure,
         * short enough to wait for while testing. */
        const val DEFAULT_DURATION_MS = 3_000L
    }
}

object ProjectStore {

    private const val FILE = "projects.txt"

    fun load(context: Context): List<Project> {
        val f = File(context.filesDir, FILE)
        if (!f.exists()) return emptyList()
        return runCatching {
            f.readLines().mapNotNull { line ->
                val parts = line.split('|')
                if (parts.size < 3) return@mapNotNull null
                val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                val at = parts[2].toLongOrNull() ?: return@mapNotNull null
                // Files written before the timeline existed have no fourth field.
                val duration = parts.getOrNull(3)?.toLongOrNull() ?: Project.DEFAULT_DURATION_MS
                Project(id, parts[1], at, duration)
            }
        }.getOrDefault(emptyList())
    }

    fun add(context: Context, name: String): Project {
        val project = Project(System.currentTimeMillis(), name, System.currentTimeMillis())
        val f = File(context.filesDir, FILE)
        runCatching {
            f.appendText(project.id.toString() + "|" + project.name + "|" + project.createdAt +
                "|" + project.durationMs + "\n")
        }
        return project
    }

    fun find(context: Context, id: Long): Project? = load(context).firstOrNull { it.id == id }

    /** Rewrites the whole list. Projects are few and the file is tiny, so a targeted
     * edit would be more code for no gain. */
    fun update(context: Context, project: Project) {
        val others = load(context).filterNot { it.id == project.id }
        val all = others + project
        val text = all.joinToString("") { p ->
            p.id.toString() + "|" + p.name + "|" + p.createdAt + "|" + p.durationMs + "\n"
        }
        runCatching { File(context.filesDir, FILE).writeText(text) }
    }

    fun count(context: Context): Int = load(context).size
}
