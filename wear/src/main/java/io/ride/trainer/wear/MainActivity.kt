package io.ride.trainer.wear

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { HrScreen() } }
    }
}

/** Wear OS 6 (API 36) replaced BODY_SENSORS with a granular heart-rate permission. */
private val hrPermission =
    if (Build.VERSION.SDK_INT >= 36) "android.permission.health.READ_HEART_RATE" else Manifest.permission.BODY_SENSORS

private val requiredPermissions = arrayOf(hrPermission, Manifest.permission.ACTIVITY_RECOGNITION, Manifest.permission.POST_NOTIFICATIONS)

@Composable
private fun HrScreen() {
    val context = LocalContext.current
    val state by HrService.state.collectAsStateWithLifecycle()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        // Heart rate is the one we can't do without; the others are nice-to-have.
        if (result[hrPermission] == true ||
            ContextCompat.checkSelfPermission(context, hrPermission) == PackageManager.PERMISSION_GRANTED
        ) HrService.start(context)
    }

    fun start() {
        val missing = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) HrService.start(context) else launcher.launch(missing.toTypedArray())
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            state.heartRate?.toString() ?: "--",
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold,
            color = if (state.running) Color(0xFFFF5252) else Color.Unspecified,
        )
        Text("bpm", style = MaterialTheme.typography.labelMedium)
        Text(
            when {
                state.error != null -> state.error!!
                state.starting -> "Starting…"
                state.running && state.phoneConnected -> "Sending to phone"
                state.running -> "Phone not reachable"
                else -> "Tap Start before riding"
            },
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        if (state.running || state.starting) {
            Button(onClick = { HrService.stop(context) }) { Text("Stop") }
        } else {
            Button(onClick = ::start) { Text("Start") }
        }
    }
}
