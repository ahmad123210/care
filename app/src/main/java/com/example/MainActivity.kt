package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.model.AppRole
import com.example.data.model.CareMode
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.InfoMessageDialog
import com.example.ui.screens.MonitoringActiveBadge
import com.example.ui.screens.MonitoringConsentScreen
import com.example.ui.screens.ChildInteractionScreen
import com.example.ui.screens.MonitorDashboardScreen
import com.example.ui.screens.PatientInteractionScreen
import com.example.ui.screens.RoleSelectionScreen
import com.example.ui.screens.TargetPairingScreen
import com.example.ui.screens.TargetSettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.CareViewModel
import androidx.compose.ui.res.stringResource

@dagger.hilt.android.AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val careViewModel: CareViewModel by viewModels()
    private val authViewModel: com.example.ui.viewmodel.AuthViewModel by viewModels()

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.example.i18n.AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by careViewModel.userPrefs.themeModeFlow.collectAsStateWithLifecycle()
            val textScale by careViewModel.userPrefs.textScaleFlow.collectAsStateWithLifecycle()
            val dark = when (themeMode) {
                com.example.data.preferences.ThemeMode.LIGHT -> false
                com.example.data.preferences.ThemeMode.DARK -> true
                com.example.data.preferences.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            // Status bar icons follow the app theme, not only the system one.
            androidx.compose.runtime.DisposableEffect(dark) {
                val style = if (dark) {
                    androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            MyApplicationTheme(darkTheme = dark, textScale = textScale) {
                CareAppRoot(careViewModel = careViewModel, authViewModel = authViewModel)
            }
        }
    }
}

