package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppLanguage
import com.example.data.model.AppRole
import com.example.data.model.CareActiveRequest
import com.example.data.model.CareDevice
import com.example.data.model.CareLogEntry
import com.example.data.model.CareMessage
import com.example.data.model.CareMode
import com.example.data.model.CareReminderCard
import com.example.data.model.CaregiverMember
import com.example.data.model.CaregiverRole
import com.example.data.model.MedicineSchedule
import com.example.data.model.PairRequest
import com.example.data.model.QuickRequestType
import com.example.data.model.UserSession
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CareLocalRepository
import com.example.data.repository.DeviceRepository
import com.example.util.AudioMessageManager
import com.example.util.NumberUtils
import com.example.service.MonitoringService
import com.example.util.SpeechRecognitionHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.example.i18n.str
import com.example.R

data class CareUiState(
    val currentRole: AppRole? = null,
    val language: AppLanguage = AppLanguage.ARABIC,
    val session: UserSession = UserSession(),
    val isAuthLoading: Boolean = false,
    val authErrorMessage: String? = null,

    // Target Device State
    val targetDeviceId: String = "",
    val targetDevice: CareDevice? = null,
    val isTargetPaired: Boolean = false,
    val targetCodeSecondsRemaining: Int = 0,
    val isTargetLoading: Boolean = false,
    val targetErrorMessage: String? = null,
    val needsMonitoringConsent: Boolean = false,
    val pendingPairRequests: List<PairRequest> = emptyList(),

    // Monitor State
    val monitoredDevices: List<CareDevice> = emptyList(),
    val selectedMonitorDeviceId: String = "",
    val isPairingLoading: Boolean = false,
    val pairingErrorMessage: String? = null,
    val pairingSuccessMessage: String? = null,
    val showPairDialog: Boolean = false,
    val showDeleteConfirmDialog: Boolean = false,

    // Active Monitor Tab (0: Devices, 1: Messages/Requests, 2: Medicines, 3: Care Team, 4: Logs)
    val activeMonitorTab: Int = 0,

    // Messages & Quick Requests
    val messages: List<CareMessage> = emptyList(),
    val isRecordingVoice: Boolean = false,
    val isPlayingVoice: Boolean = false,
    val isLiveIntercomActive: Boolean = false,
    val voiceRecordingSeconds: Int = 0,

    // Medicines & Daily Routine
    val medicines: List<MedicineSchedule> = emptyList(),
    val showAddMedicineDialog: Boolean = false,

    // Care Team & Roles
    val careTeam: List<CaregiverMember> = emptyList(),
    val showAddMemberDialog: Boolean = false,
    val infoMessage: String? = null,

    // Event Logs & Timeline
    val logs: List<CareLogEntry> = emptyList(),

    // Voice Commands
    val isVoiceCommandActive: Boolean = false,

    // Live Alert Banner (when noise > threshold or fall detected)
    val activeAlertText: String? = null,

    // Completion notification (when patient takes medicine / finishes routine)
    val activeCompletionNotification: String? = null,

    // Floating Voice Player Overlay (Play/Stop widget)
    val activeFloatingVoiceMessage: CareMessage? = null,

    // Dialogs for patient customization and reminders
    val showEditNameDialog: Boolean = false,
    val showSendReminderDialog: Boolean = false,

    // AI daily summary
    val dailySummary: String? = null,
    val isSummaryLoading: Boolean = false,

    // Target: pending photo request from a caregiver
    val pendingSnapshotRequest: Long = 0L,
    val isCapturingSnapshot: Boolean = false
)

/**
 * Production CareViewModel with full session persistence, auto-login,
 * bidirectional WhatsApp chat sync, and live push-to-talk intercom.
 */
class CareViewModel(application: Application) : AndroidViewModel(application) {

    val userPrefs = UserPreferencesRepository(application)
    private val authRepo = AuthRepository()
    private val deviceRepo = DeviceRepository()
    private val localRepo = CareLocalRepository(application)
    private val audioManager = AudioMessageManager(application)

    private var speechHelper: SpeechRecognitionHelper? = null

    // Restore persistent session and role immediately
    private val savedSession = userPrefs.getStoredAuthSession()
    private val savedRole = userPrefs.getStoredRole()
    private val savedIsTargetPaired = userPrefs.isTargetPaired()
    private val savedPatientName = userPrefs.getPatientName()
    private val savedSelectedDev = userPrefs.getLastSelectedMonitorDeviceId()

    private val _uiState = MutableStateFlow(
        CareUiState(
            currentRole = savedRole,
            language = userPrefs.languageFlow.value,
            targetDeviceId = userPrefs.targetDeviceId.value,
            targetDevice = CareDevice(
                deviceId = userPrefs.targetDeviceId.value,
                mode = userPrefs.currentMode.value,
                patientDisplayName = savedPatientName,
                name = savedPatientName.ifBlank { if (userPrefs.currentMode.value == CareMode.CHILD) str(R.string.the_child) else str(R.string.the_patient) },
                isMonitoringActive = true
            ),
            // The Firebase Auth SDK session is the source of truth; Firestore requests use it.
            session = authRepo.sessionState.value,
            needsMonitoringConsent = !userPrefs.hasMonitoringConsent(),
            isTargetPaired = savedIsTargetPaired,
            selectedMonitorDeviceId = savedSelectedDev
        )
    )
    val uiState: StateFlow<CareUiState> = _uiState.asStateFlow()

    private var targetCountdownJob: Job? = null
    private var observeDevicesJob: Job? = null
    private var observeTargetJob: Job? = null
    private var telemetryCollectionJob: Job? = null
    private var observeMessagesJob: Job? = null
    private var observeMedicinesJob: Job? = null
    private var observeLogsJob: Job? = null
    private var voiceTimerJob: Job? = null
    private var observePairRequestsJob: Job? = null
    private var rawMonitoredDevices: List<CareDevice> = emptyList()
    private var stalenessTickerJob: Job? = null
    private var handledSnapshotRequest = 0L
    private var observeTeamJob: Job? = null
    private var lastPlayedIntercomTimestamp = System.currentTimeMillis()

