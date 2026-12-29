package com.example.veil.data.scan

import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract

/**
 * Helpers to translate Storage Access Framework URIs into something humans (and stubborn
 * emulators) understand.
 *
 * Many emulators accept `content://` URIs and Veil prefers those because they work under scoped
 * storage. Some (RetroArch, DraStic, older melonDS) only accept raw file paths. For URIs from the
 * built-in External Storage provider the document id encodes the volume and relative path
 * (`primary:Roms/snes/Game.sfc` or `1A2B-3C4D:Roms/…`), so we can rebuild a `/storage/…` path.
 * The target app still needs its own storage permission to open that path.
 */
object SafPaths {
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    fun toFilePath(uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme == "file") return uri.path
        if (uri.authority != EXTERNAL_STORAGE_AUTHORITY) return null
        val docId = runCatching { rootDocumentId(uri) }.getOrNull() ?: return null
        return docIdToPath(docId)
    }

    fun docIdToPath(docId: String): String? {
        if (docId.startsWith("raw:")) return docId.removePrefix("raw:")
        val volume = docId.substringBefore(':', missingDelimiterValue = "")
        val relative = docId.substringAfter(':', missingDelimiterValue = "")
        if (volume.isEmpty()) return null
        @Suppress("DEPRECATION")
        val root = if (volume.equals("primary", ignoreCase = true)) {
            Environment.getExternalStorageDirectory().absolutePath
        } else {
            "/storage/$volume"
        }
        return if (relative.isEmpty()) root else "$root/$relative"
    }

    /**
     * The document id a scan should start from. Folders are either plain tree URIs
     * (`/tree/<id>`) or sub-folders addressed through a parent grant (`/tree/<parent>/document/<id>`).
     */
    fun rootDocumentId(uri: Uri): String = when {
        isTreeDocument(uri) -> DocumentsContract.getDocumentId(uri)
        uri.pathSegments.firstOrNull() == "document" -> DocumentsContract.getDocumentId(uri)
        else -> DocumentsContract.getTreeDocumentId(uri)
    }

    private fun isTreeDocument(uri: Uri): Boolean {
        val segments = uri.pathSegments
        return segments.size >= 4 && segments[0] == "tree" && segments[2] == "document"
    }

    /** "Internal storage › Roms › snes" style label for a tree. */
    fun describeTree(treeUri: Uri): String {
        val docId = runCatching { rootDocumentId(treeUri) }.getOrNull()
            ?: return treeUri.lastPathSegment.orEmpty()
        val volume = docId.substringBefore(':')
        val relative = docId.substringAfter(':', "")
        val volumeLabel = if (volume.equals("primary", true)) "Internal storage" else "SD card ($volume)"
        return if (relative.isEmpty()) volumeLabel else "$volumeLabel › ${relative.replace("/", " › ")}"
    }

    fun treeName(treeUri: Uri): String {
        val docId = runCatching { rootDocumentId(treeUri) }.getOrNull() ?: return ""
        return docId.substringAfter(':', "").substringAfterLast('/')
    }

    fun parentPath(path: String?): String? = path?.substringBeforeLast('/', "")?.ifEmpty { null }
}
