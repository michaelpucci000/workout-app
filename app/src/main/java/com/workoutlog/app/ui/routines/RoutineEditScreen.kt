package com.workoutlog.app.ui.routines

import androidx.activity.compose.BackHandler
import com.workoutlog.app.ui.appBarColors
import com.workoutlog.app.ui.DecoShape
import com.workoutlog.app.ui.DecoCard
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.data.Exercise
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.SetType
import com.workoutlog.app.ui.LocalExtraColors
import com.workoutlog.app.ui.MoveUpBadge
import com.workoutlog.app.ui.ReorderDialog
import com.workoutlog.app.ui.ReorderEntry
import com.workoutlog.app.ui.SetTypeButton
import com.workoutlog.app.ui.SetValueCells
import com.workoutlog.app.ui.SetValues
import com.workoutlog.app.ui.appViewModel
import com.workoutlog.app.ui.exercises.ExercisePickerDialog
import com.workoutlog.app.ui.exercises.ExerciseThumb
import com.workoutlog.app.ui.linkSuperset
import com.workoutlog.app.ui.setNumbers
import com.workoutlog.app.ui.supersetLetter
import com.workoutlog.app.ui.unlinkSuperset
import com.workoutlog.app.ui.valueHeaders
import kotlinx.coroutines.launch

data class EditSet(val type: SetType = SetType.NORMAL, val values: SetValues = SetValues(null, null, null, null))

data class EditItem(
    val key: Long,
    val routineExerciseId: Long,
    val exercise: Exercise,
    val supersetGroup: Int?,
    val moveUp: Boolean,
    val sets: List<EditSet>,
)

private fun link(items: List<EditItem>, from: Int, to: Int) =
    linkSuperset(items, from, to, { it.supersetGroup }, { i, g -> i.copy(supersetGroup = g) })

private fun unlink(items: List<EditItem>, idx: Int) =
    unlinkSuperset(items, idx, { it.supersetGroup }, { i, g -> i.copy(supersetGroup = g) })

class RoutineEditViewModel(private val repo: Repository, private val routineId: Long) : ViewModel() {
    var loaded by mutableStateOf(routineId == 0L)
        private set
    var name by mutableStateOf("")
    var items by mutableStateOf(listOf<EditItem>())
    var dirty by mutableStateOf(false)
        private set
    private var nextKey = 1L

    init {
        if (routineId != 0L) viewModelScope.launch {
            repo.getRoutine(routineId)?.let { r ->
                name = r.routine.name
                items = r.ordered.map { re ->
                    EditItem(
                        nextKey++, re.routineExercise.id, re.exercise, re.routineExercise.supersetGroup, re.routineExercise.moveUp,
                        re.sets.sortedBy { it.position }.map { EditSet(it.setType, SetValues(it.weight, it.reps, it.durationSec, it.distance)) },
                    )
                }
            }
            loaded = true
        }
    }

    private fun change(block: () -> Unit) { block(); dirty = true }

    fun rename(n: String) = change { name = n }

    fun addExercises(ids: List<Long>) = viewModelScope.launch {
        val added = ids.mapNotNull { repo.getExercise(it) }.map { ex ->
            EditItem(nextKey++, 0, ex, null, false, List(3) { EditSet() })
        }
        change { items = items + added }
    }

    fun update(key: Long, f: (EditItem) -> EditItem) = change { items = items.map { if (it.key == key) f(it) else it } }
    fun remove(key: Long) = change {
        val idx = items.indexOfFirst { it.key == key }
        items = unlink(items, idx).filter { it.key != key }
    }
    fun reorder(keys: List<Long>) = change { items = keys.mapNotNull { k -> items.firstOrNull { it.key == k } } }
    fun superset(sourceKey: Long, targetKey: Long) = change {
        items = link(items, items.indexOfFirst { it.key == sourceKey }, items.indexOfFirst { it.key == targetKey })
    }
    fun unsuperset(key: Long) = change {
        items = unlink(items, items.indexOfFirst { it.key == key })
    }

    private var saving = false

    /** Saves once; a second tap while saving (or while the screen closes) does nothing. */
    fun save(done: () -> Unit) {
        if (saving) return
        saving = true
        viewModelScope.launch { saveNow(); done() }
    }

