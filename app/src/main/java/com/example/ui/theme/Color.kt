package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Brand: a calm teal ("care") with a warm amber accent. Chosen for contrast on
// both light and dark backgrounds and to stay readable for older eyes.
val CareTeal = Color(0xFF0F766E)
val CareTealLight = Color(0xFF5EEAD4)
val CareTealContainer = Color(0xFFCCFBF1)
val CareTealContainerDark = Color(0xFF134E4A)
val CareAmber = Color(0xFFD97706)
val CareAmberLight = Color(0xFFFCD34D)
val CareAmberContainer = Color(0xFFFEF3C7)
val CareAmberContainerDark = Color(0xFF78350F)
val CareSky = Color(0xFF0369A1)
val CareSkyLight = Color(0xFF7DD3FC)

val SurfaceLight = Color(0xFFF8FAFC)
val SurfaceDark = Color(0xFF0B1220)
val SurfaceContainerDark = Color(0xFF111A2B)

/** Status colours that keep the same meaning everywhere in the app. */
data class CareStatusColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val offline: Color,
)

val LightStatusColors = CareStatusColors(
    success = Color(0xFF059669),
    onSuccess = Color.White,
    successContainer = Color(0xFFD1FAE5),
    onSuccessContainer = Color(0xFF065F46),
    warning = Color(0xFFD97706),
    onWarning = Color.White,
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF78350F),
    danger = Color(0xFFDC2626),
    onDanger = Color.White,
    dangerContainer = Color(0xFFFEE2E2),
    onDangerContainer = Color(0xFF7F1D1D),
    info = Color(0xFF2563EB),
    infoContainer = Color(0xFFDBEAFE),
    onInfoContainer = Color(0xFF1E3A8A),
    offline = Color(0xFF94A3B8),
)

val DarkStatusColors = CareStatusColors(
    success = Color(0xFF34D399),
    onSuccess = Color(0xFF022C22),
    successContainer = Color(0xFF064E3B),
    onSuccessContainer = Color(0xFFD1FAE5),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF451A03),
    warningContainer = Color(0xFF78350F),
    onWarningContainer = Color(0xFFFEF3C7),
    danger = Color(0xFFF87171),
    onDanger = Color(0xFF450A0A),
    dangerContainer = Color(0xFF7F1D1D),
    onDangerContainer = Color(0xFFFEE2E2),
    info = Color(0xFF60A5FA),
    infoContainer = Color(0xFF1E3A8A),
    onInfoContainer = Color(0xFFDBEAFE),
    offline = Color(0xFF64748B),
)
