package com.jalil.quran.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val QBlack = Color(0xFF040806)
val QDeepGreen = Color(0xFF0A2A1B)
val QGreen = Color(0xFF12402A)
val QCard = Color(0xFF0D2C1F)
val QGold = Color(0xFFD4AF37)
val QGoldBright = Color(0xFFFFD86B)
val QGoldDark = Color(0xFFA8862A)
val QGoldLight = Color(0xFFF1E2B0)
val QMuted = Color(0xFFA9B8AE)
val QError = Color(0xFFE57373)
val QOk = Color(0xFF7FD18B)

/** True when running on Android TV / Google TV: bigger targets, D-pad first. */
val LocalIsTv = staticCompositionLocalOf { false }

@Composable
fun JalilTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = QGold,
            onPrimary = QBlack,
            secondary = QGreen,
            background = QBlack,
            onBackground = QGoldLight,
            surface = QCard,
            onSurface = QGoldLight,
            surfaceVariant = QDeepGreen,
        ),
        content = content,
    )
}
