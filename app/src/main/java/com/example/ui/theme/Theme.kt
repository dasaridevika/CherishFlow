package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = CosmicPrimary,
    secondary = CosmicSecondary,
    tertiary = CosmicTertiary,
    background = CosmicBackground,
    surface = CosmicSurface,
    onPrimary = CosmicBackground,
    onSecondary = CosmicBackground,
    onBackground = LightText,
    onSurface = LightText,
    onSurfaceVariant = CosmicMutedText
  )

private val LightColorScheme =
  lightColorScheme(
    primary = CoralPrimary,
    secondary = SoftLavender,
    tertiary = PeachAccent,
    background = WarmCreamBackground,
    surface = CardSurface,
    onPrimary = CardSurface,
    onSecondary = DarkText,
    onTertiary = DarkText,
    onBackground = DarkText,
    onSurface = DarkText,
    onSurfaceVariant = MutedText
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force dark theme as the default premium experience
  // Dynamic color selection is disabled by default for CherishFlow to preserve the custom hand-picked artistic palettes!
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

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
