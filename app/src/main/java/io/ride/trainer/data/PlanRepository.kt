package io.ride.trainer.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.UUID

/**
 * Training plans (specs/08-plans.md): the plans themselves in `plans.json`, and every started plan,
 * active, ended or finished, in `plan-progress.json` (PLAN-10). [dir] is the app's files directory.
 */
class PlanRepository(
    private val dir: File,
    private val starters: () -> List<Plan> = { emptyList() },
    private val onError: (String, Throwable) -> Unit = { _, _ -> },
) {
    @Serializable
    private data class PlanStore(val version: Int = 1, val plans: List<Plan>)

    @Serializable
    private data class ProgressStore(val version: Int = 1, val runs: List<PlanRun>)

    private val plansFile = File(dir, "plans.json")
    private val progressFile = File(dir, "plan-progress.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _plans = MutableStateFlow(
        load(plansFile, PlanStore.serializer(), { it.plans }) {
            // PLAN-22: starters on first launch.
            starters().also { writePlans(it) }
        }
    )
    val plans: StateFlow<List<Plan>> = _plans.asStateFlow()

    private val _runs = MutableStateFlow(load(progressFile, ProgressStore.serializer(), { it.runs }) { emptyList() })
    /** Every started plan, oldest first. */
    val runs: StateFlow<List<PlanRun>> = _runs.asStateFlow()

    fun get(id: String): Plan? = _plans.value.firstOrNull { it.id == id }

    /** PLAN-4: the active run, if any. */
    fun active(today: LocalDate): PlanRun? = _runs.value.lastOrNull { it.active(today) }

    /** PLAN-9: the most recent run, if it finished rather than being ended. */
    fun justFinished(today: LocalDate): PlanRun? = _runs.value.lastOrNull()?.takeIf { it.finished(today) }

    /** Saves [plan]. If it's the active plan, its days not yet done follow the change (PLAN-7). */
    fun save(plan: Plan, today: LocalDate) {
        val list = _plans.value.toMutableList()
        val i = list.indexOfFirst { it.id == plan.id }
        if (i >= 0) list[i] = plan else list.add(plan)
        updatePlans(list)
        active(today)?.takeIf { it.planId == plan.id }?.let { run -> replaceRun(run.replan(plan)) }
    }

    /** PLAN-12: deleting the active plan ends it first. */
    fun delete(id: String, today: LocalDate) {
        active(today)?.takeIf { it.planId == id }?.let { end(today) }
        updatePlans(_plans.value.filterNot { it.id == id })
    }

    fun duplicate(id: String): Plan? {
        val p = get(id) ?: return null
        val copy = p.copy(
            id = UUID.randomUUID().toString(),
            name = "${p.name} (copy)",
            weeks = p.weeks.map { w -> w.copy(days = w.days.map { it?.withNewIds() }) },
        )
        updatePlans(_plans.value + copy)
        return copy
    }

    /** PLAN-22: adds back any starter whose name is missing. */
    fun restoreStarters() {
        val names = _plans.value.map { it.name }.toSet()
        updatePlans(_plans.value + starters().filterNot { it.name in names })
    }

    /** PLAN-4: starting a plan ends any other active one. */
    fun start(planId: String, start: LocalDate, today: LocalDate) {
        val plan = get(planId) ?: return
        end(today)
        updateRuns(_runs.value + startRun(plan, start))
    }

    /** PLAN-8. */
    fun end(today: LocalDate) {
        val run = active(today) ?: return
        replaceRun(run.end(today))
    }

    /** PLAN-5: a saved ride started from plan day [key] (PLAN-28) counts for it if long enough. */
    fun onRideSaved(runId: String, key: String, rideId: String, riddenSec: Int) {
        val run = _runs.value.firstOrNull { it.id == runId } ?: return
        run.withRide(key, rideId, riddenSec)?.let(::replaceRun)
    }

    /** PLAN-24: moves the active plan's day [key] to [to]. Returns false if it can't go there. */
    fun moveDay(key: String, to: LocalDate, today: LocalDate): Boolean {
        val moved = active(today)?.move(key, to, today) ?: return false
        replaceRun(moved)
        return true
    }

    /** PLAN-5: a deleted ride stops counting. */
    fun onRideDeleted(rideId: String) {
        val changed = _runs.value.map { it.withoutRide(rideId) ?: it }
        if (changed != _runs.value) updateRuns(changed)
    }

    fun run(id: String): PlanRun? = _runs.value.firstOrNull { it.id == id }

    private fun replaceRun(run: PlanRun) = updateRuns(_runs.value.map { if (it.id == run.id) run else it })

    private fun updatePlans(list: List<Plan>) {
        _plans.value = list
        writePlans(list)
    }

    private fun writePlans(list: List<Plan>) =
        writeAtomically(plansFile, json.encodeToString(PlanStore.serializer(), PlanStore(plans = list)))

    private fun updateRuns(list: List<PlanRun>) {
        _runs.value = list
        writeAtomically(progressFile, json.encodeToString(ProgressStore.serializer(), ProgressStore(runs = list)))
    }

    /** PROG-3, PROG-5 for plans: unknown fields ignored, and an unreadable file kept as `.broken.json`. */
    private fun <S, T> load(file: File, serializer: KSerializer<S>, get: (S) -> List<T>, missing: () -> List<T>): List<T> {
        if (!file.exists()) return missing()
        return try {
            get(json.decodeFromString(serializer, file.readText()))
        } catch (e: Exception) {
            onError("Could not read ${file.name}; keeping a backup", e)
            file.copyTo(File(dir, file.nameWithoutExtension + ".broken.json"), overwrite = true)
            emptyList()
        }
    }
}
