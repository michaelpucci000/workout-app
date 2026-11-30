package com.workoutlog.app.ui.exercises

val MUSCLE_GROUPS = listOf(
    "Chest", "Back", "Shoulders", "Biceps", "Triceps", "Forearms", "Abs",
    "Quads", "Hamstrings", "Glutes", "Calves", "Full body", "Cardio", "Other",
)

/** Optional finer targets under each main group. Groups not listed here have none. */
val MUSCLE_SUBGROUPS: Map<String, List<String>> = mapOf(
    "Chest" to listOf("Upper chest", "Mid chest", "Lower chest"),
    "Back" to listOf(
        "Upper lats", "Lower lats", "Teres major", "Upper traps", "Mid traps", "Lower traps",
        "Rhomboids", "Lower back",
    ),
    "Shoulders" to listOf("Front delts", "Side delts", "Rear delts", "Rotator cuff"),
    "Biceps" to listOf("Long head", "Short head", "Brachialis"),
    "Triceps" to listOf("Long head", "Lateral head", "Medial head"),
    "Forearms" to listOf("Brachioradialis", "Wrist flexors", "Wrist extensors", "Grip"),
    "Abs" to listOf("Upper abs", "Lower abs", "Obliques", "Deep core"),
    "Quads" to listOf("Rectus femoris", "Outer quad", "Inner quad (VMO)", "Adductors", "Hip flexors"),
    "Hamstrings" to listOf("Outer hamstrings", "Inner hamstrings"),
    "Glutes" to listOf("Glute max", "Glute med", "Glute min"),
    "Calves" to listOf("Gastrocnemius", "Soleus", "Tibialis"),
)

/*
 * An exercise's muscle group is stored as one text value: the main group ("Back"), or the main
 * group and a sub-group joined by [MUSCLE_SEPARATOR] ("Back / Upper lats"). Values saved before
 * sub-groups existed are plain main groups, so they need no migration and backups stay compatible.
 */
const val MUSCLE_SEPARATOR = " / "

/** The main group of a stored muscle value: "Back / Upper lats" gives "Back". */
fun muscleMain(value: String): String = value.substringBefore(MUSCLE_SEPARATOR).trim()

/** The sub-group of a stored muscle value, or "" when there is none. */
fun muscleSub(value: String): String =
    if (MUSCLE_SEPARATOR in value) value.substringAfter(MUSCLE_SEPARATOR).trim() else ""

/** Joins a main group and an optional sub-group into the stored value. */
fun muscleValue(main: String, sub: String): String =
    if (main.isBlank() || sub.isBlank()) main else main + MUSCLE_SEPARATOR + sub

val EQUIPMENT = listOf(
    "Barbell", "Dumbbell", "Machine", "Cable", "Smith machine", "Bodyweight",
    "Kettlebell", "Band", "Plate", "Other",
)

/** Rest choices in seconds for pickers. */
val REST_CHOICES = listOf(30, 45, 60, 75, 90, 105, 120, 150, 180, 210, 240, 300)
