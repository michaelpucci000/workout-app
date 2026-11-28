package com.workoutlog.app.ui.settings

import android.annotation.SuppressLint
import com.workoutlog.app.ui.appBarColors
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workoutlog.app.BuildConfig
import com.workoutlog.app.WorkoutApp
import com.workoutlog.app.data.AppSettings
import com.workoutlog.app.timer.RestSound
import com.workoutlog.app.timer.RestSoundPlayer
import com.workoutlog.app.ui.exercises.DropdownField
import com.workoutlog.app.ui.exercises.REST_CHOICES
import com.workoutlog.app.ui.fmtRest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SuppressLint("BatteryLife")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as WorkoutApp
    val settings by app.settings.settings.collectAsStateWithLifecycle(AppSettings())
    val scope = rememberCoroutineScope()
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { resumeTick++; onPauseOrDispose {} }
    val pm = context.getSystemService(PowerManager::class.java)
    val unrestricted = remember(resumeTick) { pm.isIgnoringBatteryOptimizations(context.packageName) }

    var importing by remember { mutableStateOf(false) }
    var importMessage by remember { mutableStateOf<Pair<String, String>?>(null) }
    val pickHevy = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        scope.launch {
            importMessage = try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                }
                val r = withContext(Dispatchers.IO) { app.hevyImporter.import(text) }
                "Import complete" to buildString {
                    append("Imported ${r.workouts} workouts (${r.sets} sets).")
                    if (r.newExercises > 0) append(" Added ${r.newExercises} new exercises to your list.")
                    if (r.skippedDuplicates > 0) append(" Skipped ${r.skippedDuplicates} workouts that were already imported.")
                }
            } catch (e: Exception) {
                "Import failed" to (e.message ?: "Could not read that file.")
            }
            importing = false
        }
    }

    Scaffold(topBar = { TopAppBar(colors = appBarColors(), title = { Text("Settings") }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())) {
            Section("Appearance")
            DropdownField(
                "Style", com.workoutlog.app.ui.AppStyle.from(settings.style), com.workoutlog.app.ui.AppStyle.entries, { it.label },
                { scope.launch { app.settings.setStyle(it.name) } },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Section("Rest timer")
            SwitchRow("Start rest timer when a set is checked", settings.restTimerEnabled) {
                scope.launch { app.settings.setRestEnabled(it) }
            }
            DropdownField(
                "Default rest", settings.defaultRestSeconds, REST_CHOICES, ::fmtRest,
                { scope.launch { app.settings.setDefaultRest(it) } },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Text(
                "Each exercise can override this from its rest chip in a workout or in the exercise editor.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            DropdownField(
                "Sound when rest ends", RestSound.from(settings.restSound), RestSound.entries, { it.label },
                { sound ->
                    scope.launch { app.settings.setRestSound(sound.name) }
                    RestSoundPlayer.play(context, sound, force = true)
                },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Text(
                "Picking a sound plays a preview. The phone always vibrates; the sound is skipped when the phone is on silent or vibrate.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            ClickRow(
                "Battery optimization",
                if (unrestricted) "Unrestricted. The rest timer can alert with the screen off."
                else "Restricted. Tap to allow, so the rest timer alert is never delayed.",
            ) {
                if (!unrestricted) context.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                ) else context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
            ClickRow("Notification settings", "Make sure \"Rest timer finished\" is allowed to alert.") {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Section("Move up weight")
            SwitchRow(
                "Clear the flag automatically",
                settings.autoClearMoveUp,
                sub = "When I finish a workout where I logged a heavier weight on that exercise. Off means the flag stays until I turn it off.",
            ) { scope.launch { app.settings.setAutoClearMoveUp(it) } }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Section("Calendar")
            SwitchRow("Start weeks on Monday", settings.weekStartsMonday) {
                scope.launch { app.settings.setWeekStartsMonday(it) }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Section("Import")
            ClickRow(
                "Import from Hevy",
                "Pick the workouts CSV from Hevy (Settings, Export & Import Data, Export workouts). Safe to run again: workouts already imported are skipped.",
            ) { pickHevy.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Section("Backup")
            BackupSection(settings)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Section("App")
            UpdateRow()
        }
    }
    ImportDialogs(importing, importMessage) { importMessage = null }
}

@Composable
private fun ImportDialogs(importing: Boolean, message: Pair<String, String>?, onDismiss: () -> Unit) {
    if (importing) AlertDialog(
        onDismissRequest = {},
        title = { Text("Importing…") },
        text = { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(); Spacer(Modifier.width(16.dp)); Text("This takes a few seconds.") } },
        confirmButton = {},
    )
    message?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        )
    }
}

@Composable
private fun Section(title: String) = Text(
    title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
    color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
)

@Composable
private fun SwitchRow(title: String, checked: Boolean, sub: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ClickRow(title: String, sub: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun UpdateRow() {
    val context = LocalContext.current
    val vm = com.workoutlog.app.ui.appViewModel { com.workoutlog.app.ui.UpdateViewModel() }
    val s = vm.state
    val status = when (s) {
        com.workoutlog.app.ui.UpdateState.Idle -> "Tap to check for a newer version."
        com.workoutlog.app.ui.UpdateState.Checking -> "Checking…"
        com.workoutlog.app.ui.UpdateState.UpToDate -> "You have the latest version."
        is com.workoutlog.app.ui.UpdateState.Available -> "Version ${s.info.versionName} is available. Tap to install."
        is com.workoutlog.app.ui.UpdateState.Downloading -> "Downloading… ${(s.progress * 100).toInt()}%"
        is com.workoutlog.app.ui.UpdateState.Failed -> s.message
    }
    ClickRow("Version ${BuildConfig.VERSION_NAME}", status) {
        when (s) {
            is com.workoutlog.app.ui.UpdateState.Available -> vm.install(context, s.info)
            is com.workoutlog.app.ui.UpdateState.Downloading, com.workoutlog.app.ui.UpdateState.Checking -> {}
            else -> vm.check()
        }
    }
    com.workoutlog.app.ui.InstallPermissionDialog(vm)
}
