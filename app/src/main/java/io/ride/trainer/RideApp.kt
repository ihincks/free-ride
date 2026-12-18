package io.ride.trainer

import android.app.Application
import io.ride.trainer.ble.BikeConnection
import io.ride.trainer.data.ProgramRepository
import io.ride.trainer.watch.WatchLink

/** Holds app-wide singletons so the bike link survives screen rotation and navigation. */
class RideApp : Application() {
    lateinit var programs: ProgramRepository
        private set
    lateinit var bike: BikeConnection
        private set
    lateinit var watch: WatchLink
        private set

    override fun onCreate() {
        super.onCreate()
        programs = ProgramRepository(this)
        bike = BikeConnection(this)
        watch = WatchLink(this).also { it.start() }
    }
}
