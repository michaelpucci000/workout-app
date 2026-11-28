package com.workoutlog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

data class ReorderEntry(val key: Long, val title: String, val supersetGroup: Int?)

/** Full-screen drag-to-reorder list. Returns the keys in their new order. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReorderDialog(entries: List<ReorderEntry>, onDismiss: () -> Unit, onDone: (List<Long>) -> Unit) {
    var list by remember { mutableStateOf(entries) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        list = list.toMutableList().apply { add(to.index, removeAt(from.index)) }
    }
    val colors = LocalExtraColors.current
    val haptics = LocalHapticFeedback.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Scaffold(topBar = {
                TopAppBar(
                colors = appBarColors(),
                    title = {
                        Column {
                            Text("Reorder")
                            Text(
                                "Hold an exercise and drag it",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Cancel") } },
                    actions = { TextButton(onClick = { onDone(list.map { it.key }) }) { Text("Done") } },
                )
            }) { pad ->
                LazyColumn(state = listState, modifier = Modifier.padding(pad).fillMaxSize()) {
                    items(list, key = { it.key }) { entry ->
                        ReorderableItem(reorderState, key = entry.key) { dragging ->
                            Surface(
                                tonalElevation = if (dragging) 6.dp else 0.dp,
                                shadowElevation = if (dragging) 6.dp else 0.dp,
                                // Hold anywhere on the row to drag it.
                                modifier = Modifier.longPressDraggableHandle(
                                    onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                                ),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        Modifier.width(4.dp).heightIn(min = 60.dp).fillMaxHeight().background(
                                            entry.supersetGroup?.let { colors.superset[it % colors.superset.size] }
                                                ?: MaterialTheme.colorScheme.surface
                                        )
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Text(entry.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    // The handle drags immediately, without holding first.
                                    Box(
                                        Modifier.size(56.dp).draggableHandle(
                                            onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                                        ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Filled.DragHandle, "Drag to reorder")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Puts the item at [target] in the same superset as the item at [source] and moves it right
 * after the last member of that group, so grouped exercises sit together.
 */
fun <T> linkSuperset(
    list: List<T>, source: Int, target: Int,
    group: (T) -> Int?, withGroup: (T, Int?) -> T,
): List<T> {
    val g = group(list[source]) ?: group(list[target]) ?: ((list.mapNotNull(group).maxOrNull() ?: -1) + 1)
    val updated = list.toMutableList()
    updated[source] = withGroup(updated[source], g)
    val moving = withGroup(updated[target], g)
    updated.removeAt(target)
    val lastMember = updated.indexOfLast { group(it) == g }
    updated.add(lastMember + 1, moving)
    return updated
}

/** Removes an item from its superset; a group left with one member is dissolved. */
fun <T> unlinkSuperset(list: List<T>, index: Int, group: (T) -> Int?, withGroup: (T, Int?) -> T): List<T> {
    val g = group(list[index]) ?: return list
    val updated = list.toMutableList()
    updated[index] = withGroup(updated[index], null)
    val remaining = updated.withIndex().filter { group(it.value) == g }
    if (remaining.size == 1) updated[remaining[0].index] = withGroup(remaining[0].value, null)
    return updated
}
