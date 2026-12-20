package io.ride.trainer.data

/**
 * Starter workouts (PROG-6, PROG-18). Zones are the main target; resistance levels are hints, rough
 * guesses for the C6's 0–100 scale. Edit to taste.
 */
object DefaultWorkouts {

    private fun seg(name: String, min: Double, zone: Int, res: Int?, cad: Int?) =
        Segment(name = name, durationSec = (min * 60).toInt(), zone = zone, targetResistance = res, targetCadence = cad)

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
    )
}
