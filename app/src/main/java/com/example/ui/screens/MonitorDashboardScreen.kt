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
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Settings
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
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DisplaySettingsDialog
import com.example.ui.components.QuickActionTile
import com.example.ui.components.StatusDot
import com.example.ui.components.StatusPill
import com.example.ui.components.rememberNow
import com.example.ui.components.timeAgo
import com.example.ui.theme.CareTheme
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TextFields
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
    onRingDevice: (deviceId: String) -> Unit = {},
    onListenClip: (deviceId: String) -> Unit = {},
    onOpenAppOnDevice: (deviceId: String) -> Unit = {},
    onRequestDeviceLocation: (deviceId: String) -> Unit = {},
    onSaveDeviceSettings: (deviceId: String, fields: Map<String, Any>) -> Unit = { _, _ -> },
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
    onDeleteMedicine: (MedicineSchedule) -> Unit = {},
    textScale: Float = 1f,
    themeMode: com.example.data.preferences.ThemeMode = com.example.data.preferences.ThemeMode.SYSTEM,
    onTextScale: (Float) -> Unit = {},
    onThemeMode: (com.example.data.preferences.ThemeMode) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    var showDisplaySettings by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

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
                        Icon(imageVector = Icons.Default.MoreVert, contentDescription = stringResource(R.string.more_options))
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.display_settings)) },
                            leadingIcon = { Icon(imageVector = Icons.Default.TextFields, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                showDisplaySettings = true
                            }
                        )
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
                                showSignOutConfirm = true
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
                        icon = { Icon(imageVector = Icons.Default.Groups, contentDescription = null) },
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
                        val isSos = req.type == "SOS"
                        val st = CareTheme.status
                        val bannerNow = rememberNow(15_000L)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isSos) st.dangerContainer else st.warningContainer),
                            border = BorderStroke(2.dp, if (isSos) st.danger else st.warning),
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
                                            color = if (isSos) st.onDangerContainer else st.onWarningContainer
                                        )
                                        Text(
                                            text = "${dev.effectiveDisplayName} • ${timeAgo(req.timestamp, bannerNow)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSos) st.onDangerContainer else st.onWarningContainer
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onResolveActiveRequest(dev.deviceId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CareTheme.status.success, contentColor = CareTheme.status.onSuccess),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("resolve_request_button")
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
                        color = CareTheme.status.successContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CareTheme.status.success),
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
                                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = CareTheme.status.success, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${dev.effectiveDisplayName}: ${dev.latestCompletionAlert}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CareTheme.status.onSuccessContainer
                                )
                            }
                            IconButton(onClick = { onDismissCompletionAlert(dev.deviceId) }, modifier = Modifier.size(32.dp)) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = stringResource(R.string.dismiss), tint = CareTheme.status.onSuccessContainer, modifier = Modifier.size(18.dp))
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
                            IconButton(onClick = onDismissAlert, modifier = Modifier.size(32.dp)) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = stringResource(R.string.dismiss), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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
                    onStartLiveCall = onStartLiveCall,
                    onRequestSnapshot = onRequestSnapshot,
                    onOpenChat = { onTabSelected(1) },
                    onRingDevice = onRingDevice,
                    onListenClip = onListenClip,
                    onOpenAppOnDevice = onOpenAppOnDevice,
                    onRequestDeviceLocation = onRequestDeviceLocation,
                    onSaveDeviceSettings = onSaveDeviceSettings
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
                2 -> MedicinesTabContent(medicines = medicines, onOpenAddMedicine = { onOpenAddMedicine(true) }, onDeleteMedicine = onDeleteMedicine)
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

    if (showDisplaySettings) {
        DisplaySettingsDialog(
            textScale = textScale,
            themeMode = themeMode,
            onTextScale = onTextScale,
            onThemeMode = onThemeMode,
            onDismiss = { showDisplaySettings = false }
        )
    }

    if (showSignOutConfirm) {
        ConfirmActionDialog(
            title = stringResource(R.string.sign_out),
            message = stringResource(R.string.sign_out_confirm_body),
            confirmLabel = stringResource(R.string.sign_out),
            onConfirm = onSignOut,
            onDismiss = { showSignOutConfirm = false }
        )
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

// --- Tab 0: Live Devices ---

/** Online means the phone said so and sent a heartbeat in the last 2 minutes. */
private fun CareDevice.isReallyOnline(now: Long): Boolean = isOnline && !isStale(now)

/** Count of things that need the caregiver now on this device. */
private fun CareDevice.attentionCount(now: Long): Int {
    var n = 0
    if (activeRequest != null && !activeRequest.isResolved) n++
    if (isFallDetected) n++
    if (isOutsideGeofence) n++
    if (!missedMedicineAlert.isNullOrBlank()) n++
    if (batteryLevel in 0..14 && !isCharging) n++
    if (!isReallyOnline(now)) n++
    return n
}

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
    onStartLiveCall: (String) -> Unit = {},
    onRequestSnapshot: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    onRingDevice: (String) -> Unit = {},
    onListenClip: (String) -> Unit = {},
    onOpenAppOnDevice: (String) -> Unit = {},
    onRequestDeviceLocation: (String) -> Unit = {},
    onSaveDeviceSettings: (String, Map<String, Any>) -> Unit = { _, _ -> }
) {
    if (devices.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(96.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(imageVector = Icons.Default.Sensors, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = stringResource(R.string.no_devices_yet), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.no_devices_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(16.dp))
                // Three steps, so a first-time caregiver knows exactly what to do.
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(R.string.onboard_step1, R.string.onboard_step2, R.string.onboard_step3).forEachIndexed { i, res ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(stringResource(res), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onOpenPairDialog, shape = RoundedCornerShape(14.dp)) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.link_device_now))
                }
            }
        }
    } else {
        val now = rememberNow()
        // Selecting a chip shows that person's card first; the others follow.
        val ordered = remember(devices, selectedDeviceId) {
            devices.sortedByDescending { it.deviceId == selectedDeviceId }
        }
        Column(modifier = Modifier.fillMaxSize()) {
            if (devices.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    devices.forEach { dev ->
                        val isSelected = dev.deviceId == selectedDeviceId
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectDevice(dev.deviceId) },
                            leadingIcon = {
                                StatusDot(
                                    color = if (dev.isReallyOnline(now)) CareTheme.status.success else CareTheme.status.offline,
                                    size = 8
                                )
                            },
                            label = { Text(dev.effectiveDisplayName, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) }
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "overview") { OverviewCard(devices = devices, now = now) }
                items(ordered, key = { it.deviceId }) { device ->
                    CareDeviceLiveCard(
                        device = device,
                        now = now,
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
                        onStartLiveCall = { onStartLiveCall(device.deviceId) },
                        onRequestSnapshot = {
                            onSelectDevice(device.deviceId)
                            onRequestSnapshot()
                        },
                        onOpenChat = {
                            onSelectDevice(device.deviceId)
                            onOpenChat()
                        },
                        onRing = { onRingDevice(device.deviceId) },
                        onListenClip = { onListenClip(device.deviceId) },
                        onOpenApp = { onOpenAppOnDevice(device.deviceId) },
                        onLocate = { onRequestDeviceLocation(device.deviceId) },
                        onSaveSettings = { fields -> onSaveDeviceSettings(device.deviceId, fields) }
                    )
                }
            }
        }
    }
}

