package com.workoutlog.app.ui.home

import androidx.compose.foundation.clickable
import com.workoutlog.app.ui.appBarColors
import com.workoutlog.app.ui.DecoShape
import com.workoutlog.app.ui.DecoCard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.data.Repository
import com.workoutlog.app.timer.RestTimer
import com.workoutlog.app.data.RoutineFull
import com.workoutlog.app.data.Workout
import com.workoutlog.app.ui.MoveUpBadge
import com.workoutlog.app.ui.DecoRule
import com.workoutlog.app.ui.Sunburst
import com.workoutlog.app.ui.gilded
import com.workoutlog.app.ui.arena
import com.workoutlog.app.ui.UpdateBanner
import com.workoutlog.app.ui.UpdateState
import com.workoutlog.app.ui.UpdateViewModel
import com.workoutlog.app.ui.appViewModel
import com.workoutlog.app.ui.fmtElapsed
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(private val repo: Repository, private val restTimer: RestTimer) : ViewModel() {
    val routines = repo.observeRoutines().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val active = repo.observeActiveWorkout().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun start(routineId: Long?, then: (Long) -> Unit) = viewModelScope.launch { then(repo.startWorkout(routineId)) }
    fun discardAndStart(activeId: Long, routineId: Long?, then: (Long) -> Unit) = viewModelScope.launch {
        repo.discardWorkout(activeId)
        restTimer.skip() // the discarded workout's rest timer
        then(repo.startWorkout(routineId))
    }
    fun duplicate(id: Long) = viewModelScope.launch { repo.duplicateRoutine(id) }
    fun delete(id: Long) = viewModelScope.launch { repo.deleteRoutine(id) }
    fun rename(r: RoutineFull, name: String) = viewModelScope.launch { repo.renameRoutine(r.routine, name) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpenWorkout: () -> Unit, onEditRoutine: (Long) -> Unit) {
    val vm = appViewModel { HomeViewModel(it.repository, it.restTimer) }
    val routines by vm.routines.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    var pendingStart by remember { mutableStateOf<Long?>(null) }
    var pendingStartSet by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<RoutineFull?>(null) }
    var deleting by remember { mutableStateOf<RoutineFull?>(null) }

    fun start(routineId: Long?) {
        if (active != null) { pendingStart = routineId; pendingStartSet = true }
        else vm.start(routineId) { onOpenWorkout() }
    }

    val updates = appViewModel { UpdateViewModel() }
    LaunchedEffect(Unit) {
        if (!UpdateViewModel.checkedThisLaunch) { UpdateViewModel.checkedThisLaunch = true; updates.check(quiet = true) }
    }

    val isGilded = gilded
    val isArena = arena
    Scaffold(topBar = { TopAppBar(colors = appBarColors(), title = { Text("Workout") }) }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isGilded) item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Sunburst()
                    DecoRule(Modifier.padding(top = 6.dp))
                }
            }
            if (isArena) item { DecoRule() }
            if (updates.state is UpdateState.Available || updates.state is UpdateState.Downloading) item { UpdateBanner(updates) }
            active?.let { w -> item { ActiveBanner(w, onOpenWorkout) } }
            item {
                OutlinedButton(shape = DecoShape, onClick = { start(null) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text("Start empty workout")
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Routines", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onEditRoutine(0) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Add, null); Spacer(Modifier.width(4.dp)); Text("New routine")
                    }
                }
            }
            val list = routines
            if (list != null && list.isEmpty()) item {
                Text(
                    "No routines yet. Create one like \"Push Day\" from your exercises.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(list.orEmpty(), key = { it.routine.id }) { r ->
                RoutineCard(
                    r,
                    onStart = { start(r.routine.id) },
                    onEdit = { onEditRoutine(r.routine.id) },
                    onRename = { renaming = r },
                    onDuplicate = { vm.duplicate(r.routine.id) },
                    onDelete = { deleting = r },
                )
            }
        }
    }

    if (pendingStartSet) active?.let { w ->
        AlertDialog(
            onDismissRequest = { pendingStartSet = false },
            title = { Text("Workout in progress") },
            text = { Text("You already have \"${w.name}\" in progress. Resume it, or discard it and start a new one?") },
            confirmButton = { TextButton(onClick = { pendingStartSet = false; onOpenWorkout() }) { Text("Resume") } },
            dismissButton = {
                TextButton(onClick = {
                    pendingStartSet = false
                    vm.discardAndStart(w.id, pendingStart) { onOpenWorkout() }
                }) { Text("Discard & start new") }
            },
        )
    }
    renaming?.let { r ->
        var text by remember(r.routine.id) { mutableStateOf(r.routine.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename routine") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true) },
            confirmButton = {
                TextButton(enabled = text.isNotBlank(), onClick = { vm.rename(r, text.trim()); renaming = null }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }
    deleting?.let { r ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${r.routine.name}\"?") },
            text = { Text("Past workouts from this routine are kept.") },
            confirmButton = { TextButton(onClick = { vm.delete(r.routine.id); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ActiveBanner(w: Workout, onOpen: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(w.id) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    DecoCard(
        onClick = onOpen,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Workout in progress", style = MaterialTheme.typography.labelLarge)
                Text(w.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(fmtElapsed(now - w.startedAt), style = MaterialTheme.typography.bodyMedium)
            }
            Button(shape = DecoShape, onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) { Text("Resume") }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun RoutineCard(
    r: RoutineFull,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val ordered = r.ordered
    val flagged = ordered.filter { it.routineExercise.moveUp }
    DecoCard(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.routine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit() })
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename() })
                        DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; onDuplicate() })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
                    }
                }
            }
            Text(
                ordered.joinToString(", ") { it.exercise.name }.ifEmpty { "No exercises" },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 12.dp),
            )
            if (flagged.isNotEmpty()) {
                FlowRow(
                    Modifier.padding(top = 8.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    flagged.forEach { MoveUpBadge(text = it.exercise.name) }
                }
            }
            FilledTonalButton(shape = DecoShape, 
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, end = 12.dp).heightIn(min = 52.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Start routine")
            }
        }
    }
}
