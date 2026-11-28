package com.workoutlog.app.ui.exercises

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workoutlog.app.data.Exercise
import com.workoutlog.app.data.Repository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExercisesViewModel(private val repo: Repository) : ViewModel() {
    val exercises: StateFlow<List<Exercise>> =
        repo.observeExercises().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun create(e: Exercise, then: (Long) -> Unit = {}) = viewModelScope.launch { then(repo.saveExercise(e)) }
}
