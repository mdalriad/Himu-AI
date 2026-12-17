package com.himu.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Purple = Color(0xFF8B5CF6)
val Pink = Color(0xFFEC4899)
val Blue = Color(0xFF3B82F6)
val HimuGradient = Brush.linearGradient(listOf(Purple, Pink, Blue))
val CodeBg = Color(0xFF1E1B2E)

@Composable
fun HimuTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val scheme = if (dark) darkColorScheme(
        primary = Color(0xFFB69CFF), secondary = Pink, tertiary = Blue,
        background = Color(0xFF0F0B1E), surface = Color(0xFF181330),
        surfaceVariant = Color(0xFF241D44), onSurfaceVariant = Color(0xFFD9D2F5)
    ) else lightColorScheme(
        primary = Purple, secondary = Pink, tertiary = Blue,
        background = Color(0xFFFAF7FF), surface = Color.White,
        surfaceVariant = Color(0xFFF0EAFE), onSurfaceVariant = Color(0xFF3B2F63)
    )
    MaterialTheme(
        colorScheme = scheme,
        shapes = Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp)),
        content = content
    )
}
