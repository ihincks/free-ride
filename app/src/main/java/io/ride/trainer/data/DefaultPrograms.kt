package io.ride.trainer.data

/**
 * Starter programs. Resistance levels are guesses for the C6's 0–100 scale; edit to taste.
 */
object DefaultPrograms {

    private fun seg(name: String, min: Double, res: Int?, cad: Int?) =
        Segment(name = name, durationSec = (min * 60).toInt(), targetResistance = res, targetCadence = cad)

    fun all(): List<Program> = listOf(
        Program(
            name = "Easy Spin 20",
            segments = listOf(
                seg("Warm-up", 5.0, 20, 85),
                seg("Steady", 10.0, 30, 90),
                seg("Cool-down", 5.0, 15, 80),
            ),
        ),
        Program(
            name = "Intervals 6×1",
            segments = buildList {
                add(seg("Warm-up", 8.0, 25, 85))
                repeat(6) { i ->
                    add(seg("Hard ${i + 1}/6", 1.0, 50, 95))
                    add(seg("Recover", 2.0, 25, 85))
                }
                add(seg("Cool-down", 5.0, 15, 80))
            },
        ),
        Program(
            name = "Climb Pyramid",
            segments = listOf(
                seg("Warm-up", 5.0, 25, 85),
                seg("Climb 1", 3.0, 35, 80),
                seg("Climb 2", 3.0, 45, 75),
                seg("Summit", 3.0, 55, 70),
                seg("Climb 2", 3.0, 45, 75),
                seg("Climb 1", 3.0, 35, 80),
                seg("Cool-down", 5.0, 15, 80),
            ),
        ),
        Program(
            name = "Tempo 2×10",
            segments = listOf(
                seg("Warm-up", 5.0, 25, 85),
                seg("Tempo 1", 10.0, 40, 90),
                seg("Easy", 3.0, 20, 85),
                seg("Tempo 2", 10.0, 40, 90),
                seg("Cool-down", 5.0, 15, 80),
            ),
        ),
    )
}
