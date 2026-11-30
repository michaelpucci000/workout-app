package com.workoutlog.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.RoutineSet
import com.workoutlog.app.data.SetType
import com.workoutlog.app.data.WorkoutSet

/** Values shared by planned (routine) and logged (workout) sets. */
data class SetValues(val weight: Double?, val reps: Int?, val durationSec: Int?, val distance: Double?)

val WorkoutSet.values get() = SetValues(weight, reps, durationSec, distance)
val RoutineSet.values get() = SetValues(weight, reps, durationSec, distance)

/** Column headers for the value columns of a set table. */
fun valueHeaders(type: ExerciseType): List<String> = when (type) {
    ExerciseType.WEIGHT_REPS -> listOf("LBS", "REPS")
    ExerciseType.BODYWEIGHT_REPS -> listOf("REPS")
    ExerciseType.ASSISTED_BODYWEIGHT -> listOf("-LBS", "REPS")
    ExerciseType.DURATION -> listOf("TIME")
    ExerciseType.DISTANCE_TIME -> listOf("MI", "TIME")
}

/** The editable value cells for one set row, laid out with equal weights. */
@Composable
fun RowScope.SetValueCells(
    type: ExerciseType,
    values: SetValues,
    onChange: (SetValues) -> Unit,
    background: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    placeholders: SetValues? = null,
) {
    val cell = Modifier.weight(1f)
    @Composable
    fun weightCell() = SetValueField(
        fmtNum(values.weight), { onChange(values.copy(weight = cleanDecimal(it).toDoubleOrNull())) },
        cell, placeholder = fmtNum(placeholders?.weight).ifEmpty { "0" }, background = background,
    )
    @Composable
    fun repsCell() = SetValueField(
        values.reps?.toString() ?: "", { onChange(values.copy(reps = cleanInt(it).toIntOrNull())) },
        cell, placeholder = placeholders?.reps?.toString() ?: "0", keyboardType = KeyboardType.Number, background = background,
    )
    @Composable
    fun timeCell() = SetValueField(
        values.durationSec?.let(::fmtDuration) ?: "", { onChange(values.copy(durationSec = parseDuration(cleanDuration(it)))) },
        cell, placeholder = placeholders?.durationSec?.let(::fmtDuration) ?: "m:ss", keyboardType = KeyboardType.Phone, background = background,
    )
    @Composable
    fun distanceCell() = SetValueField(
        fmtNum(values.distance), { onChange(values.copy(distance = cleanDecimal(it).toDoubleOrNull())) },
        cell, placeholder = fmtNum(placeholders?.distance).ifEmpty { "0" }, background = background,
    )
    when (type) {
        ExerciseType.WEIGHT_REPS, ExerciseType.ASSISTED_BODYWEIGHT -> { weightCell(); repsCell() }
        ExerciseType.BODYWEIGHT_REPS -> repsCell()
        ExerciseType.DURATION -> timeCell()
        ExerciseType.DISTANCE_TIME -> { distanceCell(); timeCell() }
    }
}

/** Set number / type label. Tapping opens the set type menu plus any extra actions. */
@Composable
fun SetTypeButton(
    number: Int,
    type: SetType,
    onType: (SetType) -> Unit,
    modifier: Modifier = Modifier,
    extraActions: List<Pair<String, () -> Unit>> = emptyList(),
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        // Gilded: the set number sits inside a diamond.
        if (gilded) Diamond(24.dp, LocalExtraColors.current.giltDim, filled = false)
        // Arena: the set number sits on a gold coin.
        if (arena) Coin(28.dp)
        TextButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            Text(
                setLabel(type, number),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = when (type) {
                    SetType.WARMUP -> MaterialTheme.colorScheme.tertiary
                    SetType.DROP -> MaterialTheme.colorScheme.primary
                    SetType.FAILURE -> MaterialTheme.colorScheme.error
                    SetType.NORMAL -> MaterialTheme.colorScheme.onSurface
                },
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SetType.entries.forEach { t ->
                DropdownMenuItem(
                    text = { Text(if (t == type) "✓  ${t.label}" else t.label) },
                    onClick = { onType(t); open = false },
                )
            }
            extraActions.forEach { (label, action) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { action(); open = false })
            }
        }
    }
}

/** What a set's number cell shows: the number for a normal set, else the type's letter (W, D, F). */
fun setLabel(type: SetType, number: Int): String = if (type == SetType.NORMAL) number.toString() else type.short

/** [setLabel] for every set in order, numbered by [setNumbers]. */
fun setLabels(types: List<SetType>): List<String> = setNumbers(types).mapIndexed { i, n -> setLabel(types[i], n) }

/** Numbers normal sets 1, 2, 3 while warm-ups and other types show their letter. */
fun setNumbers(types: List<SetType>): List<Int> {
    var n = 0
    return types.map { if (it == SetType.NORMAL || it == SetType.FAILURE || it == SetType.DROP) ++n else n }
}
