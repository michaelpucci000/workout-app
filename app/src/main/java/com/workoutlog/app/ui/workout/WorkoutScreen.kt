package com.workoutlog.app.ui.workout

import android.Manifest
import com.workoutlog.app.ui.appBarColors
import com.workoutlog.app.ui.DecoShape
import com.workoutlog.app.ui.DecoCard
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.PrType
import com.workoutlog.app.data.WorkoutExerciseFull
import com.workoutlog.app.data.WorkoutSet
import com.workoutlog.app.timer.RestState
import com.workoutlog.app.ui.Diamond
import com.workoutlog.app.ui.DecoRule
import com.workoutlog.app.ui.LocalExtraColors
import com.workoutlog.app.ui.gilded
import com.workoutlog.app.ui.arena
import com.workoutlog.app.ui.Coin
import com.workoutlog.app.ui.MoveUpBadge
import com.workoutlog.app.ui.ReorderDialog
import com.workoutlog.app.ui.ReorderEntry
import com.workoutlog.app.ui.SetTypeButton
import com.workoutlog.app.ui.SetValueCells
import com.workoutlog.app.ui.SetValues
import com.workoutlog.app.ui.appViewModel
import com.workoutlog.app.ui.describeSet
import com.workoutlog.app.ui.exercises.ExercisePickerDialog
import com.workoutlog.app.ui.exercises.ExerciseThumb
import com.workoutlog.app.ui.exercises.PhotoViewer
import com.workoutlog.app.ui.exercises.REST_CHOICES
import com.workoutlog.app.ui.fmtDateTime
import com.workoutlog.app.ui.fmtElapsed
import com.workoutlog.app.ui.fmtRest
import com.workoutlog.app.ui.routines.SupersetPickDialog
import com.workoutlog.app.ui.setNumbers
import com.workoutlog.app.ui.supersetLetter
import com.workoutlog.app.ui.valueHeaders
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
    val isGilded = gilded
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
            if (isGilded || isArena) item { DecoRule() }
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
        val changedRoutine = full.workout.routineId != null && (
            full.workout.removedRoutineExerciseIds.isNotEmpty() ||
                full.exercises.any { it.workoutExercise.routineExerciseId == null || it.workoutExercise.setDelta != 0 }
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
                    } + if (!none && changedRoutine) "\n\nYou added or removed exercises or sets. You can save those changes to the routine on the next screen." else ""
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

