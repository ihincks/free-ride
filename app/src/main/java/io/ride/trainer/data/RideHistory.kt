package io.ride.trainer.data

import io.ride.trainer.ride.RideRecord
import io.ride.trainer.ride.RideTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Saved rides (specs/06-history.md): an index in `history.json` and one `rides/<id>.json` per ride
 * with its samples. [dir] is the app's files directory.
 */
class RideHistory(
    private val dir: File,
    private val onError: (String, Throwable) -> Unit = { _, _ -> },
) {
    @Serializable
    private data class Store(val version: Int = 1, val rides: List<RideRecord>)

    private val index = File(dir, "history.json")
    private val tracks = File(dir, "rides")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _rides = MutableStateFlow(load())
    /** Newest first (HIST-7). */
    val rides: StateFlow<List<RideRecord>> = _rides.asStateFlow()

    fun get(id: String): RideRecord? = _rides.value.firstOrNull { it.id == id }

    /** HIST-1. The track is written first, so the index never points at a ride with no data file. */
    fun add(record: RideRecord, track: RideTrack) {
        writeAtomically(trackFile(record.id), json.encodeToString(RideTrack.serializer(), track))
        update(listOf(record) + _rides.value.filterNot { it.id == record.id })
    }

    /** HIST-5. */
    fun delete(id: String) {
        update(_rides.value.filterNot { it.id == id })
        trackFile(id).delete()
    }

    /** HIST-4: null if the sample file is missing or unreadable. */
    fun track(id: String): RideTrack? {
        val f = trackFile(id)
        if (!f.exists()) return null
        return try {
            json.decodeFromString(RideTrack.serializer(), f.readText())
        } catch (e: Exception) {
            onError("Could not read ${f.name}", e)
            null
        }
    }

    private fun trackFile(id: String) = File(tracks, "$id.json")

    private fun update(list: List<RideRecord>) {
        val sorted = list.sortedByDescending { it.startedAt }
        _rides.value = sorted
        writeAtomically(index, json.encodeToString(Store.serializer(), Store(rides = sorted)))
    }

    private fun load(): List<RideRecord> {
        if (!index.exists()) return emptyList()
        return try {
            json.decodeFromString(Store.serializer(), index.readText()).rides.sortedByDescending { it.startedAt }
        } catch (e: Exception) {
            onError("Could not read history.json; keeping a backup", e)
            index.copyTo(File(dir, "history.broken.json"), overwrite = true)
            emptyList()
        }
    }
}

/** HIST-7: number of rides and total ridden seconds that started in the last [days] days. */
fun recentTotals(rides: List<RideRecord>, nowMs: Long, days: Int = 7): Pair<Int, Int> {
    val since = nowMs - days * 24L * 60 * 60 * 1000
    val recent = rides.filter { it.startedAt >= since }
    return recent.size to recent.sumOf { it.summary.durationSec }
}
