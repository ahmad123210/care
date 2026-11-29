package com.example.ui.screens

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
    modifier: Modifier = Modifier
) {
    var isNightLightOn by remember { mutableStateOf(false) }
    var lastSentChildRequest by remember { mutableStateOf<String?>(null) }
    var isIntercomActive by remember { mutableStateOf(false) }

    val childCards = listOf(
        Triple(stringResource(R.string.child_want_parent), "❤️", QuickRequestType.SOS),
        Triple(stringResource(R.string.child_milk_food), "🍼", QuickRequestType.FOOD),
        Triple(stringResource(R.string.child_water), "💧", QuickRequestType.WATER),
        Triple(stringResource(R.string.child_bathroom), "🚻", QuickRequestType.BATHROOM),
        Triple(stringResource(R.string.child_toy), "🧸", QuickRequestType.TV),
        Triple(stringResource(R.string.child_sleepy), "😴", QuickRequestType.LIE_DOWN)
    )

    val currentDb = device?.currentDb ?: 32
    val isCrying = currentDb > 65

    val backgroundColor = if (isNightLightOn) Color(0xFFFFFBEB) else Color(0xFFF0FDF4)

    Scaffold(
        topBar = {
            Surface(
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                                color = Color(0xFF0F172A)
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
                                    if (isNightLightOn) Color(0xFFFDE047) else Color(0xFFF1F5F9),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.LightMode,
                                contentDescription = stringResource(R.string.night_light),
                                tint = if (isNightLightOn) Color(0xFF854D0E) else Color(0xFF64748B)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.settings),
                                tint = Color(0xFF64748B)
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

            Text(
                text = stringResource(R.string.child_what_to_say),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A),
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
                            onSendQuickRequest(reqType)
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.5.dp, Color(0xFFBAE6FD)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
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
                                color = Color(0xFF0369A1),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Walkie-Talkie Direct Intercom button
            Button(
                onClick = {
                    if (isIntercomActive) onStopLiveIntercom() else onStartLiveIntercom()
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
