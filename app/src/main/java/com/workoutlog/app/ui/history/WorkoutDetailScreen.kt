package com.workoutlog.app.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.PrHit
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.WorkoutFull
import com.workoutlog.app.ui.appViewModel
import com.workoutlog.app.ui.describeSet
import com.workoutlog.app.ui.fmtDateTime
import com.workoutlog.app.ui.fmtDurationShort
import com.workoutlog.app.ui.fmtNum
import com.workoutlog.app.ui.setNumbers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailData(val full: WorkoutFull?, val prs: List<PrHit>)

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutDetailViewModel(private val repo: Repository, val workoutId: Long) : ViewModel() {
    val data = repo.observeWorkout(workoutId)
        .mapLatest { f -> DetailData(f, f?.let { repo.recordHits(it) }.orEmpty()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun delete() = viewModelScope.launch { repo.discardWorkout(workoutId) }
    fun saveAsRoutine(name: String, then: () -> Unit) = viewModelScope.launch { repo.saveWorkoutAsRoutine(workoutId, name); then() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutDetailScreen(workoutId: Long, onBack: () -> Unit, onEdit: () -> Unit, onOpenExercise: (Long) -> Unit) {
    val vm = appViewModel(key = "detail-$workoutId") { WorkoutDetailViewModel(it.repository, workoutId) }
    val data by vm.data.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var savingRoutine by remember { mutableStateOf(false) }
    var savedRoutine by remember { mutableStateOf<String?>(null) }
    val d = data
    if (d != null && d.full == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val full = d?.full

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(full?.workout?.name ?: "") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Edit workout") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Edit workout") }, onClick = { menu = false; onEdit() })
                            DropdownMenuItem(text = { Text("Save as routine") }, onClick = { menu = false; savingRoutine = true })
                            DropdownMenuItem(text = { Text("Delete workout") }, onClick = { menu = false; confirmDelete = true })
                        }
                    }
                },
            )
        },
    ) { pad ->
        if (full == null) return@Scaffold
        val prsBySet = d.prs.groupBy { it.setId }
        val done = full.exercises.flatMap { we -> we.sets.filter { it.done }.map { we.exercise.type to it } }
        val volume = done.sumOf { (t, s) -> if (t == ExerciseType.WEIGHT_REPS) (s.weight ?: 0.0) * (s.reps ?: 0) else 0.0 }
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(fmtDateTime(full.workout.startedAt), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Stat("Time", fmtDurationShort((full.workout.finishedAt ?: full.workout.startedAt) - full.workout.startedAt))
                    if (volume > 0) Stat("Volume", "${fmtNum(volume)} lb")
                    Stat("Sets", done.size.toString())
                    if (d.prs.isNotEmpty()) Stat("PRs", d.prs.distinctBy { it.setId }.size.toString())
                }
                if (full.workout.notes.isNotBlank()) Text(full.workout.notes, Modifier.padding(top = 8.dp))
            }
            items(full.ordered, key = { it.workoutExercise.id }) { we ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(
                            we.exercise.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onOpenExercise(we.exercise.id) }.padding(vertical = 4.dp),
                        )
                        val sets = we.orderedSets
                        val numbers = setNumbers(sets.map { it.setType })
                        sets.forEachIndexed { i, set ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    set.setType.short.ifEmpty { numbers[i].toString() }, Modifier.width(32.dp),
                                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(describeSet(we.exercise.type, set), Modifier.weight(1f))
                                prsBySet[set.id]?.let { hits ->
                                    Icon(Icons.Filled.EmojiEvents, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        hits.joinToString { it.type.label }, style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (savingRoutine && full != null) {
        var name by remember { mutableStateOf(full.workout.name) }
        AlertDialog(
            onDismissRequest = { savingRoutine = false },
            title = { Text("Save as routine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Makes a new routine with exactly the exercises and sets from this workout.")
                    OutlinedTextField(name, { name = it }, label = { Text("Routine name") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    savingRoutine = false
                    val n = name.trim()
                    vm.saveAsRoutine(n) { savedRoutine = n }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { savingRoutine = false }) { Text("Cancel") } },
        )
    }
    savedRoutine?.let { n ->
        AlertDialog(
            onDismissRequest = { savedRoutine = null },
            title = { Text("Routine saved") },
            text = { Text("\"$n\" is now on the Workout tab.") },
            confirmButton = { TextButton(onClick = { savedRoutine = null }) { Text("OK") } },
        )
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete workout?") },
        text = { Text("This workout and its sets will be permanently deleted.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

