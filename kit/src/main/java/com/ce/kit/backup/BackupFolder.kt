package com.ce.kit.backup

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** The folder cannot be used any more: it was deleted, or Android took back the permission to write in it. */
class NoFolderException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** The folder the user chose for the automatic copies ([tree], from the system's folder picker: Drive, another cloud or the phone). */
internal class BackupFolder(private val context: Context, private val tree: Uri) {
    data class Entry(val uri: Uri, val name: String)

    /** The folder itself: its name and whether it can be renamed, which a folder of Drive no longer can once it is in the trash. */
    data class Look(val name: String, val renames: Boolean)

    private val resolver: ContentResolver = context.contentResolver
    private val folder: Uri = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

    /** Its files, as far as the provider knows them now (a cloud may still be reading them). */
    fun files(): List<Entry> = reaching {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME)
        val cursor = resolver.query(children, columns, null as Bundle?, null) ?: throw NoFolderException("the folder does not answer")
        cursor.use { c ->
            buildList {
                while (c.moveToNext()) add(Entry(DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)), c.getString(1).orEmpty()))
            }
        }
    }

    /** Copies [file] into the folder as [name]; what was written is read again, and a copy that is not whole does not stay. */
    fun put(file: File, name: String) {
        val made = reaching { DocumentsContract.createDocument(resolver, folder, "application/zip", name) } ?: throw NoFolderException("the folder does not take files")
        try {
            (resolver.openOutputStream(made, "w") ?: throw IOException("the copy could not be opened")).use { out -> file.inputStream().use { it.copyTo(out) } }
            val written = resolver.openInputStream(made)?.use { input -> file.inputStream().buffered().use { same(it, input.buffered()) } }
            if (written == false) throw IOException("what was written is not what was sent")
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, made) }
            throw e
        }
    }

    fun delete(entry: Entry) {
        DocumentsContract.deleteDocument(resolver, entry.uri)
    }

    fun look(): Look = reaching {
        val cursor = resolver.query(folder, arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_FLAGS), null as Bundle?, null)
        cursor?.use { c -> if (c.moveToFirst()) Look(c.getString(0).orEmpty(), c.getInt(1) and Document.FLAG_SUPPORTS_RENAME != 0) else null }
            ?: throw NoFolderException("the folder does not answer")
    }

    /** Whether Android still lets the app write here. */
    fun allowed(): Boolean = resolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission }

    /** Keeps the permission after a restart; false if this place does not give one that lasts. */
    fun keep(): Boolean = runCatching { resolver.takePersistableUriPermission(tree, ACCESS) }.isSuccess && allowed()

    fun release() {
        runCatching { resolver.releasePersistableUriPermission(tree, ACCESS) }
    }

    private fun <T> reaching(block: () -> T): T = try {
        block()
    } catch (e: SecurityException) {
        throw NoFolderException("no permission", e)
    } catch (e: FileNotFoundException) {
        throw NoFolderException("the folder is gone", e)
    } catch (e: IllegalArgumentException) {
        // The app of that cloud is not installed (or not signed in) any more.
        throw NoFolderException("nobody answers for the folder", e)
    }

    companion object {
        const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

        /** The folders of the phone itself (and its card): a copy there is lost with it. */
        fun onThisDevice(tree: Uri): Boolean = tree.authority.orEmpty().let { it == "com.android.externalstorage.documents" || it.startsWith("com.android.providers.") }

        private fun same(a: java.io.InputStream, b: java.io.InputStream): Boolean {
            while (true) {
                val x = a.read()
                if (x != b.read()) return false
                if (x < 0) return true
            }
        }
    }
}
