package com.workoutlog.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.data.UpdateInfo
import com.workoutlog.app.data.Updater
import kotlinx.coroutines.launch

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class Failed(val message: String) : UpdateState
}

class UpdateViewModel : ViewModel() {
    var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set
    var needsPermission by mutableStateOf(false)

    fun check(quiet: Boolean = false) = viewModelScope.launch {
        if (!quiet) state = UpdateState.Checking
        state = try {
            Updater.check()?.let { UpdateState.Available(it) } ?: if (quiet) UpdateState.Idle else UpdateState.UpToDate
        } catch (e: Exception) {
            if (quiet) UpdateState.Idle else UpdateState.Failed("Couldn't check for updates. Are you online?")
        }
    }

    fun install(context: Context, info: UpdateInfo) {
        if (!Updater.canInstall(context)) { needsPermission = true; return }
        viewModelScope.launch {
            state = UpdateState.Downloading(info, 0f)
            try {
                val apk = Updater.download(context, info) { p -> state = UpdateState.Downloading(info, p) }
                state = UpdateState.Available(info)
                Updater.install(context, apk)
            } catch (e: Exception) {
                state = UpdateState.Failed("Download failed: ${e.message}")
            }
        }
    }

    companion object {
        /** Check automatically once per app launch. */
        var checkedThisLaunch = false
    }
}

/** Shown on the Workout tab when a newer version is on GitHub. */
@Composable
fun UpdateBanner(vm: UpdateViewModel) {
    val context = LocalContext.current
    val s = vm.state
    val info = (s as? UpdateState.Available)?.info ?: (s as? UpdateState.Downloading)?.info ?: return
    DecoCard(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Update available", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Version ${info.versionName}", style = MaterialTheme.typography.bodyMedium)
                }
                Button(shape = DecoShape, 
                    onClick = { vm.install(context, info) }, enabled = s !is UpdateState.Downloading,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (s is UpdateState.Downloading) "Downloading…" else "Install") }
            }
            if (s is UpdateState.Downloading) LinearProgressIndicator(
                progress = { s.progress }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
        }
    }
    InstallPermissionDialog(vm)
}

@Composable
fun InstallPermissionDialog(vm: UpdateViewModel) {
    val context = LocalContext.current
    if (vm.needsPermission) AlertDialog(
        onDismissRequest = { vm.needsPermission = false },
        title = { Text("Allow updates") },
        text = {
            Text(
                "One time only: Android needs your OK for Workout Log to install its own updates. " +
                    "Tap Open settings, turn on \"Allow from this source\", come back, and tap Install again."
            )
        },
        confirmButton = {
            TextButton(onClick = { vm.needsPermission = false; Updater.openInstallPermissionSettings(context) }) { Text("Open settings") }
        },
        dismissButton = { TextButton(onClick = { vm.needsPermission = false }) { Text("Cancel") } },
    )
}
