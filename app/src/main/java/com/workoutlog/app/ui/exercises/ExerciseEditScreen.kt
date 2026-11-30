package com.workoutlog.app.ui.exercises

import android.net.Uri
import com.workoutlog.app.ui.appBarColors
import com.workoutlog.app.ui.DecoShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.workoutlog.app.data.Exercise
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.Repository
import com.workoutlog.app.ui.appViewModel
import com.workoutlog.app.ui.fmtRest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ExerciseEditViewModel(private val repo: Repository, val id: Long) : ViewModel() {
    var loaded by mutableStateOf(id == 0L)
        private set
    var original: Exercise? = null
        private set
    var name by mutableStateOf("")
    var muscle by mutableStateOf("")
    var equipment by mutableStateOf("")
    var type by mutableStateOf(ExerciseType.WEIGHT_REPS)
    var notes by mutableStateOf("")
    var rest by mutableStateOf<Int?>(null)
    var photoPath by mutableStateOf<String?>(null)
    private val newPhotos = mutableListOf<String>()

    init {
        if (id != 0L) viewModelScope.launch {
            repo.getExercise(id)?.let { e ->
                original = e
                name = e.name; muscle = e.muscleGroup; equipment = e.equipment; type = e.type
                notes = e.notes; rest = e.restSeconds; photoPath = e.photoPath
            }
            loaded = true
        }
    }

    fun setPhoto(path: String?) {
        // Remove a photo picked during this edit that is now being replaced.
        photoPath?.let { if (it in newPhotos) { Photos.delete(it); newPhotos.remove(it) } }
        if (path != null) newPhotos += path
        photoPath = path
    }

    /** Set once Save or Delete is tapped, so a double tap can't save twice or close two screens. */
    private var busy = false

    fun save(done: () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch { saveNow(); done() }
    }

    private suspend fun saveNow() {
        val base = original ?: Exercise(name = "")
        repo.saveExercise(
            base.copy(
                name = name.trim(), muscleGroup = muscle, equipment = equipment, type = type,
                notes = notes, restSeconds = rest, photoPath = photoPath,
            )
        )
        original?.photoPath?.let { if (it != photoPath) Photos.delete(it) }
        newPhotos.clear()
    }

    fun delete(done: () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            if (id != 0L) repo.deleteExercise(id)
            done()
        }
    }

    override fun onCleared() {
        // Discard photos that were picked but never saved.
        newPhotos.forEach { Photos.delete(it) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseEditScreen(id: Long, onBack: () -> Unit) {
    val vm = appViewModel(key = "exercise-$id") { ExerciseEditViewModel(it.repository, id) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    var viewPhoto by remember { mutableStateOf(false) }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    fun import(uri: Uri) = scope.launch {
        val path = withContext(Dispatchers.IO) { Photos.importImage(context, uri) }
        if (path != null) vm.setPhoto(path)
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let { import(it) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) import(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                title = { Text(if (id == 0L) "New exercise" else "Edit exercise") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") }
                    TextButton(enabled = vm.name.isNotBlank(), onClick = { vm.save(onBack) }) { Text("Save") }
                },
            )
        },
    ) { pad ->
        if (!vm.loaded) return@Scaffold
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ExerciseThumb(vm.photoPath, size = 96, onClick = { viewPhoto = true })
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(shape = DecoShape, onClick = {
                            cameraUri = Photos.cameraUri(context).also { camera.launch(it) }
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.PhotoCamera, null); Spacer(Modifier.size(6.dp)); Text("Camera")
                        }
                        OutlinedButton(shape = DecoShape, onClick = {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.PhotoLibrary, null); Spacer(Modifier.size(6.dp)); Text("Gallery")
                        }
                    }
                    if (vm.photoPath != null) TextButton(onClick = { vm.setPhoto(null) }) { Text("Remove photo") }
                }
            }
            OutlinedTextField(
                value = vm.name, onValueChange = { vm.name = it }, label = { Text("Name") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            DropdownField("Muscle group", vm.muscle, listOf("") + MUSCLE_GROUPS, { it.ifEmpty { "None" } }, { vm.muscle = it }, Modifier.fillMaxWidth())
            DropdownField("Equipment", vm.equipment, listOf("") + EQUIPMENT, { it.ifEmpty { "None" } }, { vm.equipment = it }, Modifier.fillMaxWidth())
            DropdownField("Exercise type", vm.type, ExerciseType.entries, { it.label }, { vm.type = it }, Modifier.fillMaxWidth())
            DropdownField(
                "Rest timer", vm.rest, listOf<Int?>(null) + REST_CHOICES,
                { it?.let(::fmtRest) ?: "Default (from settings)" }, { vm.rest = it }, Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = vm.notes, onValueChange = { vm.notes = it }, label = { Text("Notes") },
                placeholder = { Text("e.g. seat on notch 4, grip just outside shoulders") },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
            Button(shape = DecoShape, 
                enabled = vm.name.isNotBlank(), onClick = { vm.save(onBack) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text("Save") }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete exercise?") },
            text = { Text("It will be removed from your list and from routines. Past workouts keep their history.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onBack) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
    if (viewPhoto && vm.photoPath != null) PhotoViewer(vm.photoPath!!) { viewPhoto = false }
}

@Composable
fun PhotoViewer(path: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(model = File(path), contentDescription = "Exercise photo", modifier = Modifier.fillMaxWidth())
        }
    }
}

