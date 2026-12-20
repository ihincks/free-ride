package io.ride.trainer.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * Stores workouts as JSON in [dir], the app's files directory (PROG-3, PROG-17).
 * Before 2026-12-20 they were "programs", in `programs.json`; that file is read once if there's no
 * `workouts.json` yet, and left in place as a backup.
 */
class WorkoutRepository(
    private val dir: File,
    private val onError: (String, Throwable) -> Unit = { _, _ -> },
) {
    @Serializable
    private data class Store(val version: Int = 2, val workouts: List<Workout>)

    @Serializable
    private data class LegacyStore(val version: Int = 1, val programs: List<Workout>)

    private val file = File(dir, "workouts.json")
    private val legacy = File(dir, "programs.json")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    private val _workouts = MutableStateFlow(load())
    val workouts: StateFlow<List<Workout>> = _workouts.asStateFlow()

    fun get(id: String): Workout? = _workouts.value.firstOrNull { it.id == id }

    fun save(workout: Workout) {
        val list = _workouts.value.toMutableList()
        val i = list.indexOfFirst { it.id == workout.id }
        if (i >= 0) list[i] = workout else list.add(workout)
        update(list)
    }

    fun delete(id: String) = update(_workouts.value.filterNot { it.id == id })

    /** PROG-9. */
    fun duplicate(id: String) {
        val w = get(id) ?: return
        save(w.withNewIds().copy(name = "${w.name} (copy)"))
    }

    /** PROG-6: adds back any starter whose name is missing. */
    fun restoreDefaults() {
        val existing = _workouts.value.map { it.name }.toSet()
        update(_workouts.value + DefaultWorkouts.all().filterNot { it.name in existing })
    }

    private fun update(list: List<Workout>) {
        _workouts.value = list
        write(list)
    }

    private fun write(list: List<Workout>) =
        writeAtomically(file, json.encodeToString(Store.serializer(), Store(workouts = list)))

    private fun load(): List<Workout> {
        val (source, read) = when {
            file.exists() -> file to { json.decodeFromString(Store.serializer(), file.readText()).workouts }
            legacy.exists() -> legacy to { json.decodeFromString(LegacyStore.serializer(), legacy.readText()).programs }
            else -> {
                val defaults = DefaultWorkouts.all()
                write(defaults)
                return defaults
            }
        }
        return try {
            read().also { if (source == legacy) write(it) } // PROG-17: migrate, keeping programs.json
        } catch (e: Exception) {
            // PROG-5: keep the unreadable file before falling back to the starters.
            onError("Could not read ${source.name}; keeping a backup", e)
            source.copyTo(File(dir, source.nameWithoutExtension + ".broken.json"), overwrite = true)
            DefaultWorkouts.all()
        }
    }
}

/** A copy with new ids for the workout and each segment (PROG-9, PLAN-2). */
fun Workout.withNewIds(): Workout = copy(
    id = UUID.randomUUID().toString(),
    segments = segments.map { it.copy(id = UUID.randomUUID().toString()) },
)