/** One line at the top: everything is fine, or how many things need attention. */
@Composable
private fun OverviewCard(devices: List<CareDevice>, now: Long) {
    val status = CareTheme.status
    val attention = devices.sumOf { it.attentionCount(now) }
    val online = devices.count { it.isReallyOnline(now) }
    val ok = attention == 0
    Surface(
        color = if (ok) status.successContainer else status.warningContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().testTag("overview_card")
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (ok) "🌿" else "👀", fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (ok) stringResource(R.string.overview_all_good) else stringResource(R.string.overview_attention, attention),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (ok) status.onSuccessContainer else status.onWarningContainer
                )
                Text(
                    text = stringResource(R.string.overview_online, online, devices.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ok) status.onSuccessContainer else status.onWarningContainer
                )
            }
        }
    }
}

@Composable
private fun CareDeviceLiveCard(
    device: CareDevice,
    now: Long,
    onSwitchMode: (CareMode) -> Unit,
    onUnlink: () -> Unit,
    onOpenEditName: () -> Unit,
    onOpenSendReminder: () -> Unit,
    onStartLiveCall: () -> Unit = {},
    onRequestSnapshot: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    onRing: () -> Unit = {},
    onListenClip: () -> Unit = {},
    onOpenApp: () -> Unit = {},
    onLocate: () -> Unit = {},
    onSaveSettings: (Map<String, Any>) -> Unit = {}
) {
    val status = CareTheme.status
    var showSettings by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val isChild = device.mode == CareMode.CHILD
    val isLoudNoise = device.currentDb > device.soundThresholdDb
    val online = device.isReallyOnline(now)
    var showUnlinkConfirm by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = if (device.isFallDetected) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(
            if (device.isFallDetected || isLoudNoise) 2.dp else 1.dp,
            when {
                device.isFallDetected -> MaterialTheme.colorScheme.error
                isLoudNoise -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth().testTag("device_card_${device.deviceId}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header: avatar, name, mode, battery, more menu
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Surface(
                        shape = CircleShape,
                        color = if (isChild) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isChild) Icons.Default.BabyChangingStation else Icons.Default.Elderly,
                                contentDescription = null,
                                tint = if (isChild) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Box(Modifier.align(Alignment.BottomEnd).background(MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp)) {
                        StatusDot(color = if (online) status.success else status.offline, pulse = online, size = 12)
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = device.effectiveDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = (if (isChild) stringResource(R.string.child_monitor_mode) else stringResource(R.string.elder_care_mode)) +
                            " · " + if (online) stringResource(R.string.status_online) else stringResource(R.string.status_last_seen, timeAgo(device.lastHeartbeat, now)),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (online) MaterialTheme.colorScheme.onSurfaceVariant else status.warning,
                        maxLines = 1
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (device.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        contentDescription = stringResource(R.string.battery_level),
                        modifier = Modifier.size(16.dp),
                        tint = if (device.batteryLevel < 20 && !device.isCharging) MaterialTheme.colorScheme.error else status.success
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(text = "${device.batteryLevel}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Box {
                    IconButton(onClick = { showMore = true }, modifier = Modifier.testTag("device_more_${device.deviceId}")) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.more_options))
                    }
                    DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit_name)) },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = { showMore = false; onOpenEditName() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.device_settings_title)) },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            onClick = { showMore = false; showSettings = true }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isChild) stringResource(R.string.switch_to_elder) else stringResource(R.string.switch_to_child)) },
                            leadingIcon = { Icon(Icons.Default.SwapHoriz, contentDescription = null) },
                            onClick = { showMore = false; onSwitchMode(if (isChild) CareMode.ELDER else CareMode.CHILD) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.unlink_device), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { showMore = false; showUnlinkConfirm = true }
                        )
                    }
                }
            }

            // Status chips: away from home, missed dose, monitoring paused
            val chips = buildList {
                if (device.isOutsideGeofence) add(Triple(stringResource(R.string.chip_outside_home), status.danger, status.dangerContainer))
                if (!device.missedMedicineAlert.isNullOrBlank()) add(Triple(stringResource(R.string.chip_missed_dose), status.warning, status.warningContainer))
                if (!device.isMonitoringActive) add(Triple(stringResource(R.string.chip_paused), status.offline, MaterialTheme.colorScheme.surfaceVariant))
                if (device.isQuietHour(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))) add(Triple(stringResource(R.string.chip_quiet_hours), MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.surfaceVariant))
                if (device.lastCheckInAt > 0 && now - device.lastCheckInAt < 12 * 60 * 60 * 1000L) {
                    add(Triple(stringResource(R.string.chip_checked_in, timeAgo(device.lastCheckInAt, now)), status.success, status.successContainer))
                }
            }
            if (chips.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    chips.forEach { (text, color, container) -> StatusPill(text = text, color = color, container = container) }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Room sound level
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
                LinearProgressIndicator(
                    progress = { progress },
                    color = if (isLoudNoise) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                )
            }

            // Location, with a button that opens the map app
            if (device.latitude != 0.0 || device.longitude != 0.0) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    onClick = { openInMaps(context, device.latitude, device.longitude, device.effectiveDisplayName) },
                    modifier = Modifier.fillMaxWidth().testTag("open_map_${device.deviceId}")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                        Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = stringResource(R.string.device_location), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = stringResource(R.string.lat_lng, String.format(Locale.US, "%.4f", device.latitude), String.format(Locale.US, "%.4f", device.longitude)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(stringResource(R.string.open_map), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            device.health?.takeIf { it.hasAnyReading }?.let { health ->
                Spacer(modifier = Modifier.height(12.dp))
                com.example.health.HealthSummaryCard(health)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick actions: one tap for the four things caregivers do most.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickActionTile(
                    icon = Icons.Default.Headphones,
                    label = stringResource(R.string.action_live_call),
                    onClick = onStartLiveCall,
                    enabled = online,
                    modifier = Modifier.weight(1f).testTag("start_live_call_button")
                )
                QuickActionTile(
                    icon = Icons.Default.NotificationsActive,
                    label = stringResource(R.string.action_reminder),
                    onClick = onOpenSendReminder,
                    tint = MaterialTheme.colorScheme.secondary,
                    container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f).testTag("open_send_reminder_button")
                )
                QuickActionTile(
                    icon = Icons.Default.Message,
                    label = stringResource(R.string.tab_chat),
                    onClick = onOpenChat,
                    tint = MaterialTheme.colorScheme.tertiary,
                    container = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                    modifier = Modifier.weight(1f).testTag("open_chat_${device.deviceId}")
                )
                QuickActionTile(
                    icon = Icons.Default.CameraAlt,
                    label = stringResource(R.string.action_photo),
                    onClick = onRequestSnapshot,
                    enabled = online,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    container = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            // Remote tools: find the phone, refresh its location, and the panel settings.
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickActionTile(
                    icon = Icons.Default.NotificationsActive,
                    label = stringResource(R.string.tool_ring),
                    onClick = onRing,
                    enabled = online,
                    tint = status.danger,
                    container = status.dangerContainer,
                    modifier = Modifier.weight(1f).testTag("ring_device_${device.deviceId}")
                )
                QuickActionTile(
                    icon = Icons.Default.MyLocation,
                    label = stringResource(R.string.tool_locate),
                    onClick = onLocate,
                    enabled = online && device.shareLocation,
                    tint = MaterialTheme.colorScheme.tertiary,
                    container = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                    modifier = Modifier.weight(1f).testTag("locate_device_${device.deviceId}")
                )
                QuickActionTile(
                    icon = Icons.Default.Settings,
                    label = stringResource(R.string.tool_settings),
                    onClick = { showSettings = true },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    container = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f).testTag("device_settings_${device.deviceId}")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickActionTile(
                    icon = Icons.Default.Hearing,
                    label = stringResource(R.string.tool_listen_clip),
                    onClick = onListenClip,
                    enabled = online,
                    modifier = Modifier.weight(1f).testTag("listen_clip_${device.deviceId}")
                )
                QuickActionTile(
                    icon = Icons.Default.OpenInNew,
                    label = stringResource(R.string.tool_open_app),
                    onClick = onOpenApp,
                    enabled = online,
                    tint = MaterialTheme.colorScheme.secondary,
                    container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f).testTag("open_app_${device.deviceId}")
                )
            }
        }
    }

    if (showSettings) {
        DeviceSettingsDialog(device = device, onSave = onSaveSettings, onDismiss = { showSettings = false })
    }

    if (showUnlinkConfirm) {
        ConfirmActionDialog(
            title = stringResource(R.string.unlink_confirm_title, device.effectiveDisplayName),
            message = stringResource(R.string.unlink_confirm_body),
            confirmLabel = stringResource(R.string.unlink_device),
            onConfirm = onUnlink,
            onDismiss = { showUnlinkConfirm = false }
        )
    }
}

