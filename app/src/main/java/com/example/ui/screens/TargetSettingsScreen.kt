package com.example.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.CareDevice
import com.example.data.model.CareMode
import androidx.compose.ui.res.stringResource
import com.example.i18n.str
import com.example.R

/**
 * Settings on the care panel (the child's or elder's phone). The panel is a communication
 * panel, not an admin: mode, alerts, quiet hours, safe zone, location sharing and pause are
 * set from the caregiver's phone. Here the person only adjusts the display, grants
 * permissions, and decides what only they can decide (health data, auto-answer).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetSettingsScreen(
    device: CareDevice?,
    isHealthSharingEnabled: Boolean = false,
    errorMessage: String?,
    onToggleHealthSharing: (Boolean) -> Unit = {},
    isLiveAutoAnswerEnabled: Boolean = false,
    onToggleLiveAutoAnswer: (Boolean) -> Unit = {},
    onPermissionsChanged: () -> Unit,
    onOpenPairing: () -> Unit,
    onBack: () -> Unit,
    textScale: Float = 1f,
    themeMode: com.example.data.preferences.ThemeMode = com.example.data.preferences.ThemeMode.SYSTEM,
    onTextScale: (Float) -> Unit = {},
    onThemeMode: (com.example.data.preferences.ThemeMode) -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.target_settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!errorMessage.isNullOrBlank()) {
                Text(errorMessage, color = MaterialTheme.colorScheme.error)
            }

            // Bigger text first: it is the setting older users need most.
            SettingsCard(stringResource(R.string.display_settings)) {
                com.example.ui.components.DisplaySettingsContent(
                    textScale = textScale,
                    themeMode = themeMode,
                    onTextScale = onTextScale,
                    onThemeMode = onThemeMode
                )
            }

            PermissionsCard(onPermissionsChanged = onPermissionsChanged)

            // What the caregiver set, shown read-only so the person knows what is shared.
            SettingsCard(stringResource(R.string.panel_managed_title)) {
                val mode = if (device?.mode == CareMode.ELDER) stringResource(R.string.mode_elder) else stringResource(R.string.mode_child)
                Text(stringResource(R.string.panel_managed_desc), fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.panel_mode_is, mode), fontWeight = FontWeight.Bold)
                Text(
                    if (device?.isMonitoringActive == false) stringResource(R.string.chip_paused) else stringResource(R.string.monitoring_active),
                    fontSize = 13.sp
                )
                Text(
                    if (device?.shareLocation == false) stringResource(R.string.panel_location_off) else stringResource(R.string.panel_location_on),
                    fontSize = 13.sp
                )
                if (!device?.emergencyPhone.isNullOrBlank()) {
                    Text(stringResource(R.string.panel_quick_call_is, device?.emergencyName?.ifBlank { device.emergencyPhone } ?: ""), fontSize = 13.sp)
                }
            }

            if (device?.mode == CareMode.CHILD) {
                SettingsCard(stringResource(R.string.call_start)) {
                    var autoAnswer by remember { mutableStateOf(isLiveAutoAnswerEnabled) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.call_auto_answer), fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.call_auto_answer_desc), fontSize = 13.sp)
                        }
                        Switch(
                            checked = autoAnswer,
                            onCheckedChange = { autoAnswer = it; onToggleLiveAutoAnswer(it) }
                        )
                    }
                }
            }

            if (device?.mode == CareMode.ELDER) {
                SettingsCard(stringResource(R.string.health_title)) {
                    com.example.health.HealthConnectSettings(
                        enabled = isHealthSharingEnabled,
                        onEnabledChange = onToggleHealthSharing
                    )
                }
            }

            SettingsCard(stringResource(R.string.caregivers)) {
                Text(stringResource(R.string.add_caregiver_hint), fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenPairing, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.show_pairing_code))
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

private data class PermissionRow(
    val title: String,
    val why: String,
    val granted: Boolean,
    val action: () -> Unit
)

/** Shows every permission the target phone uses, why, and a button to grant it. */
@Composable
fun PermissionsCard(onPermissionsChanged: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val asked = remember { mutableStateOf(setOf<String>()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh++
        onPermissionsChanged()
    }

    fun has(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
    fun request(vararg perms: String) {
        // After one refusal Android may stop showing the dialog; send the person to settings instead.
        if (perms.all { it in asked.value }) openAppSettings(context) else {
            asked.value = asked.value + perms
            launcher.launch(arrayOf(*perms))
        }
    }

    val rows = remember(refresh) { buildList {
        add(PermissionRow(str(R.string.perm_mic), str(R.string.perm_mic_why), has(Manifest.permission.RECORD_AUDIO)) {
            request(Manifest.permission.RECORD_AUDIO)
        })
        add(PermissionRow(str(R.string.perm_location), str(R.string.perm_location_why), has(Manifest.permission.ACCESS_FINE_LOCATION) || has(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            request(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        })
        val hasLocation = has(Manifest.permission.ACCESS_FINE_LOCATION) || has(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 29 && hasLocation) {
            // Android asks for "all the time" separately, only after foreground location.
            add(PermissionRow(str(R.string.perm_background_location), str(R.string.perm_background_location_why), has(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
                request(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            })
        }
        add(PermissionRow(str(R.string.perm_call), str(R.string.perm_call_why), has(Manifest.permission.CALL_PHONE)) {
            request(Manifest.permission.CALL_PHONE)
        })
        add(PermissionRow(str(R.string.perm_camera), str(R.string.perm_camera_why), has(Manifest.permission.CAMERA)) {
            request(Manifest.permission.CAMERA)
        })
        add(PermissionRow(str(R.string.perm_overlay), str(R.string.perm_overlay_why), Settings.canDrawOverlays(context)) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        })
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        add(PermissionRow(str(R.string.perm_dnd), str(R.string.perm_dnd_why), nm?.isNotificationPolicyAccessGranted == true) {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
        if (Build.VERSION.SDK_INT >= 34) {
            add(PermissionRow(str(R.string.perm_full_screen), str(R.string.perm_full_screen_why), nm?.canUseFullScreenIntent() == true) {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            })
        }
        if (Build.VERSION.SDK_INT >= 33) {
            add(PermissionRow(str(R.string.perm_notifications), str(R.string.perm_notifications_why), has(Manifest.permission.POST_NOTIFICATIONS)) {
                request(Manifest.permission.POST_NOTIFICATIONS)
            })
        }
        if (Build.VERSION.SDK_INT >= 31) {
            val am = context.getSystemService(AlarmManager::class.java)
            add(PermissionRow(str(R.string.perm_exact_alarms), str(R.string.perm_exact_alarms_why), am?.canScheduleExactAlarms() == true) {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            })
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        add(PermissionRow(str(R.string.perm_battery), str(R.string.perm_battery_why), pm.isIgnoringBatteryOptimizations(context.packageName)) {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
    } }

    SettingsCard(stringResource(R.string.permissions)) {
        rows.forEach { row ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                Icon(
                    imageVector = if (row.granted) Icons.Default.CheckCircle else Icons.Default.Error,
                    contentDescription = null,
                    tint = if (row.granted) Color(0xFF10B981) else Color(0xFFF59E0B)
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(row.title, fontWeight = FontWeight.Bold)
                    Text(row.why, fontSize = 12.sp)
                }
                if (!row.granted) TextButton(onClick = row.action) { Text(stringResource(R.string.grant)) }
            }
        }
    }
}

private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}
