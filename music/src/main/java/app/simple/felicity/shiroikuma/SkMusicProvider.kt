package app.simple.felicity.shiroikuma

import android.database.Cursor
import android.database.MatrixCursor
import android.media.MediaScannerConnection
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import app.simple.felicity.manager.SharedPreferences
import app.simple.felicity.preferences.SkMusicTrees
import java.io.File
import java.io.FileNotFoundException

/**
 * Fork (白い熊 音楽): the music directories that were chosen in the app's own file dialog, in the form in which the library
 * reads every directory - as a tree of documents. The ids are those of Android's own storage provider, see [SkMusicTrees].
 *
 * It shows nothing beyond those directories, and no storage in Android's picker ([queryRoots] is empty). Other apps
 * reach a file only where the app hands them one, as when a song is shared.
 */
class SkMusicProvider : DocumentsProvider() {

    override fun onCreate(): Boolean = true

    /** The file of a document, as long as it lies in one of the directories of the library. */
    private fun fileOf(id: String): File {
        context?.let { SharedPreferences.init(it) }
        val path = SkMusicTrees.pathOf(id)
        if (path == null || SkMusicTrees.recordedOwn().none { t -> SkMusicTrees.treeIdOf(t)?.let { SkMusicTrees.covers(it, id) } == true })
            throw FileNotFoundException("Not in a music directory: $id")
        return File(path)
    }

    private fun existing(id: String): File = fileOf(id).also { if (!it.exists()) throw FileNotFoundException("Gone: $id") }

    private fun child(parent: String, name: String): String = if (parent.endsWith(":")) parent + name else "$parent/$name"

    private fun typeOf(file: File): String =
        if (file.isDirectory) Document.MIME_TYPE_DIR
        else MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"

    private fun add(to: MatrixCursor, id: String, file: File) {
        val directory = file.isDirectory
        to.newRow()
            .add(Document.COLUMN_DOCUMENT_ID, id)
            .add(Document.COLUMN_DISPLAY_NAME, file.name)
            .add(Document.COLUMN_MIME_TYPE, typeOf(file))
            .add(Document.COLUMN_SIZE, if (directory) 0L else file.length())
            .add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            .add(Document.COLUMN_FLAGS, when {
                !file.canWrite() -> 0
                directory -> Document.FLAG_DIR_SUPPORTS_CREATE or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
                else -> Document.FLAG_SUPPORTS_WRITE or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
            })
    }

    override fun queryRoots(projection: Array<String>?): Cursor = MatrixCursor(projection ?: arrayOf(Root.COLUMN_ROOT_ID))

    override fun queryDocument(documentId: String, projection: Array<String>?): Cursor =
        MatrixCursor(projection ?: COLUMNS).also { add(it, documentId, existing(documentId)) }

    override fun queryChildDocuments(parentDocumentId: String, projection: Array<String>?, sortOrder: String?): Cursor {
        // what cannot be listed is an error, never an empty directory
        val files = existing(parentDocumentId).listFiles() ?: throw FileNotFoundException("Cannot be read: $parentDocumentId")
        return MatrixCursor(projection ?: COLUMNS, files.size).also { c -> files.forEach { add(c, child(parentDocumentId, it.name), it) } }
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean =
        SkMusicTrees.pathOf(documentId) != null && SkMusicTrees.covers(parentDocumentId, documentId)

    override fun getDocumentType(documentId: String): String = typeOf(existing(documentId))

    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        val file = existing(documentId)
        val bits = ParcelFileDescriptor.parseMode(mode)
        if (bits == ParcelFileDescriptor.MODE_READ_ONLY) return ParcelFileDescriptor.open(file, bits)
        // written to: the phone's media list reads the file again when it is closed
        return ParcelFileDescriptor.open(file, bits, Handler(Looper.getMainLooper())) { announce(file) }
    }

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        val parent = existing(parentDocumentId)
        if (displayName.isEmpty() || '/' in displayName || displayName == "." || displayName == "..") throw FileNotFoundException("Not a name: $displayName")
        var file = File(parent, displayName)
        var n = 0
        while (file.exists()) {
            val ending = displayName.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
            file = File(parent, displayName.removeSuffix(ending) + " (${++n})" + ending)
        }
        val made = if (mimeType == Document.MIME_TYPE_DIR) file.mkdir() else runCatching { file.createNewFile() }.getOrDefault(false)
        if (!made) throw FileNotFoundException("Cannot be made: $file")
        return child(parentDocumentId, file.name)
    }

    override fun renameDocument(documentId: String, displayName: String): String {
        val file = existing(documentId)
        if (displayName.isEmpty() || '/' in displayName || displayName == "." || displayName == "..") throw FileNotFoundException("Not a name: $displayName")
        val to = File(file.parentFile, displayName)
        val id = SkMusicTrees.idOf(to.path)
        if (id == null || to.exists() || !file.renameTo(to)) throw FileNotFoundException("Cannot be renamed: $documentId")
        announce(file)
        announce(to)
        return id
    }

    override fun deleteDocument(documentId: String) {
        val file = existing(documentId)
        if (SkMusicTrees.recordedOwn().any { SkMusicTrees.treeIdOf(it) == documentId }) throw FileNotFoundException("A music directory itself: $documentId")
        // a directory goes only when it is empty
        if (!file.delete()) throw FileNotFoundException("Cannot be deleted: $documentId")
        announce(file)
    }

    private fun announce(file: File) {
        MediaScannerConnection.scanFile(context ?: return, arrayOf(file.path), null, null)
    }

    private companion object {
        val COLUMNS = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
                              Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS)
    }
}
