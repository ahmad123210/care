package com.example.call

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import kotlinx.coroutines.delay

/**
 * Live audio UI for both phones: the incoming-call question on the target phone,
 * and a bar with mute / hang up while a call is ringing or connected.
 */
@Composable
fun LiveCallOverlay(modifier: Modifier = Modifier) {
    val state by LiveCallManager.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    when (val s = state) {
        is LiveCallManager.State.Idle -> Unit
        is LiveCallManager.State.Incoming -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.call_incoming_title)) },
            text = {
                Text(stringResource(R.string.call_incoming_body, s.callerName.ifBlank { stringResource(R.string.a_caregiver) }))
            },
            confirmButton = { Button(onClick = { LiveCallManager.answer(context) }) { Text(stringResource(R.string.call_answer)) } },
            dismissButton = { TextButton(onClick = LiveCallManager::decline) { Text(stringResource(R.string.reject)) } }
        )
        is LiveCallManager.State.Ended -> {
            LaunchedEffect(s) {
                delay(4_000)
                LiveCallManager.dismissEnded()
            }
            CallBar(modifier, endedText(s.reason), connected = false, muted = false, showControls = false)
        }
        is LiveCallManager.State.Outgoing ->
            CallBar(modifier, stringResource(R.string.call_ringing), connected = false, muted = false)
        is LiveCallManager.State.Connecting ->
            CallBar(modifier, stringResource(R.string.call_connecting), connected = false, muted = false)
        is LiveCallManager.State.Connected -> {
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(s.since) {
                while (true) {
                    now = System.currentTimeMillis()
                    delay(1_000)
                }
            }
            val secs = ((now - s.since) / 1000).coerceAtLeast(0)
            CallBar(
                modifier,
                stringResource(R.string.call_connected, "%d:%02d".format(secs / 60, secs % 60)),
                connected = true,
                muted = s.muted
            )
        }
    }
}

@Composable
private fun endedText(reason: LiveCallManager.Reason): String = stringResource(
    when (reason) {
        LiveCallManager.Reason.HUNG_UP -> R.string.call_ended
        LiveCallManager.Reason.NO_ANSWER -> R.string.call_no_answer
        LiveCallManager.Reason.DECLINED -> R.string.call_declined
        LiveCallManager.Reason.FAILED -> R.string.call_failed
        LiveCallManager.Reason.NO_PERMISSION -> R.string.call_no_permission
    }
)

@Composable
private fun CallBar(
    modifier: Modifier,
    text: String,
    connected: Boolean,
    muted: Boolean,
    showControls: Boolean = true
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0F172A),
            modifier = Modifier
                .navigationBarsPadding()
                .padding(12.dp)
                .fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("🎧 $text", color = Color.White, fontWeight = FontWeight.Bold)
                if (showControls) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        if (connected) {
                            OutlinedButton(onClick = LiveCallManager::toggleMute) {
                                Text(stringResource(if (muted) R.string.call_unmute else R.string.call_mute), color = Color.White)
                            }
                        }
                        Button(
                            onClick = LiveCallManager::hangUp,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                        ) {
                            Text(stringResource(R.string.call_hang_up))
                        }
                    }
                }
            }
        }
    }
}