    init {
        // Collect Language
        viewModelScope.launch {
            userPrefs.languageFlow.collectLatest { lang ->
                _uiState.value = _uiState.value.copy(language = lang)
            }
        }

        // Collect Role
        viewModelScope.launch {
            userPrefs.roleFlow.collectLatest { role ->
                _uiState.value = _uiState.value.copy(currentRole = role)
                when (role) {
                    AppRole.TARGET -> {
                        initTargetDevice()
                    }
                    AppRole.MONITOR -> {
                        val currentSession = _uiState.value.session
                        if (currentSession.isAuthenticated) {
                            startObservingMonitoredDevices(currentSession.userId)
                        }
                    }
                    null -> {
                        MonitoringService.stop(getApplication())
                    }
                }
            }
        }

        // Collect Auth Session
        viewModelScope.launch {
            authRepo.sessionState.collectLatest { session ->
                if (session.isAuthenticated) {
                    userPrefs.saveAuthSession(session)
                    _uiState.value = _uiState.value.copy(session = session)
                    if (_uiState.value.currentRole == AppRole.MONITOR) {
                        startObservingMonitoredDevices(session.userId)
                    }
                }
            }
        }

        // The role collector above resumes monitoring for the saved role.

        // Setup Speech Recognition Helper
        speechHelper = SpeechRecognitionHelper(application) { recognizedRequest ->
            sendQuickRequest(recognizedRequest)
        }
    }

    private fun startObservingDeviceData(devId: String) {
        if (devId.isBlank()) return

        // 1. Observe real-time Cloud Firestore messages
        observeMessagesJob?.cancel()
        observeMessagesJob = viewModelScope.launch {
            try {
                deviceRepo.observeMessages(devId).collectLatest { msgs ->
                    val prevLatest = _uiState.value.messages.firstOrNull()
                    _uiState.value = _uiState.value.copy(messages = msgs)
                    // Cache into local Room
                    try {
                        msgs.forEach { localRepo.saveMessage(it) }
                    } catch (e: Exception) {
                        android.util.Log.e("CareViewModel", "Error caching messages", e)
                    }

                    // Check for incoming voice note from the other party to show floating player
                    val newLatest = msgs.firstOrNull()
                    if (newLatest != null && newLatest.id != prevLatest?.id && newLatest.hasAudio) {
                        _uiState.value = _uiState.value.copy(activeFloatingVoiceMessage = newLatest)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("CareViewModel", "Error in observeMessages", e)
            }
        }

        // 2. Observe medicines
        observeMedicinesJob?.cancel()
        observeMedicinesJob = viewModelScope.launch {
            try {
                deviceRepo.observeMedicines(devId).collectLatest { meds ->
                    _uiState.value = _uiState.value.copy(medicines = meds)
                }
            } catch (e: Exception) {
                android.util.Log.e("CareViewModel", "Error in getMedicines", e)
            }
        }

        // 3. Observe event logs in real-time from Cloud Firestore
        observeLogsJob?.cancel()
        observeLogsJob = viewModelScope.launch {
            try {
                deviceRepo.observeLogs(devId).collectLatest { cloudLogs ->
                    // Cache to local Room and update UI
                    try {
                        cloudLogs.forEach { localRepo.logEvent(it) }
                    } catch (e: Exception) {
                        android.util.Log.e("CareViewModel", "Error caching logs", e)
                    }
                    _uiState.value = _uiState.value.copy(logs = cloudLogs)
                }
            } catch (e: Exception) {
                android.util.Log.e("CareViewModel", "Error in observeLogs", e)
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        userPrefs.setLanguage(language)
        com.example.i18n.AppLocale.apply(getApplication(), language)
        // Push alerts are written by the server in the language saved with the token.
        _uiState.value.session.takeIf { it.isAuthenticated }?.let { registerPushToken(it.userId) }
    }

    fun selectRole(role: AppRole) {
        userPrefs.setRole(role)
    }

    fun resetRole() {
        MonitoringService.stop(getApplication())
        userPrefs.clearRole()
        userPrefs.setTargetPaired(false)
        _uiState.value = _uiState.value.copy(currentRole = null, isTargetPaired = false)
    }

    fun setMonitorTab(tab: Int) {
        _uiState.value = _uiState.value.copy(activeMonitorTab = tab)
    }

    fun selectMonitorDevice(deviceId: String) {
        if (deviceId.isBlank()) return
        userPrefs.setLastSelectedMonitorDeviceId(deviceId)
        if (_uiState.value.selectedMonitorDeviceId == deviceId && observeMessagesJob?.isActive == true) {
            return
        }
        _uiState.value = _uiState.value.copy(selectedMonitorDeviceId = deviceId)
        startObservingDeviceData(deviceId)
        observeTeamJob?.cancel()
        observeTeamJob = viewModelScope.launch {
            deviceRepo.observeTeam(deviceId).collectLatest { team ->
                _uiState.value = _uiState.value.copy(careTeam = team)
            }
        }
    }

    // --- Caregiver Real Authentication (Email & Google) with Auto-Login ---

    fun signIn(email: String, pass: String) {
        if (email.isBlank() || pass.isBlank()) {
            _uiState.value = _uiState.value.copy(authErrorMessage = str(R.string.enter_email_password))
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAuthLoading = true, authErrorMessage = null)
            val result = authRepo.signIn(email, pass)
            result.onSuccess { session ->
                userPrefs.saveAuthSession(session)
                userPrefs.setRole(AppRole.MONITOR)
                _uiState.value = _uiState.value.copy(
                    isAuthLoading = false,
                    authErrorMessage = null,
                    session = session,
                    currentRole = AppRole.MONITOR
                )
                startObservingMonitoredDevices(session.userId)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isAuthLoading = false,
                    authErrorMessage = err.localizedMessage ?: str(R.string.sign_in_failed)
                )
            }
        }
    }

    fun signUp(email: String, pass: String, confirmPass: String) {
        if (email.isBlank() || pass.isBlank()) {
            _uiState.value = _uiState.value.copy(authErrorMessage = str(R.string.fill_all_fields))
            return
        }
        if (pass != confirmPass) {
            _uiState.value = _uiState.value.copy(authErrorMessage = str(R.string.passwords_mismatch))
            return
        }
        if (pass.length < 6) {
            _uiState.value = _uiState.value.copy(authErrorMessage = str(R.string.password_too_short))
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAuthLoading = true, authErrorMessage = null)
            val result = authRepo.signUp(email, pass)
            result.onSuccess { session ->
                userPrefs.saveAuthSession(session)
                userPrefs.setRole(AppRole.MONITOR)
                _uiState.value = _uiState.value.copy(
                    isAuthLoading = false,
                    authErrorMessage = null,
                    session = session,
                    currentRole = AppRole.MONITOR
                )
                startObservingMonitoredDevices(session.userId)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isAuthLoading = false,
                    authErrorMessage = err.localizedMessage ?: str(R.string.sign_up_failed)
                )
            }
        }
    }

