package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Elderly
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import com.example.ui.components.FloatingVoicePlayerView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.CareDevice
import com.example.data.model.CareLogEntry
import com.example.data.model.CareMessage
import com.example.data.model.CareMode
import com.example.data.model.CaregiverMember
import com.example.data.model.CaregiverRole
import com.example.data.model.MedicineSchedule
import com.example.ui.components.WhatsAppChatView
import com.example.util.NumberUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.i18n.str

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorDashboardScreen(
    currentLanguage: AppLanguage,
    devices: List<CareDevice>,
    selectedDeviceId: String,
    activeTab: Int,
    messages: List<CareMessage>,
    medicines: List<MedicineSchedule>,
    careTeam: List<CaregiverMember>,
    logs: List<CareLogEntry>,
    isRecordingVoice: Boolean,
    isPlayingVoice: Boolean,
    voiceRecordingSeconds: Int = 0,
    activeAlertText: String? = null,
    showPairDialog: Boolean,
    isPairingLoading: Boolean,
    pairingErrorMessage: String?,
    pairingSuccessMessage: String?,
    showDeleteConfirmDialog: Boolean,
    showAddMedicineDialog: Boolean,
    showAddMemberDialog: Boolean,
    onTabSelected: (Int) -> Unit,
    onSelectDevice: (String) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onOpenPairDialog: () -> Unit,
    onDismissPairDialog: () -> Unit,
    onConfirmPair: (code: String, nickname: String) -> Unit,
    onSwitchMode: (deviceId: String, newMode: CareMode) -> Unit,
    onUnlinkDevice: (deviceId: String) -> Unit,
    onSendTextMessage: (text: String, isAutoPlay: Boolean) -> Unit,
    onSendImageMessage: (String, String) -> Unit = { _, _ -> },
    onStartVoiceRecord: () -> Unit,
    onStopVoiceRecord: (isAutoPlay: Boolean) -> Unit,
    onPlayAudioMessage: (CareMessage) -> Unit,
    floatingVoiceMessage: CareMessage? = null,
    onPlayFloatingVoice: () -> Unit = {},
    onStopFloatingVoice: () -> Unit = {},
    onDismissFloatingVoice: () -> Unit = {},
    showEditNameDialog: Boolean = false,
    onOpenEditNameDialog: () -> Unit = {},
    onSavePatientName: (String) -> Unit = {},
    onDismissEditNameDialog: () -> Unit = {},
    showSendReminderDialog: Boolean = false,
    onOpenSendReminderDialog: () -> Unit = {},
    onStartLiveCall: (deviceId: String) -> Unit = {},
    onSendReminderCard: (title: String, message: String, emoji: String) -> Unit = { _, _, _ -> },
    onDismissSendReminderDialog: () -> Unit = {},
    onResolveActiveRequest: (deviceId: String) -> Unit,
    onDismissCompletionAlert: (deviceId: String) -> Unit,
    onStartLiveIntercom: () -> Unit = {},
    onStopLiveIntercom: () -> Unit = {},
    isLiveIntercomActive: Boolean = false,
    onOpenAddMedicine: (Boolean) -> Unit,
    onSaveMedicine: (name: String, dosage: String, hour: Int, minute: Int, isAutoSpeech: Boolean) -> Unit,
    onOpenAddMember: (Boolean) -> Unit,
    onSaveMember: (email: String, role: CaregiverRole, durationHours: Int) -> Unit,
    onRemoveMember: (String) -> Unit,
    onShowDeleteConfirmDialog: (Boolean) -> Unit,
    onConfirmDeleteAllData: () -> Unit,
    onDismissAlert: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onResetRole: () -> Unit,
    dailySummary: String? = null,
    isSummaryLoading: Boolean = false,
    onGenerateSummary: () -> Unit = {},
    onDismissSummary: () -> Unit = {},
    onExportReport: () -> Unit = {},
    onRequestSnapshot: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    val activeDeviceWithRequest = devices.firstOrNull { it.activeRequest != null && !it.activeRequest.isResolved }
    val activeDeviceWithCompletion = devices.firstOrNull { !it.latestCompletionAlert.isNullOrBlank() }
    val selectedDevice = devices.firstOrNull { it.deviceId == selectedDeviceId } ?: devices.firstOrNull()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.monitor_dashboard_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.paired_devices_count, devices.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val nextLang = if (currentLanguage == AppLanguage.ARABIC) AppLanguage.ENGLISH else AppLanguage.ARABIC
                            onLanguageChange(nextLang)
                        },
                        modifier = Modifier.testTag("monitor_language_button")
                    ) {
                        Icon(imageVector = Icons.Default.Language, contentDescription = stringResource(R.string.change_language))
                    }

                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.testTag("monitor_more_menu_button")
                    ) {
                        Icon(imageVector = Icons.Default.MoreVert, contentDescription = "Menu")
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.select_role_title)) },
                            leadingIcon = { Icon(imageVector = Icons.Default.SwapHoriz, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onResetRole()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_all_data_title)) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = {
                                showMenu = false
                                onShowDeleteConfirmDialog(true)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.sign_out)) },
                            leadingIcon = { Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onSignOut()
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            Column {
                FloatingVoicePlayerView(
                    message = floatingVoiceMessage,
                    isPlaying = isPlayingVoice,
                    onPlay = onPlayFloatingVoice,
                    onStop = onStopFloatingVoice,
                    onDismiss = onDismissFloatingVoice
                )

                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = activeTab == 0,
                        onClick = { onTabSelected(0) },
                        icon = { Icon(imageVector = Icons.Default.Sensors, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_monitoring), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                    NavigationBarItem(
                        selected = activeTab == 1,
                        onClick = { onTabSelected(1) },
                        icon = { Icon(imageVector = Icons.Default.Message, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_chat), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                    NavigationBarItem(
                        selected = activeTab == 2,
                        onClick = { onTabSelected(2) },
                        icon = { Icon(imageVector = Icons.Default.Medication, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_medicines), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                    NavigationBarItem(
                        selected = activeTab == 3,
                        onClick = { onTabSelected(3) },
                        icon = { Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_team), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                    NavigationBarItem(
                        selected = activeTab == 4,
                        onClick = { onTabSelected(4) },
                        icon = { Icon(imageVector = Icons.Default.History, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_log), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }
        },
        floatingActionButton = {
            if (activeTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = onOpenPairDialog,
                    icon = { Icon(imageVector = Icons.Default.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.pair_new_device)) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("pair_new_device_fab")
                )
            } else if (activeTab == 2) {
                ExtendedFloatingActionButton(
                    onClick = { onOpenAddMedicine(true) },
                    icon = { Icon(imageVector = Icons.Default.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.add_medicine)) },
                    shape = RoundedCornerShape(16.dp)
                )
            } else if (activeTab == 3) {
                ExtendedFloatingActionButton(
                    onClick = { onOpenAddMember(true) },
                    icon = { Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null) },
                    text = { Text(stringResource(R.string.add_team_member)) },
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // 1. Floating Emergency Request Badge (when patient taps Water, Bathroom, SOS)
            AnimatedVisibility(visible = activeDeviceWithRequest != null) {
                activeDeviceWithRequest?.let { dev ->
                    val req = dev.activeRequest
                    if (req != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                            border = BorderStroke(2.dp, Color(0xFFF59E0B)),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Text(text = req.emoji, fontSize = 28.sp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.live_request, req.title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF92400E)
                                        )
                                        Text(
                                            text = "${dev.name} • ${req.details}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFB45309)
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onResolveActiveRequest(dev.deviceId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(stringResource(R.string.request_handled), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Task / Medicine Completion Banner
            AnimatedVisibility(visible = activeDeviceWithCompletion != null) {
                activeDeviceWithCompletion?.let { dev ->
                    Surface(
                        color = Color(0xFFD1FAE5),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF10B981)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${dev.name}: ${dev.latestCompletionAlert}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF065F46)
                                )
                            }
                            IconButton(onClick = { onDismissCompletionAlert(dev.deviceId) }, modifier = Modifier.size(22.dp)) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = null, tint = Color(0xFF065F46), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // 3. Fall & Noise Warning Banner
            AnimatedVisibility(visible = activeAlertText != null) {
                activeAlertText?.let { alertMsg ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = alertMsg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                            IconButton(onClick = onDismissAlert, modifier = Modifier.size(24.dp)) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Tab Content
            when (activeTab) {
                0 -> LiveDevicesTabContent(
                    devices = devices,
                    selectedDeviceId = selectedDeviceId,
                    onSelectDevice = onSelectDevice,
                    onSwitchMode = onSwitchMode,
                    onUnlink = onUnlinkDevice,
                    onOpenPairDialog = onOpenPairDialog,
                    onOpenEditName = onOpenEditNameDialog,
                    onOpenSendReminder = onOpenSendReminderDialog,
                    onStartLiveCall = onStartLiveCall
                )
                1 -> WhatsAppChatView(
                    targetName = selectedDevice?.effectiveDisplayName ?: stringResource(R.string.patient_device),
                    messages = messages,
                    isRecording = isRecordingVoice,
                    isPlaying = isPlayingVoice,
                    voiceDurationSeconds = voiceRecordingSeconds,
                    onSendText = { text -> onSendTextMessage(text, false) },
                    onSendImage = onSendImageMessage,
                    onStartVoice = onStartVoiceRecord,
                    onStopVoice = { onStopVoiceRecord(false) },
                    onPlayAudio = onPlayAudioMessage
                )
                2 -> MedicinesTabContent(medicines = medicines, onOpenAddMedicine = { onOpenAddMedicine(true) })
                3 -> CareTeamTabContent(members = careTeam, onOpenAddMember = { onOpenAddMember(true) }, onRemoveMember = onRemoveMember)
                4 -> Column(Modifier.fillMaxSize()) {
                    CareToolsRow(
                        latestSnapshotUrl = devices.firstOrNull { it.deviceId == selectedDeviceId }?.latestSnapshotUrl,
                        isSummaryLoading = isSummaryLoading,
                        onGenerateSummary = onGenerateSummary,
                        onExportReport = onExportReport,
                        onRequestSnapshot = onRequestSnapshot
                    )
                    Box(Modifier.weight(1f)) { LogsTabContent(logs = logs) }
                }
            }
        }
    }

    if (showPairDialog) {
        PairDeviceDialog(isLoading = isPairingLoading, errorMessage = pairingErrorMessage, onDismiss = onDismissPairDialog, onConfirm = onConfirmPair)
    }

    if (showAddMedicineDialog) {
        AddMedicineDialog(onDismiss = { onOpenAddMedicine(false) }, onConfirm = onSaveMedicine)
    }

    if (showAddMemberDialog) {
        AddCareTeamMemberDialog(onDismiss = { onOpenAddMember(false) }, onConfirm = onSaveMember)
    }

    if (showEditNameDialog) {
        EditPatientNameDialog(
            initialName = selectedDevice?.patientDisplayName ?: "",
            onDismiss = onDismissEditNameDialog,
            onConfirm = onSavePatientName
        )
    }

    if (showSendReminderDialog) {
        SendReminderCardDialog(
            targetDeviceName = selectedDevice?.effectiveDisplayName ?: stringResource(R.string.care_device),
            onDismiss = onDismissSendReminderDialog,
            onConfirm = onSendReminderCard
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { onShowDeleteConfirmDialog(false) },
            title = { Text(text = stringResource(R.string.delete_all_data_title), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) },
            text = { Text(stringResource(R.string.delete_all_data_desc)) },
            confirmButton = {
                Button(onClick = onConfirmDeleteAllData, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error), modifier = Modifier.testTag("confirm_delete_all_button")) {
                    Text(stringResource(R.string.confirm_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { onShowDeleteConfirmDialog(false) }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

// --- Tab 0: Live Devices with Real Audio Mic Level ---

@Composable
private fun LiveDevicesTabContent(
    devices: List<CareDevice>,
    selectedDeviceId: String,
    onSelectDevice: (String) -> Unit,
    onSwitchMode: (String, CareMode) -> Unit,
    onUnlink: (String) -> Unit,
    onOpenPairDialog: () -> Unit,
    onOpenEditName: () -> Unit,
    onOpenSendReminder: () -> Unit,
    onStartLiveCall: (String) -> Unit = {}
) {
    if (devices.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), modifier = Modifier.size(80.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(imageVector = Icons.Default.Sensors, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = stringResource(R.string.no_devices_yet), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.no_devices_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onOpenPairDialog, shape = RoundedCornerShape(12.dp)) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.link_device_now))
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            // Multi-device switcher chips
            if (devices.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    devices.forEach { dev ->
                        val isSelected = dev.deviceId == selectedDeviceId
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectDevice(dev.deviceId) },
                            label = { Text(dev.effectiveDisplayName, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) }
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(devices, key = { it.deviceId }) { device ->
                    CareDeviceLiveCard(
                        device = device,
                        onSwitchMode = { newMode -> onSwitchMode(device.deviceId, newMode) },
                        onUnlink = { onUnlink(device.deviceId) },
                        onOpenEditName = {
                            onSelectDevice(device.deviceId)
                            onOpenEditName()
                        },
                        onOpenSendReminder = {
                            onSelectDevice(device.deviceId)
                            onOpenSendReminder()
                        },
                        onStartLiveCall = { onStartLiveCall(device.deviceId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CareDeviceLiveCard(
    device: CareDevice,
    onSwitchMode: (CareMode) -> Unit,
    onUnlink: () -> Unit,
    onOpenEditName: () -> Unit,
    onOpenSendReminder: () -> Unit,
    onStartLiveCall: () -> Unit = {}
) {
    val isChild = device.mode == CareMode.CHILD
    val isLoudNoise = device.currentDb > device.soundThresholdDb

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = if (device.isFallDetected) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.5.dp, if (device.isFallDetected) MaterialTheme.colorScheme.error else if (isLoudNoise) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = if (isChild) Color(0xFFE0F2FE) else Color(0xFFFEF3C7), modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(imageVector = if (isChild) Icons.Default.BabyChangingStation else Icons.Default.Elderly, contentDescription = null, tint = if (isChild) Color(0xFF0284C7) else Color(0xFFD97706), modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = device.effectiveDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = onOpenEditName, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = stringResource(R.string.edit_name),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(text = if (isChild) stringResource(R.string.child_monitor_mode) else stringResource(R.string.elder_care_mode), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(imageVector = if (device.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (device.batteryLevel < 20) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "${device.batteryLevel}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Real Ambient Mic Sound Gauge
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (isLoudNoise) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = if (isLoudNoise && isChild) stringResource(R.string.loud_crying) else stringResource(R.string.room_sound_level), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (isLoudNoise) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(text = "${device.currentDb} dB", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (isLoudNoise) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                }

                Spacer(modifier = Modifier.height(6.dp))

                val progress = (device.currentDb / 100f).coerceIn(0f, 1f)
                LinearProgressIndicator(progress = { progress }, color = if (isLoudNoise) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().height(8.dp))
            }

            // GPS Location Card
            if (device.latitude != 0.0 || device.longitude != 0.0) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.device_location),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = stringResource(R.string.lat_lng, String.format(Locale.US, "%.4f", device.latitude), String.format(Locale.US, "%.4f", device.longitude)),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF475569)
                            )
                        }
                    }
                }
            }

            device.health?.takeIf { it.hasAnyReading }?.let { health ->
                Spacer(modifier = Modifier.height(12.dp))
                com.example.health.HealthSummaryCard(health)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Live audio (two-way, the target phone shows a notification while it runs).
            OutlinedButton(
                onClick = onStartLiveCall,
                enabled = device.isOnline,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("start_live_call_button")
            ) {
                Text(stringResource(R.string.call_start), fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Action Buttons: Send Reminder Card + Mode Switching
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenSendReminder,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("open_send_reminder_button")
                ) {
                    Icon(imageVector = Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.send_reminder_card), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = isChild, onClick = { onSwitchMode(CareMode.CHILD) }, label = { Text(stringResource(R.string.child), fontSize = 11.sp) })
                    FilterChip(selected = !isChild, onClick = { onSwitchMode(CareMode.ELDER) }, label = { Text(stringResource(R.string.elder), fontSize = 11.sp) })
                    IconButton(onClick = onUnlink, modifier = Modifier.size(32.dp)) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Unlink", tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// --- Tab 2: Medicines ---

@Composable
private fun MedicinesTabContent(medicines: List<MedicineSchedule>, onOpenAddMedicine: () -> Unit) {
    if (medicines.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(imageVector = Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = stringResource(R.string.no_medicines), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.no_medicines_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onOpenAddMedicine, shape = RoundedCornerShape(12.dp)) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.add_medicine_now))
                }
            }
        }
    } else {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
            items(medicines, key = { it.id }) { med ->
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = if (med.isTakenToday) Color(0xFFF0FDF4) else Color.White), border = BorderStroke(1.dp, if (med.isTakenToday) Color(0xFF10B981) else Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "💊", fontSize = 28.sp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(text = med.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(text = stringResource(R.string.dose_at_time, med.dosage, med.formattedTime), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(shape = CircleShape, color = if (med.isTakenToday) Color(0xFF10B981) else Color(0xFFF1F5F9), modifier = Modifier.size(36.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = if (med.isTakenToday) Color.White else Color(0xFF94A3B8))
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- Tab 3: Care Team ---

@Composable
private fun CareTeamTabContent(members: List<CaregiverMember>, onOpenAddMember: () -> Unit, onRemoveMember: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(text = stringResource(R.string.team_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = stringResource(R.string.team_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }

        if (members.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = stringResource(R.string.no_team_members), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(onClick = onOpenAddMember) {
                            Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.add_nurse_doctor_visitor))
                        }
                    }
                }
            }
        } else {
            items(members, key = { it.userId }) { member ->
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(text = member.email, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(text = stringResource(R.string.role_label, member.role.label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            Text(text = if (member.durationHours > 0) stringResource(R.string.time_left_hours, member.durationHours) else stringResource(R.string.permanent_access), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onRemoveMember(member.userId) }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = stringResource(R.string.revoke_access), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

// --- Tab 4: Logs ---

/** AI daily summary, PDF report for the doctor, and on-demand photo (with the patient's approval). */
@Composable
private fun CareToolsRow(
    latestSnapshotUrl: String?,
    isSummaryLoading: Boolean,
    onGenerateSummary: () -> Unit,
    onExportReport: () -> Unit,
    onRequestSnapshot: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onGenerateSummary, enabled = !isSummaryLoading, modifier = Modifier.weight(1f)) {
                Text(if (isSummaryLoading) stringResource(R.string.summarizing) else stringResource(R.string.daily_summary), fontSize = 12.sp)
            }
            OutlinedButton(onClick = onExportReport, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.pdf_report), fontSize = 12.sp)
            }
            OutlinedButton(onClick = onRequestSnapshot, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.request_photo), fontSize = 12.sp)
            }
        }
        if (!latestSnapshotUrl.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            coil.compose.AsyncImage(
                model = latestSnapshotUrl,
                contentDescription = stringResource(R.string.latest_photo),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))
            )
        }
    }
}

@Composable
private fun LogsTabContent(logs: List<CareLogEntry>) {
    if (logs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(text = stringResource(R.string.no_events_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        val dateFormat = SimpleDateFormat("dd/MM hh:mm a", Locale.getDefault())
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            items(logs, key = { it.id }) { log ->
                val icon = when (log.eventType) {
                    "SOUND" -> "🔊"
                    "FALL" -> "⚠️"
                    "REQUEST" -> "✋"
                    "MEDICINE" -> "💊"
                    "VOICE" -> "🎙️"
                    "CRY" -> "👶"
                    "GEOFENCE" -> "📍"
                    "BATTERY" -> "🔋"
                    "MEDICINE_MISSED" -> "⏰"
                    "PAIRING" -> "🔗"
                    else -> "📝"
                }
                Surface(color = Color.White, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(text = icon, fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = log.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(text = log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = dateFormat.format(Date(log.timestamp)), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8), fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

// --- Dialogs ---

@Composable
private fun PairDeviceDialog(isLoading: Boolean, errorMessage: String?, onDismiss: () -> Unit, onConfirm: (code: String, nickname: String) -> Unit) {
    var code by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.pair_dialog_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.pair_dialog_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(16.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { input ->
                            val normalized = NumberUtils.normalizeDigits(input)
                            if (normalized.length <= 6) code = normalized
                        },
                        textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center, fontFamily = FontFamily.Monospace, letterSpacing = 4.sp, fontWeight = FontWeight.Bold, fontSize = 20.sp),
                        placeholder = { Text("123456", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("pair_code_input")
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(value = nickname, onValueChange = { nickname = it }, label = { Text(stringResource(R.string.device_name_label)) }, placeholder = { Text(stringResource(R.string.nickname_hint)) }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().testTag("device_nickname_input"))
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(code, nickname) }, enabled = code.length == 6 && !isLoading, modifier = Modifier.testTag("pair_dialog_confirm_button")) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(stringResource(R.string.confirm_pair))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun AddMedicineDialog(onDismiss: () -> Unit, onConfirm: (name: String, dosage: String, hour: Int, minute: Int, isAutoSpeech: Boolean) -> Unit) {
    var name by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var hour by remember { mutableIntStateOf(8) }
    var minute by remember { mutableIntStateOf(0) }
    var isAutoSpeech by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_medicine_or_routine), fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.medicine_name)) }, placeholder = { Text(stringResource(R.string.medicine_name_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(value = dosage, onValueChange = { dosage = it }, label = { Text(stringResource(R.string.dose_or_details)) }, placeholder = { Text(stringResource(R.string.dose_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.time_label, String.format(Locale.US, "%02d:%02d", hour, minute)), fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(onClick = { hour = (hour + 1) % 24 }) { Text(stringResource(R.string.hour_label, hour)) }
                    OutlinedButton(onClick = { minute = (minute + 15) % 60 }) { Text(stringResource(R.string.minute_label, minute)) }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, dosage, hour, minute, isAutoSpeech) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save_schedule)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun AddCareTeamMemberDialog(onDismiss: () -> Unit, onConfirm: (email: String, role: CaregiverRole, durationHours: Int) -> Unit) {
    var email by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(CaregiverRole.NURSE) }
    var durationHours by remember { mutableIntStateOf(24) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_team_member_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(stringResource(R.string.member_email)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.choose_role_permission), fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = selectedRole == CaregiverRole.NURSE, onClick = { selectedRole = CaregiverRole.NURSE }, label = { Text(stringResource(R.string.nurse), fontSize = 11.sp) })
                    FilterChip(selected = selectedRole == CaregiverRole.NANNY, onClick = { selectedRole = CaregiverRole.NANNY }, label = { Text(stringResource(R.string.nanny), fontSize = 11.sp) })
                    FilterChip(selected = selectedRole == CaregiverRole.DOCTOR, onClick = { selectedRole = CaregiverRole.DOCTOR }, label = { Text(stringResource(R.string.doctor), fontSize = 11.sp) })
                    FilterChip(selected = selectedRole == CaregiverRole.VISITOR, onClick = { selectedRole = CaregiverRole.VISITOR }, label = { Text(stringResource(R.string.temp_visitor), fontSize = 11.sp) })
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.access_duration, if (durationHours > 0) stringResource(R.string.n_hours, durationHours) else stringResource(R.string.permanent)), fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = durationHours == 8, onClick = { durationHours = 8 }, label = { Text(stringResource(R.string.eight_hours)) })
                    FilterChip(selected = durationHours == 24, onClick = { durationHours = 24 }, label = { Text(stringResource(R.string.one_day)) })
                    FilterChip(selected = durationHours == 168, onClick = { durationHours = 168 }, label = { Text(stringResource(R.string.one_week)) })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(email, selectedRole, durationHours) }, enabled = email.isNotBlank()) { Text(stringResource(R.string.add_and_delegate)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun EditPatientNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_patient_name), fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.set_patient_name_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.patient_name)) },
                    placeholder = { Text(stringResource(R.string.patient_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.save_name))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun SendReminderCardDialog(
    targetDeviceName: String = "",
    onDismiss: () -> Unit,
    onConfirm: (title: String, message: String, emoji: String) -> Unit
) {
    val presets = remember {
        listOf(
            Triple(str(R.string.preset_water), str(R.string.preset_water_msg), "💧"),
            Triple(str(R.string.preset_medicine), str(R.string.preset_medicine_msg), "💊"),
            Triple(str(R.string.preset_walk), str(R.string.preset_walk_msg), "🚶"),
            Triple(str(R.string.preset_posture), str(R.string.preset_posture_msg), "🪑"),
            Triple(str(R.string.preset_snack), str(R.string.preset_snack_msg), "🍲")
        )
    }
    var customTitle by remember { mutableStateOf("") }
    var customMessage by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    val chipsScrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("send_reminder_dialog"),
        title = {
            Column {
                Text(stringResource(R.string.send_reminder_card), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("send_reminder_dialog_title"))
                if (targetDeviceName.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.to_target, targetDeviceName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.reminder_pick_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable presets row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(chipsScrollState),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { p ->
                        val isSelected = selectedPreset == p
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFFCBD5E1)
                            ),
                            onClick = {
                                selectedPreset = p
                                customTitle = p.first
                                customMessage = p.second
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(text = p.third, fontSize = 16.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = p.first,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = customTitle,
                    onValueChange = {
                        customTitle = it
                        if (selectedPreset != null && selectedPreset?.first != it) {
                            selectedPreset = null
                        }
                    },
                    label = { Text(stringResource(R.string.reminder_title)) },
                    placeholder = { Text(stringResource(R.string.reminder_title_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("reminder_title_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = customMessage,
                    onValueChange = { customMessage = it },
                    label = { Text(stringResource(R.string.reminder_details)) },
                    placeholder = { Text(stringResource(R.string.reminder_details_hint)) },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("reminder_message_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val emoji = selectedPreset?.third ?: "🔔"
                    onConfirm(customTitle.trim(), customMessage.trim(), emoji)
                },
                enabled = customTitle.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                modifier = Modifier.testTag("confirm_send_reminder_button")
            ) {
                Icon(imageVector = Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.send_reminder_now), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("dismiss_send_reminder_button")) { Text(stringResource(R.string.cancel)) }
        }
    )
}
