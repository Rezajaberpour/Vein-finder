package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ClinicalDarkColorScheme =
  darkColorScheme(
    primary = BiometricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = SurgicalSurfaceElevated,
    onPrimaryContainer = BiometricCyan,
    secondary = InfraredEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = Color(0xFF0E3325),
    onSecondaryContainer = InfraredEmerald,
    tertiary = ClinicalAmber,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SurgicalSurface,
    onSurface = TextPrimary,
    surfaceVariant = SurgicalSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = ArterialCrimson,
    onError = ObsidianBg,
  )

private val AppShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun RagBinTheme(
  content: @Composable () -> Unit,
) {
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    MaterialTheme(
      colorScheme = ClinicalDarkColorScheme,
      typography = AppTypography,
      shapes = AppShapes,
      content = content,
    )
  }
}

private fun Color(value: Long) = androidx.compose.ui.graphics.Color(value)
