package com.example.health

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.launch

/**
 * Target phone, elder mode: lets the person share a few vital signs from Health Connect.
 * Turning it on asks Health Connect for read access first.
 */
@Composable
fun HealthConnectSettings(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val reader = remember { HealthConnectReader(context) }
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(enabled) }
    var granted by remember { mutableStateOf(false) }
    val availability = remember { reader.availability() }

    LaunchedEffect(Unit) { granted = reader.hasPermissions() }

    val launcher = rememberLauncherForActivityResult(HealthConnectReader.permissionContract()) { result ->
        granted = result.containsAll(HealthConnectReader.PERMISSIONS)
        // Partial access still works: only the allowed readings are shared.
        on = result.isNotEmpty()
        onEnabledChange(on)
    }

    Column {
        Text(stringResource(R.string.health_desc), fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        when (availability) {
            HealthConnectReader.Availability.NOT_SUPPORTED ->
                Text(stringResource(R.string.health_not_supported), fontSize = 13.sp)

            HealthConnectReader.Availability.NEEDS_INSTALL_OR_UPDATE ->
                OutlinedButton(onClick = { context.startActivity(HealthConnectReader.installIntent()) }) {
                    Text(stringResource(R.string.health_install))
                }

            HealthConnectReader.Availability.AVAILABLE -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.health_share), fontWeight = FontWeight.Bold)
                        if (on && !granted) Text(stringResource(R.string.health_partial), fontSize = 12.sp)
                    }
                    Switch(checked = on, onCheckedChange = { want ->
                        if (want) {
                            scope.launch {
                                if (reader.hasPermissions()) {
                                    granted = true; on = true; onEnabledChange(true)
                                } else {
                                    launcher.launch(HealthConnectReader.PERMISSIONS)
                                }
                            }
                        } else {
                            on = false
                            onEnabledChange(false)
                        }
                    })
                }
            }
        }
    }
}