@Composable
fun CareAppRoot(careViewModel: CareViewModel, authViewModel: com.example.ui.viewmodel.AuthViewModel) {
    val uiState by careViewModel.uiState.collectAsStateWithLifecycle()
    val textScale by careViewModel.userPrefs.textScaleFlow.collectAsStateWithLifecycle()
    val themeMode by careViewModel.userPrefs.themeModeFlow.collectAsStateWithLifecycle()
    var showTargetSettingsScreen by remember { mutableStateOf(false) }
    var showPairingFromSettings by remember { mutableStateOf(false) }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        if (uiState.currentRole == AppRole.TARGET) {
            careViewModel.initTargetDevice()
        }
    }

    // Ask only for what each role needs, and on the target phone only after consent.
    LaunchedEffect(uiState.currentRole, uiState.needsMonitoringConsent) {
        val permissions = mutableListOf<String>()
        if (uiState.currentRole == AppRole.TARGET && !uiState.needsMonitoringConsent) {
            permissions += Manifest.permission.RECORD_AUDIO
            permissions += Manifest.permission.ACCESS_FINE_LOCATION
            permissions += Manifest.permission.ACCESS_COARSE_LOCATION
        }
        if (uiState.currentRole != null &&
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
        ) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }
        if (permissions.isNotEmpty()) permissionsLauncher.launch(permissions.toTypedArray())
    }

    // Android 12 and older: rebuild the screen so every string uses the new language.
    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    var shownLanguage by remember { mutableStateOf(uiState.language) }
    LaunchedEffect(uiState.language) {
        if (uiState.language != shownLanguage) {
            shownLanguage = uiState.language
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) activity?.recreate()
        }
    }

    val layoutDirection = if (uiState.language == AppLanguage.ARABIC) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
      androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            when (uiState.currentRole) {
                null -> {
                    RoleSelectionScreen(
                        currentLanguage = uiState.language,
                        onLanguageChange = careViewModel::setLanguage,
                        onRoleSelected = careViewModel::selectRole
                    )
                }

                AppRole.TARGET -> if (uiState.needsMonitoringConsent) {
                    MonitoringConsentScreen(
                        onAccept = careViewModel::grantMonitoringConsent,
                        onDecline = careViewModel::declineMonitoringConsent
                    )
                } else {
                    val isPaired = uiState.isTargetPaired || (uiState.targetDevice != null && uiState.targetDevice!!.pairedMonitorIds.isNotEmpty())

                    val backContext = androidx.compose.ui.platform.LocalContext.current

                    // A paired care panel shows over the lock screen when a caregiver brings it
                    // to the front, and can be pinned inside the app (set by the caregiver).
                    val lockToApp = isPaired && uiState.targetDevice?.lockToApp == true
                    LaunchedEffect(isPaired, lockToApp) {
                        val act = backContext as? android.app.Activity ?: return@LaunchedEffect
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                            act.setShowWhenLocked(isPaired)
                            act.setTurnScreenOn(isPaired)
                        }
                        val am = act.getSystemService(android.app.ActivityManager::class.java)
                        val pinned = am?.lockTaskModeState != android.app.ActivityManager.LOCK_TASK_MODE_NONE
                        try {
                            if (lockToApp && !pinned) act.startLockTask()
                            if (!lockToApp && pinned) act.stopLockTask()
                        } catch (e: Exception) {
                            android.util.Log.w("CareApp", "Screen pinning unavailable: ${e.message}")
                        }
                    }
                    BackHandler {
                        if (showPairingFromSettings) {
                            showPairingFromSettings = false
                        } else if (showTargetSettingsScreen) {
                            showTargetSettingsScreen = false
                        } else if (isPaired) {
                            // A paired phone stays a care panel: Back only leaves the app.
                            (backContext as? android.app.Activity)?.moveTaskToBack(true)
                        } else {
                            careViewModel.resetRole()
                        }
                    }

                    if (isPaired && !showTargetSettingsScreen) {
                        // Directly open interaction screen upon successful setup / app launch
                        if (uiState.targetDevice?.mode == CareMode.CHILD) {
                            ChildInteractionScreen(
                                device = uiState.targetDevice,
                                messages = uiState.messages,
                                isRecordingVoice = uiState.isRecordingVoice,
                                isPlayingVoice = uiState.isPlayingVoice,
                                floatingVoiceMessage = uiState.activeFloatingVoiceMessage,
                                onSendQuickRequest = careViewModel::sendQuickRequest,
                                onStartVoiceRecord = careViewModel::startVoiceRecording,
                                onStopAndSendVoiceRecord = { careViewModel.stopAndSendVoiceRecording("PATIENT", false) },
                                onStartLiveIntercom = { careViewModel.startLiveIntercom("PATIENT") },
                                onStopLiveIntercom = { careViewModel.stopLiveIntercom("PATIENT") },
                                onPlayMessageAudio = careViewModel::playMessageAudio,
                                onPlayFloatingVoice = { uiState.activeFloatingVoiceMessage?.let { careViewModel.playMessageAudio(it) } },
                                onStopFloatingVoice = careViewModel::stopPlayingAudio,
                                onDismissFloatingVoice = careViewModel::dismissFloatingVoiceMessage,
                                onOpenSettings = { showTargetSettingsScreen = true },
                                onCheckIn = careViewModel::sendCheckIn,
                                onShareLocation = careViewModel::sendMyLocationNow
                            )
                        } else {
                            PatientInteractionScreen(
                                device = uiState.targetDevice,
                                messages = uiState.messages,
                                medicines = uiState.medicines,
                                isRecordingVoice = uiState.isRecordingVoice,
                                isPlayingVoice = uiState.isPlayingVoice,
                                isVoiceCommandActive = uiState.isVoiceCommandActive,
                                voiceDurationSeconds = uiState.voiceRecordingSeconds,
                                floatingVoiceMessage = uiState.activeFloatingVoiceMessage,
                                onSendQuickRequest = careViewModel::sendQuickRequest,
                                onStartVoiceRecord = careViewModel::startVoiceRecording,
                                onStopAndSendVoiceRecord = { careViewModel.stopAndSendVoiceRecording("PATIENT", false) },
                                onStartLiveIntercom = { careViewModel.startLiveIntercom("PATIENT") },
                                onStopLiveIntercom = { careViewModel.stopLiveIntercom("PATIENT") },
                                onSendTextMessage = { text -> careViewModel.sendTextMessage(text, "PATIENT") },
                                onSendImageMessage = { base64, caption -> careViewModel.sendImageMessage(base64, caption, "PATIENT") },
                                onPlayMessageAudio = careViewModel::playMessageAudio,
                                onPlayFloatingVoice = { uiState.activeFloatingVoiceMessage?.let { careViewModel.playMessageAudio(it) } },
                                onStopFloatingVoice = careViewModel::stopPlayingAudio,
                                onDismissFloatingVoice = careViewModel::dismissFloatingVoiceMessage,
                                onAcknowledgeMedicine = careViewModel::acknowledgeMedicine,
                                onDismissReminderCard = { careViewModel.dismissReminderCard(uiState.targetDevice?.deviceId ?: "") },
                                onToggleVoiceCommand = careViewModel::toggleVoiceCommand,
                                onOpenSettings = { showTargetSettingsScreen = true },
                                onCheckIn = careViewModel::sendCheckIn,
                                onShareLocation = careViewModel::sendMyLocationNow
                            )
                        }
                    } else if (isPaired && !showPairingFromSettings) {
                        TargetSettingsScreen(
                            device = uiState.targetDevice,
                            isHealthSharingEnabled = careViewModel.isHealthSharingEnabled(),
                            onToggleHealthSharing = careViewModel::setHealthSharing,
                            isLiveAutoAnswerEnabled = careViewModel.isLiveAutoAnswerEnabled(),
                            onToggleLiveAutoAnswer = careViewModel::setLiveAutoAnswer,
                            errorMessage = uiState.targetErrorMessage,
                            onPermissionsChanged = careViewModel::initTargetDevice,
                            onOpenPairing = { showPairingFromSettings = true },
                            onBack = { showTargetSettingsScreen = false },
                            textScale = textScale,
                            themeMode = themeMode,
                            onTextScale = careViewModel::setTextScale,
                            onThemeMode = careViewModel::setThemeMode
                        )
                    } else {
                        TargetPairingScreen(
                            device = uiState.targetDevice,
                            secondsRemaining = uiState.targetCodeSecondsRemaining,
                            isLoading = uiState.isTargetLoading,
                            errorMessage = uiState.targetErrorMessage,
                            onRegenerateCode = careViewModel::regenerateTargetCode,
                            canChangeRole = !isPaired,
                            onBackToRoles = {
                                if (isPaired) {
                                    showPairingFromSettings = false
                                } else {
                                    careViewModel.resetRole()
                                }
                            }
                        )
                    }

                    // Photo requested by a caregiver: nothing is captured without approval here.
                    if (uiState.pendingSnapshotRequest > 0L) {
                        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                        val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                            if (granted) careViewModel.approveSnapshot(lifecycleOwner) else careViewModel.declineSnapshot()
                        }
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = {},
                            title = { androidx.compose.material3.Text(stringResource(R.string.snapshot_request_title)) },
                            text = {
                                androidx.compose.material3.Text(
                                    stringResource(R.string.snapshot_request_body, uiState.targetDevice?.snapshotRequestedBy?.ifBlank { null } ?: stringResource(R.string.a_caregiver))
                                )
                            },
                            confirmButton = {
                                androidx.compose.material3.Button(onClick = {
                                    cameraLauncher.launch(Manifest.permission.CAMERA)
                                }) { androidx.compose.material3.Text(stringResource(R.string.take_photo)) }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(onClick = careViewModel::declineSnapshot) {
                                    androidx.compose.material3.Text(stringResource(R.string.reject))
                                }
                            }
                        )
                    }

                    // Suspected fall: give the person a chance to say they are OK.
                    val fallState by com.example.detection.FallAlertCoordinator.state.collectAsStateWithLifecycle()
                    (fallState as? com.example.detection.FallAlertCoordinator.State.Pending)?.let { pending ->
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = {},
                            title = { androidx.compose.material3.Text(stringResource(R.string.are_you_ok)) },
                            text = {
                                androidx.compose.material3.Text(
                                    stringResource(R.string.fall_countdown, pending.secondsLeft)
                                )
                            },
                            confirmButton = {
                                androidx.compose.material3.Button(onClick = { com.example.detection.FallAlertCoordinator.cancel() }) {
                                    androidx.compose.material3.Text(stringResource(R.string.im_ok))
                                }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(onClick = {
                                    com.example.detection.FallAlertCoordinator.cancel()
                                    careViewModel.sendQuickRequest(com.example.data.model.QuickRequestType.SOS)
                                }) { androidx.compose.material3.Text(stringResource(R.string.need_help)) }
                            }
                        )
                    }

                    // A caregiver is making this phone ring (to find it or get attention).
                    val ringing by com.example.tools.RingAlarm.ringing.collectAsStateWithLifecycle()
                    if (ringing) {
                        com.example.ui.screens.RingingDialog(onStop = { com.example.tools.RingAlarm.stop() })
                    }
                    if (uiState.targetDevice?.isMonitoringActive != false && uiState.targetDeviceId.isNotBlank()) {
                        MonitoringActiveBadge()
                    }
                }

                AppRole.MONITOR -> {
                    uiState.infoMessage?.let { msg ->
                        InfoMessageDialog(message = msg, onDismiss = careViewModel::dismissInfoMessage)
                    }
                    // Back goes to the first tab, then leaves the app. It never signs out:
                    // that used to happen by accident and stopped all alerts.
                    BackHandler(enabled = !uiState.session.isAuthenticated || uiState.activeMonitorTab != 0) {
                        if (uiState.session.isAuthenticated) {
                            careViewModel.setMonitorTab(0)
                        } else {
                            careViewModel.resetRole()
                        }
                    }

                    if (!uiState.session.isAuthenticated) {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val authState by authViewModel.state.collectAsStateWithLifecycle()
                        AuthScreen(
                            isLoading = authState.isLoading,
                            errorMessage = authState.errorMessage,
                            onSignIn = authViewModel::signIn,
                            onSignUp = authViewModel::signUp,
                            onSignInWithGoogle = { authViewModel.signInWithGoogle(context) },
                            onBackToRoles = careViewModel::resetRole
                        )
                    } else {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        var pendingCallDevice by remember { mutableStateOf("") }
                        val callMicLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                            if (granted) {
                                com.example.call.LiveCallManager.startCall(
                                    context, pendingCallDevice, uiState.session.userId, uiState.session.email
                                )
                            } else {
                                android.widget.Toast.makeText(context, R.string.call_no_permission, android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                        MonitorDashboardScreen(
                            currentLanguage = uiState.language,
                            devices = uiState.monitoredDevices,
                            selectedDeviceId = uiState.selectedMonitorDeviceId,
                            activeTab = uiState.activeMonitorTab,
                            messages = uiState.messages,
                            medicines = uiState.medicines,
                            careTeam = uiState.careTeam,
                            logs = uiState.logs,
                            isRecordingVoice = uiState.isRecordingVoice,
                            isPlayingVoice = uiState.isPlayingVoice,
                            voiceRecordingSeconds = uiState.voiceRecordingSeconds,
                            activeAlertText = uiState.activeAlertText,
                            showPairDialog = uiState.showPairDialog,
                            isPairingLoading = uiState.isPairingLoading,
                            pairingErrorMessage = uiState.pairingErrorMessage,
                            pairingSuccessMessage = uiState.pairingSuccessMessage,
                            showDeleteConfirmDialog = uiState.showDeleteConfirmDialog,
                            showAddMedicineDialog = uiState.showAddMedicineDialog,
                            showAddMemberDialog = uiState.showAddMemberDialog,
                            onTabSelected = careViewModel::setMonitorTab,
                            onSelectDevice = careViewModel::selectMonitorDevice,
                            onLanguageChange = careViewModel::setLanguage,
                            onOpenPairDialog = { careViewModel.showPairDialog(true) },
                            onDismissPairDialog = { careViewModel.showPairDialog(false) },
                            onConfirmPair = careViewModel::pairTargetDevice,
                            onSwitchMode = careViewModel::switchDeviceCareMode,
                            onUnlinkDevice = careViewModel::unlinkDevice,
                            onSendTextMessage = { text, _ -> careViewModel.sendTextMessage(text, "CAREGIVER") },
                            onSendImageMessage = { base64, caption -> careViewModel.sendImageMessage(base64, caption, "CAREGIVER") },
                            onStartVoiceRecord = careViewModel::startVoiceRecording,
                            onStopVoiceRecord = { isAuto -> careViewModel.stopAndSendVoiceRecording("CAREGIVER", isAuto) },
                            onStartLiveIntercom = { careViewModel.startLiveIntercom("CAREGIVER") },
                            onStopLiveIntercom = { careViewModel.stopLiveIntercom("CAREGIVER") },
                            isLiveIntercomActive = uiState.isLiveIntercomActive,
                            onPlayAudioMessage = careViewModel::playMessageAudio,
                            floatingVoiceMessage = uiState.activeFloatingVoiceMessage,
                            onPlayFloatingVoice = { uiState.activeFloatingVoiceMessage?.let { careViewModel.playMessageAudio(it) } },
                            onStopFloatingVoice = careViewModel::stopPlayingAudio,
                            onDismissFloatingVoice = careViewModel::dismissFloatingVoiceMessage,
                            showEditNameDialog = uiState.showEditNameDialog,
                            onOpenEditNameDialog = { careViewModel.showEditNameDialog(true) },
                            onSavePatientName = careViewModel::updatePatientDisplayName,
                            onDismissEditNameDialog = { careViewModel.showEditNameDialog(false) },
                            showSendReminderDialog = uiState.showSendReminderDialog,
                            onOpenSendReminderDialog = { careViewModel.showSendReminderDialog(true) },
                            onRingDevice = careViewModel::ringDevice,
                            onListenClip = careViewModel::requestListenClip,
                            onOpenAppOnDevice = careViewModel::requestOpenApp,
                            onRequestDeviceLocation = careViewModel::requestDeviceLocation,
                            onSaveDeviceSettings = careViewModel::saveDeviceSettings,
                            onStartLiveCall = { deviceId ->
                                pendingCallDevice = deviceId
                                callMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onSendReminderCard = careViewModel::sendReminderCard,
                            onDismissSendReminderDialog = { careViewModel.showSendReminderDialog(false) },
                            onResolveActiveRequest = careViewModel::resolveActiveRequest,
                            onDismissCompletionAlert = careViewModel::dismissCompletionAlert,
                            onOpenAddMedicine = careViewModel::showAddMedicineDialog,
                            onSaveMedicine = careViewModel::addMedicineSchedule,
                            onOpenAddMember = careViewModel::showAddMemberDialog,
                            onSaveMember = careViewModel::addCareTeamMember,
                            onRemoveMember = careViewModel::removeCareTeamMember,
                            onShowDeleteConfirmDialog = careViewModel::showDeleteConfirmDialog,
                            onConfirmDeleteAllData = careViewModel::confirmDeleteAllData,
                            onDismissAlert = careViewModel::dismissAlert,
                            onSignOut = careViewModel::signOut,
                            onResetRole = careViewModel::resetRole,
                            dailySummary = uiState.dailySummary,
                            isSummaryLoading = uiState.isSummaryLoading,
                            onGenerateSummary = careViewModel::generateDailySummary,
                            onDismissSummary = careViewModel::dismissDailySummary,
                            onExportReport = { careViewModel.exportReport(context) },
                            onRequestSnapshot = careViewModel::requestSnapshot,
                            onDeleteMedicine = careViewModel::deleteMedicine,
                            textScale = textScale,
                            themeMode = themeMode,
                            onTextScale = careViewModel::setTextScale,
                            onThemeMode = careViewModel::setThemeMode
                        )
                        uiState.dailySummary?.let { summary ->
                            InfoMessageDialog(message = summary, onDismiss = careViewModel::dismissDailySummary)
                        }
                    }
                }
            }
        }
        // Live audio: incoming call on the target phone, call bar on both.
        com.example.call.LiveCallOverlay()
      }
    }
}
