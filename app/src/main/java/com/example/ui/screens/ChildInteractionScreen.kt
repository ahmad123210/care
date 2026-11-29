package com.example.ui.screens

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.QuickRequestType
import com.example.ui.components.FloatingVoicePlayerView
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * Child / Baby interaction and calming screen.
 * Features soothing sound meter, night light toggle, quick expressive cards, and voice note recorder.
 */
@Composable
fun ChildInteractionScreen(
    device: CareDevice?,
    messages: List<CareMessage>,
    isRecordingVoice: Boolean,
    isPlayingVoice: Boolean,
    floatingVoiceMessage: CareMessage? = null,
    onSendQuickRequest: (QuickRequestType) -> Unit,
    onStartVoiceRecord: () -> Unit,
    onStopAndSendVoiceRecord: () -> Unit,
    onStartLiveIntercom: () -> Unit = {},
    onStopLiveIntercom: () -> Unit = {},
    onPlayMessageAudio: (CareMessage) -> Unit,
    onPlayFloatingVoice: () -> Unit = {},
    onStopFloatingVoice: () -> Unit = {},
    onDismissFloatingVoice: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onCheckIn: () -> Unit = {},
    onShareLocation: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isNightLightOn by remember { mutableStateOf(false) }
    var lastSentChildRequest by remember { mutableStateOf<String?>(null) }
    var isIntercomActive by remember { mutableStateOf(false) }
    var lastSentAt by remember { mutableStateOf(0L) }
    LaunchedEffect(lastSentAt) {
        if (lastSentAt > 0L) {
            kotlinx.coroutines.delay(4_000)
            lastSentChildRequest = null
        }
    }

    // Night light: a warm, bright screen that stays on, so the phone works as a lamp.
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(isNightLightOn) {
        val window = (view.context as? android.app.Activity)?.window
        view.keepScreenOn = isNightLightOn
        window?.let {
            val attrs = it.attributes
            attrs.screenBrightness = if (isNightLightOn) 0.7f else android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            it.attributes = attrs
        }
        onDispose {
            view.keepScreenOn = false
            window?.let {
                val attrs = it.attributes
                attrs.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                it.attributes = attrs
            }
        }
    }

    val childCards = listOf(
        // "I want Mom / Dad" is a wish, not an emergency: it must not raise an SOS alarm.
        Triple(stringResource(R.string.child_want_parent), "❤️", QuickRequestType.FAMILY),
        Triple(stringResource(R.string.child_milk_food), "🍼", QuickRequestType.FOOD),
        Triple(stringResource(R.string.child_water), "💧", QuickRequestType.WATER),
        Triple(stringResource(R.string.child_bathroom), "🚻", QuickRequestType.BATHROOM),
        Triple(stringResource(R.string.child_toy), "🧸", QuickRequestType.TV),
        Triple(stringResource(R.string.child_sleepy), "😴", QuickRequestType.LIE_DOWN),
        Triple(stringResource(R.string.child_call_me), "☎️", QuickRequestType.CALL_ME),
        Triple(stringResource(R.string.child_hurt), "🤕", QuickRequestType.PAIN)
    )

    val currentDb = device?.currentDb ?: 32
    val isCrying = currentDb > (device?.soundThresholdDb ?: 65)

    val backgroundColor = if (isNightLightOn) Color(0xFFFFE8A3) else MaterialTheme.colorScheme.background

    Scaffold(
        topBar = {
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
                            color = Color(0xFF38BDF8).copy(alpha = 0.2f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.BabyChangingStation,
                                    contentDescription = null,
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = device?.effectiveDisplayName ?: stringResource(R.string.child_room),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isCrying) stringResource(R.string.crying_detected) else stringResource(R.string.room_quiet),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCrying) Color(0xFFEF4444) else Color(0xFF10B981)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { isNightLightOn = !isNightLightOn },
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    if (isNightLightOn) Color(0xFFFDE047) else MaterialTheme.colorScheme.surfaceVariant,
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.LightMode,
                                contentDescription = stringResource(R.string.night_light),
                                tint = if (isNightLightOn) Color(0xFF854D0E) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.settings),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            FloatingVoicePlayerView(
                message = floatingVoiceMessage,
                isPlaying = isPlayingVoice,
                onPlay = onPlayFloatingVoice,
                onStop = onStopFloatingVoice,
                onDismiss = onDismissFloatingVoice
            )
        },
        containerColor = backgroundColor
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {

            // Confirmation banner
            AnimatedVisibility(visible = lastSentChildRequest != null) {
                lastSentChildRequest?.let { title ->
                    Surface(
                        color = Color(0xFF0284C7),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.child_sent_to_parents, title),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(14.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            CarePanelToolsRow(
                device = device,
                onCheckIn = onCheckIn,
                onShareLocation = onShareLocation,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Text(
                text = stringResource(R.string.child_what_to_say),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isNightLightOn) Color(0xFF451A03) else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            // Child Request Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(childCards) { (title, emoji, reqType) ->
                    Card(
                        onClick = {
                            lastSentChildRequest = title
                            lastSentAt = System.currentTimeMillis()
                            onSendQuickRequest(reqType)
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, Color(0xFFBAE6FD)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 110.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(text = emoji, fontSize = 36.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.tertiary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Walkie-Talkie Direct Intercom button
            Button(
                onClick = {
                    // The state was never flipped before, so "end" never ran.
                    if (isIntercomActive) onStopLiveIntercom() else onStartLiveIntercom()
                    isIntercomActive = !isIntercomActive
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isIntercomActive) Color(0xFFEF4444) else Color(0xFF0284C7)
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(
                    imageVector = if (isIntercomActive) Icons.Default.Stop else Icons.Default.PhoneInTalk,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isIntercomActive) stringResource(R.string.end_live_talk) else stringResource(R.string.child_live_talk),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Voice Recording button
            Button(
                onClick = {
                    if (isRecordingVoice) onStopAndSendVoiceRecord() else onStartVoiceRecord()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecordingVoice) Color(0xFFEF4444) else Color(0xFFEC4899) // Rose
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(
                    imageVector = if (isRecordingVoice) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isRecordingVoice) stringResource(R.string.child_stop_send_voice) else stringResource(R.string.child_record_voice),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            }
        }
    }
}
