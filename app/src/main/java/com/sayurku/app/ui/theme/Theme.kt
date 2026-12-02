package com.sayurku.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class SayurStatusColors(
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val onInfo: Color,
    val infoContainer: Color,
    val onInfoContainer: Color
)

val LocalSayurStatusColors = staticCompositionLocalOf {
    SayurStatusColors(
        danger = StatusDangerRed,
        onDanger = StatusDangerOnRed,
        dangerContainer = StatusDangerContainerLight,
        onDangerContainer = StatusDangerOnContainerLight,
        warning = StatusWarningOrange,
        onWarning = StatusWarningOnOrange,
        warningContainer = StatusWarningContainerLight,
        onWarningContainer = StatusWarningOnContainerLight,
        info = StatusInfoBlue,
        onInfo = StatusInfoOnBlue,
        infoContainer = StatusInfoContainerLight,
        onInfoContainer = StatusInfoOnContainerLight
    )
}

private val LightSayurColorScheme = lightColorScheme(
    primary = SayurGreenPrimaryLight,
    onPrimary = SayurGreenOnPrimaryLight,
    primaryContainer = SayurGreenPrimaryContainerLight,
    onPrimaryContainer = SayurGreenOnPrimaryContainerLight,
    secondary = SayurGreenSecondaryLight,
    onSecondary = SayurGreenOnSecondaryLight,
    secondaryContainer = SayurGreenSecondaryContainerLight,
    onSecondaryContainer = SayurGreenOnSecondaryContainerLight,
    background = SayurBackgroundLight,
    onBackground = SayurOnBackgroundLight,
    surface = SayurSurfaceLight,
    onSurface = SayurOnSurfaceLight,
    surfaceVariant = SayurSurfaceVariantLight,
    onSurfaceVariant = SayurOnSurfaceVariantLight,
    outline = SayurOutlineLight,
    error = StatusDangerRed,
    onError = StatusDangerOnRed,
    errorContainer = StatusDangerContainerLight,
    onErrorContainer = StatusDangerOnContainerLight
)

private val DarkSayurColorScheme = darkColorScheme(
    primary = SayurGreenPrimaryDark,
    onPrimary = SayurGreenOnPrimaryDark,
    primaryContainer = SayurGreenPrimaryContainerDark,
    onPrimaryContainer = SayurGreenOnPrimaryContainerDark,
    secondary = SayurGreenSecondaryDark,
    onSecondary = SayurGreenOnSecondaryDark,
    secondaryContainer = SayurGreenSecondaryContainerDark,
    onSecondaryContainer = SayurGreenOnSecondaryContainerDark,
    background = SayurBackgroundDark,
    onBackground = SayurOnBackgroundDark,
    surface = SayurSurfaceDark,
    onSurface = SayurOnSurfaceDark,
    surfaceVariant = SayurSurfaceVariantDark,
    onSurfaceVariant = SayurOnSurfaceVariantDark,
    outline = SayurOutlineDark,
    error = StatusDangerRed,
    onError = StatusDangerOnRed,
    errorContainer = StatusDangerContainerDark,
    onErrorContainer = StatusDangerOnContainerDark
)

@Composable
fun SayurKuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkSayurColorScheme else LightSayurColorScheme
    val statusColors = if (darkTheme) {
        SayurStatusColors(
            danger = StatusDangerRed,
            onDanger = StatusDangerOnRed,
            dangerContainer = StatusDangerContainerDark,
            onDangerContainer = StatusDangerOnContainerDark,
            warning = StatusWarningOrange,
            onWarning = StatusWarningOnOrange,
            warningContainer = StatusWarningContainerDark,
            onWarningContainer = StatusWarningOnContainerDark,
            info = StatusInfoBlue,
            onInfo = StatusInfoOnBlue,
            infoContainer = StatusInfoContainerDark,
            onInfoContainer = StatusInfoOnContainerDark
        )
    } else {
        SayurStatusColors(
            danger = StatusDangerRed,
            onDanger = StatusDangerOnRed,
            dangerContainer = StatusDangerContainerLight,
            onDangerContainer = StatusDangerOnContainerLight,
            warning = StatusWarningOrange,
            onWarning = StatusWarningOnOrange,
            warningContainer = StatusWarningContainerLight,
            onWarningContainer = StatusWarningOnContainerLight,
            info = StatusInfoBlue,
            onInfo = StatusInfoOnBlue,
            infoContainer = StatusInfoContainerLight,
            onInfoContainer = StatusInfoOnContainerLight
        )
    }

    CompositionLocalProvider(LocalSayurStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SayurTypography,
            content = content
        )
    }
}

object SayurThemeExtras {
    val statusColors: SayurStatusColors
        @Composable
        get() = LocalSayurStatusColors.current
}
