package io.ride.trainer

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import io.ride.trainer.ui.RideNavHost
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
}
