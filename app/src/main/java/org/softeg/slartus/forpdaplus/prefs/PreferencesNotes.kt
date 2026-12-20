package org.softeg.slartus.forpdaplus.prefs

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AlertDialog
import org.softeg.slartus.forpdaplus.R
import org.softeg.slartus.forpdaplus.common.AppLog
import org.softeg.slartus.forpdaplus.db.NotesTable
import org.softeg.slartus.forpdaplus.repositories.NotesRepository
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

object PreferencesNotes {
    const val BACKUP_REQUEST_CODE = 6101
    const val RESTORE_REQUEST_CODE = 6102

    fun showBackupNotesBackupDialog(activity: Activity) {
        activity.startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, "forpda_notes.sqlite")
        }, BACKUP_REQUEST_CODE)
    }

    fun restoreNotes(activity: Activity) {
        activity.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }, RESTORE_REQUEST_CODE)
    }

    fun backupNotes(activity: Activity, uri: Uri) {
        Thread {
            var file: File? = null
            try {
                file = File.createTempFile("forpda-notes-", ".sqlite", activity.cacheDir)
                val temporary = file
                ZipInputStream(activity.assets.open("databases/notes.zip")).use { template ->
                    if (template.nextEntry == null) throw IOException("Missing notes database template")
                    temporary.outputStream().use { template.copyTo(it) }
                }
                NotesTable.writeBackup(temporary.absolutePath)
                val output = activity.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Unable to open backup file")
                output.use { destination -> temporary.inputStream().use { it.copyTo(destination) } }
                activity.runOnUiThread {
                    if (!activity.isFinishing && !activity.isDestroyed) AlertDialog.Builder(activity)
                        .setMessage(R.string.notes_backup_saved)
                        .setPositiveButton(R.string.ok, null).show()
                }
            } catch (error: Exception) {
                activity.runOnUiThread { AppLog.e(activity, error) }
            } finally {
                file?.delete()
            }
        }.start()
    }

    fun restoreNotes(activity: Activity, uri: Uri) {
        Thread {
            var file: File? = null
            try {
                file = File.createTempFile("forpda-notes-", ".sqlite", activity.cacheDir)
                val temporary = file
                val input = activity.contentResolver.openInputStream(uri) ?: throw IOException("Unable to open backup file")
                input.use { source -> temporary.outputStream().use { source.copyTo(it) } }
                val notes = NotesTable.getNotesFromFile(temporary.absolutePath)
                activity.runOnUiThread {
                    if (!activity.isFinishing && !activity.isDestroyed) AlertDialog.Builder(activity)
                        .setTitle(R.string.attention)
                        .setMessage(activity.getString(R.string.notes_restore_confirm, notes.size))
                        .setPositiveButton(R.string.ok) { _, _ ->
                            Thread {
                                try {
                                    val count = NotesTable.restoreFrom(notes)
                                    NotesRepository.instance.load()
                                    activity.runOnUiThread {
                                        if (!activity.isFinishing && !activity.isDestroyed) AlertDialog.Builder(activity)
                                            .setMessage(activity.getString(R.string.notes_restore_done, count))
                                            .setPositiveButton(R.string.ok, null).show()
                                    }
                                } catch (error: Exception) {
                                    activity.runOnUiThread { AppLog.e(activity, error) }
                                }
                            }.start()
                        }
                        .setNegativeButton(R.string.cancel, null).show()
                }
            } catch (error: Exception) {
                activity.runOnUiThread { AppLog.e(activity, error) }
            } finally {
                file?.delete()
            }
        }.start()
    }
}
