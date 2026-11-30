package com.workoutlog.app.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.workoutlog.app.WorkoutApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class DriveFile(val id: String, val name: String, val createdTime: String, val size: Long)

/**
 * Backups in the hidden "app data" folder of my Google Drive. Only this app can see that folder;
 * it doesn't show up in the Drive app. The newest [KEEP] backups are kept.
 */
object DriveBackup {
    const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val KEEP = 5
    private const val API = "https://www.googleapis.com"

    val request: AuthorizationRequest =
        AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resume(it) }
        addOnFailureListener { c.resumeWithException(it) }
        addOnCanceledListener { c.cancel() }
    }

    /** Asks Google for access. If the result has a resolution, the user must approve it on screen. */
    suspend fun authorize(context: Context): AuthorizationResult =
        Identity.getAuthorizationClient(context).authorize(request).await()

    class NeedsSignIn : Exception("Google Drive needs you to sign in again. Open Settings and tap \"Back up now\".")

    /** A token without showing any UI, or [NeedsSignIn]. */
    suspend fun silentToken(context: Context): String {
        val r = authorize(context)
        if (r.hasResolution()) throw NeedsSignIn()
        return r.accessToken ?: throw NeedsSignIn()
    }

    private fun open(token: String, url: String, method: String = "GET"): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("Authorization", "Bearer $token")
        }

    private fun HttpURLConnection.check(): HttpURLConnection {
        if (responseCode !in 200..299) {
            val body = errorStream?.bufferedReader()?.readText().orEmpty()
            throw IOException("Google Drive error $responseCode: ${body.take(300)}")
        }
        return this
    }

    suspend fun list(token: String): List<DriveFile> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode("name contains 'workoutlog-backup'", "UTF-8")
        val url = "$API/drive/v3/files?spaces=appDataFolder&q=$q&orderBy=createdTime%20desc&fields=files(id,name,createdTime,size)&pageSize=100"
        val json = open(token, url).check().inputStream.bufferedReader().use { JSONObject(it.readText()) }
        val files = json.getJSONArray("files")
        (0 until files.length()).map { i ->
            val f = files.getJSONObject(i)
            DriveFile(f.getString("id"), f.getString("name"), f.getString("createdTime"), f.optString("size", "0").toLongOrNull() ?: 0)
        }
    }

    suspend fun upload(token: String, file: File, name: String) = withContext(Dispatchers.IO) {
        val boundary = "workoutlog-${System.nanoTime()}"
        val meta = JSONObject().put("name", name).put("parents", org.json.JSONArray().put("appDataFolder")).toString()
        val conn = open(token, "$API/upload/drive/v3/files?uploadType=multipart&fields=id", "POST").apply {
            doOutput = true
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
        }
        // Stream the body without holding the whole file in memory.
        val head = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$boundary\r\nContent-Type: application/zip\r\n\r\n".toByteArray()
        val tail = "\r\n--$boundary--\r\n".toByteArray()
        conn.setFixedLengthStreamingMode(head.size + file.length() + tail.size)
        conn.outputStream.use { out ->
            out.write(head)
            file.inputStream().use { it.copyTo(out) }
            out.write(tail)
        }
        conn.check().inputStream.close()
    }

    suspend fun download(token: String, id: String): InputStream = withContext(Dispatchers.IO) {
        open(token, "$API/drive/v3/files/$id?alt=media").check().inputStream
    }

    suspend fun delete(token: String, id: String) = withContext(Dispatchers.IO) {
        open(token, "$API/drive/v3/files/$id", "DELETE").check().inputStream.close()
    }

    /** Makes a backup now and uploads it. Keeps the newest few and removes older ones. */
    suspend fun backUp(app: WorkoutApp, token: String) {
        // A unique file, so a manual backup and the background one never share it.
        val file = File.createTempFile("drive-backup", ".zip", app.cacheDir)
        try {
            withContext(Dispatchers.IO) { app.backup.writeZip(file) }
            val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
            upload(token, file, "workoutlog-backup-$stamp.zip")
            list(token).drop(KEEP).forEach { runCatching { delete(token, it.id) } }
            app.settings.setDriveResult(System.currentTimeMillis(), null)
        } finally {
            file.delete()
        }
    }

    /** Queues a background backup (runs when there is a network connection). */
    fun schedule(context: Context) {
        val work = OneTimeWorkRequestBuilder<DriveBackupWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("drive-backup", ExistingWorkPolicy.REPLACE, work)
    }
}

class DriveBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as WorkoutApp
        if (!app.settings.current().driveEnabled) return Result.success()
        return try {
            DriveBackup.backUp(app, DriveBackup.silentToken(app))
            Result.success()
        } catch (e: DriveBackup.NeedsSignIn) {
            app.settings.setDriveResult(null, e.message)
            Result.failure()
        } catch (e: Exception) {
            app.settings.setDriveResult(null, "Last attempt failed: ${e.message}")
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
