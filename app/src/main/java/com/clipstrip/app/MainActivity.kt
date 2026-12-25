package com.clipstrip.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.clipstrip.app.service.ClipboardMonitorService
import kotlinx.coroutines.launch

/** Setup + history screen. Compose lives only here, never in the keyboard or overlay. */
class MainActivity : ComponentActivity() {

    private var overlayOk by mutableStateOf(false)

    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { startService() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val items by clipRepo.items.collectAsState()
                val scope = rememberCoroutineScope()
                Screen(
                    items = items.map { it.text },
                    overlayOk = overlayOk,
                    onEnableIme = { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                    onPickIme = { getSystemService(InputMethodManager::class.java).showInputMethodPicker() },
                    onOverlay = {
                        startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
                        )
                    },
                    onStartService = {
                        if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else startService()
                    },
                    onStopService = { stopService(Intent(this, ClipboardMonitorService::class.java)) },
                    onClear = { scope.launch { clipRepo.clear() } },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        overlayOk = Settings.canDrawOverlays(this) // user returns from Settings
    }

    private fun startService() =
        ContextCompat.startForegroundService(this, Intent(this, ClipboardMonitorService::class.java))
}

@Composable
private fun Screen(
    items: List<String>,
    overlayOk: Boolean,
    onEnableIme: () -> Unit,
    onPickIme: () -> Unit,
    onOverlay: () -> Unit,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onClear: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("ClipStrip", style = MaterialTheme.typography.headlineMedium)
        Text("Recommended: 1) enable the keyboard, 2) switch to it. Your last 10 copies then appear above the keys.")
        Button(onEnableIme, Modifier.fillMaxWidth()) { Text("1. Enable ClipStrip keyboard") }
        Button(onPickIme, Modifier.fillMaxWidth()) { Text("2. Switch to ClipStrip") }

        Text("Optional floating popup", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onOverlay, Modifier.fillMaxWidth()) {
            Text(if (overlayOk) "Overlay permission granted" else "Grant overlay permission")
        }
        OutlinedButton(onStartService, Modifier.fillMaxWidth()) { Text("Start notification shortcut") }
        OutlinedButton(onStopService, Modifier.fillMaxWidth()) { Text("Stop") }

        Text("Last ${items.size} copies", style = MaterialTheme.typography.titleMedium)
        items.forEach { Text("• $it", maxLines = 2, overflow = TextOverflow.Ellipsis) }
        if (items.isNotEmpty()) OutlinedButton(onClear) { Text("Clear history") }
    }
}
