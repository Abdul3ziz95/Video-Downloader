package com.abdul3ziz.downloader.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Brand gradient used for primary actions and selected pills. */
val TealGradient = Brush.horizontalGradient(listOf(Color(0xFF1B8A99), Color(0xFF0E5E70)))

object Semantic {
    val success = Color(0xFF1E8E5A)
    val warning = Color(0xFFB26A00)
    val danger = Color(0xFFC62F3A)
    val info = Color(0xFF2A6FB0)
}

private val Light = lightColorScheme(
    primary = Color(0xFF11687A), onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F1F5), onPrimaryContainer = Color(0xFF00363F),
    secondary = Color(0xFF4A6A72), tertiary = Color(0xFFE8A41C),
    background = Color(0xFFF2F8FA), onBackground = Color(0xFF10202A),
    surface = Color(0xFFF2F8FA), onSurface = Color(0xFF10202A),
    surfaceVariant = Color(0xFFE6F0F3), onSurfaceVariant = Color(0xFF4D6670),
    surfaceContainerLowest = Color.White, surfaceContainer = Color(0xFFE9F2F5),
    outline = Color(0xFF8AA0A8), outlineVariant = Color(0xFFD3E0E5),
    errorContainer = Color(0xFFFBE3E3), onErrorContainer = Color(0xFF5C1111)
)

private val Dark = darkColorScheme(
    primary = Color(0xFF5CCBDB), onPrimary = Color(0xFF00363F),
    primaryContainer = Color(0xFF123F49), onPrimaryContainer = Color(0xFFD1F4FA),
    secondary = Color(0xFFA9C8D0), tertiary = Color(0xFFFFC857),
    background = Color(0xFF0D151C), onBackground = Color(0xFFE3EEF2),
    surface = Color(0xFF0D151C), onSurface = Color(0xFFE3EEF2),
    surfaceVariant = Color(0xFF1C2B34), onSurfaceVariant = Color(0xFFA9BEC6),
    surfaceContainerLowest = Color(0xFF16222B), surfaceContainer = Color(0xFF1C2B34),
    outline = Color(0xFF6F878F), outlineVariant = Color(0xFF2C3E48),
    errorContainer = Color(0xFF4A1C1F), onErrorContainer = Color(0xFFFFDAD9)
)

@Composable
fun AppTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
