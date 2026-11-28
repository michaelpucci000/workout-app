package com.workoutlog.app.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import com.workoutlog.app.ui.appBarColors
import com.workoutlog.app.ui.DecoShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workoutlog.app.data.Exercise
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.ui.appViewModel

/** Full-screen multi-select list of my exercises, with quick create. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerDialog(
    title: String = "Add exercises",
    single: Boolean = false,
    onDismiss: () -> Unit,
    onPicked: (List<Long>) -> Unit,
) {
    val vm = appViewModel { ExercisesViewModel(it.repository) }
    val all by vm.exercises.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf<String?>(null) }
    var equipment by remember { mutableStateOf<String?>(null) }
    val selected = remember { mutableStateListOf<Long>() }
    var creating by remember { mutableStateOf(false) }

    fun toggle(id: Long) {
        if (single) { onPicked(listOf(id)); return }
        if (id in selected) selected.remove(id) else selected.add(id)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.imePadding(),
                topBar = {
                    TopAppBar(
                colors = appBarColors(),
                        title = { Text(title) },
                        navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Close") } },
                        actions = { TextButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, null); Text("New") } },
                    )
                },
                bottomBar = {
                    if (!single) Button(shape = DecoShape, 
                        enabled = selected.isNotEmpty(),
                        onClick = { onPicked(selected.toList()) },
                        modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 52.dp),
                    ) { Text(if (selected.isEmpty()) "Select exercises" else "Add ${selected.size} exercise${if (selected.size > 1) "s" else ""}") }
                },
            ) { pad ->
                Column(Modifier.padding(pad).fillMaxSize()) {
                    ExerciseSearchBar(query) { query = it }
                    FilterRow(all, muscle, equipment, { muscle = it }, { equipment = it })
                    if (all.isEmpty()) EmptyHint("No exercises yet", "Tap \"New\" to create one.")
                    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                        items(filterExercises(all, query, muscle, equipment), key = { it.id }) { ex ->
                            ExerciseRow(ex, onClick = { toggle(ex.id) }) {
                                if (!single) Checkbox(checked = ex.id in selected, onCheckedChange = { toggle(ex.id) })
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }

    if (creating) QuickCreateDialog(
        onDismiss = { creating = false },
        onCreate = { e -> creating = false; vm.create(e) { id -> if (single) onPicked(listOf(id)) else selected.add(id) } },
    )
}

@Composable
private fun QuickCreateDialog(onDismiss: () -> Unit, onCreate: (Exercise) -> Unit) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf("") }
    var equipment by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ExerciseType.WEIGHT_REPS) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New exercise") },
        text = {
            Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                DropdownField("Muscle group", muscle, listOf("") + MUSCLE_GROUPS, { it.ifEmpty { "None" } }, { muscle = it })
                DropdownField("Equipment", equipment, listOf("") + EQUIPMENT, { it.ifEmpty { "None" } }, { equipment = it })
                DropdownField("Type", type, ExerciseType.entries, { it.label }, { type = it })
                Text("Add a photo and notes later from the Exercises tab.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                onCreate(Exercise(name = name.trim(), muscleGroup = muscle, equipment = equipment, type = type))
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
