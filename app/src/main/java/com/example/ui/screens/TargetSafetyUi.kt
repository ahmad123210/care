package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CareDevice
import com.example.data.model.PairRequest
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * Shown on the target (child / patient) phone before any monitoring starts.
 * Explains exactly what is shared and with whom.
 */
@Composable
fun MonitoringConsentScreen(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Shield,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.consent_title),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        val items = listOf(
            stringResource(R.string.consent_item_sound),
            stringResource(R.string.consent_item_motion),
            stringResource(R.string.consent_item_battery),
            stringResource(R.string.consent_item_location),
            stringResource(R.string.consent_item_messages),
            stringResource(R.string.consent_item_health)
        )
        items.forEach {
            Text(
                text = it,
                fontSize = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.consent_footer),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAccept, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.consent_accept))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onDecline, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.consent_decline))
        }
    }
}

/** Target phone: a caregiver asked to pair. Nothing is shared until approved. */
@Composable
fun PairRequestDialog(
    request: PairRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.pair_request_title)) },
        text = {
            Text(
                stringResource(R.string.pair_request_body, request.email.ifBlank { stringResource(R.string.a_caregiver_short) })
            )
        },
        confirmButton = { Button(onClick = onApprove) { Text(stringResource(R.string.approve)) } },
        dismissButton = { TextButton(onClick = onReject) { Text(stringResource(R.string.reject)) } }
    )
}

@Composable
fun InfoMessageDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } }
    )
}

/** Always-visible indicator on the target phone while monitoring runs. */
@Composable
fun MonitoringActiveBadge(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xFFDC2626).copy(alpha = 0.92f),
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
                Text(stringResource(R.string.monitoring_active), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Tools on the care panel: call the caregiver's number, tell caregivers "I'm OK", send the
 * current location, and a torch. The caregiver chooses the number in the panel settings.
 */
@Composable
fun CarePanelToolsRow(
    device: CareDevice?,
    onCheckIn: () -> Unit,
    onShareLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val phone = device?.emergencyPhone.orEmpty()
    var torchOn by remember { mutableStateOf(false) }
    val hasTorch = remember { com.example.tools.Flashlight.isAvailable(context) }

    fun dial(direct: Boolean) {
        val uri = android.net.Uri.parse("tel:$phone")
        val intent = if (direct) android.content.Intent(android.content.Intent.ACTION_CALL, uri)
        else android.content.Intent(android.content.Intent.ACTION_DIAL, uri)
        try {
            context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            android.widget.Toast.makeText(context, R.string.call_not_possible, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    val callPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted -> dial(direct = granted) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        com.example.ui.components.QuickActionTile(
            icon = Icons.Default.Call,
            label = if (device?.emergencyName.isNullOrBlank()) stringResource(R.string.tool_call_caregiver)
            else stringResource(R.string.tool_call_name, device!!.emergencyName),
            onClick = {
                if (phone.isBlank()) {
                    android.widget.Toast.makeText(context, R.string.call_number_not_set, android.widget.Toast.LENGTH_LONG).show()
                } else if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CALL_PHONE) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    dial(direct = true)
                } else {
                    callPermission.launch(android.Manifest.permission.CALL_PHONE)
                }
            },
            tint = Color(0xFF059669),
            container = Color(0xFF059669).copy(alpha = 0.12f),
            modifier = Modifier.weight(1f).testTag("panel_call_caregiver")
        )
        com.example.ui.components.QuickActionTile(
            icon = Icons.Default.CheckCircle,
            label = stringResource(R.string.im_ok),
            onClick = onCheckIn,
            modifier = Modifier.weight(1f).testTag("panel_check_in")
        )
        com.example.ui.components.QuickActionTile(
            icon = Icons.Default.LocationOn,
            label = stringResource(R.string.tool_send_location),
            onClick = onShareLocation,
            tint = MaterialTheme.colorScheme.tertiary,
            container = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
            modifier = Modifier.weight(1f).testTag("panel_send_location")
        )
        if (hasTorch) {
            com.example.ui.components.QuickActionTile(
                icon = Icons.Default.FlashlightOn,
                label = stringResource(R.string.tool_flashlight),
                onClick = { torchOn = com.example.tools.Flashlight.toggle(context) ?: false },
                tint = if (torchOn) Color(0xFF854D0E) else MaterialTheme.colorScheme.onSurfaceVariant,
                container = if (torchOn) Color(0xFFFDE047) else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f).testTag("panel_flashlight")
            )
        }
    }
}

/** Shown while a caregiver makes this phone ring. */
@Composable
fun RingingDialog(onStop: () -> Unit) {
    AlertDialog(
        onDismissRequest = onStop,
        icon = { Icon(Icons.Default.NotificationsActive, contentDescription = null) },
        title = { Text(stringResource(R.string.ring_notif_title)) },
        text = { Text(stringResource(R.string.ring_dialog_body)) },
        confirmButton = { Button(onClick = onStop) { Text(stringResource(R.string.stop_ringing)) } }
    )
}
