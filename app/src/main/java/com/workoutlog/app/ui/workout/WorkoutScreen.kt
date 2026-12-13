package com.workoutlog.app.ui.workout

import android.Manifest
import com.workoutlog.app.timer.RestTimer
import com.workoutlog.app.ui.appBarColors
import com.workoutlog.app.ui.DecoShape
import android.annotation.SuppressLint
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workoutlog.app.data.WorkoutExerciseFull
import com.workoutlog.app.ui.DecoRule
import com.workoutlog.app.ui.arena
import com.workoutlog.app.ui.ReorderDialog
import com.workoutlog.app.ui.ReorderEntry
import com.workoutlog.app.ui.appViewModel
import com.workoutlog.app.ui.exercises.ExercisePickerDialog
import com.workoutlog.app.ui.exercises.PhotoViewer
import com.workoutlog.app.ui.fmtDateTime
import com.workoutlog.app.ui.fmtElapsed
import com.workoutlog.app.ui.routines.SupersetPickDialog
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutScreen(
    onBack: () -> Unit,
    onFinished: (Long) -> Unit,
    onOpenExercise: (Long) -> Unit = {},
    editWorkoutId: Long? = null,
) {
    val vm = appViewModel(key = "workout-${editWorkoutId ?: "active"}") { WorkoutViewModel(it, editWorkoutId) }
    val editing = editWorkoutId != null
    val records by vm.records.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.celebrations.collect { snackbar.showSnackbar(it, withDismissAction = true) } }
    var editingTimes by remember { mutableStateOf(false) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val previous by vm.previous.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val rest by vm.restTimer.state.collectAsStateWithLifecycle()
    val batteryPrompt by vm.showBatteryPrompt.collectAsStateWithLifecycle()

    var picking by remember { mutableStateOf(false) }
    var reordering by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var supersetFor by remember { mutableStateOf<WorkoutExerciseFull?>(null) }
    var restFor by remember { mutableStateOf<WorkoutExerciseFull?>(null) }
    var photo by remember { mutableStateOf<String?>(null) }
    var finishing by remember { mutableStateOf(false) }

    // Ask for notification permission so the rest timer can alert (Android 13+).
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (!editing && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val full = (ui as? WorkoutUi.Active)?.full
    if (ui is WorkoutUi.None && !finishing) {
        // Workout finished elsewhere, discarded or deleted: leave.
        LaunchedEffect(Unit) { onBack() }
        return
    }
    if (full == null) return
    val ordered = full.ordered
    val isArena = arena

    Scaffold(
        // The whole screen sits above the keyboard, so the rest bar stays visible while typing.
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = {
                    Column(Modifier.clickable { renaming = true }) {
                        Text(full.workout.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        if (editing) Text(
                            fmtDateTime(full.workout.startedAt), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        ) else ElapsedText(full.workout.startedAt)
                    }
                },
                actions = {
                    if (editing) Button(shape = DecoShape, onClick = onBack, modifier = Modifier.heightIn(min = 44.dp)) { Text("Done") }
                    else Button(shape = DecoShape, onClick = { confirmFinish = true }, modifier = Modifier.heightIn(min = 44.dp)) { Text("Finish") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Rename workout") }, onClick = { menu = false; renaming = true })
                            if (editing) DropdownMenuItem(text = { Text("Change date & time") }, onClick = { menu = false; editingTimes = true })
                            if (ordered.size > 1) DropdownMenuItem(text = { Text("Reorder exercises") }, onClick = { menu = false; reordering = true })
                            DropdownMenuItem(
                                text = { Text(if (editing) "Delete workout" else "Discard workout") },
                                onClick = { menu = false; confirmDiscard = true },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = { if (!editing) rest?.let { RestBar(it, vm.restTimer::adjust, vm.restTimer::skip) } },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    dismissAction = { TextButton(onClick = { data.dismiss() }) { Text("OK") } },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EmojiEvents, null); Spacer(Modifier.width(10.dp))
                        Text(data.visuals.message, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize().testTag("workout-list"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isArena) item { DecoRule() }
            if (ordered.isEmpty()) item {
                Text(
                    "Add your first exercise to get started.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center,
                )
            }
            items(ordered, key = { it.workoutExercise.id }) { we ->
                ExerciseCard(
                    we = we,
                    previous = previous[we.exercise.id].orEmpty(),
                    defaultRest = settings.defaultRestSeconds,
                    vm = vm,
                    canSuperset = ordered.size > 1,
                    onReorder = { reordering = true },
                    onSuperset = { supersetFor = we },
                    onRest = { restFor = we },
                    onPhoto = { photo = we.exercise.photoPath },
                    onOpen = { onOpenExercise(we.exercise.id) },
                    records = records,
                    editing = editing,
                )
            }
            item {
                FilledTonalButton(shape = DecoShape, onClick = { picking = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text("Add exercises")
                }
            }
            item {
                TextButton(onClick = { confirmDiscard = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(if (editing) "Delete workout" else "Discard workout", color = MaterialTheme.colorScheme.error)
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }

    if (picking) ExercisePickerDialog(onDismiss = { picking = false }, onPicked = { vm.addExercises(it); picking = false })
    if (reordering) ReorderDialog(
        ordered.map { ReorderEntry(it.workoutExercise.id, it.exercise.name, it.workoutExercise.supersetGroup) },
        onDismiss = { reordering = false }, onDone = { vm.reorder(it); reordering = false },
    )
    supersetFor?.let { src ->
        SupersetPickDialog(
            options = ordered.filter { it.workoutExercise.id != src.workoutExercise.id }.map { it.workoutExercise.id to it.exercise.name },
            onDismiss = { supersetFor = null },
            onPick = { vm.superset(src.workoutExercise.id, it); supersetFor = null },
        )
    }
    restFor?.let { we ->
        RestPickDialog(
            current = we.exercise.restSeconds, default = settings.defaultRestSeconds,
            onDismiss = { restFor = null },
            onPick = { vm.setRest(we.exercise.id, it); restFor = null },
        )
    }
    photo?.let { PhotoViewer(it) { photo = null } }
    if (renaming) {
        var text by remember { mutableStateOf(full.workout.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Workout name") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true) },
            confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { vm.rename(text.trim()); renaming = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
    if (confirmFinish) {
        val all = full.exercises.flatMap { it.sets }
        val undone = all.count { !it.done }
        val none = all.none { it.done }
        val fromRoutine = full.workout.routineId != null
        // Exercises I added that have nothing checked are dropped on finish, so they can't reach the routine.
        val addedEmpty = if (fromRoutine) full.ordered.filter { we ->
            we.workoutExercise.routineExerciseId == null && we.sets.none { it.done }
        }.map { it.exercise.name } else emptyList()
        val changedRoutine = fromRoutine && (
            full.workout.removedRoutineExerciseIds.isNotEmpty() ||
                full.exercises.any {
                    (it.workoutExercise.routineExerciseId == null && it.sets.any { s -> s.done }) || it.workoutExercise.setDelta != 0
                }
            )
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text(if (none) "No completed sets" else "Finish workout?") },
            text = {
                Text(
                    when {
                        none -> "Mark at least one set as done, or discard this workout."
                        undone > 0 -> "$undone set${if (undone > 1) "s" else ""} not marked done won't be saved in this workout. The routine keeps them."
                        else -> "Nice work."
                    } + (if (!none && addedEmpty.isNotEmpty()) "\n\n${addedEmpty.joinToString()} ha${if (addedEmpty.size == 1) "s" else "ve"} no sets marked done, so ${if (addedEmpty.size == 1) "it" else "they"} won't be saved or added to the routine." else "") +
                        if (!none && changedRoutine) "\n\nYou added or removed exercises or sets. You can save those changes to the routine on the next screen." else ""
                )
            },
            confirmButton = {
                if (none) TextButton(onClick = { confirmFinish = false; confirmDiscard = true }) { Text("Discard") }
                else TextButton(onClick = {
                    confirmFinish = false; finishing = true
                    vm.finish(onFinished)
                }) { Text("Finish") }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Keep going") } },
        )
    }
    if (confirmDiscard) AlertDialog(
        onDismissRequest = { confirmDiscard = false },
        title = { Text(if (editing) "Delete workout?" else "Discard workout?") },
        text = { Text(if (editing) "This workout and its sets will be permanently deleted." else "Everything logged in this workout will be deleted.") },
        confirmButton = {
            TextButton(onClick = { confirmDiscard = false; vm.discard() }) {
                Text(if (editing) "Delete" else "Discard", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Cancel") } },
    )
    if (batteryPrompt && !editing) BatteryPrompt(onDone = vm::batteryPromptHandled)
    if (editingTimes) EditTimesDialog(
        startedAt = full.workout.startedAt,
        finishedAt = full.workout.finishedAt ?: full.workout.startedAt,
        onDismiss = { editingTimes = false },
        onSave = { start, end -> vm.setTimes(start, end); editingTimes = false },
    )
}

@Composable
private fun ElapsedText(startedAt: Long) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    Text(fmtElapsed(now - startedAt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
}

@SuppressLint("BatteryLife")
@Composable
fun BatteryPrompt(onDone: () -> Unit) {
    val context = LocalContext.current
    val pm = context.getSystemService(PowerManager::class.java)
    if (pm.isIgnoringBatteryOptimizations(context.packageName)) {
        LaunchedEffect(Unit) { onDone() }
        return
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Keep the rest timer reliable") },
        text = {
            Text(
                "Samsung phones can put apps to sleep, which may delay the rest timer alert when the screen is off. " +
                    "Allow this app to run without battery restrictions?"
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onDone()
                context.startActivity(RestTimer.batteryExemptionIntent(context))
            }) { Text("Allow") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Not now") } },
    )
}
