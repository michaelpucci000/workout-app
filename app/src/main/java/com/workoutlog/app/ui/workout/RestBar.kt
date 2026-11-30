package com.workoutlog.app.ui.workout

import com.workoutlog.app.ui.DecoShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.workoutlog.app.timer.RestState
import com.workoutlog.app.ui.DecoRule
import com.workoutlog.app.ui.LocalExtraColors
import com.workoutlog.app.ui.gilded
import com.workoutlog.app.ui.arena
import com.workoutlog.app.ui.Coin
import com.workoutlog.app.ui.exercises.REST_CHOICES
import com.workoutlog.app.ui.fmtElapsed
import com.workoutlog.app.ui.fmtRest
import kotlinx.coroutines.delay

@Composable
private fun restButtonColors(arena: Boolean) = if (arena) ButtonDefaults.outlinedButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow, contentColor = MaterialTheme.colorScheme.onSurface,
) else ButtonDefaults.outlinedButtonColors()

@Composable
internal fun RestBar(state: RestState, onAdjust: (Int) -> Unit, onSkip: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state) { while (true) { now = System.currentTimeMillis(); delay(200) } }
    val remaining = state.remainingMs(now)
    val isArena = arena
    Surface(
        tonalElevation = 3.dp, shadowElevation = 8.dp, modifier = Modifier.testTag("rest-bar"),
        color = if (isArena) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
    ) {
        Column {
            if (gilded) DecoRule()
            LinearProgressIndicator(
                progress = { (remaining / (state.totalSeconds * 1000f)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {},
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(shape = DecoShape, onClick = { onAdjust(-15) }, modifier = Modifier.heightIn(min = 52.dp), colors = restButtonColors(isArena)) { Text("-15s") }
                if (isArena) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(contentAlignment = Alignment.Center) {
                        Coin(76.dp)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("REST", style = MaterialTheme.typography.labelSmall, color = LocalExtraColors.current.ink)
                            Text(fmtElapsed(remaining + 999), style = MaterialTheme.typography.titleLarge.copy(fontFamily = com.workoutlog.app.ui.MarcellusSerif), color = LocalExtraColors.current.ink)
                        }
                    }
                } else Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Rest", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(fmtElapsed(remaining + 999), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(shape = DecoShape, onClick = { onAdjust(15) }, modifier = Modifier.heightIn(min = 52.dp), colors = restButtonColors(isArena)) { Text("+15s") }
                Button(
                    shape = DecoShape, onClick = onSkip, modifier = Modifier.heightIn(min = 52.dp),
                    colors = if (isArena) ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary,
                    ) else ButtonDefaults.buttonColors(),
                ) { Text("Skip") }
            }
        }
    }
}

@Composable
internal fun RestPickDialog(current: Int?, default: Int, onDismiss: () -> Unit, onPick: (Int?) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rest timer for this exercise") },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                item {
                    PickRow("Default (${fmtRest(default)})", current == null) { onPick(null) }
                }
                items(REST_CHOICES) { s -> PickRow(fmtRest(s), current == s) { onPick(s) } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PickRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        if (selected) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
    }
}
