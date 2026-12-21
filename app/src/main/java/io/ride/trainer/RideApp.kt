package io.ride.trainer

import android.app.Application
import android.util.Log
import io.ride.trainer.ble.BikeConnection
import io.ride.trainer.ble.HeartRateSensor
import io.ride.trainer.data.WorkoutRepository
import io.ride.trainer.data.PlanGenerator
import io.ride.trainer.data.PlanRepository
import io.ride.trainer.data.RideHistory
import io.ride.trainer.data.Settings

/** Holds app-wide singletons so the bike link survives screen rotation and navigation. */
class RideApp : Application() {
    lateinit var workouts: WorkoutRepository
        private set
    lateinit var history: RideHistory
        private set
    lateinit var settings: Settings
        private set
    lateinit var plans: PlanRepository
        private set
    lateinit var bike: BikeConnection
        private set
    lateinit var heartRate: HeartRateSensor
        private set
    /** RIDE-37: the ride, kept here so it outlives the activity. */
    lateinit var active: ActiveRide
        private set

    override fun onCreate() {
        super.onCreate()
        workouts = WorkoutRepository(filesDir) { msg, e -> Log.e("WorkoutRepository", msg, e) }
        settings = Settings(this)
        plans = PlanRepository(filesDir, PlanGenerator::starters) { msg, e -> Log.e("PlanRepository", msg, e) }
        history = RideHistory(filesDir) { msg, e -> Log.e("RideHistory", msg, e) }
        bike = BikeConnection(this)
        heartRate = HeartRateSensor(this)
        active = ActiveRide(this)
        // PLAN-33: the reminder's alarm is set again whenever the app starts, in case it was lost.
        Reminders.createChannel(this)
        RideService.createChannel(this) // RIDE-40
        Reminders.schedule(this)
    }
}