    fun signInWithGoogle(context: Context) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAuthLoading = true, authErrorMessage = null)
            val result = authRepo.signInWithGoogle(context)
            result.onSuccess { session ->
                userPrefs.saveAuthSession(session)
                userPrefs.setRole(AppRole.MONITOR)
                _uiState.value = _uiState.value.copy(
                    isAuthLoading = false,
                    authErrorMessage = null,
                    session = session,
                    currentRole = AppRole.MONITOR
                )
                startObservingMonitoredDevices(session.userId)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isAuthLoading = false,
                    authErrorMessage = err.localizedMessage ?: str(R.string.google_sign_in_failed)
                )
            }
        }
    }

    fun signOut() {
        authRepo.signOut()
        userPrefs.clearAuthSession()
        userPrefs.clearRole()
        _uiState.value = _uiState.value.copy(
            session = UserSession(isAuthenticated = false),
            monitoredDevices = emptyList(),
            currentRole = null
        )
    }

    // --- Target Device Actions & Sensor Monitoring ---

    /** The person using the target phone agrees to monitoring on this phone. */
    fun grantMonitoringConsent() {
        userPrefs.setMonitoringConsent(true)
        _uiState.value = _uiState.value.copy(needsMonitoringConsent = false)
        if (_uiState.value.currentRole == AppRole.TARGET) initTargetDevice()
    }

    fun declineMonitoringConsent() {
        userPrefs.setMonitoringConsent(false)
        resetRole()
    }

    // --- Target-phone settings (the person on the target phone controls these) ---

    fun isLocationSharingEnabled(): Boolean = userPrefs.isLocationSharingEnabled()

    fun setLocationSharing(enabled: Boolean) {
        userPrefs.setLocationSharingEnabled(enabled)
        val devId = userPrefs.targetDeviceId.value
        viewModelScope.launch {
            if (!enabled) deviceRepo.updateTargetFields(devId, mapOf("latitude" to 0.0, "longitude" to 0.0))
        }
        // Restart the service so the sensors pick up the change.
        MonitoringService.stop(getApplication())
        MonitoringService.start(getApplication())
    }

    fun setSoundThreshold(db: Int) = updateOwnDevice(mapOf("soundThresholdDb" to db.coerceIn(40, 95)))

    fun setQuietHours(start: Int, end: Int) = updateOwnDevice(mapOf("quietHoursStart" to start, "quietHoursEnd" to end))

    fun setHomeAtCurrentLocation(radiusM: Int) {
        val dev = _uiState.value.targetDevice ?: return
        if (dev.latitude == 0.0 && dev.longitude == 0.0) {
            _uiState.value = _uiState.value.copy(targetErrorMessage = str(R.string.no_location_yet))
            return
        }
        updateOwnDevice(
            mapOf(
                "geofenceLat" to dev.latitude, "geofenceLng" to dev.longitude,
                "geofenceRadiusM" to radiusM, "isOutsideGeofence" to false
            )
        )
    }

    fun clearGeofence() = updateOwnDevice(mapOf("geofenceRadiusM" to 0, "isOutsideGeofence" to false))

    fun setMonitoringPaused(paused: Boolean) {
        updateOwnDevice(mapOf("isMonitoringActive" to !paused))
        if (paused) MonitoringService.stop(getApplication()) else initTargetDevice()
    }

    private fun updateOwnDevice(fields: Map<String, Any?>) {
        val devId = userPrefs.targetDeviceId.value
        if (devId.isBlank()) return
        viewModelScope.launch { deviceRepo.updateTargetFields(devId, fields) }
    }

    fun approvePairRequest(request: PairRequest) {
        val devId = userPrefs.targetDeviceId.value
        viewModelScope.launch {
            deviceRepo.approvePairRequest(devId, request).onFailure { err ->
                _uiState.value = _uiState.value.copy(targetErrorMessage = str(R.string.approve_failed, err.localizedMessage.orEmpty()))
            }
        }
    }

    fun rejectPairRequest(request: PairRequest) {
        val devId = userPrefs.targetDeviceId.value
        viewModelScope.launch { deviceRepo.rejectPairRequest(devId, request) }
    }

    fun initTargetDevice() {
        val mode = userPrefs.currentMode.value
        if (!userPrefs.hasMonitoringConsent()) {
            _uiState.value = _uiState.value.copy(needsMonitoringConsent = true)
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isTargetLoading = true, targetErrorMessage = null)
            val identity = authRepo.ensureDeviceIdentity()
            val deviceId = identity.getOrElse { err ->
                _uiState.value = _uiState.value.copy(
                    isTargetLoading = false,
                    targetErrorMessage = err.localizedMessage ?: str(R.string.device_identity_failed)
                )
                return@launch
            }
            if (deviceId != userPrefs.targetDeviceId.value) {
                // New identity: pairings made with the old local id no longer apply.
                userPrefs.setTargetPaired(false)
                _uiState.value = _uiState.value.copy(isTargetPaired = false)
            }
            userPrefs.setTargetDeviceId(deviceId)
            _uiState.value = _uiState.value.copy(targetDeviceId = deviceId)
            startObservingDeviceData(deviceId)

            observePairRequestsJob?.cancel()
            observePairRequestsJob = launch {
                deviceRepo.observePairRequests(deviceId).collectLatest { requests ->
                    _uiState.value = _uiState.value.copy(pendingPairRequests = requests)
                }
            }

            val result = deviceRepo.registerTargetDevice(deviceId, mode)

            result.onSuccess { dev ->
                val isPaired = dev.pairedMonitorIds.isNotEmpty() || userPrefs.isTargetPaired()
                if (isPaired) {
                    userPrefs.setTargetPaired(true)
                }
                _uiState.value = _uiState.value.copy(
                    targetDevice = dev,
                    isTargetPaired = isPaired,
                    isTargetLoading = false,
                    targetErrorMessage = null
                )
                startTargetCountdown(dev.pairingCodeExpiresAt)
                // Sensors run in a foreground service so monitoring continues with the screen off.
                MonitoringService.start(getApplication())
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isTargetLoading = false,
                    targetErrorMessage = err.localizedMessage ?: str(R.string.target_register_failed)
                )
            }

            observeTargetJob?.cancel()
            observeTargetJob = launch {
                deviceRepo.observeTargetDevice(deviceId).collectLatest { updated ->
                    if (updated != null) {
                        val isPaired = updated.pairedMonitorIds.isNotEmpty() || userPrefs.isTargetPaired()
                        if (isPaired) {
                            userPrefs.setTargetPaired(true)
                        }
                        _uiState.value = _uiState.value.copy(
                            targetDevice = updated,
                            isTargetPaired = isPaired
                        )

                        // Photo request from a caregiver (recent and not yet answered)
                        if (updated.snapshotRequestAt > handledSnapshotRequest &&
                            System.currentTimeMillis() - updated.snapshotRequestAt < 5 * 60 * 1000L &&
                            _uiState.value.pendingSnapshotRequest != updated.snapshotRequestAt
                        ) {
                            _uiState.value = _uiState.value.copy(pendingSnapshotRequest = updated.snapshotRequestAt)
                        }

                        // Check for incoming Live Intercom audio from Caregiver
                        val sender = updated.liveIntercomSender
                        val ts = updated.liveIntercomTimestamp
                        val hasClip = !updated.liveIntercomAudio.isNullOrBlank() || !updated.liveIntercomUrl.isNullOrBlank()
                        if (hasClip && sender == "CAREGIVER" && ts > lastPlayedIntercomTimestamp) {
                            lastPlayedIntercomTimestamp = ts
                            audioManager.playAudio(updated.liveIntercomAudio, updated.liveIntercomUrl)
                        }
                    }
                }
            }
        }
    }

    fun regenerateTargetCode() {
        initTargetDevice()
    }

    fun setTargetModeLocally(mode: CareMode) {
        userPrefs.setCareMode(mode)
        val devId = userPrefs.targetDeviceId.value
        viewModelScope.launch {
            deviceRepo.switchCareMode(devId, mode)
        }
    }

    private fun startTargetCountdown(expiresAt: Long) {
        targetCountdownJob?.cancel()
        targetCountdownJob = viewModelScope.launch {
            while (true) {
                val remainingMs = expiresAt - System.currentTimeMillis()
                val seconds = (remainingMs / 1000L).coerceAtLeast(0L).toInt()
                _uiState.value = _uiState.value.copy(targetCodeSecondsRemaining = seconds)
                if (seconds <= 0) break
                delay(1000L)
            }
        }
    }

    // --- Quick Requests & Patient Communication ---

    fun sendQuickRequest(request: QuickRequestType) {
        val devId = userPrefs.targetDeviceId.value
        viewModelScope.launch {
            audioManager.speakAloud(request.spokenPhrase)

            val activeReq = CareActiveRequest(
                type = request.name,
                title = request.title,
                emoji = request.iconEmoji,
                details = request.spokenPhrase,
                timestamp = System.currentTimeMillis(),
                isResolved = false
            )
            deviceRepo.publishActiveRequest(devId, activeReq)

            val msg = CareMessage(
                id = "req_${System.currentTimeMillis()}",
                deviceId = devId,
                senderId = devId,
                senderName = _uiState.value.targetDevice?.name ?: str(R.string.patient_device),
                senderRole = "PATIENT",
                text = str(R.string.request_message, request.iconEmoji, request.title),
                timestamp = System.currentTimeMillis()
            )
            deviceRepo.sendMessage(msg)
            localRepo.saveMessage(msg)

            val log = CareLogEntry(
                id = "log_${System.currentTimeMillis()}",
                deviceId = devId,
                eventType = "REQUEST",
                title = str(R.string.help_request, request.title),
                details = request.spokenPhrase,
                timestamp = System.currentTimeMillis()
            )
            localRepo.logEvent(log)
        }
    }

    fun resolveActiveRequest(deviceId: String) {
        viewModelScope.launch {
            deviceRepo.resolveActiveRequest(deviceId)
        }
    }

    // --- Live Walkie-Talkie / Intercom (تحدث مباشر بين الطرفين) ---

    fun startLiveIntercom(senderRole: String) {
        val result = audioManager.startVoiceRecording()
        if (result.isSuccess) {
            _uiState.value = _uiState.value.copy(isLiveIntercomActive = true)
        }
    }

    fun stopLiveIntercom(senderRole: String) {
        val result = audioManager.stopVoiceRecording()
        _uiState.value = _uiState.value.copy(isLiveIntercomActive = false)

        result.onSuccess { (base64, durationSecs) ->
            val devId = if (senderRole == "PATIENT") {
                userPrefs.targetDeviceId.value
            } else {
                _uiState.value.selectedMonitorDeviceId.ifBlank {
                    _uiState.value.monitoredDevices.firstOrNull()?.deviceId ?: ""
                }
            }

            viewModelScope.launch {
                deviceRepo.sendLiveIntercomAudio(devId, senderRole, base64)

                val msg = CareMessage(
                    id = "intercom_${System.currentTimeMillis()}",
                    deviceId = devId,
                    senderId = _uiState.value.session.userId.ifBlank { devId },
                    senderName = if (senderRole == "PATIENT") str(R.string.patient_live) else str(R.string.caregiver_live),
                    senderRole = senderRole,
                    text = str(R.string.live_voice_message, durationSecs),
                    audioBase64 = base64,
                    audioDurationSeconds = durationSecs,
                    isAutoPlay = false,
                    timestamp = System.currentTimeMillis()
                )
                deviceRepo.sendMessage(msg)
                localRepo.saveMessage(msg)
            }
        }
    }

    // --- Voice Recording & Messages (زر التحدث السريع) ---

    fun startVoiceRecording() {
        val result = audioManager.startVoiceRecording()
        if (result.isSuccess) {
            _uiState.value = _uiState.value.copy(isRecordingVoice = true, voiceRecordingSeconds = 0)
            voiceTimerJob?.cancel()
            voiceTimerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    _uiState.value = _uiState.value.copy(voiceRecordingSeconds = _uiState.value.voiceRecordingSeconds + 1)
                }
            }
        }
    }

    fun stopAndSendVoiceRecording(senderRole: String = "PATIENT", isAutoPlay: Boolean = false) {
        voiceTimerJob?.cancel()
        val result = audioManager.stopVoiceRecording()
        _uiState.value = _uiState.value.copy(isRecordingVoice = false, voiceRecordingSeconds = 0)

        result.onSuccess { (base64, durationSecs) ->
            val devId = if (senderRole == "PATIENT") {
                userPrefs.targetDeviceId.value
            } else {
                _uiState.value.selectedMonitorDeviceId.ifBlank {
                    _uiState.value.monitoredDevices.firstOrNull()?.deviceId ?: ""
                }
            }

            viewModelScope.launch {
                val msg = CareMessage(
                    id = "voice_${System.currentTimeMillis()}",
                    deviceId = devId,
                    senderId = _uiState.value.session.userId.ifBlank { devId },
                    senderName = if (senderRole == "PATIENT") str(R.string.patient_or_child) else (_uiState.value.session.email.ifBlank { str(R.string.the_caregiver) }),
                    senderRole = senderRole,
                    text = str(R.string.voice_message_secs, durationSecs),
                    audioBase64 = base64,
                    audioDurationSeconds = durationSecs,
                    isAutoPlay = false,
                    timestamp = System.currentTimeMillis()
                )
                deviceRepo.sendMessage(msg)
                localRepo.saveMessage(msg)

                // Show floating voice player widget
                _uiState.value = _uiState.value.copy(activeFloatingVoiceMessage = msg)

                val log = CareLogEntry(
                    id = "log_${System.currentTimeMillis()}",
                    deviceId = devId,
                    eventType = "VOICE",
                    title = str(R.string.new_voice_message),
                    details = str(R.string.recording_length, durationSecs),
                    timestamp = System.currentTimeMillis()
                )
                deviceRepo.publishLogEntry(log)
                localRepo.logEvent(log)
            }
        }
    }

    fun sendTextMessage(text: String, senderRole: String) {
        if (text.isBlank()) return
        val devId = if (senderRole == "PATIENT") {
            userPrefs.targetDeviceId.value
        } else {
            _uiState.value.selectedMonitorDeviceId.ifBlank {
                _uiState.value.monitoredDevices.firstOrNull()?.deviceId ?: return
            }
        }

        viewModelScope.launch {
            val msg = CareMessage(
                id = "msg_${System.currentTimeMillis()}",
                deviceId = devId,
                senderId = if (senderRole == "PATIENT") devId else _uiState.value.session.userId,
                senderName = if (senderRole == "PATIENT") str(R.string.patient_or_child) else (_uiState.value.session.email.ifBlank { str(R.string.the_caregiver) }),
                senderRole = senderRole,
                text = text,
                isAutoPlay = false,
                timestamp = System.currentTimeMillis()
            )
            deviceRepo.sendMessage(msg)
            localRepo.saveMessage(msg)
        }
    }

    fun sendImageMessage(base64Image: String, caption: String, senderRole: String) {
        if (base64Image.isBlank()) return
        val devId = if (senderRole == "PATIENT") {
            userPrefs.targetDeviceId.value
        } else {
            _uiState.value.selectedMonitorDeviceId.ifBlank {
                _uiState.value.monitoredDevices.firstOrNull()?.deviceId ?: return
            }
        }

        viewModelScope.launch {
            val msg = CareMessage(
                id = "img_${System.currentTimeMillis()}",
                deviceId = devId,
                senderId = if (senderRole == "PATIENT") devId else _uiState.value.session.userId,
                senderName = if (senderRole == "PATIENT") str(R.string.patient_or_child) else (_uiState.value.session.email.ifBlank { str(R.string.the_caregiver) }),
                senderRole = senderRole,
                text = caption.ifBlank { str(R.string.shared_photo) },
                imageBase64 = base64Image,
                isAutoPlay = false,
                timestamp = System.currentTimeMillis()
            )
            deviceRepo.sendMessage(msg)
            localRepo.saveMessage(msg)

            val log = CareLogEntry(
                id = "log_${System.currentTimeMillis()}",
                deviceId = devId,
                eventType = "IMAGE",
                title = str(R.string.photo_shared_in_chat),
                details = caption.ifBlank { str(R.string.new_photo_sent) },
                timestamp = System.currentTimeMillis()
            )
            deviceRepo.publishLogEntry(log)
            localRepo.logEvent(log)
        }
    }

    fun playMessageAudio(message: CareMessage) {
        if (!message.hasAudio) return
        _uiState.value = _uiState.value.copy(
            isPlayingVoice = true,
            activeFloatingVoiceMessage = message
        )
        audioManager.playAudio(message.audioBase64, message.audioUrl) {
            _uiState.value = _uiState.value.copy(isPlayingVoice = false)
        }
    }

    fun stopPlayingAudio() {
        audioManager.stopPlaying()
        _uiState.value = _uiState.value.copy(isPlayingVoice = false)
    }

    fun dismissFloatingVoiceMessage() {
        audioManager.stopPlaying()
        _uiState.value = _uiState.value.copy(
            isPlayingVoice = false,
            activeFloatingVoiceMessage = null
        )
    }

    fun updatePatientDisplayName(newName: String) {
        if (newName.isBlank()) return
        val devId = _uiState.value.selectedMonitorDeviceId.ifBlank {
            _uiState.value.monitoredDevices.firstOrNull()?.deviceId ?: userPrefs.targetDeviceId.value
        }
        userPrefs.setPatientName(newName)

        viewModelScope.launch {
            deviceRepo.updatePatientDisplayName(devId, newName)
            _uiState.value = _uiState.value.copy(
                showEditNameDialog = false,
                targetDevice = _uiState.value.targetDevice?.copy(patientDisplayName = newName)
            )
        }
    }

    fun showEditNameDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showEditNameDialog = show)
    }

    fun sendReminderCard(title: String, message: String, emoji: String) {
        if (title.isBlank()) return
        val devId = _uiState.value.selectedMonitorDeviceId.ifBlank {
            _uiState.value.monitoredDevices.firstOrNull()?.deviceId ?: return
        }

        viewModelScope.launch {
            val card = CareReminderCard(
                id = "rem_${System.currentTimeMillis()}",
                title = title,
                message = message,
                emoji = emoji,
                timestamp = System.currentTimeMillis()
            )
            deviceRepo.sendReminderCard(devId, card)
            _uiState.value = _uiState.value.copy(showSendReminderDialog = false)

            // Also post to WhatsApp chat
            val chatMsg = CareMessage(
                id = "rem_msg_${System.currentTimeMillis()}",
                deviceId = devId,
                senderId = _uiState.value.session.userId,
                senderName = str(R.string.caregiver_reminder_sender),
                senderRole = "CAREGIVER",
                text = str(R.string.reminder_card_message, emoji, title, message),
                timestamp = System.currentTimeMillis()
            )
            deviceRepo.sendMessage(chatMsg)
            localRepo.saveMessage(chatMsg)
        }
    }

    fun dismissReminderCard(deviceId: String) {
        viewModelScope.launch {
            deviceRepo.dismissReminderCard(deviceId)
        }
    }

    fun showSendReminderDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showSendReminderDialog = show)
    }

    // --- Medicines & Routine Scheduling ---

    fun showAddMedicineDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showAddMedicineDialog = show)
    }

    fun addMedicineSchedule(name: String, dosage: String, hour: Int, minute: Int, isAutoSpeech: Boolean) {
        if (name.isBlank()) return
        val devId = _uiState.value.selectedMonitorDeviceId.ifBlank {
            _uiState.value.monitoredDevices.firstOrNull()?.deviceId ?: userPrefs.targetDeviceId.value
        }

        viewModelScope.launch {
            val med = MedicineSchedule(
                deviceId = devId,
                name = name,
                dosage = dosage,
                timeHour = hour,
                timeMinute = minute,
                isAutoSpeech = isAutoSpeech
            )
            val saved = deviceRepo.saveMedicine(med)
            _uiState.value = _uiState.value.copy(
                showAddMedicineDialog = false,
                infoMessage = if (saved.isFailure) str(R.string.medicine_save_failed, saved.exceptionOrNull()?.localizedMessage.orEmpty()) else null
            )

            val log = CareLogEntry(
                id = "log_${System.currentTimeMillis()}",
                deviceId = devId,
                eventType = "MEDICINE",
                title = str(R.string.medicine_added_log, name),
                details = str(R.string.dose_at_hour, dosage, med.formattedTime),
                timestamp = System.currentTimeMillis()
            )
            localRepo.logEvent(log)
        }
    }

    fun acknowledgeMedicine(medicine: MedicineSchedule) {
        viewModelScope.launch {
            deviceRepo.markMedicineTaken(medicine.deviceId.ifBlank { userPrefs.targetDeviceId.value }, medicine.id)
            audioManager.speakAloud(str(R.string.thanks_medicine_taken, medicine.name))
            deviceRepo.notifyCompletion(medicine.deviceId, str(R.string.took_medicine, medicine.name))
        }
    }

    fun dismissCompletionAlert(deviceId: String) {
        viewModelScope.launch {
            deviceRepo.clearCompletionAlert(deviceId)
        }
    }

    // --- Care Team & Role Delegation ---

    fun showAddMemberDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showAddMemberDialog = show)
    }

    /**
     * Assigns a role and access duration to a caregiver who already paired with the
     * selected device (invite: share the pairing code shown on the target phone).
     */
    fun addCareTeamMember(email: String, role: CaregiverRole, durationHours: Int) {
        if (email.isBlank()) return
        val devId = _uiState.value.selectedMonitorDeviceId
        val device = _uiState.value.monitoredDevices.firstOrNull { it.deviceId == devId } ?: return
        val myUid = _uiState.value.session.userId
        if (device.ownerUserId != myUid) {
            _uiState.value = _uiState.value.copy(
                showAddMemberDialog = false,
                infoMessage = str(R.string.owner_only_team)
            )
            return
        }
        val memberUid = device.memberEmails.entries
            .firstOrNull { it.value.equals(email.trim(), ignoreCase = true) }?.key
        if (memberUid == null) {
            _uiState.value = _uiState.value.copy(
                showAddMemberDialog = false,
                infoMessage = str(R.string.member_must_pair_first, email.trim())
            )
            return
        }
        val expiresAt = if (durationHours > 0) System.currentTimeMillis() + (durationHours * 3600 * 1000L) else 0L
        val member = CaregiverMember(
            userId = memberUid,
            email = email.trim(),
            role = role,
            durationHours = durationHours,
            expiresAt = expiresAt,
            canEditMedicine = role != CaregiverRole.VISITOR,
            canTakeSnapshot = role != CaregiverRole.VISITOR,
            canChangeSettings = role == CaregiverRole.OWNER || role == CaregiverRole.NURSE
        )
        viewModelScope.launch {
            val res = deviceRepo.saveTeamMember(devId, member)
            _uiState.value = _uiState.value.copy(
                showAddMemberDialog = false,
                infoMessage = if (res.isSuccess) str(R.string.member_role_saved, member.email) else str(R.string.member_save_failed, res.exceptionOrNull()?.localizedMessage.orEmpty())
            )
        }
    }

    fun removeCareTeamMember(userId: String) {
        val devId = _uiState.value.selectedMonitorDeviceId
        if (devId.isBlank()) return
        viewModelScope.launch { deviceRepo.removeTeamMember(devId, userId) }
    }

    fun dismissInfoMessage() {
        _uiState.value = _uiState.value.copy(infoMessage = null)
    }

    // --- Voice Command Toggle ---

    fun toggleVoiceCommand() {
        val newState = !_uiState.value.isVoiceCommandActive
        _uiState.value = _uiState.value.copy(isVoiceCommandActive = newState)
        if (newState) {
            speechHelper?.startListening()
            audioManager.speakAloud(str(R.string.voice_commands_on))
        } else {
            speechHelper?.stopListening()
        }
    }

    // --- Monitor Actions ---


    /**
     * Applies derived state to the devices: offline when no heartbeat for 2 minutes,
     * and the alert banner (fall, SOS, missed medicine, offline, low battery, loud sound).
     */
    private fun publishMonitoredDevices() {
        val now = System.currentTimeMillis()
        val list = rawMonitoredDevices.map { it.copy(isOnline = !it.isStale(now)) }
        val fall = list.firstOrNull { it.isFallDetected }
        val sos = list.firstOrNull { it.activeRequest?.type == "SOS" && it.activeRequest?.isResolved == false }
        val missed = list.firstOrNull {
            !it.missedMedicineAlert.isNullOrBlank() && now - it.missedMedicineAt < 6 * 3600 * 1000L
        }
        val offline = list.firstOrNull { !it.isOnline && it.isMonitoringActive }
        val lowBattery = list.firstOrNull { it.isOnline && !it.isCharging && it.batteryLevel < CareDevice.LOW_BATTERY_PCT }
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val outside = list.firstOrNull { it.isOutsideGeofence }
        val loud = list.firstOrNull { it.isOnline && it.currentDb > it.soundThresholdDb && !it.isQuietHour(hour) }
        val crying = list.firstOrNull { it.isOnline && it.isCrying && !it.isQuietHour(hour) }
        val alertText = when {
            fall != null -> str(R.string.banner_fall, fall.effectiveDisplayName)
            sos != null -> str(R.string.banner_sos, sos.effectiveDisplayName)
            missed != null -> str(R.string.banner_missed, missed.missedMedicineAlert.orEmpty())
            outside != null -> str(R.string.banner_outside, outside.effectiveDisplayName)
            offline != null -> str(R.string.banner_offline, offline.effectiveDisplayName)
            lowBattery != null -> str(R.string.banner_low_battery, lowBattery.effectiveDisplayName, lowBattery.batteryLevel)
            crying != null -> str(R.string.banner_crying, crying.effectiveDisplayName)
            loud != null -> str(R.string.banner_loud, loud.currentDb, loud.effectiveDisplayName)
            else -> null
        }
        _uiState.value = _uiState.value.copy(monitoredDevices = list, activeAlertText = alertText)
    }

    private fun startObservingMonitoredDevices(monitorId: String) {
        registerPushToken(monitorId)
        stalenessTickerJob?.cancel()
        stalenessTickerJob = viewModelScope.launch {
            while (true) {
                delay(30_000L)
                if (rawMonitoredDevices.isNotEmpty()) publishMonitoredDevices()
            }
        }
        observeDevicesJob?.cancel()
        observeDevicesJob = viewModelScope.launch {
            deviceRepo.observeMonitoredDevices(monitorId).collectLatest { list ->

                // As owner, remove caregivers whose access duration has passed.
                list.filter { it.ownerUserId == monitorId }.forEach { dev ->
                    launch { deviceRepo.removeExpiredMembers(dev) }
                }

                val selected = _uiState.value.selectedMonitorDeviceId
                if (list.isNotEmpty() && list.none { it.deviceId == selected }) {
                    selectMonitorDevice(list.first().deviceId)
                } else if (selected.isNotBlank() && observeMessagesJob?.isActive != true) {
                    selectMonitorDevice(selected)
                }

                rawMonitoredDevices = list
                publishMonitoredDevices()

                // Check for live intercom audio from Patient
                val livePatientDev = list.firstOrNull {
                    (!it.liveIntercomAudio.isNullOrBlank() || !it.liveIntercomUrl.isNullOrBlank()) &&
                        it.liveIntercomSender == "PATIENT" && it.liveIntercomTimestamp > lastPlayedIntercomTimestamp
                }
                if (livePatientDev != null) {
                    lastPlayedIntercomTimestamp = livePatientDev.liveIntercomTimestamp
                    audioManager.playAudio(livePatientDev.liveIntercomAudio, livePatientDev.liveIntercomUrl)
                }
            }
        }
    }

    /** Saves this phone's FCM token so the caregiver gets alerts while the app is closed. */
    private fun registerPushToken(userId: String) {
        if (userId.isBlank()) return
        viewModelScope.launch {
            try {
                val token = com.google.firebase.messaging.FirebaseMessaging.getInstance().token.await()
                deviceRepo.saveMessagingToken(userId, token)
            } catch (e: Exception) {
                android.util.Log.w("CareViewModel", "FCM token unavailable: ${e.message}")
            }
        }
    }

    // --- AI summary, PDF report, photo requests ---

    private fun selectedDevice(): CareDevice? =
        _uiState.value.monitoredDevices.firstOrNull { it.deviceId == _uiState.value.selectedMonitorDeviceId }

    fun generateDailySummary() {
        val dev = selectedDevice() ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSummaryLoading = true)
            val res = com.example.ai.DailySummaryGenerator.generate(dev, _uiState.value.logs, _uiState.value.medicines)
            _uiState.value = _uiState.value.copy(
                isSummaryLoading = false,
                dailySummary = res.getOrElse { it.localizedMessage ?: str(R.string.summary_failed) }
            )
        }
    }

    fun dismissDailySummary() {
        _uiState.value = _uiState.value.copy(dailySummary = null)
    }

    fun exportReport(context: Context) {
        val dev = selectedDevice() ?: return
        viewModelScope.launch {
            try {
                val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.example.report.CareReportPdf.build(getApplication(), dev, _uiState.value.logs, _uiState.value.medicines)
                }
                com.example.report.CareReportPdf.share(context, file)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(infoMessage = str(R.string.report_failed, e.localizedMessage.orEmpty()))
            }
        }
    }

    /** Caregiver asks the target phone for a photo; the person there must approve it. */
    fun requestSnapshot() {
        val dev = selectedDevice() ?: return
        viewModelScope.launch {
            val res = deviceRepo.updateTargetFields(
                dev.deviceId,
                mapOf("snapshotRequestAt" to System.currentTimeMillis(), "snapshotRequestedBy" to _uiState.value.session.email)
            )
            _uiState.value = _uiState.value.copy(
                infoMessage = if (res.isSuccess) str(R.string.snapshot_requested)
                else str(R.string.no_snapshot_permission)
            )
        }
    }

    /** Target: the person approved; takes one photo and uploads it. */
    fun approveSnapshot(owner: androidx.lifecycle.LifecycleOwner) {
        val devId = userPrefs.targetDeviceId.value
        val requestAt = _uiState.value.pendingSnapshotRequest
        _uiState.value = _uiState.value.copy(pendingSnapshotRequest = 0L, isCapturingSnapshot = true)
        handledSnapshotRequest = requestAt
        viewModelScope.launch {
            try {
                val b64 = com.example.camera.SnapshotCapturer.captureBase64Jpeg(getApplication(), owner)
                deviceRepo.uploadSnapshot(devId, b64)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(targetErrorMessage = str(R.string.photo_failed, e.localizedMessage.orEmpty()))
            } finally {
                _uiState.value = _uiState.value.copy(isCapturingSnapshot = false)
            }
        }
    }

    fun declineSnapshot() {
        handledSnapshotRequest = _uiState.value.pendingSnapshotRequest
        _uiState.value = _uiState.value.copy(pendingSnapshotRequest = 0L)
    }


    fun showPairDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(
            showPairDialog = show,
            pairingErrorMessage = null,
            pairingSuccessMessage = null
        )
    }

    fun pairTargetDevice(code: String, nickname: String) {
        val cleanCode = NumberUtils.normalizeDigits(code)
        if (cleanCode.length != 6) {
            _uiState.value = _uiState.value.copy(pairingErrorMessage = str(R.string.code_must_be_6))
            return
        }

        val currentUserId = _uiState.value.session.userId
        if (currentUserId.isBlank()) {
            _uiState.value = _uiState.value.copy(pairingErrorMessage = str(R.string.sign_in_to_pair))
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isPairingLoading = true, pairingErrorMessage = null)
            val result = deviceRepo.pairWithCode(currentUserId, cleanCode, nickname)

            result.onSuccess { targetId ->
                userPrefs.addPairedDeviceId(targetId)
                _uiState.value = _uiState.value.copy(
                    isPairingLoading = false,
                    showPairDialog = false,
                    infoMessage = str(R.string.pair_request_sent),
                    pairingSuccessMessage = str(R.string.pair_request_sent)
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isPairingLoading = false,
                    pairingErrorMessage = err.localizedMessage ?: str(R.string.pair_code_wrong)
                )
            }
        }
    }

    fun switchDeviceCareMode(deviceId: String, newMode: CareMode) {
        viewModelScope.launch {
            deviceRepo.switchCareMode(deviceId, newMode)
        }
    }

    fun unlinkDevice(deviceId: String) {
        val currentUserId = _uiState.value.session.userId
        viewModelScope.launch {
            userPrefs.removePairedDeviceId(deviceId)
            deviceRepo.unlinkDevice(deviceId, currentUserId)
        }
    }

    fun showDeleteConfirmDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showDeleteConfirmDialog = show)
    }

    fun confirmDeleteAllData() {
        val currentUserId = _uiState.value.session.userId
        viewModelScope.launch {
            MonitoringService.stop(getApplication())
            deviceRepo.deleteAllUserData(currentUserId)
            userPrefs.clearAll()
            authRepo.signOut()
            _uiState.value = CareUiState(
                currentRole = null,
                language = AppLanguage.ARABIC,
                session = UserSession(isAuthenticated = false),
                isTargetPaired = false
            )
        }
    }

    fun dismissAlert() {
        _uiState.value = _uiState.value.copy(activeAlertText = null)
    }

    override fun onCleared() {
        super.onCleared()
        audioManager.cleanup()
        speechHelper?.stopListening()
    }
}
