package com.orbit.app.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.orbit.app.container
import com.orbit.app.data.AppDatabase
import com.orbit.app.data.Prefs
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * A backup is a zip with the database, the settings and the app's files folder
 * (documents added in later phases live there too), so it keeps covering new sections.
 */
object BackupManager {
    private const val DB_ENTRY = "database/${AppDatabase.NAME}"
    private const val PREFS_ENTRY = "shared_prefs/${Prefs.FILE}.xml"
    private const val FILES_PREFIX = "files/"

    fun export(context: Context, target: Uri) {
        val db = context.container.db
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        val out = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException("Cannot open target")
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putFile(DB_ENTRY, context.getDatabasePath(AppDatabase.NAME))
            zip.putFile(PREFS_ENTRY, prefsFile(context))
            userFiles(context).walkTopDown().filter { it.isFile }.forEach { file ->
                zip.putFile(FILES_PREFIX + file.relativeTo(userFiles(context)).invariantSeparatorsPath, file)
            }
        }
    }

    /** Checks the backup, swaps the data in and restarts the app. Returns false if the file isn't a backup. */
    fun restore(context: Context, source: Uri): Boolean {
        val staging = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        val input = context.contentResolver.openInputStream(source) ?: return false
        try {
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val dest = File(staging, entry.name).canonicalFile
                    if (!dest.path.startsWith(staging.canonicalPath + File.separator)) continue
                    dest.parentFile?.mkdirs()
                    dest.outputStream().use { zip.copyTo(it) }
                }
            }
        } catch (_: Exception) {
            return false
        }
        val dbFile = File(staging, DB_ENTRY)
        if (!dbFile.isFile || !dbFile.isSqlite()) {
            staging.deleteRecursively()
            return false
        }

        context.container.db.close()
        val livePath = context.getDatabasePath(AppDatabase.NAME)
        listOf("", "-wal", "-shm", "-journal").forEach { File(livePath.path + it).delete() }
        dbFile.copyTo(livePath, overwrite = true)

        File(staging, PREFS_ENTRY).takeIf { it.isFile }?.copyTo(prefsFile(context), overwrite = true)

        val stagedFiles = File(staging, FILES_PREFIX.trimEnd('/'))
        userFiles(context).deleteRecursively()
        if (stagedFiles.isDirectory) stagedFiles.copyRecursively(userFiles(context), overwrite = true)
        staging.deleteRecursively()

        restart(context)
        return true
    }

    private fun restart(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        context.startActivity(Intent.makeRestartActivityTask(launch.component))
        Runtime.getRuntime().exit(0)
    }

    /** Where sections store user files (e.g. study documents), so backups include them. */
    fun userFiles(context: Context) = File(context.filesDir, "user").apply { mkdirs() }

    private fun prefsFile(context: Context) = File(context.dataDir, "shared_prefs/${Prefs.FILE}.xml")

    private fun ZipOutputStream.putFile(name: String, file: File) {
        if (!file.isFile) return
        putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(this) }
        closeEntry()
    }

    private fun File.isSqlite(): Boolean = inputStream().use {
        val header = ByteArray(16)
        it.read(header) == 16 && String(header, Charsets.US_ASCII).startsWith("SQLite format 3")
    }
}
