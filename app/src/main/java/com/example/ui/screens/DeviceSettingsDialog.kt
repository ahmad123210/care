package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Elderly
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.CareDevice
import com.example.data.model.CareMode
import java.util.Locale

/**
 * Settings of a care panel, changed from the caregiver's phone. The care panel itself is
 * a communication panel, not an admin, so its mode (child / elder), alerts, quiet hours,
 * safe zone, location sharing and pause are all decided here.
 *
 * [onSave] receives only the fields that changed, ready for the device document.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceSettingsDialog(
    device: CareDevice,
    onSave: (Map<String, Any>) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf(device.mode) }
    var monitoring by remember { mutableStateOf(device.isMonitoringActive) }
    var shareLocation by remember { mutableStateOf(device.shareLocation) }
    var lockToApp by remember { mutableStateOf(device.lockToApp) }
    var threshold by remember { mutableFloatStateOf(device.soundThresholdDb.toFloat()) }
    var quietStart by remember { mutableIntStateOf(device.quietHoursStart) }
    var quietEnd by remember { mutableIntStateOf(device.quietHoursEnd) }
    var phone by remember { mutableStateOf(device.emergencyPhone) }
    var phoneName by remember { mutableStateOf(device.emergencyName) }
    var zoneOn by remember { mutableStateOf(device.geofenceRadiusM > 0) }
    var zoneMoveHere by remember { mutableStateOf(false) }
    var radius by remember { mutableFloatStateOf((device.geofenceRadiusM.takeIf { it > 0 } ?: 300).toFloat()) }
    val hasLocation = device.latitude != 0.0 || device.longitude != 0.0

    fun changes(): Map<String, Any> = buildMap {
        if (mode != device.mode) put("mode", mode.name)
        if (monitoring != device.isMonitoringActive) put("isMonitoringActive", monitoring)
        if (shareLocation != device.shareLocation) put("shareLocation", shareLocation)
        if (lockToApp != device.lockToApp) put("lockToApp", lockToApp)
        if (threshold.toInt() != device.soundThresholdDb) put("soundThresholdDb", threshold.toInt())
        if (quietStart != device.quietHoursStart) put("quietHoursStart", quietStart)
        if (quietEnd != device.quietHoursEnd) put("quietHoursEnd", quietEnd)
        val cleanPhone = phone.filter { it.isDigit() || it == '+' }
        if (cleanPhone != device.emergencyPhone) put("emergencyPhone", cleanPhone)
        if (phoneName.trim() != device.emergencyName) put("emergencyName", phoneName.trim())
        if (!zoneOn && device.geofenceRadiusM > 0) {
            put("geofenceRadiusM", 0)
            put("isOutsideGeofence", false)
        } else if (zoneOn) {
            val needsCentre = zoneMoveHere || device.geofenceRadiusM == 0
            if (needsCentre && hasLocation) {
                put("geofenceLat", device.latitude)
                put("geofenceLng", device.longitude)
                put("isOutsideGeofence", false)
            }
            if (radius.toInt() != device.geofenceRadiusM && (hasLocation || device.geofenceRadiusM > 0)) {
                put("geofenceRadiusM", radius.toInt())
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(stringResource(R.string.device_settings_title), fontWeight = FontWeight.Bold)
                            Text(device.effectiveDisplayName, style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.btn_cancel)) }
                    },
                    actions = {
                        TextButton(
                            onClick = { onSave(changes()); onDismiss() },
                            modifier = Modifier.testTag("device_settings_save")
                        ) { Text(stringResource(R.string.save), fontWeight = FontWeight.Bold) }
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Section(stringResource(R.string.device_settings_mode)) {
                    Text(stringResource(R.string.device_settings_mode_desc), fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = mode == CareMode.CHILD,
                            onClick = { mode = CareMode.CHILD },
                            leadingIcon = { Icon(Icons.Default.BabyChangingStation, contentDescription = null) },
                            label = { Text(stringResource(R.string.mode_child)) },
                            modifier = Modifier.testTag("settings_mode_child")
                        )
                        FilterChip(
                            selected = mode == CareMode.ELDER,
                            onClick = { mode = CareMode.ELDER },
                            leadingIcon = { Icon(Icons.Default.Elderly, contentDescription = null) },
                            label = { Text(stringResource(R.string.mode_elder)) },
                            modifier = Modifier.testTag("settings_mode_elder")
                        )
                    }
                }

                Section(stringResource(R.string.device_settings_quick_call)) {
                    Text(stringResource(R.string.device_settings_quick_call_desc), fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = phoneName,
                        onValueChange = { phoneName = it.take(40) },
                        label = { Text(stringResource(R.string.device_settings_phone_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(20) },
                        label = { Text(stringResource(R.string.device_settings_phone)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth().testTag("settings_emergency_phone")
                    )
                }

                Section(stringResource(R.string.sharing)) {
                    SwitchRow(stringResource(R.string.device_settings_monitoring), stringResource(R.string.device_settings_monitoring_desc), monitoring) { monitoring = it }
                    Spacer(Modifier.height(8.dp))
                    SwitchRow(stringResource(R.string.share_location), stringResource(R.string.device_settings_location_desc), shareLocation) { shareLocation = it }
                    Spacer(Modifier.height(8.dp))
                    SwitchRow(stringResource(R.string.device_settings_lock), stringResource(R.string.device_settings_lock_desc), lockToApp) { lockToApp = it }
                }

                Section(stringResource(R.string.sound_sensitivity)) {
                    Text(stringResource(R.string.sound_threshold_desc, threshold.toInt()))
                    Slider(value = threshold, onValueChange = { threshold = it }, valueRange = 40f..95f)
                }

                Section(stringResource(R.string.quiet_hours)) {
                    Text(stringResource(R.string.quiet_hours_desc), fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    HourPicker(stringResource(R.string.from), quietStart) { quietStart = it }
                    HourPicker(stringResource(R.string.to), quietEnd) { quietEnd = it }
                    TextButton(onClick = { quietStart = -1; quietEnd = -1 }) { Text(stringResource(R.string.clear_quiet_hours)) }
                }

                Section(stringResource(R.string.safe_zone)) {
                    SwitchRow(
                        stringResource(R.string.device_settings_safe_zone),
                        if (hasLocation) stringResource(R.string.device_settings_safe_zone_desc)
                        else stringResource(R.string.device_settings_safe_zone_no_location),
                        zoneOn
                    ) { zoneOn = it }
                    if (zoneOn) {
                        Text(stringResource(R.string.radius_m, radius.toInt()))
                        Slider(value = radius, onValueChange = { radius = it }, valueRange = 100f..2000f)
                        if (device.geofenceRadiusM > 0 && hasLocation) {
                            SwitchRow(stringResource(R.string.device_settings_zone_move), "", zoneMoveHere) { zoneMoveHere = it }
                        }
                    }
                }

                Button(
                    onClick = { onSave(changes()); onDismiss() },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text(stringResource(R.string.save)) }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            if (desc.isNotBlank()) Text(desc, fontSize = 13.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun HourPicker(label: String, hour: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.width(48.dp))
        TextButton(onClick = { onChange(if (hour <= 0) 23 else hour - 1) }) { Text("−") }
        Text(if (hour in 0..23) String.format(Locale.US, "%02d:00", hour) else "--:--")
        TextButton(onClick = { onChange(if (hour !in 0..22) 0 else hour + 1) }) { Text("+") }
    }
}
