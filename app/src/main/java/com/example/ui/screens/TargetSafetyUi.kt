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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PairRequest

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
            text = "قبل البدء: ما الذي سيُشارك من هذا الهاتف؟",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        val items = listOf(
            "🎙️ مستوى الصوت المحيط (رقم بالديسيبل فقط، دون تسجيل الصوت)",
            "📳 الحركة وكشف السقوط من حساس الحركة",
            "🔋 نسبة البطارية وحالة الشحن",
            "📍 الموقع التقريبي للهاتف (إذا سمحت بإذن الموقع)",
            "💬 الرسائل والطلبات الصوتية التي ترسلها أنت بنفسك"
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
            text = "تُرسل هذه البيانات فقط إلى الرعاة الذين توافق أنت على اقترانهم من هذا الهاتف. " +
                "سيظهر إشعار دائم ومؤشر واضح طوال فترة المراقبة، ويمكنك إيقافها في أي وقت.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAccept, modifier = Modifier.fillMaxWidth()) {
            Text("أوافق، ابدأ المراقبة")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onDecline, modifier = Modifier.fillMaxWidth()) {
            Text("لا أوافق")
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
        title = { Text("طلب اقتران جديد") },
        text = {
            Text(
                "${request.email.ifBlank { "راعٍ" }} يريد متابعة هذا الهاتف. " +
                    "إذا وافقت سيرى مستوى الصوت والحركة والبطارية والموقع والرسائل. هل توافق؟"
            )
        },
        confirmButton = { Button(onClick = onApprove) { Text("موافق") } },
        dismissButton = { TextButton(onClick = onReject) { Text("رفض") } }
    )
}

@Composable
fun InfoMessageDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("حسناً") } }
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
                Text("المراقبة نشطة", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