private fun openInMaps(context: android.content.Context, lat: Double, lng: Double, label: String) {
    val uri = android.net.Uri.parse("geo:$lat,$lng?q=$lat,$lng(${android.net.Uri.encode(label)})")
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
    try {
        context.startActivity(intent)
    } catch (e: android.content.ActivityNotFoundException) {
        val web = android.net.Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lng")
        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, web)) }
    }
}

// --- Tab 2: Medicines ---

@Composable
private fun MedicinesTabContent(
    medicines: List<MedicineSchedule>,
    onOpenAddMedicine: () -> Unit,
    onDeleteMedicine: (MedicineSchedule) -> Unit = {}
) {
    val status = CareTheme.status
    if (medicines.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("💊", fontSize = 56.sp)
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = stringResource(R.string.no_medicines), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.no_medicines_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onOpenAddMedicine, shape = RoundedCornerShape(14.dp)) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.add_medicine_now))
                }
            }
        }
        return
    }

    val sorted = remember(medicines) { medicines.sortedBy { it.timeHour * 60 + it.timeMinute } }
    val taken = medicines.count { it.isTakenToday }
    val nowCal = java.util.Calendar.getInstance()
    val nowMinutes = nowCal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + nowCal.get(java.util.Calendar.MINUTE)
    val next = sorted.firstOrNull { !it.isTakenToday && it.timeHour * 60 + it.timeMinute >= nowMinutes }
    var toDelete by remember { mutableStateOf<MedicineSchedule?>(null) }

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        // Today's progress
        item(key = "progress") {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.doses_today, taken, medicines.size), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { if (medicines.isEmpty()) 0f else taken.toFloat() / medicines.size },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                    )
                    if (next != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.next_dose, next.name, next.formattedTime), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }
        items(sorted, key = { it.id }) { med ->
            val isLate = !med.isTakenToday && med.timeHour * 60 + med.timeMinute < nowMinutes
            val isNext = med.id == next?.id
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        med.isTakenToday -> status.successContainer
                        isLate -> status.warningContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(if (isNext) 2.dp else 1.dp, if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("medicine_${med.id}")
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Time first: it is what caregivers scan for.
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(med.formattedTime, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(text = med.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = when {
                                med.isTakenToday -> stringResource(R.string.dose_taken_label, med.dosage)
                                isLate -> stringResource(R.string.dose_late_label, med.dosage)
                                else -> med.dosage
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                med.isTakenToday -> status.onSuccessContainer
                                isLate -> status.onWarningContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Surface(shape = CircleShape, color = if (med.isTakenToday) status.success else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(34.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = if (med.isTakenToday) status.onSuccess else MaterialTheme.colorScheme.outline)
                        }
                    }
                    IconButton(onClick = { toDelete = med }, modifier = Modifier.testTag("delete_medicine_${med.id}")) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete_medicine), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    toDelete?.let { med ->
        ConfirmActionDialog(
            title = stringResource(R.string.delete_medicine_title, med.name),
            message = stringResource(R.string.delete_medicine_body),
            confirmLabel = stringResource(R.string.delete_medicine),
            onConfirm = { onDeleteMedicine(med) },
            onDismiss = { toDelete = null }
        )
    }
}

// --- Tab 3: Care Team ---

@Composable
private fun CareTeamTabContent(members: List<CaregiverMember>, onOpenAddMember: () -> Unit, onRemoveMember: (String) -> Unit) {
    var toRemove by remember { mutableStateOf<CaregiverMember?>(null) }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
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
                        Text("🤝", fontSize = 48.sp)
                        Spacer(modifier = Modifier.height(8.dp))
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
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Initial avatar
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(member.email.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(text = member.email, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(text = stringResource(R.string.role_label, member.role.label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            Text(text = if (member.durationHours > 0) stringResource(R.string.time_left_hours, member.durationHours) else stringResource(R.string.permanent_access), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { toRemove = member }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = stringResource(R.string.revoke_access), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
    toRemove?.let { member ->
        ConfirmActionDialog(
            title = stringResource(R.string.revoke_access),
            message = stringResource(R.string.revoke_confirm_body, member.email),
            confirmLabel = stringResource(R.string.revoke_access),
            onConfirm = { onRemoveMember(member.userId) },
            onDismiss = { toRemove = null }
        )
    }
}

// --- Tab 4: Log & tools ---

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
            QuickActionTile(
                icon = Icons.Default.AutoAwesome,
                label = if (isSummaryLoading) stringResource(R.string.summarizing) else stringResource(R.string.tool_summary),
                onClick = onGenerateSummary,
                enabled = !isSummaryLoading,
                modifier = Modifier.weight(1f)
            )
            QuickActionTile(
                icon = Icons.Default.PictureAsPdf,
                label = stringResource(R.string.tool_report),
                onClick = onExportReport,
                tint = MaterialTheme.colorScheme.secondary,
                container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.weight(1f)
            )
            QuickActionTile(
                icon = Icons.Default.CameraAlt,
                label = stringResource(R.string.action_photo),
                onClick = onRequestSnapshot,
                tint = MaterialTheme.colorScheme.tertiary,
                container = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                modifier = Modifier.weight(1f)
            )
        }
        if (isSummaryLoading) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp)))
        }
        if (!latestSnapshotUrl.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            coil.compose.AsyncImage(
                model = latestSnapshotUrl,
                contentDescription = stringResource(R.string.latest_photo),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(14.dp))
            )
        }
    }
}

