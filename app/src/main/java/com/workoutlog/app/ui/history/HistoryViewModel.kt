package com.workoutlog.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.PrHit
import com.workoutlog.app.data.RecordEngine
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.WorkoutFull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** A finished workout with the numbers shown on its timeline card. */
data class WorkoutCard(
    val full: WorkoutFull,
    val durationMs: Long,
    val volume: Double,
    val sets: Int,
    val prs: List<PrHit>,
)

data class HistoryData(val cards: List<WorkoutCard>, val byId: Map<Long, WorkoutCard>)

class HistoryViewModel(private val repo: Repository) : ViewModel() {
    val data: StateFlow<HistoryData?> = repo.observeFinishedWorkouts()
        .map { list ->
            val hits = RecordEngine.sweep(repo.recordRows(list)).groupBy { it.workoutId }
            val cards = list.map { w ->
                val done = w.exercises.flatMap { we -> we.sets.filter { it.done }.map { we.exercise.type to it } }
                WorkoutCard(
                    full = w,
                    durationMs = (w.workout.finishedAt ?: w.workout.startedAt) - w.workout.startedAt,
                    volume = done.sumOf { (t, s) -> if (t == ExerciseType.WEIGHT_REPS) (s.weight ?: 0.0) * (s.reps ?: 0) else 0.0 },
                    sets = done.size,
                    prs = hits[w.workout.id].orEmpty(),
                )
            }
            HistoryData(cards, cards.associateBy { it.full.workout.id })
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}
