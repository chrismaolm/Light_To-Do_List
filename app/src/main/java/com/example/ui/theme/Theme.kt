package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.model.ThemeMode

private val BaseLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer
)

private val BaseDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

@Immutable
data class SettingIconTint(
    val container: Color,
    val content: Color
)

@Immutable
data class SettingIconPalette(
    val appearance: SettingIconTint,
    val notifications: SettingIconTint,
    val allTasks: SettingIconTint,
    val completedTasks: SettingIconTint,
    val cleanup: SettingIconTint,
    val account: SettingIconTint
)

@Immutable
data class SemanticColors(
    val isDark: Boolean,
    val priorityHigh: Color,
    val priorityMedium: Color,
    val priorityLow: Color,
    val starAccent: Color,
    val completedCheck: Color,
    val glassSurface: Color,
    val glassScrim: Color,
    val islandSurface: Color,
    val settingIcons: SettingIconPalette
)

private val LightSettingIcons = SettingIconPalette(
    appearance = SettingIconTint(SettingAppearanceBgLight, SettingAppearanceFgLight),
    notifications = SettingIconTint(SettingNotifyBgLight, SettingNotifyFgLight),
    allTasks = SettingIconTint(SettingAllBgLight, SettingAllFgLight),
    completedTasks = SettingIconTint(SettingDoneBgLight, SettingDoneFgLight),
    cleanup = SettingIconTint(SettingCleanBgLight, SettingCleanFgLight),
    account = SettingIconTint(SettingAccountBgLight, SettingAccountFgLight)
)

private val DarkSettingIcons = SettingIconPalette(
    appearance = SettingIconTint(SettingAppearanceBgDark, SettingAppearanceFgDark),
    notifications = SettingIconTint(SettingNotifyBgDark, SettingNotifyFgDark),
    allTasks = SettingIconTint(SettingAllBgDark, SettingAllFgDark),
    completedTasks = SettingIconTint(SettingDoneBgDark, SettingDoneFgDark),
    cleanup = SettingIconTint(SettingCleanBgDark, SettingCleanFgDark),
    account = SettingIconTint(SettingAccountBgDark, SettingAccountFgDark)
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticColors(
        isDark = false,
        priorityHigh = PriorityHighLight,
        priorityMedium = PriorityMediumLight,
        priorityLow = PriorityLowLight,
        starAccent = StarAmberLight,
        completedCheck = LightTertiary,
        glassSurface = LightSurfaceContainerLowest.copy(alpha = 0.86f),
        glassScrim = LightBackground.copy(alpha = 0.36f),
        islandSurface = LightSurfaceContainerLowest,
        settingIcons = LightSettingIcons
    )
}

@Composable
fun QingDanTheme(
    themeMode: ThemeMode,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val targetScheme = if (isDark) BaseDarkColorScheme else BaseLightColorScheme
    val duration = if (reduceMotion) 0 else 220

    val animatedScheme = animateColorScheme(targetScheme, duration)
    val islandColor = animateColorAsState(
        if (isDark) DarkSurfaceContainerLow else LightSurfaceContainerLowest,
        tween(duration),
        label = "islandSurface"
    ).value

    val semanticColors = SemanticColors(
        isDark = isDark,
        priorityHigh = animateColorAsState(
            if (isDark) PriorityHighDark else PriorityHighLight,
            tween(duration),
            label = "priorityHigh"
        ).value,
        priorityMedium = animateColorAsState(
            if (isDark) PriorityMediumDark else PriorityMediumLight,
            tween(duration),
            label = "priorityMedium"
        ).value,
        priorityLow = animateColorAsState(
            if (isDark) PriorityLowDark else PriorityLowLight,
            tween(duration),
            label = "priorityLow"
        ).value,
        starAccent = animateColorAsState(
            if (isDark) StarAmberDark else StarAmberLight,
            tween(duration),
            label = "starAccent"
        ).value,
        completedCheck = animateColorAsState(
            if (isDark) DarkTertiary else LightTertiary,
            tween(duration),
            label = "completedCheck"
        ).value,
        glassSurface = if (isDark) {
            DarkSurfaceContainerHigh.copy(alpha = 0.86f)
        } else {
            LightSurfaceContainerLowest.copy(alpha = 0.86f)
        },
        glassScrim = if (isDark) {
            DarkBackground.copy(alpha = 0.42f)
        } else {
            LightBackground.copy(alpha = 0.34f)
        },
        islandSurface = islandColor,
        settingIcons = if (isDark) DarkSettingIcons else LightSettingIcons
    )

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = QingDanTypography,
            shapes = QingDanShapes,
            content = content
        )
    }
}

