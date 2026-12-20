package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.MatrixPalettePreset

@Immutable
data class MatrixExtras(
  val glowPrimary: Color = MatrixGreen,
  val glowAccent: Color = MatrixGreenMint,
  val glowDim: Color = MatrixGreenDim,
  val cardGlass: Color = MatrixSurfaceCard,
  val cardBorder: Color = MatrixGreenBorder,
  val voidBg: Color = MatrixVoid,
)

val LocalMatrixExtras = staticCompositionLocalOf { MatrixExtras() }

private val MatrixShapes = Shapes(
  extraSmall = RoundedCornerShape(4.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun MatrixRadioTheme(
  palette: MatrixPalettePreset = MatrixPalettePreset.CLASSIC_GREEN,
  content: @Composable () -> Unit,
) {
  val primary = Color(palette.primaryHex)
  val accent = Color(palette.accentHex)
  val dim = Color(palette.dimHex)
  val bg = Color(palette.bgHex)
  val surface = Color(palette.surfaceHex)

  val colorScheme = darkColorScheme(
    primary = primary,
    onPrimary = Color(0xFF001A06),
    primaryContainer = dim.copy(alpha = 0.35f),
    onPrimaryContainer = accent,
    secondary = accent,
    onSecondary = Color(0xFF001A06),
    secondaryContainer = surface.copy(alpha = 0.9f),
    onSecondaryContainer = accent,
    tertiary = MatrixCyan,
    onTertiary = Color(0xFF00181D),
    background = bg,
    onBackground = MatrixTextPrimary,
    surface = surface,
    onSurface = MatrixTextPrimary,
    surfaceVariant = surface.copy(alpha = 0.8f),
    onSurfaceVariant = MatrixTextSecondary,
    outline = primary.copy(alpha = 0.42f),
    outlineVariant = primary.copy(alpha = 0.18f),
    error = MatrixError,
    onError = Color(0xFF1A0005),
  )

  val extras = MatrixExtras(
    glowPrimary = primary,
    glowAccent = accent,
    glowDim = dim,
    cardGlass = surface.copy(alpha = 0.78f),
    cardBorder = primary.copy(alpha = 0.36f),
    voidBg = bg,
  )

  CompositionLocalProvider(LocalMatrixExtras provides extras) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = MatrixTypography,
      shapes = MatrixShapes,
      content = content,
    )
  }
}