@Composable
private fun ExerciseCard(
    we: WorkoutExerciseFull,
    previous: List<WorkoutSet>,
    defaultRest: Int,
    vm: WorkoutViewModel,
    canSuperset: Boolean,
    onReorder: () -> Unit,
    onSuperset: () -> Unit,
    onRest: () -> Unit,
    onPhoto: () -> Unit,
    onOpen: () -> Unit,
    records: Map<Long, List<PrType>>,
    editing: Boolean,
) {
    val extra = LocalExtraColors.current
    val ex = we.exercise
    val re = we.routineExercise
    val group = we.workoutExercise.supersetGroup
    var menu by remember { mutableStateOf(false) }

    DecoCard(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            if (group != null) Box(Modifier.width(5.dp).fillMaxHeight().background(extra.superset[group % extra.superset.size]))
            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                // Header
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExerciseThumb(ex.photoPath, size = 44, onClick = onPhoto)
                    Spacer(Modifier.width(10.dp))
                    Column(
                        Modifier.weight(1f).combinedClickable(
                            onClick = onOpen, onClickLabel = "Exercise history and charts",
                            onLongClick = onReorder, onLongClickLabel = "Reorder exercises",
                        ).padding(vertical = 6.dp),
                    ) {
                        Text(
                            ex.name, style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (gilded || arena) FontWeight.Normal else FontWeight.Bold,
                            color = if (gilded || arena) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                        )
                        if (group != null) Text(
                            "Superset ${supersetLetter(group)}", style = MaterialTheme.typography.labelMedium,
                            color = extra.superset[group % extra.superset.size],
                        )
                    }
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.MoreVert, "Exercise options") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Reorder exercises") }, onClick = { menu = false; onReorder() })
                            if (canSuperset) DropdownMenuItem(text = { Text("Superset with…") }, onClick = { menu = false; onSuperset() })
                            if (group != null) DropdownMenuItem(text = { Text("Remove from superset") }, onClick = { menu = false; vm.unsuperset(we.workoutExercise.id) })
                            DropdownMenuItem(text = { Text("Remove exercise") }, onClick = { menu = false; vm.removeExercise(we.workoutExercise.id) })
                        }
                    }
                }

                // Notes: always visible, edited inline, saved on every keystroke.
                NotesField(ex.notes) { vm.setNotes(ex.id, it) }

                // Move-up flag and rest timer chips (not when editing a past workout)
                if (!editing) Row(
                    Modifier.padding(horizontal = 12.dp).padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (re != null) {
                        if (re.moveUp) {
                            Box(Modifier.clickable { vm.setMoveUp(re.id, false) }.heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
                                MoveUpBadge(text = "Move up weight")
                            }
                        } else {
                            OutlinedButton(shape = DecoShape, 
                                onClick = { vm.setMoveUp(re.id, true) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 40.dp),
                            ) {
                                Icon(Icons.Filled.ArrowUpward, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
                                Text("Move up next time", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    OutlinedButton(shape = DecoShape, 
                        onClick = onRest, contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = 40.dp),
                    ) {
                        Icon(Icons.Filled.Timer, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
                        Text(fmtRest(ex.restSeconds ?: defaultRest), style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Set table
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(top = 10.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Header("SET", Modifier.width(44.dp))
                    if (!editing) Header("PREVIOUS", Modifier.weight(1.3f))
                    valueHeaders(ex.type).forEach { Header(it, Modifier.weight(1f)) }
                    if (!editing) Box(Modifier.width(52.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else Spacer(Modifier.width(8.dp))
                }
                val sets = we.orderedSets
                val numbers = setNumbers(sets.map { it.setType })
                sets.forEachIndexed { i, set ->
                    SetRow(
                        we, set, numbers[i], previous.getOrNull(i), ex.type, vm, isFirst = i == 0, isLast = i == sets.lastIndex,
                        isRecord = records[set.id].orEmpty().isNotEmpty(), editing = editing,
                    )
                }
                TextButton(
                    onClick = { vm.addSet(we) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).heightIn(min = 48.dp),
                ) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Add set") }
            }
        }
    }
}

@Composable
private fun Header(text: String, modifier: Modifier) = Text(
    text, modifier, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold,
)

@Composable
private fun SetRow(
    we: WorkoutExerciseFull,
    set: WorkoutSet,
    number: Int,
    prev: WorkoutSet?,
    type: ExerciseType,
    vm: WorkoutViewModel,
    isFirst: Boolean,
    isLast: Boolean,
    isRecord: Boolean,
    editing: Boolean,
) {
    val extra = LocalExtraColors.current
    val values = SetValues(set.weight, set.reps, set.durationSec, set.distance)
    val green = set.done && !editing
    val fieldBg = if (green) extra.doneRow else MaterialTheme.colorScheme.surfaceContainerHigh
    Row(
        Modifier.fillMaxWidth()
            .background(if (green) extra.doneRow else MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.width(44.dp)) {
            SetTypeButton(
                number, set.setType, { vm.setType(set, it) }, Modifier.fillMaxWidth(),
                extraActions = buildList {
                    if (!isFirst) add("Move set up" to { vm.moveSet(we, set, -1) })
                    if (!isLast) add("Move set down" to { vm.moveSet(we, set, 1) })
                    add("Delete set" to { vm.deleteSet(set) })
                },
            )
            if (isRecord) Icon(
                Icons.Filled.EmojiEvents, "Personal record",
                Modifier.size(16.dp).align(Alignment.TopEnd), tint = MaterialTheme.colorScheme.tertiary,
            )
        }
        if (!editing) Text(
            prev?.let { describeSet(type, it) } ?: "-",
            modifier = Modifier.weight(1.3f).clickable(enabled = prev != null) { prev?.let { vm.copyPrevious(set, it) } }
                .padding(vertical = 12.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        SetValueCells(
            type, values, { vm.setValues(set, it) }, background = fieldBg,
            placeholders = prev?.let { SetValues(it.weight, it.reps, it.durationSec, it.distance) },
        )
        if (!editing) DoneButton(set.done) { vm.toggleDone(we, set) } else Spacer(Modifier.width(2.dp))
    }
}

@Composable
private fun DoneButton(done: Boolean, onClick: () -> Unit) {
    val extra = LocalExtraColors.current
    if (arena) {
        // A round button with an ink rim that turns olive when done.
        Box(Modifier.size(52.dp).clickable(onClick = onClick, onClickLabel = if (done) "Mark not done" else "Mark done"), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(36.dp)
                    .background(if (done) extra.done else MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
                    .border(1.5.dp, if (done) extra.ink else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Check, if (done) "Mark not done" else "Mark done", Modifier.size(20.dp),
                    tint = if (done) extra.onDone else MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
        return
    }
    if (gilded) {
        // A diamond that fills green when the set is done.
        Box(Modifier.size(52.dp).clickable(onClick = onClick, onClickLabel = if (done) "Mark not done" else "Mark done"), contentAlignment = Alignment.Center) {
            Diamond(36.dp, if (done) extra.done else extra.giltDim, filled = done)
            Icon(
                Icons.Filled.Check, if (done) "Mark not done" else "Mark done", Modifier.size(18.dp),
                tint = if (done) extra.onDone else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    Box(Modifier.size(52.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(40.dp).background(
                if (done) extra.done else MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Check, if (done) "Mark not done" else "Mark done",
                tint = if (done) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Inline exercise notes. Local text while focused so typing never jumps; saved instantly. */
@Composable
private fun NotesField(notes: String, onChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(notes) }
    if (!focused && text != notes) text = notes
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 8.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.StickyNote2, null, Modifier.size(18.dp).padding(top = 2.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = text,
            onValueChange = { text = it; onChange(it) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text(
                        "Add notes (seat, grip, cues…)", style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                    inner()
                }
            },
        )
    }
}

@Composable
private fun restButtonColors(arena: Boolean) = if (arena) ButtonDefaults.outlinedButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow, contentColor = MaterialTheme.colorScheme.onSurface,
) else ButtonDefaults.outlinedButtonColors()

@Composable
private fun RestBar(state: RestState, onAdjust: (Int) -> Unit, onSkip: () -> Unit) {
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
private fun RestPickDialog(current: Int?, default: Int, onDismiss: () -> Unit, onPick: (Int?) -> Unit) {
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
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                )
            }) { Text("Allow") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Not now") } },
    )
}