private enum class LogFilter(val labelRes: Int, val types: Set<String>?) {
    ALL(R.string.filter_all, null),
    ALERTS(R.string.filter_alerts, setOf("FALL", "SOUND", "CRY", "BATTERY", "DISCONNECT", "VITALS")),
    REQUESTS(R.string.filter_requests, setOf("REQUEST", "VOICE", "REMINDER")),
    MEDICINE(R.string.filter_medicine, setOf("MEDICINE", "MEDICINE_MISSED")),
    PLACES(R.string.filter_places, setOf("GEOFENCE")),
}

@Composable
private fun LogsTabContent(logs: List<CareLogEntry>) {
    var filter by remember { mutableStateOf(LogFilter.ALL) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LogFilter.entries.forEach { f ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(stringResource(f.labelRes)) })
            }
        }
        val shown = remember(logs, filter) { filter.types?.let { t -> logs.filter { it.eventType in t } } ?: logs }
        if (shown.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📭", fontSize = 44.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(text = stringResource(R.string.no_events_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            return@Column
        }
        val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
        val dayFormat = remember { SimpleDateFormat("EEEE d MMMM", Locale.getDefault()) }
        val today = stringResource(R.string.day_today)
        val yesterday = stringResource(R.string.day_yesterday)
        val grouped = remember(shown, today, yesterday) {
            shown.sortedByDescending { it.timestamp }.groupBy { dayLabel(it.timestamp, today, yesterday, dayFormat) }
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            grouped.forEach { (day, entries) ->
                item(key = "day_$day") {
                    Text(day, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                }
                items(entries, key = { it.id }) { log -> LogRow(log, timeFormat) }
            }
        }
    }
}

