package io.ride.trainer

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import io.ride.trainer.ride.RideStatus
import io.ride.trainer.ride.pipAutoEnter
import io.ride.trainer.ui.RideNavHost
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import io.ride.trainer.ui.RideTheme

class MainActivity : ComponentActivity() {

    /** The same view model the navigation uses (both are scoped to this activity). */
    private val vm: AppViewModel by viewModels()

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) {
            val app = application as RideApp
            app.bike.connectSaved() // BIKE-4
            app.heartRate.connectSaved() // HR-2
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // LOOK-2: light bar icons over the black background, whatever the system setting.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        permissions.launch(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT))
        if (savedInstanceState == null) handleReminder(intent)
        setContent {
            RideTheme { RideNavHost() }
        }
        // RIDE-34 to RIDE-36: picture-in-picture follows the ride.
        vm.inPip = isInPictureInPictureMode
        addOnPictureInPictureModeChangedListener { vm.inPip = it.isInPictureInPictureMode }
        registerReceiver(pipControl, IntentFilter(ACTION_PIP_PAUSE_RESUME), Context.RECEIVER_NOT_EXPORTED)
        lifecycleScope.launch { vm.session.state.map { it.status }.distinctUntilChanged().collect(::updatePip) }
    }

    override fun onDestroy() {
        unregisterReceiver(pipControl)
        super.onDestroy()
    }

    /** RIDE-36: the window's Pause or Resume button. */
    private val pipControl = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (vm.session.state.value.status == RideStatus.Paused) vm.session.resume() else vm.session.pause()
        }
    }

    /** RIDE-34: shrink into the window on leaving only while a ride is on; RIDE-36: its Pause or Resume button. */
    private fun updatePip(status: RideStatus) {
        val actions = if (pipAutoEnter(status)) {
            val paused = status == RideStatus.Paused
            val tap = PendingIntent.getBroadcast(
                this, 0, Intent(ACTION_PIP_PAUSE_RESUME).setPackage(packageName),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val title = if (paused) "Resume" else "Pause"
            val icon = if (paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause
            listOf(RemoteAction(Icon.createWithResource(this, icon), title, title, tap))
        } else {
            emptyList()
        }
        setPictureInPictureParams(
            PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .setAutoEnterEnabled(pipAutoEnter(status))
                .setActions(actions)
                .build()
        )
    }

    override fun onStart() {
        super.onStart()
        vm.setForeground(true) // BIKE-16
    }

    override fun onStop() {
        super.onStop()
        // BIKE-16: rotating recreates the activity but doesn't count as going to the background.
        if (!isChangingConfigurations) vm.setForeground(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleReminder(intent)
    }

    /** PLAN-32: opened by tapping the morning reminder. */
    private fun handleReminder(intent: Intent) {
        val run = intent.getStringExtra(Reminders.EXTRA_RUN) ?: return
        intent.removeExtra(Reminders.EXTRA_RUN)
        Reminders.clear(this)
        vm.reminderTap.value = AppViewModel.ReminderTap(run, intent.getStringExtra(Reminders.EXTRA_KEY))
    }

    private companion object {
        const val ACTION_PIP_PAUSE_RESUME = "io.ride.trainer.PIP_PAUSE_RESUME"
    }
}
