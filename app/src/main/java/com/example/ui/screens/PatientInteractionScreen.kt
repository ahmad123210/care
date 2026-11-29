package com.example.ui.screens

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
import com.example.ui.components.SosCountdownButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CareDevice
import com.example.data.model.CareMessage
import com.example.data.model.MedicineSchedule
import com.example.data.model.QuickRequestType
import com.example.ui.components.FloatingVoicePlayerView
import com.example.ui.components.WhatsAppChatView
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * High-accessibility, high-contrast interaction screen designed for
 * patients, seniors, and individuals with hearing, speech, or mobility impairments.
 * Now includes full bidirectional WhatsApp messaging, Push-to-Talk live intercom,
 * and prominent request cards.
 */
@Composable
fun PatientInteractionScreen(
    device: CareDevice?,
    messages: List<CareMessage>,
    medicines: List<MedicineSchedule>,
    isRecordingVoice: Boolean,
    isPlayingVoice: Boolean,
    isVoiceCommandActive: Boolean,
    voiceDurationSeconds: Int = 0,
    floatingVoiceMessage: CareMessage? = null,
    onSendQuickRequest: (QuickRequestType) -> Unit,
    onStartVoiceRecord: () -> Unit,
    onStopAndSendVoiceRecord: () -> Unit,
    onStartLiveIntercom: () -> Unit,
    onStopLiveIntercom: () -> Unit,
    onSendTextMessage: (String) -> Unit,
    onSendImageMessage: (String, String) -> Unit = { _, _ -> },
    onPlayMessageAudio: (CareMessage) -> Unit,
    onPlayFloatingVoice: () -> Unit = {},
    onStopFloatingVoice: () -> Unit = {},
    onDismissFloatingVoice: () -> Unit = {},
    onAcknowledgeMedicine: (MedicineSchedule) -> Unit,
    onDismissReminderCard: () -> Unit = {},
    onToggleVoiceCommand: () -> Unit,
    onOpenSettings: () -> Unit,
    onCheckIn: () -> Unit = {},
    onShareLocation: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Quick Requests & Intercom, 1: WhatsApp Chat
    var lastSentRequest by remember { mutableStateOf<QuickRequestType?>(null) }
    var lastSentAt by remember { mutableStateOf(0L) }
    // The "sent" banner hides itself after a few seconds instead of staying forever.
    LaunchedEffect(lastSentAt) {
        if (lastSentAt > 0L) {
            kotlinx.coroutines.delay(4_000)
            lastSentRequest = null
        }
    }
    var isLiveIntercomActive by remember { mutableStateOf(false) }

    val pendingMedicine = medicines.firstOrNull { !it.isTakenToday }
    // Only a recent caregiver message is shown, and once it is opened it goes away.
    var dismissedMsgId by remember { mutableStateOf("") }
    val latestCaregiverMsg = messages.firstOrNull { it.senderRole == "CAREGIVER" }
        ?.takeIf { it.id != dismissedMsgId && System.currentTimeMillis() - it.timestamp < 30 * 60 * 1000L }
    val activeReminder = device?.activeReminderCard

    Scaffold(
        topBar = {
            PatientTopStatusBar(
                deviceName = device?.effectiveDisplayName ?: stringResource(R.string.patient_device),
                batteryLevel = device?.batteryLevel ?: 100,
                isVoiceCommandActive = isVoiceCommandActive,
                onToggleVoiceCommand = onToggleVoiceCommand,
                onOpenSettings = onOpenSettings
            )
        },
        bottomBar = {
            Column {
                // Floating Voice Note Player with Play and Stop buttons
                FloatingVoicePlayerView(
                    message = floatingVoiceMessage,
                    isPlaying = isPlayingVoice,
                    onPlay = onPlayFloatingVoice,
                    onStop = onStopFloatingVoice,
                    onDismiss = onDismissFloatingVoice
                )

                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(imageVector = Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(24.dp)) },
                        label = { Text(stringResource(R.string.tab_requests_live), fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(imageVector = Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(24.dp)) },
                        label = { Text(stringResource(R.string.tab_chat_caregiver), fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        if (selectedTab == 1) {
            // Full WhatsApp Chat Screen for Patient
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                WhatsAppChatView(
                    targetName = stringResource(R.string.caregiver_family),
                    messages = messages,
                    isRecording = isRecordingVoice,
                    isPlaying = isPlayingVoice,
                    voiceDurationSeconds = voiceDurationSeconds,
                    onSendText = onSendTextMessage,
                    onSendImage = onSendImageMessage,
                    onStartVoice = onStartVoiceRecord,
                    onStopVoice = onStopAndSendVoiceRecord,
                    onPlayAudio = onPlayMessageAudio
                )
            }
        } else {
            // One scrolling grid: nothing is pinned above the request buttons, so messages,
            // reminders and the talk bar can never cover them. Emergency first, then the
            // requests, then the tools and the talk button.
            val requestItems = QuickRequestType.entries.filter { it != QuickRequestType.SOS }
            val fullSpan: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> androidx.compose.foundation.lazy.grid.GridItemSpan) =
                { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .testTag("patient_requests_grid")
            ) {
                item(key = "banners", span = fullSpan) {
                    Column {
                        // Incoming Reminder Card from Caregiver
                        AnimatedVisibility(visible = activeReminder != null) {
                            activeReminder?.let { rem ->
                                Surface(
                                    color = Color(0xFFFEF3C7),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(2.dp, Color(0xFFF59E0B)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Text(text = rem.emoji, fontSize = 32.sp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.reminder_from_caregiver, rem.title),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF92400E)
                                            )
                                            if (rem.message.isNotBlank()) {
                                                Text(
                                                    text = rem.message,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = Color(0xFF78350F)
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = onDismissReminderCard,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(stringResource(R.string.done_check), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        // Confirmation banner when patient taps a request
                        AnimatedVisibility(visible = lastSentRequest != null) {
                            lastSentRequest?.let { req ->
                                Surface(
                                    color = Color(0xFF10B981),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.request_sent_ok, req.title),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Incoming Caregiver Message Banner (clickable to open chat)
                        if (latestCaregiverMsg != null && selectedTab == 0) {
                            Surface(
                                color = Color(0xFFEFF6FF),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, Color(0xFF3B82F6)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .clickable {
                                        dismissedMsgId = latestCaregiverMsg.id
                                        if (latestCaregiverMsg.hasAudio) {
                                            onPlayMessageAudio(latestCaregiverMsg)
                                        } else {
                                            selectedTab = 1
                                        }
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF3B82F6),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (latestCaregiverMsg.hasAudio) Icons.Default.VolumeUp else Icons.Default.Chat,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.message_from_caregiver, latestCaregiverMsg.text),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF1E3A8A)
                                        )
                                        Text(
                                            text = if (latestCaregiverMsg.hasAudio) stringResource(R.string.tap_to_listen) else stringResource(R.string.tap_to_open_chat),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF2563EB)
                                        )
                                    }
                                }
                            }
                        }

                        // Medicine Notification Card if scheduled
                        if (pendingMedicine != null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(2.dp, Color(0xFFF59E0B)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(text = "💊", fontSize = 28.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.medicine_time, pendingMedicine.name),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF92400E)
                                            )
                                            Text(
                                                text = stringResource(R.string.dose_and_time, pendingMedicine.dosage, pendingMedicine.formattedTime),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFFB45309)
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = { onAcknowledgeMedicine(pendingMedicine) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.i_took_medicine), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Emergency gets its own large button with a 3-second cancel window,
                // so it is easy to find and hard to press by mistake.
                item(key = "sos", span = fullSpan) {
                    SosCountdownButton(
                        label = QuickRequestType.SOS.title,
                        hint = stringResource(R.string.sos_hint),
                        onSend = {
                            lastSentRequest = QuickRequestType.SOS
                            lastSentAt = System.currentTimeMillis()
                            onSendQuickRequest(QuickRequestType.SOS)
                        }
                    )
                }

                item(key = "title", span = fullSpan) {
                    Text(
                        text = stringResource(R.string.tap_what_you_need),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                items(requestItems, key = { it.name }) { request ->
                    PatientRequestCard(
                        request = request,
                        onClick = {
                            lastSentRequest = request
                            lastSentAt = System.currentTimeMillis()
                            onSendQuickRequest(request)
                        }
                    )
                }

                item(key = "tools", span = fullSpan) {
                    CarePanelToolsRow(
                        device = device,
                        onCheckIn = onCheckIn,
                        onShareLocation = onShareLocation,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                // Push-to-talk to the caregiver, at the end so it never hides a request.
                item(key = "talk", span = fullSpan) {
                    PatientIntercomBar(
                        isActive = isLiveIntercomActive,
                        onStartIntercom = {
                            isLiveIntercomActive = true
                            onStartLiveIntercom()
                        },
                        onStopIntercom = {
                            isLiveIntercomActive = false
                            onStopLiveIntercom()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PatientIntercomBar(
    isActive: Boolean,
    onStartIntercom: () -> Unit,
    onStopIntercom: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulseIntercom")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseIntercomScale"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = if (isActive) Color(0xFFFEE2E2) else Color(0xFFECFDF5)),
        border = BorderStroke(2.dp, if (isActive) Color(0xFFEF4444) else Color(0xFF10B981)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    shape = CircleShape,
                    color = if (isActive) Color(0xFFEF4444) else Color(0xFF10B981),
                    modifier = Modifier
                        .size(46.dp)
                        .scale(if (isActive) pulseScale else 1f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isActive) Icons.Default.Stop else Icons.Default.PhoneInTalk,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (isActive) stringResource(R.string.live_talk_on) else stringResource(R.string.live_talk),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) Color(0xFF991B1B) else Color(0xFF065F46)
                    )
                    Text(
                        text = if (isActive) stringResource(R.string.voice_heard_now) else stringResource(R.string.tap_to_be_heard),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isActive) Color(0xFFB91C1C) else Color(0xFF047857)
                    )
                }
            }

            Button(
                onClick = {
                    if (isActive) onStopIntercom() else onStartIntercom()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isActive) Color(0xFFEF4444) else Color(0xFF10B981)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isActive) stringResource(R.string.end_talk) else stringResource(R.string.talk_now),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PatientTopStatusBar(
    deviceName: String,
    batteryLevel: Int,
    isVoiceCommandActive: Boolean,
    onToggleVoiceCommand: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF10B981).copy(alpha = 0.15f),
                    modifier = Modifier.size(12.dp)
                ) {
                    Box(modifier = Modifier.background(Color(0xFF10B981)))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = deviceName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleVoiceCommand,
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            if (isVoiceCommandActive) Color(0xFF10B981).copy(alpha = 0.15f) else Color.Transparent,
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.Hearing,
                        contentDescription = stringResource(R.string.voice_commands),
                        tint = if (isVoiceCommandActive) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BatteryFull,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (batteryLevel < 20) Color(0xFFEF4444) else Color(0xFF10B981)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$batteryLevel%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PatientRequestCard(
    request: QuickRequestType,
    onClick: () -> Unit
) {
    val isSos = request == QuickRequestType.SOS

    val backgroundColor = if (isSos) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.surface
    val borderColor = if (isSos) Color(0xFFEF4444) else MaterialTheme.colorScheme.outlineVariant
    val textColor = if (isSos) Color(0xFF991B1B) else MaterialTheme.colorScheme.onSurface

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = BorderStroke(if (isSos) 3.dp else 1.5.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSos) 4.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .testTag("patient_card_${request.name}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = request.iconEmoji, fontSize = 34.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = request.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.ExtraBold,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}
