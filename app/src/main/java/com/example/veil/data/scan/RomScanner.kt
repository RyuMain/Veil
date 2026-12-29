package com.example.veil.data.scan

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

data class ScannedFile(
    val documentUri: String,
    val name: String,
    val size: Long,
    val modified: Long,
    /** Name of the immediate parent folder. */
    val parentName: String,
    /** True when the file is inside a sub-folder of the scanned ROM folder (not directly in it). */
    val inSubfolder: Boolean = false,
) {
    /** Folder- or file-derived name to build the title from (see [TitleCleaner.gameName]). */
    val gameName: String get() = TitleCleaner.gameName(name, parentName.takeIf { inSubfolder })
}

data class ScannedDir(val documentId: String, val name: String)

/**
 * Fast SAF scanner.
 *
 * `DocumentFile.listFiles()` issues one IPC query per property per file, which is painfully slow for
 * thousands of ROMs. Instead we query `DocumentsContract` child URIs directly with a single
 * projection per directory, giving roughly one Binder round-trip per folder.
 */
class RomScanner(private val context: Context) {

    private val projection = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_SIZE,
        Document.COLUMN_LAST_MODIFIED,
    )

    private data class Child(val docId: String, val name: String, val isDir: Boolean, val size: Long, val modified: Long)

    suspend fun scan(
        treeUri: Uri,
        extensions: Set<String>,
        recursive: Boolean,
        ignorePatterns: List<String>,
        maxDepth: Int = 8,
        onProgress: suspend (Int) -> Unit = {},
    ): List<ScannedFile> = withContext(Dispatchers.IO) {
        val exts = extensions.map { it.lowercase().removePrefix(".") }.toSet()
        val ignore = (DEFAULT_IGNORED_DIRS.map { globToRegex(it) } + ignorePatterns.filter { it.isNotBlank() }.map { globToRegex(it) })
        val results = ArrayList<ScannedFile>()
        val rootId = SafPaths.rootDocumentId(treeUri)
        val queue = ArrayDeque<Triple<String, String, Int>>() // docId, name, depth
        queue.add(Triple(rootId, SafPaths.treeName(treeUri), 0))

        while (queue.isNotEmpty()) {
            coroutineContext.ensureActive()
            val (dirId, dirName, depth) = queue.removeFirst()
            // If the root can't be listed (SD card ejected, grant revoked) fail loudly instead of
            // returning an empty list — otherwise sync would treat every game as deleted.
            val children = listChildren(treeUri, dirId)
                ?: if (depth == 0) throw java.io.IOException("Cannot read $treeUri") else continue

            val files = children.filter { !it.isDir && !it.name.startsWith(".") }
            val names = files.map { it.name.lowercase() }.toSet()
            val excluded = multiDiscExclusions(treeUri, files, names)

            for (child in children) {
                if (child.name.startsWith(".")) continue
                if (ignore.any { it.matches(child.name.lowercase()) }) continue
                if (child.isDir) {
                    if (recursive && depth < maxDepth) queue.add(Triple(child.docId, child.name, depth + 1))
                    continue
                }
                val ext = TitleCleaner.extension(child.name)
                if (ext !in exts || ext in NEVER_ROMS) continue
                if (child.name.lowercase() in excluded) continue
                results += ScannedFile(
                    documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, child.docId).toString(),
                    name = child.name,
                    size = child.size,
                    modified = child.modified,
                    parentName = dirName,
                    inSubfolder = depth > 0,
                )
            }
            onProgress(results.size)
        }
        results
    }

    /** Lists immediate subdirectories of a tree, used by bulk import to match folders to platforms. */
    suspend fun listSubdirectories(treeUri: Uri): List<ScannedDir> = withContext(Dispatchers.IO) {
        val rootId = SafPaths.rootDocumentId(treeUri)
        listChildren(treeUri, rootId).orEmpty().filter { it.isDir }.map { ScannedDir(it.docId, it.name) }
    }

    /**
     * A URI for a subdirectory that is still covered by the parent's persisted grant.
     *
     * Note: `buildTreeDocumentUri(authority, childId)` would NOT work — URI grants are matched by
     * path-segment prefix, so a new `/tree/<child>` URI is a different grant. A document URI built
     * *using* the parent tree (`/tree/<parent>/document/<child>`) keeps the granted prefix.
     */
    fun childTreeUri(treeUri: Uri, documentId: String): Uri =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)

    private fun listChildren(treeUri: Uri, parentDocId: String): List<Child>? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val out = ArrayList<Child>()
        return runCatching {
            val cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
                ?: return null
            cursor.use { c ->
                val idCol = c.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
                val nameCol = c.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
                val mimeCol = c.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
                val sizeCol = c.getColumnIndex(Document.COLUMN_SIZE)
                val modCol = c.getColumnIndex(Document.COLUMN_LAST_MODIFIED)
                while (c.moveToNext()) {
                    out += Child(
                        docId = c.getString(idCol),
                        name = c.getString(nameCol) ?: continue,
                        isDir = c.getString(mimeCol) == Document.MIME_TYPE_DIR,
                        size = if (sizeCol >= 0 && !c.isNull(sizeCol)) c.getLong(sizeCol) else 0L,
                        modified = if (modCol >= 0 && !c.isNull(modCol)) c.getLong(modCol) else 0L,
                    )
                }
            }
            out
        }.getOrNull()
    }

    /**
     * Multi-disc / multi-track hygiene so each game shows up once:
     *  - files referenced by an `.m3u` playlist are hidden (the playlist is the game)
     *  - `.bin` tracks are hidden when a `.cue` or `.gdi` exists in the same folder
     */
    private fun multiDiscExclusions(treeUri: Uri, files: List<Child>, names: Set<String>): Set<String> {
        val excluded = HashSet<String>()
        files.filter { it.name.endsWith(".m3u", ignoreCase = true) }.forEach { m3u ->
            val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, m3u.docId)
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.useLines { lines ->
                    lines.map { it.trim() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }
                        .forEach { excluded += it.substringAfterLast('/').substringAfterLast('\\').lowercase() }
                }
            }
        }
        val hasSheet = names.any { it.endsWith(".cue") || it.endsWith(".gdi") }
        if (hasSheet) names.filter { it.endsWith(".bin") || it.endsWith(".raw") }.forEach { excluded += it }
        return excluded
    }

    companion object {
        val DEFAULT_IGNORED_DIRS = listOf(
            "bios", "saves", "save", "states", "savestates", "screenshots", "media", "images", "videos",
            "manuals", "cheats", "system", "_ignore", "downloaded_images", "thumbnails", "covers",
        )
        /** Extensions that are never games even if a platform lists a broad extension. */
        val NEVER_ROMS = setOf("sav", "srm", "state", "cfg", "txt", "nfo", "jpg", "jpeg", "png", "xml", "dat", "db", "ini", "log", "mcr")

        fun globToRegex(glob: String): Regex {
            val sb = StringBuilder()
            for (ch in glob.lowercase().trim()) {
                when (ch) {
                    '*' -> sb.append(".*")
                    '?' -> sb.append('.')
                    else -> sb.append(Regex.escape(ch.toString()))
                }
            }
            return Regex(sb.toString())
        }
    }
}
