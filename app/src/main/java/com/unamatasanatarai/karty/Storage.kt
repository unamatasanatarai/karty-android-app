package com.unamatasanatarai.karty

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.net.toUri
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// The image folder is a user-chosen directory accessed through the Storage Access
// Framework: no storage permissions needed, and files in it stay visible to file
// managers and a connected computer.

private const val PREFS = "karty"
private const val KEY_FOLDER = "folder"
private const val FOLDER_ACCESS =
    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

/** The chosen folder, or null if none is chosen or access to it was revoked. */
fun loadFolder(context: Context): Uri? {
    val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_FOLDER, null)?.toUri() ?: return null
    val granted = context.contentResolver.persistedUriPermissions.any {
        it.uri == saved && it.isReadPermission && it.isWritePermission
    }
    return if (granted) saved else null
}

/** Keeps access to [folder] across restarts and drops access to any previous folder. */
fun saveFolder(context: Context, folder: Uri) {
    val resolver = context.contentResolver
    resolver.takePersistableUriPermission(folder, FOLDER_ACCESS)
    resolver.persistedUriPermissions
        .filter { it.uri != folder }
        .forEach { resolver.releasePersistableUriPermission(it.uri, FOLDER_ACCESS) }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit { putString(KEY_FOLDER, folder.toString()) }
}

/** Images directly inside [folder] as (file name, uri), sorted by name. One query. */
fun listImages(context: Context, folder: Uri): List<Pair<String, Uri>> {
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(
        folder, DocumentsContract.getTreeDocumentId(folder),
    )
    val columns = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
    )
    val images = mutableListOf<Pair<String, Uri>>()
    try {
        context.contentResolver.query(children, columns, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: continue
                if (c.getString(2)?.startsWith("image/") != true) continue
                images += name to DocumentsContract.buildDocumentUriUsingTree(folder, c.getString(0))
            }
        }
    } catch (_: Exception) {
        // Folder deleted or access lost: show nothing rather than crash.
    }
    return images.sortedBy { it.first.lowercase() }
}

/**
 * Copies the image at [source] into [folder] as [name] (default: the source's own
 * file name). The provider adds " (1)" on a name clash. Returns false on failure.
 */
fun copyIntoFolder(context: Context, folder: Uri, source: Uri, name: String? = null): Boolean {
    val resolver = context.contentResolver
    val mime = resolver.getType(source) ?: "image/jpeg"
    val fileName = name ?: displayName(context, source) ?: "Card_${timestamp()}.jpg"
    val parent = DocumentsContract.buildDocumentUriUsingTree(
        folder, DocumentsContract.getTreeDocumentId(folder),
    )
    val target = runCatching {
        DocumentsContract.createDocument(resolver, parent, mime, fileName)
    }.getOrNull() ?: return false
    return try {
        resolver.openInputStream(source)!!.use { input ->
            resolver.openOutputStream(target)!!.use { output -> input.copyTo(output) }
        }
        true
    } catch (_: Exception) {
        try {
            DocumentsContract.deleteDocument(resolver, target) // don't leave an empty file
        } catch (_: Exception) {
        }
        false
    }
}

/** Where the camera app writes a new photo before it is copied into the folder. */
fun cameraFile(context: Context): File =
    File(context.cacheDir, "camera/photo.jpg").apply { parentFile?.mkdirs() }

fun cameraUri(context: Context): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cameraFile(context))

fun photoName(): String = "Photo_${timestamp()}.jpg"

private fun timestamp(): String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

private fun displayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
}.getOrNull()

/** Renames the image file itself to [newName]. False if it fails, e.g. the name is taken. */
fun renameImage(context: Context, image: Uri, newName: String): Boolean = try {
    DocumentsContract.renameDocument(context.contentResolver, image, newName) != null
} catch (_: Exception) {
    false
}

/** Deletes the image file from the folder. */
fun deleteImage(context: Context, image: Uri): Boolean = try {
    DocumentsContract.deleteDocument(context.contentResolver, image)
} catch (_: Exception) {
    false
}
