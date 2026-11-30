package com.workoutlog.app.ui.exercises

import androidx.compose.foundation.clickable
import com.workoutlog.app.ui.appBarColors
import com.workoutlog.app.ui.DecoCard
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.data.Exercise
import com.workoutlog.app.data.ExerciseRecords
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.HistorySet
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.SessionStats
import com.workoutlog.app.data.e1rm
import com.workoutlog.app.data.sessionStats
import com.workoutlog.app.ui.appViewModel
import com.workoutlog.app.ui.charts.ChartPoint
import com.workoutlog.app.ui.charts.LineChart
import com.workoutlog.app.ui.describeSet
import com.workoutlog.app.ui.setLabels
import com.workoutlog.app.ui.fmtDate
import com.workoutlog.app.ui.fmtDayHeader
import com.workoutlog.app.ui.fmtDuration
import com.workoutlog.app.ui.fmtNum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class ExerciseDetail(
    val exercise: Exercise,
    val sessions: List<SessionStats>,
    val records: ExerciseRecords,
    /** Newest first, one entry per workout. */
    val history: List<List<HistorySet>>,
)

class ExerciseDetailViewModel(repo: Repository, id: Long) : ViewModel() {
    val data = combine(repo.observeExercise(id), repo.observeHistorySets(id)) { ex, rows ->
        ex?.let {
            ExerciseDetail(
                it, sessionStats(rows), ExerciseRecords.from(rows),
                rows.groupBy { r -> r.workoutId }.values.sortedByDescending { w -> w.first().startedAt },
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}

/** A chartable measure: name, how to read it from a session, how to print it. */
private data class Metric(val label: String, val get: (SessionStats) -> Double?, val format: (Double) -> String)

private val lb: (Double) -> String = { "${fmtNum(Math.round(it * 10) / 10.0)} lb" }

private fun metricsFor(type: ExerciseType): List<Metric> = when (type) {
    ExerciseType.WEIGHT_REPS -> listOf(
        Metric("Heaviest weight", { it.heaviest }, lb),
        Metric("Est. 1RM", { it.e1rm }, lb),
        Metric("Total volume", { it.volume.takeIf { v -> v > 0 } }, lb),
        Metric("Best set volume", { it.bestSetVolume }, lb),
    )
    ExerciseType.BODYWEIGHT_REPS -> listOf(Metric("Most reps", { it.maxReps?.toDouble() }, { "${it.toInt()} reps" }))
    ExerciseType.ASSISTED_BODYWEIGHT -> listOf(
        Metric("Assist weight", { it.lightest }, lb),
        Metric("Most reps", { it.maxReps?.toDouble() }, { "${it.toInt()} reps" }),
    )
    ExerciseType.DURATION -> listOf(Metric("Longest", { it.duration?.toDouble() }, { fmtDuration(it.toInt()) }))
    ExerciseType.DISTANCE_TIME -> listOf(
        Metric("Distance", { it.distance }, { "${fmtNum(it)} mi" }),
        Metric("Duration", { it.duration?.toDouble() }, { fmtDuration(it.toInt()) }),
    )
}

private enum class Range(val label: String, val days: Long?) { M3("3M", 92), Y1("1Y", 366), ALL("All", null) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(id: Long, onBack: () -> Unit, onEdit: () -> Unit, onOpenWorkout: (Long) -> Unit) {
    val vm = appViewModel(key = "exdetail-$id") { ExerciseDetailViewModel(it.repository, id) }
    val data by vm.data.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }
    var photo by remember { mutableStateOf(false) }
    val d = data

    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                title = { Text(d?.exercise?.name ?: "") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Edit exercise") } },
            )
        },
    ) { pad ->
        if (d == null) return@Scaffold
        Column(Modifier.padding(pad).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ExerciseThumb(d.exercise.photoPath, size = 56, onClick = { photo = true })
                Spacer(Modifier.width(12.dp))
                Column {
                    val sub = listOf(d.exercise.muscleGroup, d.exercise.equipment).filter { it.isNotBlank() }.joinToString(" · ")
                    if (sub.isNotEmpty()) Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (d.exercise.notes.isNotBlank()) Text(d.exercise.notes, style = MaterialTheme.typography.bodyMedium)
                }
            }
            PrimaryTabRow(selectedTabIndex = tab) {
                listOf("Charts", "Records", "History").forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            if (d.sessions.isEmpty()) {
                EmptyHint("No history yet", "Finish a workout with this exercise to see charts and records.")
            } else when (tab) {
                0 -> ChartsTab(d)
                1 -> RecordsTab(d)
                else -> HistoryTab(d, onOpenWorkout)
            }
        }
    }
    if (photo && d?.exercise?.photoPath != null) PhotoViewer(d.exercise.photoPath) { photo = false }
}

@Composable
private fun ChartsTab(d: ExerciseDetail) {
    val metrics = metricsFor(d.exercise.type)
    var metricIndex by rememberSaveable { mutableStateOf(0) }
    var range by rememberSaveable { mutableStateOf(Range.ALL) }
    val metric = metrics[metricIndex.coerceIn(0, metrics.lastIndex)]
    val since = range.days?.let { System.currentTimeMillis() - it * 24 * 3600 * 1000 } ?: 0L
    val points = d.sessions.filter { it.date >= since }.mapNotNull { s -> metric.get(s)?.let { ChartPoint(s.date, it) } }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            // Filters in one row above the chart.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                metrics.forEachIndexed { i, m ->
                    FilterChip(selected = i == metricIndex, onClick = { metricIndex = i }, label = { Text(m.label) }, modifier = Modifier.heightIn(min = 40.dp))
                }
            }
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Range.entries.forEach { r ->
                    FilterChip(selected = r == range, onClick = { range = r }, label = { Text(r.label) }, modifier = Modifier.heightIn(min = 40.dp))
                }
            }
        }
        item {
            DecoCard(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(metric.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (points.isEmpty()) Text("No data in this range.", Modifier.padding(vertical = 24.dp))
                    else LineChart(points, metric.format, Modifier.padding(top = 4.dp))
                }
            }
        }
        if (points.size > 1) item {
            val first = points.first().value
            val last = points.last().value
            val best = points.maxOf { it.value }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallStat("Best", metric.format(best), Modifier.weight(1f))
                SmallStat("Change", (if (last >= first) "+" else "−") + metric.format(kotlin.math.abs(last - first)), Modifier.weight(1f))
                SmallStat("Sessions", points.size.toString(), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SmallStat(label: String, value: String, modifier: Modifier) {
    DecoCard(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RecordsTab(d: ExerciseDetail) {
    val r = d.records
    val type = d.exercise.type
    val any = listOf(r.heaviest, r.bestE1rm, r.bestVolume, r.maxReps, r.leastAssist, r.longestDuration, r.longestDistance).any { it != null }
    if (!any) {
        EmptyHint("No records yet", "Log a set with values to start tracking records.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        fun row(label: String, value: String?, date: Long?) {
            if (value == null) return
            item {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                        if (date != null) Text(fmtDate(date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        when (type) {
            ExerciseType.WEIGHT_REPS -> {
                row("Heaviest weight", r.heaviest?.let { describeSet(type, it.set) }, r.heaviest?.startedAt)
                row("Best est. 1RM", r.bestE1rm?.let { "${fmtNum(Math.round(it.second * 10) / 10.0)} lb" }, r.bestE1rm?.first?.startedAt)
                row("Best set volume", r.bestVolume?.let { "${fmtNum(it.set.weight!! * it.set.reps!!)} lb (${describeSet(type, it.set)})" }, r.bestVolume?.startedAt)
                row("Most reps", r.maxReps?.let { describeSet(type, it.set) }, r.maxReps?.startedAt)
            }
            ExerciseType.ASSISTED_BODYWEIGHT -> {
                row("Least assistance", r.leastAssist?.let { describeSet(type, it.set) }, r.leastAssist?.startedAt)
                row("Most reps", r.maxReps?.let { describeSet(type, it.set) }, r.maxReps?.startedAt)
            }
            ExerciseType.BODYWEIGHT_REPS -> row("Most reps", r.maxReps?.let { "${it.set.reps} reps" }, r.maxReps?.startedAt)
            ExerciseType.DURATION -> row("Longest", r.longestDuration?.let { fmtDuration(it.set.durationSec) }, r.longestDuration?.startedAt)
            ExerciseType.DISTANCE_TIME -> {
                row("Longest distance", r.longestDistance?.let { "${fmtNum(it.set.distance)} mi" }, r.longestDistance?.startedAt)
                row("Longest duration", r.longestDuration?.let { fmtDuration(it.set.durationSec) }, r.longestDuration?.startedAt)
            }
        }
        if (type.usesWeight && r.repsByWeight.isNotEmpty()) {
            item {
                Text(
                    "Most reps at each weight", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
                )
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("WEIGHT", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("REPS", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("EST. 1RM", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("DATE", Modifier.weight(1.2f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(r.repsByWeight) { (w, h) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${fmtNum(w)} lb", Modifier.weight(1f))
                    Text("${h.set.reps}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(fmtNum(Math.round(e1rm(w, h.set.reps!!) * 10) / 10.0), Modifier.weight(1f))
                    Text(fmtDate(h.startedAt), Modifier.weight(1.2f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun HistoryTab(d: ExerciseDetail, onOpenWorkout: (Long) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(d.history, key = { it.first().workoutId }) { sets ->
            DecoCard(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().clickable { onOpenWorkout(sets.first().workoutId) },
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(sets.first().workoutName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(fmtDayHeader(sets.first().startedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val labels = setLabels(sets.map { it.set.setType })
                    sets.forEachIndexed { i, h ->
                        Text(
                            "${labels[i]}   ${describeSet(d.exercise.type, h.set)}",
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}
