package io.ride.trainer.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/** Stores programs as a JSON file in the app's private storage. */
class ProgramRepository(context: Context) {

    @Serializable
    private data class Store(val version: Int = 1, val programs: List<Program>)

    private val file = File(context.filesDir, "programs.json")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    private val _programs = MutableStateFlow(load())
    val programs: StateFlow<List<Program>> = _programs.asStateFlow()

    fun get(id: String): Program? = _programs.value.firstOrNull { it.id == id }

    fun save(program: Program) {
        val list = _programs.value.toMutableList()
        val i = list.indexOfFirst { it.id == program.id }
        if (i >= 0) list[i] = program else list.add(program)
        update(list)
    }

    fun delete(id: String) = update(_programs.value.filterNot { it.id == id })

    fun duplicate(id: String) {
        val p = get(id) ?: return
        save(
            p.copy(
                id = UUID.randomUUID().toString(),
                name = "${p.name} (copy)",
                segments = p.segments.map { it.copy(id = UUID.randomUUID().toString()) },
            )
        )
    }

    fun restoreDefaults() {
        val existing = _programs.value.map { it.name }.toSet()
        update(_programs.value + DefaultPrograms.all().filterNot { it.name in existing })
    }

    private fun update(list: List<Program>) {
        _programs.value = list
        // Write to a temp file then rename, so a crash mid-write can't corrupt saved programs.
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(Store.serializer(), Store(programs = list)))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }

    private fun load(): List<Program> {
        if (!file.exists()) {
            val defaults = DefaultPrograms.all()
            file.writeText(json.encodeToString(Store.serializer(), Store(programs = defaults)))
            return defaults
        }
        return try {
            json.decodeFromString(Store.serializer(), file.readText()).programs
        } catch (e: Exception) {
            Log.e("ProgramRepository", "Could not read programs.json; keeping a backup", e)
            file.copyTo(File(file.parentFile, "programs.broken.json"), overwrite = true)
            DefaultPrograms.all()
        }
    }
}
