package com.fonoprontuario.app.backup

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.room.withTransaction
import com.fonoprontuario.app.data.AppDatabase
import com.fonoprontuario.app.data.AttachmentStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class PasswordRequiredException : IOException("Backup is password protected")

class InvalidBackupException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Exports and restores a single file with the database and every attachment. */
class BackupManager(
    private val context: Context,
    private val database: AppDatabase,
    private val attachmentStore: AttachmentStore,
    private val dataFiles: DataFiles,
) {
    /** Writes to a document picked by the user. A null [password] produces a plain ZIP. */
    suspend fun export(target: Uri, password: CharArray?) = withContext(Dispatchers.IO) {
        val snapshot = File(context.cacheDir, "backup-snapshot.db")
        try {
            // The open transaction blocks writers, so the copied file is consistent.
            database.withTransaction { dataFiles.database.copyTo(snapshot, overwrite = true) }
            val output = context.contentResolver.openOutputStream(target, "wt")
                ?: throw IOException("Cannot open backup destination")
            output.use { raw ->
                val content = if (password == null) raw else BackupCrypto.encrypt(raw, password)
                content.use { writeArchive(it, snapshot) }
            }
        } finally {
            snapshot.delete()
        }
    }

    private fun writeArchive(output: OutputStream, snapshot: File) {
        ZipOutputStream(output.buffered()).use { zip ->
            zip.addFile(DATABASE_ENTRY, snapshot)
            attachmentStore.directory.listFiles().orEmpty().forEach { file ->
                zip.addFile(ATTACHMENT_PREFIX + file.name, file)
            }
        }
    }

    private fun ZipOutputStream.addFile(name: String, file: File) {
        putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(this) }
        closeEntry()
    }

    /**
     * Replaces all current data. Everything is extracted and validated before the current files are
     * touched. The app restarts at the end, even if the swap fails, because the database is closed.
     */
    suspend fun restore(source: Uri, password: CharArray?) = withContext(Dispatchers.IO) {
        val staging = File(context.filesDir, "restore-staging")
        try {
            staging.deleteRecursively()
            val stagedAttachments = File(staging, AttachmentStore.DIRECTORY_NAME).apply { mkdirs() }
            val stagedDatabase = File(staging, DATABASE_ENTRY)
            val input = context.contentResolver.openInputStream(source) ?: throw IOException("Cannot open backup")
            input.use { extract(decryptIfNeeded(BufferedInputStream(it), password), stagedDatabase, stagedAttachments) }
            validate(stagedDatabase)
            database.close()
            try {
                dataFiles.replaceWith(stagedDatabase, stagedAttachments)
            } finally {
                staging.deleteRecursively()
                restartApp()
            }
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun restartApp() {
        val launcher = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)?.component)
        context.startActivity(Intent.makeRestartActivityTask(launcher))
        Runtime.getRuntime().exit(0)
    }

    private fun decryptIfNeeded(input: BufferedInputStream, password: CharArray?): InputStream {
        val header = ByteArray(BackupCrypto.MAGIC.size)
        input.mark(header.size)
        var count = 0
        while (count < header.size) {
            val read = input.read(header, count, header.size - count)
            if (read == -1) break
            count += read
        }
        input.reset()
        if (!header.contentEquals(BackupCrypto.MAGIC)) return input
        return BackupCrypto.decrypt(input, password ?: throw PasswordRequiredException())
    }

    private fun extract(input: InputStream, databaseFile: File, attachments: File) {
        val zip = ZipInputStream(input)
        while (true) {
            val entry = zip.nextEntry ?: break
            val target = if (entry.name == DATABASE_ENTRY) databaseFile else attachmentTarget(entry.name, attachments)
            target.outputStream().use { zip.copyTo(it) }
        }
        // Reads to the end so that the authentication of the final encrypted chunk is always checked.
        val remainder = ByteArray(DEFAULT_BUFFER_SIZE)
        while (input.read(remainder) != -1) Unit
        if (!databaseFile.exists()) throw InvalidBackupException("Backup has no database")
    }

    private fun attachmentTarget(entryName: String, attachments: File): File {
        val fileName = entryName.removePrefix(ATTACHMENT_PREFIX)
        if (!entryName.startsWith(ATTACHMENT_PREFIX) || !SAFE_FILE_NAME.matches(fileName)) {
            throw InvalidBackupException("Unexpected backup entry")
        }
        return File(attachments, fileName)
    }

    private fun validate(file: File) {
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { candidate ->
                if (candidate.version !in 1..AppDatabase.VERSION) {
                    throw InvalidBackupException("Unsupported database version ${candidate.version}")
                }
                if (!candidate.isDatabaseIntegrityOk) throw InvalidBackupException("Corrupted database")
                candidate.rawQuery("SELECT COUNT(*) FROM patients", null).use { it.moveToFirst() }
            }
        } catch (e: SQLiteException) {
            throw InvalidBackupException("Not a valid database", e)
        }
    }

    private companion object {
        const val DATABASE_ENTRY = "database.db"
        const val ATTACHMENT_PREFIX = "attachments/"
        val SAFE_FILE_NAME = Regex("[A-Za-z0-9-]+\\.[A-Za-z0-9]+")
    }
}
