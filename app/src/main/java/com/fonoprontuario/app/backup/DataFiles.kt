package com.fonoprontuario.app.backup

import java.io.File
import java.io.IOException

/**
 * Swaps the live data files during a restore, surviving a crash at any step.
 *
 * While the previous database file exists the swap is incomplete, and [recoverInterruptedSwap]
 * rolls it back. Deleting that file is the commit point.
 */
class DataFiles(val database: File, private val attachments: File) {
    private val previousDatabase = File(database.path + ".previous")
    private val previousAttachments = File(attachments.path + ".previous")
    private val journal = File(database.path + "-journal")

    /** The database must be closed. */
    fun replaceWith(newDatabase: File, newAttachments: File) {
        try {
            move(database, previousDatabase)
            if (attachments.exists()) move(attachments, previousAttachments)
            journal.delete()
            move(newDatabase, database)
            move(newAttachments, attachments)
        } catch (e: IOException) {
            recoverInterruptedSwap()
            throw e
        }
        if (!previousDatabase.delete()) throw IOException("Cannot remove the previous database")
        previousAttachments.deleteRecursively()
    }

    /** Must run before the database is opened. */
    fun recoverInterruptedSwap() {
        if (previousDatabase.exists()) {
            database.delete()
            move(previousDatabase, database)
            if (previousAttachments.exists()) {
                attachments.deleteRecursively()
                move(previousAttachments, attachments)
            }
        }
        previousAttachments.deleteRecursively()
    }

    private fun move(from: File, to: File) {
        if (!from.renameTo(to)) throw IOException("Cannot move ${from.name} to ${to.name}")
    }
}
