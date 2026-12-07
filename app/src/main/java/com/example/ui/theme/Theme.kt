package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = ElectricCyan,
    onPrimary = DeepInk,
    primaryContainer = Color(0xFF0A3D3F),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = SkyPulse,
    onSecondary = DeepInk,
    secondaryContainer = SlateCardDark,
    onSecondaryContainer = LightTextPrimary,
    tertiary = AmberWarning,
    background = DeepInk,
    onBackground = LightTextPrimary,
    surface = SlateSurfaceDark,
    onSurface = LightTextPrimary,
    surfaceVariant = SlateCardDark,
    onSurfaceVariant = LightTextSecondary,
    error = RoseError,
    onError = Color.White,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = SkyDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F3FF),
    onPrimaryContainer = Color(0xFF062C43),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = AmberWarning,
    background = LightCanvas,
    onBackground = InkPrimaryText,
    surface = LightSurface,
    onSurface = InkPrimaryText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = InkSecondaryText,
    error = RoseError,
    onError = Color.White,
  )

@Composable
fun NotifSolverTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = NotifSolverTypography,
    content = content,
  )
}
