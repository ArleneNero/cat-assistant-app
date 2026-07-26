package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = ProfessionalPrimary,
    onPrimary = ProfessionalOnPrimary,
    secondary = ProfessionalSurface,
    onSecondary = ProfessionalPrimary,
    background = ProfessionalBackground,
    onBackground = ProfessionalPrimary,
    surface = ProfessionalSurface,
    onSurface = ProfessionalPrimary,
    surfaceVariant = ProfessionalBorder,
    onSurfaceVariant = ProfessionalTextSecondary,
    outline = ProfessionalBorder
  )

private val LightColorScheme = lightColorScheme(
  primary = Color(0xFF1E1F20),
  onPrimary = Color(0xFFFFFFFF),
  secondary = Color(0xFFF2F2F2),
  onSecondary = Color(0xFF1E1F20),
  background = Color(0xFFFFFFFF),
  onBackground = Color(0xFF1E1F20),
  surface = Color(0xFFF7F7F7),
  onSurface = Color(0xFF1E1F20),
  surfaceVariant = Color(0xFFE2E2E2),
  onSurfaceVariant = Color(0xFF5F6368),
  outline = Color(0xFFD2D2D2)
)

@Composable
fun CatAssistantTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Dynamic color is available on Android 12+
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  CatAssistantTheme(darkTheme = darkTheme, content = content)
}
