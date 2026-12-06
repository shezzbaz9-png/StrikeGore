package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StrikeForceDarkColorScheme = darkColorScheme(
  primary = Sky400,
  onPrimary = Slate950,
  primaryContainer = Sky950,
  onPrimaryContainer = Sky400,
  secondary = Amber500,
  onSecondary = Slate950,
  secondaryContainer = Amber950,
  onSecondaryContainer = Amber400,
  tertiary = Emerald500,
  onTertiary = Slate950,
  background = Slate950,
  onBackground = CrispWhite,
  surface = Slate900,
  onSurface = Slate100,
  surfaceVariant = Slate800,
  onSurfaceVariant = Slate300,
  outline = Slate700,
  error = Red500,
  onError = CrispWhite,
)

@Composable
fun StrikeForceTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = StrikeForceDarkColorScheme,
    typography = StrikeForceTypography,
    content = content,
  )
}
