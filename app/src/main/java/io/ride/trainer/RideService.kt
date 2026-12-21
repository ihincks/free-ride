package io.ride.trainer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import io.ride.trainer.ride.RideStatus
import io.ride.trainer.ride.rideNotice
import io.ride.trainer.ride.rideNoticeKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/**
 * RIDE-39: a foreground service that runs while a ride is running or paused, so Android keeps the app, its
 * Bluetooth links and cues going with nothing on screen. Its notification is RIDE-40's.
 * [ActiveRide] starts and stops it; it just shows the ride.
 */
class RideService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watching: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val session = (application as RideApp).active.session
        try {
            startForeground(NOTIFICATION_ID, build(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } catch (e: Exception) {
            // RIDE-39: e.g. no Bluetooth permission on Android 14+. The ride carries on without the service.
            Log.w("RideService", "Couldn't start the ride service", e)
            stopSelf()
            return START_NOT_STICKY
        }
        if (watching == null) {
            watching = scope.launch {
                session.state.distinctUntilChangedBy(::rideNoticeKey).collect {
                    if (it.status == RideStatus.Running || it.status == RideStatus.Paused) {
                        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, build(this@RideService))
                    }
                }
            }
        }
        // A ride lost with the app can't be picked up again, so there's nothing to restart for.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "ride-in-progress"
        private const val NOTIFICATION_ID = 2

        /** RIDE-40: silent, separate from plan reminders. */
        fun createChannel(context: Context) {
            val channel = NotificationChannel(CHANNEL, "Ride in progress", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows the ride while it runs in the background"
                setSound(null, null)
                enableVibration(false)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        /** RIDE-40: the notification for the ride as it is now. */
        private fun build(context: Context): Notification {
            val state = (context.applicationContext as RideApp).active.session.state.value
            val n = rideNotice(state)
            // RIDE-37: tapping opens the app, which goes to the ride screen.
            val open = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val tap = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val b = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(n.title)
                .setContentText(n.text)
                .setContentIntent(tap)
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .addAction(
                    if (n.paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                    if (n.paused) "Resume" else "Pause",
                    RideControlReceiver.pauseResume(context),
                )
            val offset = n.chronoOffsetMs
            if (offset != null) {
                b.setUsesChronometer(true)
                    .setChronometerCountDown(n.countDown)
                    .setShowWhen(true)
                    .setWhen(System.currentTimeMillis() + offset)
            } else {
                b.setShowWhen(false)
            }
            return b.build()
        }

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, RideService::class.java))
            } catch (e: Exception) {
                // Android 12+ refuses a start from the background. Rides start on screen, so this shouldn't happen.
                Log.w("RideService", "Couldn't start the ride service", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RideService::class.java))
        }
    }
}

/** RIDE-36, RIDE-40: the Pause or Resume button of the picture-in-picture window and the ride's notification. */
class RideControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val session = (context.applicationContext as RideApp).active.session
        if (session.state.value.status == RideStatus.Paused) session.resume() else session.pause()
    }

    companion object {
        fun pauseResume(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 0, Intent(context, RideControlReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
