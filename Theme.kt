package com.abdul3ziz.downloader.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Teal = Color(0xFF0E5E6F)
private val Amber = Color(0xFFFFB547)

private val Light = lightColorScheme(
    primary = Teal, onPrimary = Color.White,
    secondary = Color(0xFF8A5A00), tertiary = Amber,
    background = Color(0xFFF6FAFB), surface = Color(0xFFF6FAFB)
)
private val Dark = darkColorScheme(
    primary = Color(0xFF7FD3E4), onPrimary = Color(0xFF00363F),
    secondary = Amber, tertiary = Amber,
    background = Color(0xFF0F1722), surface = Color(0xFF0F1722)
)

@Composable
fun AppTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
