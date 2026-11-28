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

/**
 * Settings on the target (child / patient) phone: permissions with explanations,
 * what is shared, alert sensitivity, quiet hours, the elder-mode safe zone, and pausing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetSettingsScreen(
    device: CareDevice?,
    isLocationSharingEnabled: Boolean,
    errorMessage: String?,
    onToggleLocationSharing: (Boolean) -> Unit,
    onSetSoundThreshold: (Int) -> Unit,
    onSetQuietHours: (Int, Int) -> Unit,
    onSetHomeHere: (Int) -> Unit,
    onClearGeofence: () -> Unit,
    onPauseMonitoring: (Boolean) -> Unit,
    onPermissionsChanged: () -> Unit,
    onOpenPairing: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("إعدادات هذا الهاتف") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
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

            PermissionsCard(onPermissionsChanged = onPermissionsChanged)

            SettingsCard("المشاركة") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("مشاركة الموقع", fontWeight = FontWeight.Bold)
                        Text("يرى الرعاة الموقع التقريبي لهذا الهاتف", fontSize = 13.sp)
                    }
                    Switch(checked = isLocationSharingEnabled, onCheckedChange = onToggleLocationSharing)
                }
                Spacer(Modifier.height(8.dp))
                val paused = device?.isMonitoringActive == false
                OutlinedButton(onClick = { onPauseMonitoring(!paused) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (paused) "استئناف المراقبة" else "إيقاف المراقبة مؤقتاً")
                }
            }

            SettingsCard("حساسية تنبيه الصوت") {
                var threshold by remember(device?.soundThresholdDb) {
                    mutableFloatStateOf((device?.soundThresholdDb ?: 65).toFloat())
                }
                Text("يُرسل تنبيه عندما يتجاوز الصوت ${threshold.toInt()} ديسيبل")
                Slider(
                    value = threshold,
                    onValueChange = { threshold = it },
                    onValueChangeFinished = { onSetSoundThreshold(threshold.toInt()) },
                    valueRange = 40f..95f
                )
            }

            SettingsCard("ساعات الهدوء") {
                var start by remember(device?.quietHoursStart) { mutableIntStateOf(device?.quietHoursStart ?: -1) }
                var end by remember(device?.quietHoursEnd) { mutableIntStateOf(device?.quietHoursEnd ?: -1) }
                Text("لا تُرسل تنبيهات الصوت المرتفع في هذه الساعات (السقوط والنداء العاجل تبقى فعالة).", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                HourStepper("من", start) { start = it }
                HourStepper("إلى", end) { end = it }
                Row {
                    TextButton(onClick = { onSetQuietHours(start, end) }) { Text("حفظ") }
                    TextButton(onClick = {
                        start = -1; end = -1; onSetQuietHours(-1, -1)
                    }) { Text("إلغاء ساعات الهدوء") }
                }
            }

            if (device?.mode == CareMode.ELDER) {
                SettingsCard("المنطقة الآمنة") {
                    var radius by remember { mutableFloatStateOf((device.geofenceRadiusM.takeIf { it > 0 } ?: 300).toFloat()) }
                    Text(
                        if (device.geofenceRadiusM > 0) "مفعّلة بنصف قطر ${device.geofenceRadiusM} متر حول المنزل"
                        else "غير مفعّلة. فعّلها لتنبيه الرعاة إذا خرج هذا الهاتف من محيط المنزل.",
                        fontSize = 13.sp
                    )
                    Text("نصف القطر: ${radius.toInt()} متر")
                    Slider(value = radius, onValueChange = { radius = it }, valueRange = 100f..2000f)
                    Row {
                        Button(onClick = { onSetHomeHere(radius.toInt()) }) { Text("الموقع الحالي هو المنزل") }
                        Spacer(Modifier.width(8.dp))
                        if (device.geofenceRadiusM > 0) {
                            TextButton(onClick = onClearGeofence) { Text("إيقاف") }
                        }
                    }
                }
            }

            SettingsCard("الرعاة") {
                Text("لإضافة راعٍ جديد اعرض رمز الاقتران عليه، ثم وافق على طلبه من هذا الهاتف.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenPairing, modifier = Modifier.fillMaxWidth()) {
                    Text("عرض رمز الاقتران")
                }
            }
        }
    }
}

@Composable
private fun HourStepper(label: String, hour: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.width(40.dp))
        TextButton(onClick = { onChange(if (hour <= 0) 23 else hour - 1) }) { Text("−") }
        Text(if (hour in 0..23) String.format(java.util.Locale.US, "%02d:00", hour) else "--:--")
        TextButton(onClick = { onChange(if (hour !in 0..22) 0 else hour + 1) }) { Text("+") }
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
        add(PermissionRow("الميكروفون", "لقياس مستوى الصوت ورصد البكاء، وللرسائل الصوتية", has(Manifest.permission.RECORD_AUDIO)) {
            request(Manifest.permission.RECORD_AUDIO)
        })
        add(PermissionRow("الموقع", "ليعرف الرعاة مكان الهاتف وللمنطقة الآمنة", has(Manifest.permission.ACCESS_FINE_LOCATION) || has(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            request(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        })
        if (Build.VERSION.SDK_INT >= 33) {
            add(PermissionRow("الإشعارات", "لإشعار المراقبة الدائم وتذكير الأدوية", has(Manifest.permission.POST_NOTIFICATIONS)) {
                request(Manifest.permission.POST_NOTIFICATIONS)
            })
        }
        if (Build.VERSION.SDK_INT >= 31) {
            val am = context.getSystemService(AlarmManager::class.java)
            add(PermissionRow("المنبهات الدقيقة", "ليرن تذكير الدواء في موعده بالضبط", am?.canScheduleExactAlarms() == true) {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            })
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        add(PermissionRow("استثناء توفير البطارية", "حتى لا يوقف النظام المراقبة في الخلفية", pm.isIgnoringBatteryOptimizations(context.packageName)) {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
    } }

    SettingsCard("الأذونات") {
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
                if (!row.granted) TextButton(onClick = row.action) { Text("منح") }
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
