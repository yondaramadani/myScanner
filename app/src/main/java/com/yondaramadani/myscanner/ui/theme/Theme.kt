package com.yondaramadani.myscanner.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Ink = Color(0xFF102A2B)
private val Teal = Color(0xFF0F3D3E)
private val Leaf = Color(0xFF1F7A6B)
private val Paper = Color(0xFFF7F4EE)
private val Card = Color(0xFFFFFCF7)
private val Gold = Color(0xFFC5922C)

private val Colors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EBE6),
    onPrimaryContainer = Ink,
    secondary = Leaf,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7F3EF),
    onSecondaryContainer = Ink,
    tertiary = Gold,
    background = Paper,
    onBackground = Ink,
    surface = Card,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEAE4D8),
    onSurfaceVariant = Color(0xFF3E534F),
    outline = Color(0xFFB7C4BF),
)

@Composable
fun MyScannerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Colors,
        content = content,
    )
}
