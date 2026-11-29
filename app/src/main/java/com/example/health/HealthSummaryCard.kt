package com.example.health

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.HealthSnapshot
import java.util.Locale

/** Caregiver dashboard: the latest vital signs shared from the target phone. */
@Composable
fun HealthSummaryCard(health: HealthSnapshot, modifier: Modifier = Modifier) {
    val warn = Color(0xFFDC2626)
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (health.needsAttention) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.health_title), fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (health.heartRateBpm > 0) {
                    Text(
                        stringResource(R.string.health_hr, health.heartRateBpm),
                        color = if (health.isHeartRateAbnormal) warn else Color.Unspecified,
                        fontWeight = if (health.isHeartRateAbnormal) FontWeight.Bold else FontWeight.Normal
                    )
                }
                if (health.spo2Pct > 0) {
                    Text(
                        stringResource(R.string.health_spo2, String.format(Locale.US, "%.0f", health.spo2Pct)),
                        color = if (health.isSpo2Low) warn else Color.Unspecified,
                        fontWeight = if (health.isSpo2Low) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (health.systolic > 0) {
                    Text(
                        stringResource(R.string.health_bp, health.systolic, health.diastolic),
                        color = if (health.isBloodPressureHigh) warn else Color.Unspecified,
                        fontWeight = if (health.isBloodPressureHigh) FontWeight.Bold else FontWeight.Normal
                    )
                }
                Text(stringResource(R.string.health_steps, health.stepsToday.toInt()))
            }
            if (health.updatedAt > 0) {
                Text(
                    stringResource(
                        R.string.health_updated,
                        DateUtils.getRelativeTimeSpanString(health.updatedAt).toString()
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                stringResource(R.string.health_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
