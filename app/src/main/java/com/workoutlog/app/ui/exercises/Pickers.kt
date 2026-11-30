package com.workoutlog.app.ui.exercises

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** A read-only dropdown field. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> DropdownField(
    label: String,
    value: T,
    options: List<T>,
    display: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = modifier) {
        OutlinedTextField(
            value = display(value),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { opt ->
                DropdownMenuItem(text = { Text(display(opt)) }, onClick = { onSelect(opt); open = false })
            }
        }
    }
}

/**
 * Muscle group plus an optional sub-group (e.g. Back, then Upper lats). The second field only
 * shows when the chosen group has sub-groups. [value] is the stored form, see [muscleValue].
 */
@Composable
fun MuscleGroupFields(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val main = muscleMain(value)
    val sub = muscleSub(value)
    // Keep a value saved from elsewhere (e.g. an older custom group) selectable instead of hiding it.
    val mains = (listOf("") + MUSCLE_GROUPS).let { if (main.isNotEmpty() && main !in it) it + main else it }
    DropdownField(
        "Muscle group", main, mains, { it.ifEmpty { "None" } },
        { if (it != main) onChange(it) }, modifier,
    )
    val subs = MUSCLE_SUBGROUPS[main].orEmpty().let { if (sub.isNotEmpty() && sub !in it) it + sub else it }
    if (subs.isNotEmpty()) {
        DropdownField(
            "Sub-group (optional)", sub, listOf("") + subs, { it.ifEmpty { "Any / whole $main" } },
            { onChange(muscleValue(main, it)) }, modifier,
        )
    }
}
