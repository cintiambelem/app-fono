package com.fonoprontuario.app.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.fonoprontuario.app.domain.AttachmentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/** Keeps photos and audio in the app's private storage, out of the gallery and of other apps. */
class AttachmentStore(private val context: Context) {

    val directory: File get() = File(context.filesDir, DIRECTORY_NAME).apply { mkdirs() }

    fun fileFor(fileName: String): File = File(directory, fileName)

    fun newFile(extension: String): File = fileFor("${UUID.randomUUID()}.$extension")

    suspend fun import(source: Uri, type: AttachmentType): String = withContext(Dispatchers.IO) {
        val target = newFile(extensionOf(source, type))
        try {
            val input = context.contentResolver.openInputStream(source) ?: throw IOException("Cannot open attachment")
            input.use { from -> target.outputStream().use(from::copyTo) }
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        target.name
    }

    suspend fun delete(fileName: String) {
        withContext(Dispatchers.IO) { fileFor(fileName).delete() }
    }

    private fun extensionOf(source: Uri, type: AttachmentType): String =
        context.contentResolver.getType(source)
            ?.let(MimeTypeMap.getSingleton()::getExtensionFromMimeType)
            ?: when (type) {
                AttachmentType.PHOTO -> "jpg"
                AttachmentType.AUDIO -> "m4a"
            }

    companion object {
        const val DIRECTORY_NAME = "attachments"
    }
}
