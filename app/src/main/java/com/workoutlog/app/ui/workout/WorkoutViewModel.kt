package com.workoutlog.app.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.WorkoutApp
import com.workoutlog.app.data.AppSettings
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.SetType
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WorkoutUi {
    data object Loading : WorkoutUi
    data object None : WorkoutUi
    data class Active(val full: WorkoutFull) : WorkoutUi
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModel(app: WorkoutApp) : ViewModel() {
    private val repo = app.repository
    private val settingsRepo = app.settings
    val restTimer = app.restTimer

    val ui: StateFlow<WorkoutUi> = repo.observeActiveWorkout()
        .map { it?.id }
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

    /** Asks the screen to show the battery optimization prompt once. */
    val showBatteryPrompt = MutableStateFlow(false)

    private fun current() = (ui.value as? WorkoutUi.Active)?.full

    fun setValues(set: WorkoutSet, v: SetValues) = viewModelScope.launch {
        repo.updateSet(set.copy(weight = v.weight, reps = v.reps, durationSec = v.durationSec, distance = v.distance))
    }

    fun setType(set: WorkoutSet, t: SetType) = viewModelScope.launch { repo.updateSet(set.copy(setType = t)) }

    fun toggleDone(we: WorkoutExerciseFull, set: WorkoutSet) = viewModelScope.launch {
        if (set.done) {
            repo.updateSet(set.copy(done = false, completedAt = null))
            return@launch
        }
        // Checking an empty set copies the previous values, like tapping "Previous".
        val prev = previous.value[we.exercise.id]?.getOrNull(we.orderedSets.indexOfFirst { it.id == set.id })
        val filled = if (isEmpty(we.exercise.type, set) && prev != null)
            set.copy(weight = prev.weight, reps = prev.reps, durationSec = prev.durationSec, distance = prev.distance) else set
        repo.updateSet(filled.copy(done = true, completedAt = System.currentTimeMillis()))
        maybeStartRest(we)
    }

    private fun isEmpty(type: ExerciseType, s: WorkoutSet) = when (type) {
        ExerciseType.WEIGHT_REPS, ExerciseType.ASSISTED_BODYWEIGHT -> s.weight == null && s.reps == null
        ExerciseType.BODYWEIGHT_REPS -> s.reps == null
        ExerciseType.DURATION -> s.durationSec == null
        ExerciseType.DISTANCE_TIME -> s.distance == null && s.durationSec == null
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
        repo.updateSet(set.copy(weight = prev.weight, reps = prev.reps, durationSec = prev.durationSec, distance = prev.distance))
    }

    fun addSet(we: WorkoutExerciseFull) = viewModelScope.launch { repo.addSet(we) }
    fun deleteSet(set: WorkoutSet) = viewModelScope.launch { repo.deleteSet(set) }
    fun moveSet(we: WorkoutExerciseFull, set: WorkoutSet, delta: Int) = viewModelScope.launch { repo.moveSet(we, set, delta) }

    fun setNotes(exerciseId: Long, text: String) = viewModelScope.launch { repo.setNotes(exerciseId, text) }
    fun setRest(exerciseId: Long, seconds: Int?) = viewModelScope.launch { repo.setRest(exerciseId, seconds) }
    fun setMoveUp(routineExerciseId: Long, on: Boolean) = viewModelScope.launch { repo.setMoveUp(routineExerciseId, on) }

    fun addExercises(ids: List<Long>) = viewModelScope.launch { current()?.let { repo.addExercisesToWorkout(it.workout.id, ids) } }
    fun removeExercise(weId: Long) = viewModelScope.launch {
        val list = current()?.ordered?.map { it.workoutExercise } ?: return@launch
        val idx = list.indexOfFirst { it.id == weId }
        if (idx >= 0) repo.setWorkoutSuperset(unlinkSuperset(list, idx, { it.supersetGroup }, { w, g -> w.copy(supersetGroup = g) }))
        repo.removeWorkoutExercise(weId)
    }

    fun reorder(weIds: List<Long>) = viewModelScope.launch {
        val byId = current()?.exercises?.associateBy { it.workoutExercise.id } ?: return@launch
        repo.reorderWorkoutExercises(weIds.mapNotNull { byId[it]?.workoutExercise })
    }

    fun superset(sourceWeId: Long, targetWeId: Long) = viewModelScope.launch {
        val list = current()?.ordered?.map { it.workoutExercise } ?: return@launch
        val linked = linkSuperset(
            list, list.indexOfFirst { it.id == sourceWeId }, list.indexOfFirst { it.id == targetWeId },
            { it.supersetGroup }, { w, g -> w.copy(supersetGroup = g) },
        )
        repo.setWorkoutSuperset(linked.mapIndexed { i, w -> w.copy(position = i) })
    }

    fun unsuperset(weId: Long) = viewModelScope.launch {
        val list = current()?.ordered?.map { it.workoutExercise } ?: return@launch
        repo.setWorkoutSuperset(unlinkSuperset(list, list.indexOfFirst { it.id == weId }, { it.supersetGroup }, { w, g -> w.copy(supersetGroup = g) }))
    }

    fun rename(name: String) = viewModelScope.launch { current()?.let { repo.renameWorkout(it.workout, name) } }

    fun discard(then: () -> Unit) = viewModelScope.launch {
        current()?.let { repo.discardWorkout(it.workout.id) }
        restTimer.skip()
        then()
    }

    fun finish(then: (Long) -> Unit) = viewModelScope.launch {
        val f = current() ?: return@launch
        restTimer.skip()
        then(repo.finishWorkout(f.workout.id).workoutId)
    }
}
