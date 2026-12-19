package io.ride.trainer

import android.app.Application
import android.util.Log
import io.ride.trainer.ble.BikeConnection
import io.ride.trainer.ble.HeartRateSensor
import io.ride.trainer.data.ProgramRepository
import io.ride.trainer.data.RideHistory

/** Holds app-wide singletons so the bike link survives screen rotation and navigation. */
class RideApp : Application() {
    lateinit var programs: ProgramRepository
        private set
    lateinit var history: RideHistory
        private set
    lateinit var bike: BikeConnection
        private set
    lateinit var heartRate: HeartRateSensor
        private set

    override fun onCreate() {
        super.onCreate()
        programs = ProgramRepository(this)
        history = RideHistory(filesDir) { msg, e -> Log.e("RideHistory", msg, e) }
        bike = BikeConnection(this)
        heartRate = HeartRateSensor(this)
    }
}
