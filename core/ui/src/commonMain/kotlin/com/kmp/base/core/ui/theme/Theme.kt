package com.kmp.base.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf

val LocalCustomColors = compositionLocalOf { CustomColors() }
val LocalCustomTypography = compositionLocalOf { CustomTypography() }

val DarkColorScheme = darkColorScheme(
    primary = PrimaryColor,
    onPrimary = TextOnDarkColor,
    background = TextPrimaryColor,
    surface = TextPrimaryColor,
)

val LightColorScheme = lightColorScheme(
    primary = PrimaryColor,
    onPrimary = TextOnLightColor,
    background = PrimaryBackgroundColor,
    surface = SurfacePrimaryBackgroundColor,
)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    languageCode: String = "en",
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val customColors = if (darkTheme) DarkCustomColors else LightCustomColors
    val customTypography = createCustomTypography(customColors)

    // Optional: We can add logic here to override system locale if the library supports it
    // For now, the key(languageCode) in App.kt is the primary driver for resource re-fetching.

    CompositionLocalProvider(
        LocalCustomColors provides customColors,
        LocalCustomTypography provides customTypography
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}

object AppTheme {
    val colors: CustomColors
        @Composable
        @ReadOnlyComposable
        get() = LocalCustomColors.current

    val typography: CustomTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalCustomTypography.current
}
