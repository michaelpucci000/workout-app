package com.workoutlog.app.ui.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.identity.Identity
import com.workoutlog.app.WorkoutApp
import com.workoutlog.app.data.AppSettings
import com.workoutlog.app.data.BackupManager
import com.workoutlog.app.data.CsvExport
import com.workoutlog.app.data.DriveBackup
import com.workoutlog.app.data.DriveFile
import com.workoutlog.app.ui.fmtDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate

/** Google Drive backup, backup files and CSV export. */
@Composable
fun BackupSection(settings: AppSettings) {
    val context = LocalContext.current
    val app = context.applicationContext as WorkoutApp
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<Pair<String, String>?>(null) }
    var driveFiles by remember { mutableStateOf<List<DriveFile>?>(null) }
    var confirmRestore by remember { mutableStateOf<Pair<String, suspend () -> InputStream>?>(null) }
    var pending by remember { mutableStateOf<(suspend (String) -> Unit)?>(null) }

    fun run(label: String, block: suspend () -> Unit) = scope.launch {
        busy = label
        try { block() } catch (e: BackupManager.BadBackup) {
            message = "Can't restore" to (e.message ?: "")
        } catch (e: Exception) {
            message = "Something went wrong" to (e.message ?: e.javaClass.simpleName)
        } finally { busy = null }
    }

    // Google's consent screen, shown the first time (or when access needs renewing).
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val action = pending
        pending = null
        if (result.resultCode != Activity.RESULT_OK || action == null) {
            message = "Google Drive" to "Access wasn't granted, so nothing was backed up."
            return@rememberLauncherForActivityResult
        }
        val token = runCatching { Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data).accessToken }.getOrNull()
        if (token == null) message = "Google Drive" to "Access wasn't granted, so nothing was backed up."
        else run("Working with Google Drive…") { action(token) }
    }

    /** Runs [action] with a Drive token, showing Google's consent screen first if needed. */
    fun withDrive(label: String, action: suspend (String) -> Unit) = run(label) {
        val r = DriveBackup.authorize(context)
        val intent = r.pendingIntent
        if (r.hasResolution() && intent != null) {
            pending = action
            consent.launch(IntentSenderRequest.Builder(intent.intentSender).build())
        } else action(r.accessToken ?: throw java.io.IOException("Google didn't grant access to Drive. Try again."))
    }

    // The Restart dialog follows the app's state, so it comes back if the screen is recreated.
    suspend fun restoreFrom(open: suspend () -> InputStream) = app.restore(open)

    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) run("Saving backup…") {
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.use { app.backup.writeZip(it) } }
            message = "Backup saved" to "Keep this file somewhere safe, like Google Drive or your email."
        }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmRestore = "the backup file you picked" to {
            withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!! }
        }
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) run("Exporting…") {
            val rows = withContext(Dispatchers.IO) {
                val workouts = app.repository.observeFinishedWorkouts().first()
                context.contentResolver.openOutputStream(uri)!!.bufferedWriter().use { CsvExport.write(workouts, it) }
            }
            message = "Export complete" to "Saved $rows sets. The file uses the same columns as a Hevy export."
        }
    }

    // ---- Google Drive ----
    Row(
        Modifier.fillMaxWidth().clickable {
            if (settings.driveEnabled) scope.launch { app.settings.setDriveEnabled(false) }
            else withDrive("Backing up to Google Drive…") { token ->
                app.settings.setDriveEnabled(true)
                DriveBackup.backUp(app, token)
            }
        }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Back up to Google Drive", style = MaterialTheme.typography.bodyLarge)
            Text(
                "After every finished workout, including photos. Stored in a hidden app folder in your Drive.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = settings.driveEnabled, onCheckedChange = null)
    }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(
            "Last backed up: " + (settings.lastDriveBackup?.let(::fmtDateTime) ?: "never"),
            style = MaterialTheme.typography.bodyMedium,
        )
        settings.driveError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
    ActionRow("Back up now", "Upload a backup to Google Drive right away.") {
        withDrive("Backing up to Google Drive…") { token -> DriveBackup.backUp(app, token) }
    }
    ActionRow("Restore from Google Drive", "Pick one of your last 5 Drive backups.") {
        withDrive("Looking for backups…") { token ->
            val files = DriveBackup.list(token)
            if (files.isEmpty()) message = "No backups found" to "There are no Workout Log backups in this Google account's Drive yet."
            else driveFiles = files
        }
    }

    // ---- Files ----
    ActionRow("Export backup file", "Save everything (with photos) as one file, anywhere you like.") {
        exportFile.launch("workout-log-backup-${LocalDate.now()}.zip")
    }
    ActionRow("Restore from backup file", "Replace all data with a backup file you saved.") {
        pickFile.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
    }
    ActionRow("Export workouts as CSV", "Your full history as a spreadsheet file.") {
        exportCsv.launch("workout-log-${LocalDate.now()}.csv")
    }
    Text(
        "Android Auto Backup is also on: if you set up a new phone with the same Google account, your data comes back automatically.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )

    // ---- Dialogs ----
    driveFiles?.let { files ->
        AlertDialog(
            onDismissRequest = { driveFiles = null },
            title = { Text("Restore which backup?") },
            text = {
                Column {
                    files.forEach { f ->
                        val time = runCatching { fmtDateTime(Instant.parse(f.createdTime).toEpochMilli()) }.getOrDefault(f.name)
                        TextButton(
                            onClick = {
                                driveFiles = null
                                confirmRestore = "the Google Drive backup from $time" to {
                                    val token = DriveBackup.silentToken(context)
                                    DriveBackup.download(token, f.id)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("$time  ·  ${f.size / 1024} KB", modifier = Modifier.fillMaxWidth()) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { driveFiles = null }) { Text("Cancel") } },
        )
    }
    confirmRestore?.let { (what, open) ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text("Replace all data?") },
            text = {
                Text(
                    "Everything on this phone (workouts, exercises, routines, photos, any workout in progress) " +
                        "will be replaced with $what. This can't be undone. Tip: export a backup file first if you're unsure."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmRestore = null; run("Restoring…") { restoreFrom(open) } }) {
                    Text("Replace", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text("Cancel") } },
        )
    }
    busy?.let {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(it) },
            text = { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(); Spacer(Modifier.width(16.dp)); Text("Please wait.") } },
            confirmButton = {},
        )
    }
    if (app.restartPending) AlertDialog(
        onDismissRequest = {},
        title = { Text("Restore complete") },
        text = { Text("The app will now restart with the restored data.") },
        confirmButton = { TextButton(onClick = { app.restart() }) { Text("Restart") } },
    ) else message?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
        )
    }
}

@Composable
private fun ActionRow(title: String, sub: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
