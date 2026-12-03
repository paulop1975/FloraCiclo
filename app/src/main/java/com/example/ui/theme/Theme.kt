package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class FloraPhaseColors(
    val menstruationFill: Color,
    val menstruationStrong: Color,
    val predictedPeriodFill: Color,
    val fertileFill: Color,
    val fertileStrong: Color,
    val ovulationFill: Color,
    val ovulationStrong: Color,
    val lutealFill: Color,
    val lutealStrong: Color,
    val neutralFill: Color,
    val neutralStrong: Color,
    val iconBadgeBg: Color
)

private val LightFloraPhaseColors = FloraPhaseColors(
    menstruationFill = PhaseMenstruationFill,
    menstruationStrong = PhaseMenstruationStrong,
    predictedPeriodFill = PhaseMenstruationFill.copy(alpha = 0.28f),
    fertileFill = PhaseFertileFill,
    fertileStrong = PhaseFertileStrong,
    ovulationFill = PhaseOvulationFill,
    ovulationStrong = PhaseOvulationStrong,
    lutealFill = PhaseLutealFill,
    lutealStrong = PhaseLutealStrong,
    neutralFill = PhaseNeutralFill,
    neutralStrong = PhaseNeutralStrong,
    iconBadgeBg = Color.White.copy(alpha = 0.82f)
)

private val DarkFloraPhaseColors = FloraPhaseColors(
    menstruationFill = DarkPhaseMenstruationFill,
    menstruationStrong = DarkPhaseMenstruationStrong,
    predictedPeriodFill = DarkPhasePredictedFill,
    fertileFill = DarkPhaseFertileFill,
    fertileStrong = DarkPhaseFertileStrong,
    ovulationFill = DarkPhaseOvulationFill,
    ovulationStrong = DarkPhaseOvulationStrong,
    lutealFill = DarkPhaseLutealFill,
    lutealStrong = DarkPhaseLutealStrong,
    neutralFill = DarkPhaseNeutralFill,
    neutralStrong = DarkPhaseNeutralStrong,
    iconBadgeBg = DarkPlumBackground.copy(alpha = 0.65f)
)

val LocalFloraPhaseColors = staticCompositionLocalOf { LightFloraPhaseColors }

private val FloraLightColorScheme = lightColorScheme(
    primary = DustyRosePrimary,
    onPrimary = DustyRoseOnPrimary,
    primaryContainer = SoftRoseContainer,
    onPrimaryContainer = DeepRoseOnContainer,
    secondary = BotanicalSageSecondary,
    onSecondary = BotanicalSageOnSecondary,
    secondaryContainer = SoftSageContainer,
    onSecondaryContainer = DeepSageOnContainer,
    tertiary = SoftLavenderTertiary,
    onTertiary = SoftLavenderOnTertiary,
    tertiaryContainer = SoftLavenderContainer,
    onTertiaryContainer = DeepLavenderOnContainer,
    background = IvoryBackground,
    onBackground = DeepPlumText,
    surface = CardWhite,
    onSurface = DeepPlumText,
    surfaceVariant = WhisperRoseSurface,
    onSurfaceVariant = MutedMauveText,
    outline = SoftBorder,
    outlineVariant = SoftPetalContainer,
    error = ErrorRose,
    onError = Color.White,
    errorContainer = ErrorContainerRose,
    onErrorContainer = OnErrorContainerRose
)

private val FloraDarkColorScheme = darkColorScheme(
    primary = DarkRosePrimary,
    onPrimary = DarkRoseOnPrimary,
    primaryContainer = DarkRoseContainer,
    onPrimaryContainer = DarkRoseOnContainer,
    secondary = DarkSageSecondary,
    onSecondary = DarkSageOnSecondary,
    secondaryContainer = DarkSageContainer,
    onSecondaryContainer = DarkSageOnContainer,
    tertiary = DarkLavenderTertiary,
    onTertiary = DarkLavenderOnTertiary,
    tertiaryContainer = DarkLavenderContainer,
    onTertiaryContainer = DarkLavenderOnContainer,
    background = DarkPlumBackground,
    onBackground = DarkIvoryText,
    surface = DarkPlumSurface,
    onSurface = DarkIvoryText,
    surfaceVariant = DarkPlumSurfaceVariant,
    onSurfaceVariant = DarkMutedMauve,
    outline = DarkPlumOutline,
    outlineVariant = DarkPlumOutlineVariant,
    error = DarkErrorRose,
    onError = DarkOnErrorRose,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

val FloraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FloraCicloTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FloraDarkColorScheme else FloraLightColorScheme
    val phaseColors = if (darkTheme) DarkFloraPhaseColors else LightFloraPhaseColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalFloraPhaseColors provides phaseColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = FloraShapes,
            content = content
        )
    }
}