private fun dayLabel(ts: Long, today: String, yesterday: String, fmt: SimpleDateFormat): String {
    val cal = java.util.Calendar.getInstance()
    val todayKey = cal.get(java.util.Calendar.YEAR) * 1000 + cal.get(java.util.Calendar.DAY_OF_YEAR)
    cal.timeInMillis = ts
    val key = cal.get(java.util.Calendar.YEAR) * 1000 + cal.get(java.util.Calendar.DAY_OF_YEAR)
    return when (todayKey - key) {
        0 -> today
        1 -> yesterday
        else -> fmt.format(Date(ts))
    }
}

@Composable
private fun LogRow(log: CareLogEntry, timeFormat: SimpleDateFormat) {
    val status = CareTheme.status
    val (icon, accent) = when (log.eventType) {
        "SOUND" -> "🔊" to status.warning
        "FALL" -> "⚠️" to status.danger
        "REQUEST" -> "✋" to status.info
        "MEDICINE" -> "💊" to status.success
        "VOICE" -> "🎙️" to status.info
        "CRY" -> "👶" to status.warning
        "GEOFENCE" -> "📍" to status.danger
        "BATTERY" -> "🔋" to status.warning
        "MEDICINE_MISSED" -> "⏰" to status.warning
        "PAIRING" -> "🔗" to MaterialTheme.colorScheme.primary
        else -> "📝" to MaterialTheme.colorScheme.outline
    }
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(64.dp).background(accent))
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = icon, fontSize = 22.sp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) {
                Text(text = log.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (log.details.isNotBlank()) {
                    Text(text = log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
            Text(
                text = timeFormat.format(Date(log.timestamp)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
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
@OptIn(ExperimentalMaterial3Api::class)
private fun AddMedicineDialog(onDismiss: () -> Unit, onConfirm: (name: String, dosage: String, hour: Int, minute: Int, isAutoSpeech: Boolean) -> Unit) {
    var name by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var isAutoSpeech by remember { mutableStateOf(true) }
    // A preset chip re-creates the picker at that time (safe on every Material 3 version).
    var preset by remember { mutableStateOf(8 to 0) }
    val timeState = androidx.compose.runtime.key(preset) {
        androidx.compose.material3.rememberTimePickerState(initialHour = preset.first, initialMinute = preset.second, is24Hour = false)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_medicine_or_routine), fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.medicine_name)) }, placeholder = { Text(stringResource(R.string.medicine_name_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("medicine_name_input"))
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(value = dosage, onValueChange = { dosage = it }, label = { Text(stringResource(R.string.dose_or_details)) }, placeholder = { Text(stringResource(R.string.dose_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(12.dp))
                // Common times in one tap; the picker below allows any time.
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(
                        Triple(R.string.preset_morning, 8, 0),
                        Triple(R.string.preset_noon, 14, 0),
                        Triple(R.string.preset_evening, 20, 0),
                        Triple(R.string.preset_bedtime, 22, 0)
                    ).forEach { (label, h, m) ->
                        FilterChip(
                            selected = timeState.hour == h && timeState.minute == m,
                            onClick = { preset = h to m },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.TimeInput(state = timeState)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.read_aloud), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.read_aloud_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = isAutoSpeech, onCheckedChange = { isAutoSpeech = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), dosage.trim(), timeState.hour, timeState.minute, isAutoSpeech) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_medicine_button")
            ) { Text(stringResource(R.string.save_schedule)) }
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
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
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
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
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
