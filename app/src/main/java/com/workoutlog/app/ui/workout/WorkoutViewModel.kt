package com.workoutlog.app.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.WorkoutApp
import com.workoutlog.app.data.AppSettings
import com.workoutlog.app.data.PrType
import com.workoutlog.app.ui.describeSet
import kotlinx.coroutines.flow.MutableSharedFlow
import com.workoutlog.app.data.SetType
import com.workoutlog.app.data.WorkoutExercise
import com.workoutlog.app.data.WorkoutExerciseFull
import com.workoutlog.app.data.WorkoutFull
import com.workoutlog.app.data.WorkoutSet
import com.workoutlog.app.ui.SetValues
import com.workoutlog.app.ui.linkSuperset
import com.workoutlog.app.ui.unlinkSuperset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private fun link(list: List<WorkoutExercise>, from: Int, to: Int) =
    linkSuperset(list, from, to, { it.supersetGroup }, { w, g -> w.copy(supersetGroup = g) })

private fun unlink(list: List<WorkoutExercise>, idx: Int) =
    unlinkSuperset(list, idx, { it.supersetGroup }, { w, g -> w.copy(supersetGroup = g) })

sealed interface WorkoutUi {
    data object Loading : WorkoutUi
    data object None : WorkoutUi
    data class Active(val full: WorkoutFull) : WorkoutUi
}

@OptIn(ExperimentalCoroutinesApi::class)
/**
 * Drives the active workout, or, when [editWorkoutId] is set, editing a finished workout
 * (no rest timer, no move-up chips, every set counts as done).
 */
class WorkoutViewModel(private val app: WorkoutApp, val editWorkoutId: Long? = null) : ViewModel() {
    val editing get() = editWorkoutId != null
    private val repo = app.repository
    private val settingsRepo = app.settings
    val restTimer = app.restTimer

