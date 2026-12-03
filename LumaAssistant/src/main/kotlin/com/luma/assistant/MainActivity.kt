package com.luma.assistant

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.luma.assistant.ipc.AssistantServiceInfo

/**
 * Luma Assistant's own (deliberately plain) status screen.
 *
 * The assistant is a separate APK with its own identity, so it does not render Luma's
 * glass — it shows what it is, which contract it speaks and what it is allowed to do.
 * Keeping it minimal also keeps the assistant's attack surface and resource usage small.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AssistantStatusScreen(context = this)
                }
            }
        }
    }
}

@Composable
private fun AssistantStatusScreen(context: Context) {
    val declaresPermission = AssistantServiceInfo.declaresBindPermission(context.packageManager, context.packageName)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Luma Assistant", style = MaterialTheme.typography.headlineMedium)
        Text(
            "A separate native Android application. It never starts itself, never holds a " +
                "wakelock and has no microphone or network permission.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
        )

        StatusCard(
            title = "IPC contract",
            rows = listOf(
                "Version" to AssistantServiceInfo.CONTRACT_VERSION.toString(),
                "Bind permission" to AssistantServiceInfo.BIND_PERMISSION,
                "Permission declared" to if (declaresPermission) "Yes" else "No — this build would be rejected",
                "Transport" to "Messenger over a bound service",
            ),
        )

        StatusCard(
            title = "What this build can do",
            rows = listOf(
                "Typed commands" to "flashlight on/off · set alarm 7:30 · open display settings · call a number · open an app",
                "Typed requests" to "launch app · open system settings · flashlight · dial · create alarm",
                "Alarm / timer apps" to "handed to your clock app, which confirms",
                "Needs Luma OS" to "rendering profile, app glass, media — handled by Luma OS, not here",
                "Voice interaction" to "Not implemented — no microphone permission",
            ),
        )

        FlashlightPermissionCard()

        StatusCard(
            title = "How to pair",
            rows = listOf(
                "1" to "Install Luma OS and Luma Assistant signed with the same certificate.",
                "2" to "Luma OS binds explicitly; the assistant never self-starts.",
                "3" to "Every message is checked against the trusted certificate; others get UNSAUTHORISED.",
            ),
        )

        Spacer(Modifier.height(8.dp))
        Text(
            "Debug build: ${if (AssistantServiceInfo.isDebuggable(context.applicationInfo)) "yes" else "no"}",
            style = MaterialTheme.typography.labelSmall,
            color = Color.Gray,
        )
    }
}

/** Android requires CAMERA for the torch; the one runtime permission the assistant ever asks for. */
@Composable
private fun FlashlightPermissionCard() {
    val granted = ContextCompat.checkSelfPermission(LocalContext.current, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Flashlight control", style = MaterialTheme.typography.titleMedium)
            Text(
                if (granted) "Camera permission granted — “flashlight on” works." else "Needs the Camera permission (Android's rule for the LED). Luma Assistant never opens a preview.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!granted) {
                Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text("Allow flashlight control") }
            }
        }
    }
}

@Composable
private fun StatusCard(title: String, rows: List<Pair<String, String>>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            rows.forEach { (label, value) ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                    Text(value, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