    private suspend fun saveNow() {
        repo.saveRoutine(routineId, name.trim().ifEmpty { "Routine" }, items.map { i ->
            Repository.DraftExercise(
                i.routineExerciseId, i.exercise.id, i.supersetGroup, i.moveUp,
                i.sets.map { Repository.DraftSet(it.type, it.values.weight, it.values.reps, it.values.durationSec, it.values.distance) },
            )
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineEditScreen(routineId: Long, onBack: () -> Unit) {
    val vm = appViewModel(key = "routine-$routineId") { RoutineEditViewModel(it.repository, routineId) }
    var picking by remember { mutableStateOf(false) }
    var reordering by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var supersetFor by remember { mutableStateOf<EditItem?>(null) }

    fun back() { if (vm.dirty) confirmLeave = true else onBack() }
    BackHandler(onBack = ::back)

    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                title = { Text(if (routineId == 0L) "New routine" else "Edit routine") },
                navigationIcon = { IconButton(onClick = ::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (vm.items.size > 1) IconButton(onClick = { reordering = true }) { Icon(Icons.Filled.SwapVert, "Reorder") }
                    TextButton(enabled = vm.name.isNotBlank(), onClick = { vm.save(onBack) }) { Text("Save") }
                },
            )
        },
    ) { pad ->
        if (!vm.loaded) return@Scaffold
        LazyColumn(
            Modifier.padding(pad).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = vm.name, onValueChange = vm::rename, label = { Text("Routine name") }, singleLine = true,
                    placeholder = { Text("e.g. Push Day") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Planned values are used the first time. After that, sets pre-fill from your last workout.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            itemsIndexed(vm.items, key = { _, it -> it.key }) { _, item ->
                RoutineExerciseCard(
                    item = item,
                    others = vm.items.filter { it.key != item.key },
                    onChange = { f -> vm.update(item.key, f) },
                    onRemove = { vm.remove(item.key) },
                    onSuperset = { supersetFor = item },
                    onUnsuperset = { vm.unsuperset(item.key) },
                    onReorder = { if (vm.items.size > 1) reordering = true },
                )
            }
            item {
                FilledTonalButton(shape = DecoShape, onClick = { picking = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text("Add exercises")
                }
            }
            item {
                Button(shape = DecoShape, 
                    enabled = vm.name.isNotBlank(), onClick = { vm.save(onBack) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text("Save routine") }
            }
        }
    }

    if (picking) ExercisePickerDialog(onDismiss = { picking = false }, onPicked = { vm.addExercises(it); picking = false })
    if (reordering) ReorderDialog(
        vm.items.map { ReorderEntry(it.key, it.exercise.name, it.supersetGroup) },
        onDismiss = { reordering = false }, onDone = { vm.reorder(it); reordering = false },
    )
    supersetFor?.let { src ->
        SupersetPickDialog(
            options = vm.items.filter { it.key != src.key }.map { it.key to it.exercise.name },
            onDismiss = { supersetFor = null },
            onPick = { vm.superset(src.key, it); supersetFor = null },
        )
    }
    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false },
        title = { Text("Discard changes?") },
        confirmButton = { TextButton(onClick = { confirmLeave = false; onBack() }) { Text("Discard") } },
        dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Keep editing") } },
    )
}

@Composable
fun SupersetPickDialog(options: List<Pair<Long, String>>, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Superset with") },
        text = {
            Column {
                if (options.isEmpty()) Text("Add another exercise first.")
                options.forEach { (key, name) ->
                    TextButton(onClick = { onPick(key) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(name, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RoutineExerciseCard(
    item: EditItem,
    others: List<EditItem>,
    onChange: ((EditItem) -> EditItem) -> Unit,
    onRemove: () -> Unit,
    onSuperset: () -> Unit,
    onUnsuperset: () -> Unit,
    onReorder: () -> Unit,
) {
    val extra = LocalExtraColors.current
    var menu by remember { mutableStateOf(false) }
    val type = item.exercise.type
    DecoCard(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            item.supersetGroup?.let { g ->
                Box(Modifier.width(5.dp).fillMaxHeight().background(extra.superset[g % extra.superset.size]))
            }
            Column(Modifier.padding(12.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExerciseThumb(item.exercise.photoPath, size = 40)
                    Spacer(Modifier.width(10.dp))
                    Column(
                        Modifier.weight(1f).combinedClickable(
                            onClick = {}, onLongClick = onReorder, onLongClickLabel = "Reorder exercises",
                        ).padding(vertical = 6.dp),
                    ) {
                        Text(item.exercise.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        item.supersetGroup?.let { g ->
                            Text(
                                "Superset ${supersetLetter(g)}", style = MaterialTheme.typography.labelMedium,
                                color = extra.superset[g % extra.superset.size],
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (others.isNotEmpty()) DropdownMenuItem(text = { Text("Superset with…") }, onClick = { menu = false; onSuperset() })
                            if (item.supersetGroup != null) DropdownMenuItem(text = { Text("Remove from superset") }, onClick = { menu = false; onUnsuperset() })
                            DropdownMenuItem(text = { Text("Remove exercise") }, onClick = { menu = false; onRemove() })
                        }
                    }
                }

                // Move-up toggle: large and explicit.
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp)
                        .background(
                            if (item.moveUp) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            MaterialTheme.shapes.small,
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.moveUp) MoveUpBadge() else Text("Move up next time", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.weight(1f))
                    Switch(checked = item.moveUp, onCheckedChange = { on -> onChange { it.copy(moveUp = on) } })
                }

                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("SET", Modifier.width(52.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    valueHeaders(type).forEach {
                        Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(48.dp))
                }
                val numbers = setNumbers(item.sets.map { it.type })
                item.sets.forEachIndexed { index, set ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SetTypeButton(numbers[index], set.type, { t ->
                            onChange { it.copy(sets = it.sets.toMutableList().also { l -> l[index] = set.copy(type = t) }) }
                        }, Modifier.width(46.dp))
                        SetValueCells(type, set.values, { v ->
                            onChange { it.copy(sets = it.sets.toMutableList().also { l -> l[index] = set.copy(values = v) }) }
                        })
                        IconButton(onClick = {
                            onChange { it.copy(sets = it.sets.toMutableList().also { l -> l.removeAt(index) }) }
                        }) { Icon(Icons.Filled.Close, "Remove set") }
                    }
                }
                TextButton(
                    onClick = { onChange { it.copy(sets = it.sets + (it.sets.lastOrNull()?.copy(type = SetType.NORMAL) ?: EditSet())) } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Add set") }
            }
        }
    }
}