    val ui: StateFlow<WorkoutUi> = (if (editWorkoutId != null) flowOf(editWorkoutId) else repo.observeActiveWorkout().map { it?.id })
        .distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(WorkoutUi.None) else repo.observeWorkout(id).map { f -> f?.let { WorkoutUi.Active(it) } ?: WorkoutUi.None } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WorkoutUi.Loading)

    val settings: StateFlow<AppSettings> = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /** Sets from the previous time each exercise was done, keyed by exercise id. */
    val previous: StateFlow<Map<Long, List<WorkoutSet>>> = ui
        .map { (it as? WorkoutUi.Active)?.full }
        .filterNotNull()
        .map { f -> f.workout.id to f.exercises.map { it.exercise.id }.toSet() }
        .distinctUntilChanged()
        .mapLatest { (workoutId, ids) -> ids.associateWith { repo.lastSets(it, workoutId) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** Sets in this workout that are personal records, with what kind. */
    val records: StateFlow<Map<Long, List<PrType>>> = ui
        .map { (it as? WorkoutUi.Active)?.full }
        .filterNotNull()
        // Records depend only on done sets, so typing into an unchecked set doesn't re-run the history query.
        .distinctUntilChangedBy { f -> f.workout.id to f.exercises.map { we -> Triple(we.exercise.id, we.exercise.type, we.sets.filter { it.done }) } }
        .mapLatest { f -> repo.recordHits(f).groupBy({ it.setId }, { it.type }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** New PR messages to celebrate, shown one at a time. */
    val celebrations = MutableSharedFlow<String>(extraBufferCapacity = 8)
    private var celebrated: Set<Pair<Long, PrType>>? = null

    init {
        // Celebrate records the moment a checked set beats the old best.
        if (editWorkoutId == null) viewModelScope.launch {
            records.collect { map ->
                val now = map.flatMap { (id, types) -> types.map { id to it } }.toSet()
                val before = celebrated
                celebrated = now
                if (before == null) return@collect // records already there when the screen opened
                val full = current() ?: return@collect
                (now - before).forEach { (setId, type) ->
                    val we = full.exercises.firstOrNull { e -> e.sets.any { it.id == setId } } ?: return@forEach
                    val set = we.sets.first { it.id == setId }
                    celebrations.tryEmit("New PR · ${we.exercise.name}: ${type.label} (${describeSet(we.exercise.type, set)})")
                }
            }
        }
    }

    /** Asks the screen to show the battery optimization prompt once. */
    val showBatteryPrompt = MutableStateFlow(false)

    private fun current() = (ui.value as? WorkoutUi.Active)?.full

    fun setValues(set: WorkoutSet, v: SetValues) = viewModelScope.launch {
        repo.updateSetValues(set, v.weight, v.reps, v.durationSec, v.distance)
    }

    fun setType(set: WorkoutSet, t: SetType) = viewModelScope.launch { repo.setSetType(set.id, t) }

    fun toggleDone(we: WorkoutExerciseFull, set: WorkoutSet) = viewModelScope.launch {
        if (set.done) {
            repo.setDone(set.id, false)
            return@launch
        }
        // Checking an empty set copies the previous values, like tapping "Previous".
        val prev = previous.value[we.exercise.id]?.getOrNull(we.orderedSets.indexOfFirst { it.id == set.id })
        repo.setDone(set.id, true, we.exercise.type, fillIfEmpty = prev)
        maybeStartRest(we)
    }

    private suspend fun maybeStartRest(we: WorkoutExerciseFull) {
        val s = settingsRepo.current()
        if (!s.restTimerEnabled) return
        // In a superset, rest only after the last exercise of the group.
        val group = we.workoutExercise.supersetGroup
        if (group != null) {
            val members = current()?.ordered?.filter { it.workoutExercise.supersetGroup == group }.orEmpty()
            if (members.isNotEmpty() && members.last().workoutExercise.id != we.workoutExercise.id) return
        }
        restTimer.start(we.exercise.restSeconds ?: s.defaultRestSeconds)
        if (!s.batteryPromptShown) showBatteryPrompt.value = true
    }

    fun batteryPromptHandled() = viewModelScope.launch {
        showBatteryPrompt.value = false
        settingsRepo.setBatteryPromptShown()
    }

    fun copyPrevious(set: WorkoutSet, prev: WorkoutSet) = viewModelScope.launch {
        repo.updateSetValues(set, prev.weight, prev.reps, prev.durationSec, prev.distance)
    }

    fun addSet(we: WorkoutExerciseFull) = viewModelScope.launch { repo.addSet(we, done = editing) }
    fun deleteSet(set: WorkoutSet) = viewModelScope.launch { repo.deleteSet(set) }
    fun moveSet(we: WorkoutExerciseFull, set: WorkoutSet, delta: Int) = viewModelScope.launch { repo.moveSet(we, set, delta) }

    fun setNotes(exerciseId: Long, text: String) = viewModelScope.launch { repo.setNotes(exerciseId, text) }
    fun setRest(exerciseId: Long, seconds: Int?) = viewModelScope.launch { repo.setRest(exerciseId, seconds) }
    fun setMoveUp(routineExerciseId: Long, on: Boolean) = viewModelScope.launch { repo.setMoveUp(routineExerciseId, on) }

    fun addExercises(ids: List<Long>) = viewModelScope.launch { current()?.let { repo.addExercisesToWorkout(it.workout.id, ids, done = editing) } }
    fun removeExercise(weId: Long) = viewModelScope.launch {
        val list = current()?.ordered?.map { it.workoutExercise } ?: return@launch
        val idx = list.indexOfFirst { it.id == weId }
        if (idx >= 0) repo.setWorkoutSuperset(unlink(list, idx))
        repo.removeWorkoutExercise(weId)
    }

    fun reorder(weIds: List<Long>) = viewModelScope.launch {
        val byId = current()?.exercises?.associateBy { it.workoutExercise.id } ?: return@launch
        repo.reorderWorkoutExercises(weIds.mapNotNull { byId[it]?.workoutExercise })
    }

    fun superset(sourceWeId: Long, targetWeId: Long) = viewModelScope.launch {
        val list = current()?.ordered?.map { it.workoutExercise } ?: return@launch
        val linked = link(list, list.indexOfFirst { it.id == sourceWeId }, list.indexOfFirst { it.id == targetWeId })
        repo.setWorkoutSuperset(linked.mapIndexed { i, w -> w.copy(position = i) })
    }

    fun unsuperset(weId: Long) = viewModelScope.launch {
        val list = current()?.ordered?.map { it.workoutExercise } ?: return@launch
        repo.setWorkoutSuperset(unlink(list, list.indexOfFirst { it.id == weId }))
    }

    fun setTimes(start: Long, end: Long) = viewModelScope.launch { current()?.let { repo.setWorkoutTimes(it.workout.id, start, end) } }

    fun rename(name: String) = viewModelScope.launch { current()?.let { repo.renameWorkout(it.workout, name) } }

    /** The screen closes itself once the active workout disappears. */
    fun discard() = viewModelScope.launch {
        current()?.let { repo.discardWorkout(it.workout.id) }
        if (!editing) restTimer.skip()
    }

    fun finish(then: (Long) -> Unit) = viewModelScope.launch {
        val f = current() ?: return@launch
        restTimer.skip()
        val id = repo.finishWorkout(f.workout.id).workoutId
        // Back up to Google Drive in the background if it's turned on.
        if (settings.value.driveEnabled) com.workoutlog.app.data.DriveBackup.schedule(app)
        then(id)
    }
}
