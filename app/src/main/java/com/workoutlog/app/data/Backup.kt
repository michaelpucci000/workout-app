package com.workoutlog.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * A backup is one zip file: manifest.json, the Room database file, and every exercise photo.
 * Restoring swaps the database file and photos in place; the app then restarts.
 */
class BackupManager(private val context: Context, private val db: () -> AppDatabase) {

    private val photosDir get() = File(context.filesDir, "photos")
    private val dbFile get() = context.getDatabasePath(AppDatabase.NAME)

    /** Writes a full backup to [out]. Safe to call while the app is in use. */
    fun writeZip(out: OutputStream) {
        // Fold the write-ahead log into the main file so a single file holds everything.
        db().openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(
                JSONObject()
                    .put("app", "workoutlog")
                    .put("schemaVersion", AppDatabase.VERSION)
                    .put("createdAt", System.currentTimeMillis())
                    .toString().toByteArray()
            )
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(DB_ENTRY))
            dbFile.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
            photosDir.listFiles()?.filter { it.isFile }?.forEach { photo ->
                zip.putNextEntry(ZipEntry("photos/${photo.name}"))
                photo.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun writeZip(file: File) = file.outputStream().use { writeZip(it) }

    class BadBackup(message: String) : Exception(message)

    /**
     * Replaces all data with the backup in [input]. Checks the backup fully before touching
     * anything. Closes the database: the caller must restart the app afterwards.
     */
    fun restore(input: InputStream) {
        val staging = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        try {
            var manifest: JSONObject? = null
            ZipInputStream(input.buffered()).use { zip ->
                generateSequence { zip.nextEntry }.forEach { e ->
                    val name = e.name
                    // Only accept the files a backup contains; never write outside the staging folder.
                    when {
                        name == MANIFEST -> manifest = JSONObject(zip.readBytes().decodeToString())
                        name == DB_ENTRY -> File(staging, DB_ENTRY).outputStream().use { zip.copyTo(it) }
                        name.startsWith("photos/") && !name.contains("..") && name.count { it == '/' } == 1 && name.length > 7 ->
                            File(staging, "photos").apply { mkdirs() }.let { File(it, name.removePrefix("photos/")) }
                                .outputStream().use { zip.copyTo(it) }
                    }
                }
            }
            val m = manifest ?: throw BadBackup("This file isn't a Workout Log backup.")
            if (m.optString("app") != "workoutlog") throw BadBackup("This file isn't a Workout Log backup.")
            if (m.optInt("schemaVersion") > AppDatabase.VERSION) throw BadBackup("This backup is from a newer version of the app. Update the app first.")
            val newDb = File(staging, DB_ENTRY)
            if (!newDb.exists() || newDb.inputStream().use { String(it.readNBytes(15)) } != "SQLite format 3") {
                throw BadBackup("The backup is damaged (no database inside).")
            }

            // Point photo paths at this phone's photo folder (the path can differ between phones).
            SQLiteDatabase.openDatabase(newDb.path, null, SQLiteDatabase.OPEN_READWRITE).use { sql ->
                sql.rawQuery("SELECT id, photoPath FROM exercises WHERE photoPath IS NOT NULL", null).use { c ->
                    while (c.moveToNext()) {
                        val fixed = File(photosDir, File(c.getString(1)).name).absolutePath
                        sql.execSQL("UPDATE exercises SET photoPath = ? WHERE id = ?", arrayOf<Any>(fixed, c.getLong(0)))
                    }
                }
            }

            // Swap in the new data.
            db().close()
            listOf("", "-wal", "-shm", "-journal").forEach { File(dbFile.path + it).delete() }
            newDb.copyTo(dbFile, overwrite = true)
            photosDir.deleteRecursively()
            photosDir.mkdirs()
            File(staging, "photos").listFiles()?.forEach { it.copyTo(File(photosDir, it.name), overwrite = true) }
            context.getSharedPreferences("rest_timer", Context.MODE_PRIVATE).edit().clear().commit()
        } finally {
            staging.deleteRecursively()
        }
    }

    companion object {
        const val MANIFEST = "manifest.json"
        const val DB_ENTRY = "workoutlog.db"
    }
}
