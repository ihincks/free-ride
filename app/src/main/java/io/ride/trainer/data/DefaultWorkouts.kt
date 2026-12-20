package io.ride.trainer.data

import kotlin.math.roundToInt

/**
 * Starter workouts (PROG-6, PROG-18). Zones are the main target; resistance levels are hints, rough
 * guesses for the C6's 0–100 scale. Edit to taste.
 */
object DefaultWorkouts {

    private fun seg(name: String, min: Double, zone: Int, res: Int?, cad: Int?) =
        Segment(name = name, durationSec = (min * 60).roundToInt(), zone = zone, targetResistance = res, targetCadence = cad)

    fun all(): List<Workout> = listOf(
        Workout(
            name = "Easy Spin 20",
            segments = listOf(
                seg("Warm-up", 5.0, 1, 20, 85),
                seg("Steady", 10.0, 2, 30, 90),
                seg("Cool-down", 5.0, 1, 15, 80),
            ),
        ),
        Workout(
            name = "Intervals 6×1",
            segments = buildList {
                add(seg("Warm-up", 8.0, 1, 25, 85))
                repeat(6) { i ->
                    add(seg("Hard ${i + 1}/6", 1.0, 5, 50, 95))
                    add(seg("Recover", 2.0, 1, 25, 85))
                }
                add(seg("Cool-down", 5.0, 1, 15, 80))
            },
        ),
        Workout(
            name = "Climb Pyramid",
            segments = listOf(
                seg("Warm-up", 5.0, 1, 25, 85),
                seg("Climb 1", 3.0, 3, 35, 80),
                seg("Climb 2", 3.0, 3, 45, 75),
                seg("Summit", 3.0, 4, 55, 70),
                seg("Climb 2", 3.0, 3, 45, 75),
                seg("Climb 1", 3.0, 3, 35, 80),
                seg("Cool-down", 5.0, 1, 15, 80),
            ),
        ),
        Workout(
            name = "Tempo 2×10",
            segments = listOf(
                seg("Warm-up", 5.0, 1, 25, 85),
                seg("Tempo 1", 10.0, 3, 40, 90),
                seg("Easy", 3.0, 1, 20, 85),
                seg("Tempo 2", 10.0, 3, 40, 90),
                seg("Cool-down", 5.0, 1, 15, 80),
            ),
        ),
        // PROG-21: interval formats from the sport-science literature.
        Workout(
            name = "Norwegian 4×4",
            segments = buildList {
                add(seg("Warm-up", 10.0, 1, 25, 85))
                repeat(4) { i ->
                    add(seg("Hard ${i + 1}/4", 4.0, 5, 50, 90))
                    if (i < 3) add(seg("Active recovery", 3.0, 2, 30, 85))
                }
                add(seg("Cool-down", 5.0, 1, 15, 80))
            },
        ),
        Workout(
            name = "Tabata 2×8",
            segments = buildList {
                add(seg("Warm-up", 10.0, 1, 25, 85))
                repeat(2) { set ->
                    repeat(8) { i ->
                        add(seg("All out ${i + 1}/8", 20.0 / 60, 5, 55, 105))
                        add(seg("Rest", 10.0 / 60, 1, 15, 70))
                    }
                    if (set == 0) add(seg("Between sets", 4.0, 1, 20, 80))
                }
                add(seg("Cool-down", 5.0, 1, 15, 80))
            },
        ),
        Workout(
            name = "Rønnestad 30/15",
            segments = buildList {
                add(seg("Warm-up", 10.0, 1, 25, 85))
                repeat(3) { set ->
                    repeat(13) { i ->
                        add(seg("Set ${set + 1} · ${i + 1}/13", 0.5, 5, 50, 100))
                        add(seg("Ease", 0.25, 1, 20, 80))
                    }
                    if (set < 2) add(seg("Between sets", 3.0, 1, 20, 80))
                }
                add(seg("Cool-down", 5.0, 1, 15, 80))
            },
        ),
        Workout(
            name = "Sweet Spot 3×10",
            segments = buildList {
                add(seg("Warm-up", 8.0, 1, 25, 85))
                repeat(3) { i ->
                    add(seg("Sweet spot ${i + 1}/3", 10.0, 4, 50, 88))
                    if (i < 2) add(seg("Easy", 5.0, 2, 30, 85))
                }
                add(seg("Cool-down", 5.0, 1, 15, 80))
            },
        ),
        Workout(
            name = "Sprints 6×30",
            segments = buildList {
                add(seg("Warm-up", 10.0, 1, 25, 85))
                repeat(6) { i ->
                    add(seg("Sprint ${i + 1}/6", 0.5, 5, 65, 110))
                    if (i < 5) add(seg("Recover", 4.0, 1, 20, 80))
                }
                add(seg("Cool-down", 5.0, 1, 15, 80))
            },
        ),
        Workout(
            name = "Endurance 45",
            segments = buildList {
                add(seg("Warm-up", 5.0, 1, 20, 85))
                repeat(5) { i ->
                    add(seg("Steady", 6.0, 2, 30, 90))
                    add(seg("Spin-up ${i + 1}/5", 1.0, 2, 20, 110))
                }
                add(seg("Cool-down", 5.0, 1, 15, 80))
            },
        ),
    )
}
