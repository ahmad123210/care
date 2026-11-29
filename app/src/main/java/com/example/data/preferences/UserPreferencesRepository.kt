package com.example.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AppLanguage
import com.example.data.model.AppRole
import com.example.data.model.CareMode
import com.example.data.model.UserSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Handles persistent state for auto-login, device role, pairing persistence,
 * and seamless resumption of patient and caregiver screens.
 */
class UserPreferencesRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("care_monitor_prefs", Context.MODE_PRIVATE)

    private val _roleFlow = MutableStateFlow<AppRole?>(getStoredRole())
    val roleFlow: StateFlow<AppRole?> = _roleFlow.asStateFlow()

    private val _languageFlow = MutableStateFlow(getStoredLanguage())
    val languageFlow: StateFlow<AppLanguage> = _languageFlow.asStateFlow()

    private val _targetDeviceId = MutableStateFlow(getOrCreateDeviceId())
    val targetDeviceId: StateFlow<String> = _targetDeviceId.asStateFlow()

    private val _currentMode = MutableStateFlow(getStoredCareMode())
    val currentMode: StateFlow<CareMode> = _currentMode.asStateFlow()

    private val _isTargetPairedFlow = MutableStateFlow(isTargetPaired())
    val isTargetPairedFlow: StateFlow<Boolean> = _isTargetPairedFlow.asStateFlow()

    fun setRole(role: AppRole) {
        prefs.edit().putString(KEY_ROLE, role.name).apply()
        _roleFlow.value = role
    }

    fun clearRole() {
        prefs.edit().remove(KEY_ROLE).apply()
        _roleFlow.value = null
    }

    fun getStoredRole(): AppRole? {
        val stored = prefs.getString(KEY_ROLE, null) ?: return null
        return try {
            AppRole.valueOf(stored)
        } catch (_: Exception) {
            null
        }
    }

    fun setTargetPaired(paired: Boolean) {
        prefs.edit().putBoolean(KEY_TARGET_IS_PAIRED, paired).apply()
        _isTargetPairedFlow.value = paired
    }

    fun isTargetPaired(): Boolean {
        return prefs.getBoolean(KEY_TARGET_IS_PAIRED, false)
    }

    fun saveAuthSession(session: UserSession) {
        prefs.edit()
            .putString(KEY_AUTH_USER_ID, session.userId)
            .putString(KEY_AUTH_EMAIL, session.email)
            .putString(KEY_AUTH_TOKEN, session.idToken)
            .putBoolean(KEY_AUTH_IS_LOGGED_IN, session.isAuthenticated)
            .apply()
    }

    fun getStoredAuthSession(): UserSession {
        val isLoggedIn = prefs.getBoolean(KEY_AUTH_IS_LOGGED_IN, false)
        val uid = prefs.getString(KEY_AUTH_USER_ID, "") ?: ""
        val email = prefs.getString(KEY_AUTH_EMAIL, "") ?: ""
        val token = prefs.getString(KEY_AUTH_TOKEN, "") ?: ""
        return UserSession(
            userId = uid,
            email = email,
            idToken = token,
            isAuthenticated = isLoggedIn && uid.isNotBlank()
        )
    }

    fun clearAuthSession() {
        prefs.edit()
            .remove(KEY_AUTH_USER_ID)
            .remove(KEY_AUTH_EMAIL)
            .remove(KEY_AUTH_TOKEN)
            .remove(KEY_AUTH_IS_LOGGED_IN)
            .apply()
    }

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
        _languageFlow.value = language
    }

    private fun getStoredLanguage(): AppLanguage {
        val code = prefs.getString(KEY_LANGUAGE, AppLanguage.ARABIC.code)
        return if (code == AppLanguage.ENGLISH.code) AppLanguage.ENGLISH else AppLanguage.ARABIC
    }

    fun setCareMode(mode: CareMode) {
        prefs.edit().putString(KEY_CARE_MODE, mode.name).apply()
        _currentMode.value = mode
    }

    private fun getStoredCareMode(): CareMode {
        val modeStr = prefs.getString(KEY_CARE_MODE, CareMode.CHILD.name)
        return try {
            CareMode.valueOf(modeStr ?: CareMode.CHILD.name)
        } catch (_: Exception) {
            CareMode.CHILD
        }
    }

    /** The target's device id is its Firebase Auth (anonymous) uid. */
    fun setTargetDeviceId(id: String) {
        if (id.isBlank() || id == _targetDeviceId.value) return
        prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        _targetDeviceId.value = id
    }

    /** Whether the person using the target phone agreed to monitoring on this phone. */
    fun hasMonitoringConsent(): Boolean = prefs.getBoolean(KEY_MONITORING_CONSENT, false)

    fun setMonitoringConsent(granted: Boolean) {
        prefs.edit().putBoolean(KEY_MONITORING_CONSENT, granted).apply()
    }

    /** Whether the target phone shares its location with caregivers. */
    /** Child mode: caregivers can listen live without someone answering. Off by default. */
    fun isLiveAutoAnswerEnabled(): Boolean = prefs.getBoolean(KEY_LIVE_AUTO_ANSWER, false)

    fun setLiveAutoAnswerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LIVE_AUTO_ANSWER, enabled).apply()
    }

    /** Off until the person on the target phone turns it on and grants Health Connect access. */
    fun isHealthSharingEnabled(): Boolean = prefs.getBoolean(KEY_SHARE_HEALTH, false)

    fun setHealthSharingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHARE_HEALTH, enabled).apply()
    }

    fun isLocationSharingEnabled(): Boolean = prefs.getBoolean(KEY_SHARE_LOCATION, true)

    fun setLocationSharingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHARE_LOCATION, enabled).apply()
    }

    private fun getOrCreateDeviceId(): String {
        var id = prefs.getString(KEY_DEVICE_ID, null)
        if (id == null) {
            id = "tgt_" + UUID.randomUUID().toString().take(8)
            prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        }
        return id
    }

    fun getOrCreateCaregiverId(): String {
        var id = prefs.getString(KEY_CAREGIVER_ID, null)
        if (id == null) {
            id = "cg_" + UUID.randomUUID().toString().take(8)
            prefs.edit().putString(KEY_CAREGIVER_ID, id).apply()
        }
        return id
    }

    fun getPairedDeviceIds(): Set<String> {
        return prefs.getStringSet(KEY_PAIRED_DEVICE_IDS, emptySet()) ?: emptySet()
    }

    fun addPairedDeviceId(deviceId: String) {
        val set = getPairedDeviceIds().toMutableSet()
        set.add(deviceId)
        prefs.edit().putStringSet(KEY_PAIRED_DEVICE_IDS, set).apply()
    }

    fun removePairedDeviceId(deviceId: String) {
        val set = getPairedDeviceIds().toMutableSet()
        set.remove(deviceId)
        prefs.edit().putStringSet(KEY_PAIRED_DEVICE_IDS, set).apply()
    }

    fun getPatientName(): String {
        return prefs.getString(KEY_PATIENT_NAME, "") ?: ""
    }

    fun setPatientName(name: String) {
        prefs.edit().putString(KEY_PATIENT_NAME, name).apply()
    }

    fun getLastSelectedMonitorDeviceId(): String {
        return prefs.getString(KEY_LAST_SELECTED_DEV, "") ?: ""
    }

    fun setLastSelectedMonitorDeviceId(deviceId: String) {
        prefs.edit().putString(KEY_LAST_SELECTED_DEV, deviceId).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        _roleFlow.value = null
        _languageFlow.value = AppLanguage.ARABIC
        _currentMode.value = CareMode.CHILD
        _targetDeviceId.value = getOrCreateDeviceId()
        _isTargetPairedFlow.value = false
    }

    // --- Display: text size and light/dark theme (per phone) ---

    private val _textScaleFlow = MutableStateFlow(prefs.getFloat(KEY_TEXT_SCALE, 1f))
    /** Extra text scale on top of the system font size (1.0, 1.15 or 1.3). */
    val textScaleFlow: StateFlow<Float> = _textScaleFlow.asStateFlow()

    fun setTextScale(scale: Float) {
        val safe = scale.coerceIn(1f, 1.5f)
        prefs.edit().putFloat(KEY_TEXT_SCALE, safe).apply()
        _textScaleFlow.value = safe
    }

    private val _themeModeFlow = MutableStateFlow(
        ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_THEME_MODE, null) } ?: ThemeMode.SYSTEM
    )
    val themeModeFlow: StateFlow<ThemeMode> = _themeModeFlow.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeModeFlow.value = mode
    }

    companion object {
        private const val KEY_TEXT_SCALE = "key_text_scale"
        private const val KEY_THEME_MODE = "key_theme_mode"
        private const val KEY_ROLE = "key_app_role"
        private const val KEY_LANGUAGE = "key_app_language"
        private const val KEY_CARE_MODE = "key_care_mode"
        private const val KEY_DEVICE_ID = "key_device_id"
        private const val KEY_MONITORING_CONSENT = "key_monitoring_consent"
        private const val KEY_SHARE_LOCATION = "key_share_location"
        private const val KEY_SHARE_HEALTH = "key_share_health"
        private const val KEY_LIVE_AUTO_ANSWER = "key_live_auto_answer"
        private const val KEY_CAREGIVER_ID = "key_caregiver_id"
        private const val KEY_PAIRED_DEVICE_IDS = "key_paired_device_ids"
        private const val KEY_TARGET_IS_PAIRED = "key_target_is_paired"
        private const val KEY_AUTH_USER_ID = "key_auth_user_id"
        private const val KEY_AUTH_EMAIL = "key_auth_email"
        private const val KEY_AUTH_TOKEN = "key_auth_token"
        private const val KEY_AUTH_IS_LOGGED_IN = "key_auth_is_logged_in"
        private const val KEY_PATIENT_NAME = "key_patient_name"
        private const val KEY_LAST_SELECTED_DEV = "key_last_selected_dev"
    }
}

/** Light/dark choice; SYSTEM follows the phone setting. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }
