package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.ThemeMode
import com.example.ui.theme.CareTheme
import kotlinx.coroutines.delay

/** Current time that ticks every [periodMs], so "5 min ago" labels stay fresh. */
@Composable
fun rememberNow(periodMs: Long = 30_000L): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(periodMs) {
        while (true) {
            delay(periodMs)
            now = System.currentTimeMillis()
        }
    }
    return now
}

/** "Just now", "5 min ago", "2 h ago", "3 days ago". */
@Composable
fun timeAgo(timestamp: Long, now: Long): String {
    val diff = (now - timestamp).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    val hours = minutes / 60
    val days = hours / 24
    return when {
        minutes < 1 -> stringResource(R.string.ago_just_now)
        minutes < 60 -> stringResource(R.string.ago_minutes, minutes.toInt())
        hours < 24 -> stringResource(R.string.ago_hours, hours.toInt())
        else -> stringResource(R.string.ago_days, days.toInt())
    }
}

/** A small coloured dot, pulsing when [pulse] is true (live / alert). */
@Composable
fun StatusDot(color: Color, pulse: Boolean = false, size: Int = 10) {
    val scale = if (pulse) {
        val transition = rememberInfiniteTransition(label = "statusDot")
        transition.animateFloat(
            initialValue = 0.8f,
            targetValue = 1.25f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "statusDotScale"
        ).value
    } else 1f
    Box(
        modifier = Modifier
            .size(size.dp)
            .scale(scale)
            .background(color, CircleShape)
    )
}

/** Rounded status pill, e.g. "Online · 2 min ago". */
@Composable
fun StatusPill(text: String, color: Color, container: Color, pulse: Boolean = false, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(container, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        StatusDot(color = color, pulse = pulse, size = 8)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Square tile with an icon and a short label; used for the quick actions on a device card. */
@Composable
fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary,
    container: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) container else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.heightIn(min = 72.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Yes/no confirmation for actions that cannot be undone (unlink, delete). */
@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = { onConfirm(); onDismiss() },
                colors = if (destructive) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors(),
                modifier = Modifier.testTag("confirm_action_button")
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

val TextScaleOptions = listOf(1f, 1.15f, 1.3f)

/** Text size and light/dark choice, shared by the caregiver and the target phone. */
@Composable
fun DisplaySettingsDialog(
    textScale: Float,
    themeMode: ThemeMode,
    onTextScale: (Float) -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.display_settings), fontWeight = FontWeight.Bold) },
        text = { DisplaySettingsContent(textScale, themeMode, onTextScale, onThemeMode) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } }
    )
}

@Composable
fun DisplaySettingsContent(
    textScale: Float,
    themeMode: ThemeMode,
    onTextScale: (Float) -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
) {
    Column {
        Text(stringResource(R.string.text_size), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val labels = listOf(R.string.text_size_normal, R.string.text_size_large, R.string.text_size_xlarge)
            TextScaleOptions.forEachIndexed { i, scale ->
                FilterChip(
                    selected = kotlin.math.abs(textScale - scale) < 0.01f,
                    onClick = { onTextScale(scale) },
                    label = { Text(stringResource(labels[i]), fontSize = (13 + i * 2).sp) }
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark
            ).forEach { (mode, label) ->
                FilterChip(selected = themeMode == mode, onClick = { onThemeMode(mode) }, label = { Text(stringResource(label)) })
            }
        }
    }
}

/**
 * Big emergency button with a short countdown, so a shaky or accidental tap can be
 * cancelled before the alert goes out. [seconds] is how long the person has to cancel.
 */
@Composable
fun SosCountdownButton(
    label: String,
    hint: String,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    seconds: Int = 3,
) {
    val status = CareTheme.status
    val send by androidx.compose.runtime.rememberUpdatedState(onSend)
    var countdown by remember { mutableIntStateOf(-1) }
    var sentAt by remember { mutableLongStateOf(0L) }

    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1_000)
            countdown -= 1
        } else if (countdown == 0) {
            send()
            sentAt = System.currentTimeMillis()
            countdown = -1
        }
    }
    LaunchedEffect(sentAt) {
        if (sentAt > 0L) {
            delay(5_000)
            sentAt = 0L
        }
    }

    val counting = countdown > 0
    val pulse = rememberInfiniteTransition(label = "sos").animateFloat(
        initialValue = 1f, targetValue = if (counting) 1.04f else 1f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "sosScale"
    ).value

    Surface(
        onClick = { countdown = if (counting) -1 else seconds },
        shape = RoundedCornerShape(24.dp),
        color = if (counting) status.onDangerContainer else status.danger,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .scale(pulse)
            .testTag("sos_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Text(if (counting) countdown.toString() else "🚨", fontSize = 34.sp, color = Color.White, fontWeight = FontWeight.Black)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = when {
                        counting -> stringResource(R.string.sos_sending_in, countdown)
                        sentAt > 0L -> stringResource(R.string.sos_sent)
                        else -> label
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (counting) stringResource(R.string.sos_tap_to_cancel) else hint,
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

/** Outlined button with a leading icon, used in tool rows. */
@Composable
fun IconTextButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(14.dp), modifier = modifier) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
    }
}
