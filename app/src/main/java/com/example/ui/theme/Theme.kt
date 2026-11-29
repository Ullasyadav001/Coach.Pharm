package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightCoachPharmScheme = lightColorScheme(
  primary = ClinicalTeal,
  onPrimary = Color.White,
  primaryContainer = ClinicalTealContainer,
  onPrimaryContainer = OnClinicalTealContainer,
  secondary = DoctorCobalt,
  onSecondary = Color.White,
  secondaryContainer = DoctorCobaltContainer,
  onSecondaryContainer = OnDoctorCobaltContainer,
  tertiary = VerifiedEmerald,
  onTertiary = Color.White,
  tertiaryContainer = VerifiedEmeraldContainer,
  onTertiaryContainer = OnVerifiedEmeraldContainer,
  error = BlockedCrimson,
  onError = Color.White,
  errorContainer = BlockedCrimsonContainer,
  onErrorContainer = OnBlockedCrimsonContainer,
  background = PorcelainBg,
  onBackground = InkDark,
  surface = PureSurface,
  onSurface = InkDark,
  surfaceVariant = SoftSlateSurface,
  onSurfaceVariant = InkMuted,
  outline = SlateBorder,
)

private val DarkCoachPharmScheme = darkColorScheme(
  primary = ClinicalTealLight,
  onPrimary = Color(0xFF00373A),
  primaryContainer = Color(0xFF004F54),
  onPrimaryContainer = Color(0xFF9EF2F2),
  secondary = Color(0xFF93C5FD),
  onSecondary = Color(0xFF0A2558),
  secondaryContainer = Color(0xFF1E3A8A),
  onSecondaryContainer = Color(0xFFDBEAFE),
  tertiary = Color(0xFF34D399),
  onTertiary = Color(0xFF003825),
  tertiaryContainer = Color(0xFF065F46),
  onTertiaryContainer = Color(0xFFD1FAE5),
  error = Color(0xFFFCA5A5),
  onError = Color(0xFF7F1D1D),
  errorContainer = Color(0xFF7F1D1D),
  onErrorContainer = Color(0xFFFEE2E2),
  background = DeepSlateBg,
  onBackground = IceText,
  surface = DeepSlateSurface,
  onSurface = IceText,
  surfaceVariant = DeepSlateElevated,
  onSurfaceVariant = MutedIceText,
  outline = DeepSlateBorder,
)

val CoachPharmShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CoachPharmTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> DarkCoachPharmScheme
    else -> LightCoachPharmScheme
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = CoachPharmTypography,
    shapes = CoachPharmShapes,
    content = content,
  )
}
