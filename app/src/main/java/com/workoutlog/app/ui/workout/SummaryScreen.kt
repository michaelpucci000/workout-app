package com.workoutlog.app.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.WorkoutFull
import com.workoutlog.app.data.WorkoutSummary
import com.workoutlog.app.ui.appViewModel
import com.workoutlog.app.ui.describeSet
import com.workoutlog.app.ui.fmtElapsed
import com.workoutlog.app.ui.fmtNum
import kotlinx.coroutines.launch

class SummaryViewModel(private val repo: Repository, private val workoutId: Long) : ViewModel() {
    var full by mutableStateOf<WorkoutFull?>(null)
        private set
    var summary by mutableStateOf<WorkoutSummary?>(null)
        private set
    var changes by mutableStateOf<Repository.RoutineChanges?>(null)
        private set
    var routineUpdated by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            repo.getWorkout(workoutId)?.let { full = it; summary = repo.summarize(it) }
            changes = repo.routineChanges(workoutId)
        }
    }

    fun updateRoutine() = viewModelScope.launch {
        repo.applyRoutineChanges(workoutId)
        routineUpdated = true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(workoutId: Long, onDone: () -> Unit) {
    val vm = appViewModel(key = "summary-$workoutId") { SummaryViewModel(it.repository, workoutId) }
    val s = vm.summary
    val full = vm.full
    Scaffold(topBar = { TopAppBar(title = { Text("Workout complete") }) }) { pad ->
        if (s == null || full == null) return@Scaffold
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(s.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat("Duration", fmtElapsed(s.durationMs), Modifier.weight(1f))
                    Stat("Volume", "${fmtNum(s.volumeLb)} lb", Modifier.weight(1f))
                    Stat("Sets", s.sets.toString(), Modifier.weight(1f))
                }
            }
            items(full.ordered) { we ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(we.exercise.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        we.orderedSets.forEachIndexed { i, set ->
                            Text(
                                "${i + 1}.  ${describeSet(we.exercise.type, set)}" +
                                    if (set.setType.short.isNotEmpty()) "  (${set.setType.label})" else "",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
            vm.changes?.takeIf { !it.isEmpty }?.let { c ->
                item { RoutineChangesCard(c, vm.routineUpdated, vm::updateRoutine) }
            }
            item {
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Done") }
            }
        }
    }
}

@Composable
private fun RoutineChangesCard(c: Repository.RoutineChanges, updated: Boolean, onUpdate: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("You changed \"${c.routineName}\"", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Column(Modifier.padding(vertical = 8.dp)) {
                c.added.forEach { Text("+  Added $it") }
                c.removed.forEach { Text("−  Removed $it") }
                c.setCounts.forEach { Text("${it.exercise}: ${it.from} → ${it.to} sets") }
            }
            Text(
                "Only these changes are saved. Exercises and sets you skipped stay in the routine.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(
                onClick = onUpdate, enabled = !updated,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 52.dp),
            ) { Text(if (updated) "Routine updated" else "Update routine") }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
