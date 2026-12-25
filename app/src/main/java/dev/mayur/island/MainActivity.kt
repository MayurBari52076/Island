package dev.mayur.island

import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var resumes by mutableIntStateOf(0)
    override fun onResume() { super.onResume(); resumes++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { Home() }
            }
        }
    }

    @Composable
    private fun Home() {
        val prefs = store.data.collectAsState(null).value ?: return
        val scope = rememberCoroutineScope()
        fun save(change: (MutablePreferences) -> Unit) { scope.launch { store.edit { change(it) } } }
        val (accessOn, batteryOk) = remember(resumes) {
            val on = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                .orEmpty().contains("$packageName/")
            on to getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        }
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Island", style = MaterialTheme.typography.headlineMedium)
            Button({ startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                Text(if (accessOn) "✓ Accessibility service on" else "Fix: enable accessibility service")
            }
            Button({ startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) {
                Text(if (batteryOk) "✓ Battery unrestricted" else "Fix: exempt from battery optimisation")
            }
            val notifyOn = remember(resumes) {
                getSystemService(android.app.NotificationManager::class.java)
                    .isNotificationListenerAccessGranted(android.content.ComponentName(this@MainActivity, Listener::class.java))
            }
            Button({ startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                Text(if (notifyOn) "✓ Notification access on" else "Fix: allow notification access")
            }
            Row { Text("Hide message text", Modifier.weight(1f))
                Switch(prefs[PRIVACY] == true, { v -> save { it[PRIVACY] = v } }) }
            Text("Demo (30 seconds each)")
            Kind.entries.forEach { k ->
                OutlinedButton({
                    val now = System.currentTimeMillis()
                    Hub.put(Live("demo$k", k, "Demo " + k.name.lowercase(), "Long press to expand",
                        progress = if (k == Kind.DELIVERY || k == Kind.CHARGING) 60 else null,
                        since = if (k == Kind.TIMER || k == Kind.CALL) now else null,
                        actions = listOf(Act("Dismiss") { Hub.remove("demo$k") }), until = now + 30_000))
                }) { Text(k.name) }
            }
            Row { Text("Show island", Modifier.weight(1f))
                Switch(prefs[ENABLED] != false, { v -> save { it[ENABLED] = v } }) }
            Row { Text("Calibration outline", Modifier.weight(1f))
                Switch(prefs[GUIDE] == true, { v -> save { it[GUIDE] = v } }) }
            DIALS.forEach { dial ->
                val value = prefs[dial.key] ?: dial.default
                Text("${dial.name}: $value dp")
                Slider(value.toFloat(), { v -> save { it[dial.key] = Math.round(v) } },
                    valueRange = dial.range.first.toFloat()..dial.range.last.toFloat(),
                    steps = dial.range.last - dial.range.first - 1)
            }
            TextButton({ save { p -> DIALS.forEach { p.remove(it.key) } } }) { Text("Reset position") }
        }
    }
}
