package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.data.model.CareDevice
import com.example.ui.screens.MonitorDashboardScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import androidx.compose.ui.test.onNodeWithTag

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `test viewModel select device and show reminder dialog`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = com.example.ui.viewmodel.CareViewModel(
      app,
      com.example.data.preferences.UserPreferencesRepository(app),
      com.example.data.repository.AuthRepository(),
      com.example.data.repository.DeviceRepository(),
      com.example.data.repository.CareLocalRepository(app),
      com.example.util.AudioMessageManager(app)
    )
    vm.selectMonitorDevice("test_device_id")
    vm.showSendReminderDialog(true)
    assert(vm.uiState.value.showSendReminderDialog)
  }

  @Test
  fun `open reminder card dialog test`() {
    composeTestRule.setContent {
      MonitorDashboardScreen(
        currentLanguage = AppLanguage.ARABIC,
        devices = listOf(CareDevice(deviceId = "dev1", name = "Test")),
        selectedDeviceId = "dev1",
        activeTab = 0,
        messages = emptyList(),
        medicines = emptyList(),
        careTeam = emptyList(),
        logs = emptyList(),
        isRecordingVoice = false,
        isPlayingVoice = false,
        showPairDialog = false,
        isPairingLoading = false,
        pairingErrorMessage = null,
        pairingSuccessMessage = null,
        showDeleteConfirmDialog = false,
        showAddMedicineDialog = false,
        showAddMemberDialog = false,
        showSendReminderDialog = true,
        onTabSelected = {},
        onSelectDevice = {},
        onLanguageChange = {},
        onOpenPairDialog = {},
        onDismissPairDialog = {},
        onConfirmPair = { _, _ -> },
        onSwitchMode = { _, _ -> },
        onUnlinkDevice = {},
        onSendTextMessage = { _, _ -> },
        onStartVoiceRecord = {},
        onStopVoiceRecord = {},
        onPlayAudioMessage = {},
        onResolveActiveRequest = {},
        onDismissCompletionAlert = {},
        onOpenAddMedicine = {},
        onSaveMedicine = { _, _, _, _, _ -> },
        onOpenAddMember = {},
        onSaveMember = { _, _, _ -> },
        onRemoveMember = {},
        onShowDeleteConfirmDialog = {},
        onConfirmDeleteAllData = {},
        onResetRole = {}
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("send_reminder_dialog").assertExists()
    composeTestRule.onNodeWithTag("send_reminder_dialog_title").assertExists()
    composeTestRule.onNodeWithTag("confirm_send_reminder_button").assertExists()
  }
}

