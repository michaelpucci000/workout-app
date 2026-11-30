package com.workoutlog.app.ui.workout

import com.workoutlog.app.ui.DecoShape
import com.workoutlog.app.ui.DecoCard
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.PrType
import com.workoutlog.app.data.WorkoutExerciseFull
import com.workoutlog.app.data.WorkoutSet
import com.workoutlog.app.ui.Diamond
import com.workoutlog.app.ui.LocalExtraColors
import com.workoutlog.app.ui.gilded
import com.workoutlog.app.ui.arena
import com.workoutlog.app.ui.MoveUpBadge
import com.workoutlog.app.ui.SetTypeButton
import com.workoutlog.app.ui.SetValueCells
import com.workoutlog.app.ui.values
import com.workoutlog.app.ui.describeSet
import com.workoutlog.app.ui.exercises.ExerciseThumb
import com.workoutlog.app.ui.fmtRest
import com.workoutlog.app.ui.setNumbers
import com.workoutlog.app.ui.supersetLetter
import com.workoutlog.app.ui.valueHeaders

@Composable
internal fun ExerciseCard(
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
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val values = set.values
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
            modifier = Modifier.weight(1.3f).clickable(enabled = prev != null) { prev?.let { vm.setValues(set, it.values) } }
                .padding(vertical = 12.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        SetValueCells(
            type, values, { vm.setValues(set, it) }, background = fieldBg,
            placeholders = prev?.values,
        )
        if (!editing) DoneButton(set.done) {
            // Finishing a set ends typing: drop focus and put the keypad away.
            focusManager.clearFocus()
            keyboard?.hide()
            vm.toggleDone(we, set)
        } else Spacer(Modifier.width(2.dp))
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
