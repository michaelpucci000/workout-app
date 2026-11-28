package com.workoutlog.app.ui.history

import androidx.compose.foundation.background
import com.workoutlog.app.ui.appBarColors
import com.workoutlog.app.ui.DecoCard
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workoutlog.app.ui.appViewModel
import com.workoutlog.app.ui.describeSet
import com.workoutlog.app.ui.exercises.EmptyHint
import com.workoutlog.app.ui.fmtDayHeader
import com.workoutlog.app.ui.fmtDurationShort
import com.workoutlog.app.ui.fmtNum
import com.workoutlog.app.ui.fmtTime
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onOpenWorkout: (Long) -> Unit) {
    val vm = appViewModel { HistoryViewModel(it.repository) }
    val data by vm.data.collectAsStateWithLifecycle()
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.workoutlog.app.WorkoutApp
    val settings by app.settings.settings.collectAsStateWithLifecycle(com.workoutlog.app.data.AppSettings())
    var tab by rememberSaveable { mutableStateOf(0) }

    Scaffold(topBar = { TopAppBar(colors = appBarColors(), title = { Text("History") }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                listOf("Timeline", "Calendar").forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = tab == i, onClick = { tab = i },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(label) }
                }
            }
            val d = data ?: return@Column
            if (d.cards.isEmpty()) {
                EmptyHint("No workouts yet", "Finished workouts show up here.")
                return@Column
            }
            if (tab == 0) Timeline(d.cards, onOpenWorkout) else CalendarView(d.cards, settings.weekStartsMonday, onOpenWorkout)
        }
    }
}

@Composable
private fun Timeline(cards: List<WorkoutCard>, onOpen: (Long) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(cards, key = { it.full.workout.id }) { WorkoutCardView(it) { onOpen(it.full.workout.id) } }
    }
}

@Composable
fun WorkoutCardView(card: WorkoutCard, onClick: () -> Unit) {
    val w = card.full.workout
    DecoCard(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(w.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "${fmtDayHeader(w.startedAt)} · ${fmtTime(w.startedAt)}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                MiniStat("Time", fmtDurationShort(card.durationMs))
                if (card.volume > 0) MiniStat("Volume", "${fmtNum(card.volume)} lb")
                MiniStat("Sets", card.sets.toString())
                if (card.prs.isNotEmpty()) MiniStat("PRs", card.prs.distinctBy { it.setId }.size.toString(), trophy = true)
            }
            val ordered = card.full.ordered
            ordered.take(5).forEach { we ->
                val done = we.orderedSets.filter { it.done }
                val best = done.maxByOrNull { (it.weight ?: 0.0) * 1000 + (it.reps ?: 0) }
                Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                    Text(
                        "${done.size} × ${we.exercise.name}", Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (best != null) Text(
                        describeSet(we.exercise.type, best), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (ordered.size > 5) Text(
                "+${ordered.size - 5} more", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, trophy: Boolean = false) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trophy) Icon(Icons.Filled.EmojiEvents, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CalendarView(cards: List<WorkoutCard>, mondayFirst: Boolean, onOpen: (Long) -> Unit) {
    val zone = ZoneId.systemDefault()
    val byDay = cards.groupBy { Instant.ofEpochMilli(it.full.workout.startedAt).atZone(zone).toLocalDate() }
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val ym = YearMonth.parse(month)
    val selectedDay = selected?.let(LocalDate::parse)
    val monthCards = cards.filter { YearMonth.from(Instant.ofEpochMilli(it.full.workout.startedAt).atZone(zone)) == ym }
    val shown = if (selectedDay != null) byDay[selectedDay].orEmpty() else monthCards

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = ym.minusMonths(1).toString(); selected = null }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${ym.year}",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "${monthCards.size} workout${if (monthCards.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { month = ym.plusMonths(1).toString(); selected = null }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month")
                }
            }
        }
        item {
            MonthGrid(ym, byDay.keys, selectedDay, if (mondayFirst) DayOfWeek.MONDAY else DayOfWeek.SUNDAY) { day ->
                val list = byDay[day].orEmpty()
                when {
                    list.size == 1 -> onOpen(list.first().full.workout.id)
                    list.isNotEmpty() -> selected = if (selectedDay == day) null else day.toString()
                }
            }
        }
        item {
            Text(
                if (selectedDay != null) fmtDayHeader(selectedDay.atStartOfDay(zone).toInstant().toEpochMilli()) else "This month",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        items(shown, key = { it.full.workout.id }) { WorkoutCardView(it) { onOpen(it.full.workout.id) } }
    }
}

@Composable
private fun MonthGrid(ym: YearMonth, workoutDays: Set<LocalDate>, selected: LocalDate?, firstDow: DayOfWeek, onDay: (LocalDate) -> Unit) {
    val lead = (ym.atDay(1).dayOfWeek.value - firstDow.value + 7) % 7
    val days = ym.lengthOfMonth()
    val today = LocalDate.now()
    Column {
        Row(Modifier.fillMaxWidth()) {
            (0 until 7).forEach { i ->
                Text(
                    firstDow.plus(i.toLong()).getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.size(6.dp))
        val cells = lead + days
        (0 until (cells + 6) / 7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { col ->
                    val dayNum = week * 7 + col - lead + 1
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                        if (dayNum in 1..days) {
                            val day = ym.atDay(dayNum)
                            val has = day in workoutDays
                            val isSelected = day == selected
                            Box(
                                Modifier.fillMaxSize()
                                    .then(if (has) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                    .then(
                                        if (isSelected || day == today) Modifier.border(
                                            2.dp, if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline, CircleShape,
                                        ) else Modifier
                                    )
                                    .clickable(enabled = has) { onDay(day) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    dayNum.toString(),
                                    color = if (has) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (has) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

