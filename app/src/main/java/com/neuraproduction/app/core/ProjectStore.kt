package com.neuraproduction.app.core

import android.content.Context
import java.io.File

/**
 * Daftar project, disimpan sebagai teks satu baris per project: id|nama|waktu.
 *
 * Kenapa bukan database: sampai ada model scene yang nyata, satu file teks sudah
 * cukup dan bisa dibaca manusia. Database masuk kalau sudah ada relasi yang perlu
 * dijaga, bukan sebelum itu.
 */
data class Project(val id: Long, val name: String, val createdAt: Long)

object ProjectStore {

    private const val FILE = "projects.txt"

    fun load(context: Context): List<Project> {
        val f = File(context.filesDir, FILE)
        if (!f.exists()) return emptyList()
        return runCatching {
            f.readLines().mapNotNull { line ->
                val parts = line.split('|')
                if (parts.size != 3) return@mapNotNull null
                val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                val at = parts[2].toLongOrNull() ?: return@mapNotNull null
                Project(id, parts[1], at)
            }
        }.getOrDefault(emptyList())
    }

    fun add(context: Context, name: String): Project {
        val project = Project(System.currentTimeMillis(), name, System.currentTimeMillis())
        val f = File(context.filesDir, FILE)
        runCatching { f.appendText(project.id.toString() + "|" + project.name + "|" + project.createdAt + "\n") }
        return project
    }

    fun count(context: Context): Int = load(context).size
}
