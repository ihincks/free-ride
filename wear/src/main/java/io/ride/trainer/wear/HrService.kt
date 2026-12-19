package io.ride.trainer.wear

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import androidx.concurrent.futures.await
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.BatchingMode
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.ExerciseConfig
import androidx.health.services.client.data.ExerciseLapSummary
import androidx.health.services.client.data.ExerciseType
import androidx.health.services.client.data.ExerciseUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WatchState(
    val running: Boolean = false,
    val starting: Boolean = false,
    val heartRate: Int? = null,
    val totalKcal: Double? = null,
    val phoneConnected: Boolean = false,
    val error: String? = null,
)

/**
 * Runs a Health Services "stationary biking" exercise so the watch measures heart rate
 * continuously (even with the screen off) and forwards each reading to the phone.
 */
class HrService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val exercise by lazy { HealthServices.getClient(this).exerciseClient }
    private lateinit var phone: PhoneLink

    private val callback = object : ExerciseUpdateCallback {
        override fun onExerciseUpdateReceived(update: ExerciseUpdate) {
            val hr = update.latestMetrics.getData(DataType.HEART_RATE_BPM).lastOrNull()?.value?.toInt()
            val kcal = update.latestMetrics.getData(DataType.CALORIES_TOTAL)?.total
            _state.update {
                it.copy(
                    heartRate = hr ?: it.heartRate,
                    totalKcal = kcal ?: it.totalKcal,
                )
            }
            if (update.exerciseStateInfo.state.isEnded) {
                stopEverything()
                return
            }
            if (hr != null || kcal != null) {
                scope.launch {
                    val s = _state.value
                    phone.sendTelemetry(s.heartRate, s.totalKcal)
                    _state.update { it.copy(phoneConnected = phone.connected) }
                }
            }
        }

        override fun onLapSummaryReceived(lapSummary: ExerciseLapSummary) {}
        override fun onRegistered() {}
        override fun onRegistrationFailed(throwable: Throwable) {
            Log.e(TAG, "Exercise callback registration failed", throwable)
        }
        override fun onAvailabilityChanged(dataType: DataType<*, *>, availability: Availability) {}
    }

    override fun onCreate() {
        super.onCreate()
        phone = PhoneLink(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            scope.launch { endExercise() }
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        if (!_state.value.running && !_state.value.starting) scope.launch { startExercise() }
        return START_NOT_STICKY
    }

    private suspend fun startExercise() {
        _state.update { it.copy(starting = true, error = null) }
        try {
            val caps = exercise.getCapabilitiesAsync().await()
            val type = ExerciseType.BIKING_STATIONARY
            if (type !in caps.supportedExerciseTypes) {
                fail("This watch doesn't support stationary biking")
                return
            }
            val supported = caps.getExerciseTypeCapabilities(type).supportedDataTypes
            val wanted = setOf<DataType<*, *>>(DataType.HEART_RATE_BPM, DataType.CALORIES_TOTAL)
            val config = ExerciseConfig.builder(type)
                .setDataTypes(wanted.filter { it in supported }.toSet())
                .setIsAutoPauseAndResumeEnabled(false)
                .setIsGpsEnabled(false)
            // With the screen off the watch normally batches readings for minutes.
            // Ask for heart rate at least every 5 s so the phone stays live.
            if (BatchingMode.HEART_RATE_5_SECONDS in caps.supportedBatchingModeOverrides) {
                config.setBatchingModeOverrides(setOf(BatchingMode.HEART_RATE_5_SECONDS))
            }
            exercise.setUpdateCallback(callback)
            exercise.startExerciseAsync(config.build()).await()
            _state.update { it.copy(running = true, starting = false) }
            phone.sendState(true)
            _state.update { it.copy(phoneConnected = phone.connected) }
        } catch (e: Exception) {
            Log.e(TAG, "Could not start exercise", e)
            fail(e.message ?: "Could not start heart rate")
        }
    }

    private suspend fun endExercise() {
        try {
            exercise.endExerciseAsync().await()
        } catch (e: Exception) {
            Log.w(TAG, "endExercise: ${e.message}")
        }
        stopEverything()
    }

    private fun stopEverything() {
        scope.launch {
            runCatching { exercise.clearUpdateCallbackAsync(callback).await() }
            phone.sendState(false)
            _state.value = WatchState()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun fail(message: String) {
        _state.value = WatchState(error = message)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Free Ride heart rate", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("Free Ride")
            .setContentText("Sending heart rate to phone")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "HrService"
        private const val CHANNEL = "ride_hr"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "io.ride.trainer.wear.STOP"

        private val _state = MutableStateFlow(WatchState())
        val state: StateFlow<WatchState> = _state.asStateFlow()

        fun start(context: Context) {
            context.startForegroundService(Intent(context, HrService::class.java))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, HrService::class.java).setAction(ACTION_STOP))
        }
    }
}