@Composable
private fun animateColorScheme(target: ColorScheme, durationMillis: Int): ColorScheme {
    val spec = tween<Color>(durationMillis)
    return target.copy(
        primary = animateColorAsState(target.primary, spec, label = "primary").value,
        onPrimary = animateColorAsState(target.onPrimary, spec, label = "onPrimary").value,
        primaryContainer = animateColorAsState(target.primaryContainer, spec, label = "primaryContainer").value,
        onPrimaryContainer = animateColorAsState(target.onPrimaryContainer, spec, label = "onPrimaryContainer").value,
        secondary = animateColorAsState(target.secondary, spec, label = "secondary").value,
        onSecondary = animateColorAsState(target.onSecondary, spec, label = "onSecondary").value,
        secondaryContainer = animateColorAsState(target.secondaryContainer, spec, label = "secondaryContainer").value,
        onSecondaryContainer = animateColorAsState(target.onSecondaryContainer, spec, label = "onSecondaryContainer").value,
        tertiary = animateColorAsState(target.tertiary, spec, label = "tertiary").value,
        onTertiary = animateColorAsState(target.onTertiary, spec, label = "onTertiary").value,
        tertiaryContainer = animateColorAsState(target.tertiaryContainer, spec, label = "tertiaryContainer").value,
        onTertiaryContainer = animateColorAsState(target.onTertiaryContainer, spec, label = "onTertiaryContainer").value,
        background = animateColorAsState(target.background, spec, label = "background").value,
        onBackground = animateColorAsState(target.onBackground, spec, label = "onBackground").value,
        surface = animateColorAsState(target.surface, spec, label = "surface").value,
        onSurface = animateColorAsState(target.onSurface, spec, label = "onSurface").value,
        surfaceVariant = animateColorAsState(target.surfaceVariant, spec, label = "surfaceVariant").value,
        onSurfaceVariant = animateColorAsState(target.onSurfaceVariant, spec, label = "onSurfaceVariant").value,
        surfaceContainerLowest = animateColorAsState(target.surfaceContainerLowest, spec, label = "surfaceLowest").value,
        surfaceContainerLow = animateColorAsState(target.surfaceContainerLow, spec, label = "surfaceLow").value,
        surfaceContainer = animateColorAsState(target.surfaceContainer, spec, label = "surfaceContainer").value,
        surfaceContainerHigh = animateColorAsState(target.surfaceContainerHigh, spec, label = "surfaceHigh").value,
        surfaceContainerHighest = animateColorAsState(target.surfaceContainerHighest, spec, label = "surfaceHighest").value,
        outline = animateColorAsState(target.outline, spec, label = "outline").value,
        outlineVariant = animateColorAsState(target.outlineVariant, spec, label = "outlineVariant").value,
        error = animateColorAsState(target.error, spec, label = "error").value,
        onError = animateColorAsState(target.onError, spec, label = "onError").value,
        errorContainer = animateColorAsState(target.errorContainer, spec, label = "errorContainer").value,
        onErrorContainer = animateColorAsState(target.onErrorContainer, spec, label = "onErrorContainer").value
    )
}
