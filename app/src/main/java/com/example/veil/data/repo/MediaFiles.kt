package com.example.veil.data.repo

import android.content.Context
import android.net.Uri
import com.example.veil.domain.model.ArtType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/**
 * Owns locally stored artwork. Scraped and user-picked images are copied into app-private storage
 * (`files/media/<gameId>/<type>.<ext>`) so they survive cache eviction, work offline, and never
 * leak scraper credentials embedded in remote URLs.
 */
class MediaFiles(private val context: Context) {
    private val root: File get() = File(context.filesDir, "media").apply { mkdirs() }

    fun dirFor(gameId: Long) = File(root, gameId.toString()).apply { mkdirs() }

    suspend fun save(gameId: Long, type: ArtType, ext: String, input: InputStream): String =
        withContext(Dispatchers.IO) {
            val dir = dirFor(gameId)
            // Remove stale files of the same type with a different extension.
            dir.listFiles { f -> f.nameWithoutExtension == type.name.lowercase() }?.forEach { it.delete() }
            // Unique-ish name busts Coil's cache when art is replaced.
            val file = File(dir, "${type.name.lowercase()}.${ext.ifBlank { "img" }}")
            val tmp = File(dir, "${file.name}.tmp")
            tmp.outputStream().use { out -> input.copyTo(out) }
            tmp.renameTo(file)
            file.absolutePath + "?v=" + System.currentTimeMillis()
        }

    suspend fun importFromUri(gameId: Long, type: ArtType, uri: Uri): String? = withContext(Dispatchers.IO) {
        val mime = context.contentResolver.getType(uri).orEmpty()
        val ext = when {
            "png" in mime -> "png"
            "webp" in mime -> "webp"
            "gif" in mime -> "gif"
            else -> "jpg"
        }
        context.contentResolver.openInputStream(uri)?.use { save(gameId, type, ext, it) }
    }

    fun delete(path: String?) {
        val p = path?.substringBefore("?v=") ?: return
        if (p.startsWith(root.absolutePath)) File(p).delete()
    }

    fun deleteAll(gameId: Long) {
        File(root, gameId.toString()).deleteRecursively()
    }

    companion object {
        /** Converts a stored art reference into something Coil can load. */
        fun model(path: String?): Any? = when {
            path == null -> null
            path.startsWith("/") -> File(path.substringBefore("?v="))
            else -> path
        }

    }
}
