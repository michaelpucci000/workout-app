package com.workoutlog.app.ui.workout

import androidx.compose.foundation.layout.Arrangement
import com.workoutlog.app.ui.appBarColors
import com.workoutlog.app.ui.StatTile
import com.workoutlog.app.ui.DecoShape
import com.workoutlog.app.ui.DecoCard
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.data.PrHit
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.WorkoutFull
import com.workoutlog.app.data.WorkoutSummary
import com.workoutlog.app.ui.appViewModel
import com.workoutlog.app.ui.describeSet
import com.workoutlog.app.ui.setLabels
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
    var prs by mutableStateOf<List<PrHit>>(emptyList())
        private set
    var routineUpdated by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            repo.getWorkout(workoutId)?.let { full = it; summary = repo.summarize(it); prs = repo.recordHits(it) }
            changes = repo.routineChanges(workoutId)
        }
    }

    private var updating = false

    /** True while there are routine changes I haven't saved or turned down yet. */
    val hasUnsavedChanges get() = changes?.isEmpty == false && !routineUpdated && !updating

    /** Applies the routine changes once; further taps (a quick double tap) do nothing. */
    fun updateRoutine(then: () -> Unit = {}) {
        if (updating) return
        updating = true
        viewModelScope.launch {
            repo.applyRoutineChanges(workoutId)
            routineUpdated = true
            then()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(workoutId: Long, onDone: () -> Unit) {
    val vm = appViewModel(key = "summary-$workoutId") { SummaryViewModel(it.repository, workoutId) }
    val s = vm.summary
    val full = vm.full
    // Leaving with unsaved routine changes asks first, so an added exercise isn't lost by tapping Done.
    var askSave by remember { mutableStateOf(false) }
    val leave: () -> Unit = {
        if (vm.hasUnsavedChanges) { askSave = true } else onDone()
    }
    BackHandler(enabled = vm.hasUnsavedChanges) { askSave = true }
    if (askSave) vm.changes?.let { c ->
        AlertDialog(
            onDismissRequest = { askSave = false },
            title = { Text("Update \"${c.routineName}\"?") },
            text = { Text("You changed this routine during the workout. Save those changes so they're there next time?") },
            confirmButton = { TextButton(onClick = { askSave = false; vm.updateRoutine(onDone) }) { Text("Update routine") } },
            dismissButton = { TextButton(onClick = { askSave = false; onDone() }) { Text("Don't update") } },
        )
    }
    Scaffold(topBar = { TopAppBar(colors = appBarColors(), title = { Text("Workout complete") }) }) { pad ->
        if (s == null || full == null) return@Scaffold
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(s.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            vm.changes?.takeIf { !it.isEmpty }?.let { c ->
                item { RoutineChangesCard(c, vm.routineUpdated, { vm.updateRoutine() }) }
            }
            if (vm.prs.isNotEmpty()) item { RecordsCard(full, vm.prs) }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Duration", fmtElapsed(s.durationMs), Modifier.weight(1f))
                    StatTile("Volume", "${fmtNum(s.volumeLb)} lb", Modifier.weight(1f))
                    StatTile("Sets", s.sets.toString(), Modifier.weight(1f))
                }
            }
            items(full.ordered) { we ->
                DecoCard(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(we.exercise.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val labels = setLabels(we.orderedSets.map { it.setType })
                        we.orderedSets.forEachIndexed { i, set ->
                            Text(
                                "${labels[i]}.  ${describeSet(we.exercise.type, set)}" +
                                    if (set.setType.short.isNotEmpty()) "  (${set.setType.label})" else "",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
            item {
                Button(shape = DecoShape, onClick = leave, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Done") }
            }
        }
    }
}

@Composable
private fun RecordsCard(full: WorkoutFull, prs: List<PrHit>) {
    DecoCard(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EmojiEvents, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.width(10.dp))
                val n = prs.size
                Text(
                    "$n new personal record${if (n == 1) "" else "s"}",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                )
            }
            val names = full.exercises.associate { it.exercise.id to it.exercise }
            prs.groupBy { it.exerciseId }.forEach { (exId, hits) ->
                val ex = names[exId] ?: return@forEach
                Text(ex.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                hits.forEach { Text("${it.type.label}: ${describeSet(ex.type, it.set)}", style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@Composable
private fun RoutineChangesCard(c: Repository.RoutineChanges, updated: Boolean, onUpdate: () -> Unit) {
    DecoCard(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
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
            Button(shape = DecoShape, 
                onClick = onUpdate, enabled = !updated,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 52.dp),
            ) { Text(if (updated) "Routine updated" else "Update routine") }
        }
    }
}

