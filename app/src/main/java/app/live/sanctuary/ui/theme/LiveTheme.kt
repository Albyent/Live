package app.live.sanctuary.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsControllerCompat
import app.live.sanctuary.domain.ThemePreference

val LocalLiveColors = staticCompositionLocalOf { LightLiveColors }

object LiveThemeTokens {
    val colors: LiveColorTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalLiveColors.current
}

/**
 * Editorial sanctuary typography:
 * - Warm serif for headings and Scripture quotes
 * - Crisp sans-serif for controls and UI labels
 * - Strict minimum FontWeight.Normal (400) for all text <= 14sp
 */
val LiveTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.4).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.15).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 29.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 19.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp
    )
)

/**
 * Specialized editorial & tabular styles with slashed zeros (`tnum, zero`)
 * for timers, budgets, streaks, and cooldown clocks.
 */
object LiveTextStyles {
    val scriptureQuote = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 28.sp,
        fontStyle = FontStyle.Normal
    )

    val scriptureReference = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.6.sp
    )

    val tabularHero = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontFeatureSettings = "tnum, zero"
    )

    val tabularDisplay = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontFeatureSettings = "tnum, zero"
    )

    val tabularMetric = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        fontFeatureSettings = "tnum, zero"
    )

    val tabularBody = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontFeatureSettings = "tnum, zero"
    )

    val tabularCaption = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum, zero"
    )
}

@Composable
fun LiveTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val tokens = if (useDark) DarkLiveColors else LightLiveColors

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = tokens.sage,
            onPrimary = tokens.onSage,
            primaryContainer = tokens.sageSoft,
            onPrimaryContainer = tokens.sageDeep,
            secondary = tokens.ochre,
            onSecondary = tokens.onOchre,
            secondaryContainer = tokens.ochreSoft,
            onSecondaryContainer = tokens.ochre,
            error = tokens.terracotta,
            onError = tokens.onTerracotta,
            errorContainer = tokens.terracottaSoft,
            onErrorContainer = tokens.terracotta,
            background = tokens.canvas,
            onBackground = tokens.ink,
            surface = tokens.surface,
            onSurface = tokens.ink,
            surfaceVariant = tokens.well,
            onSurfaceVariant = tokens.mutedInk,
            surfaceContainerLowest = tokens.canvas,
            surfaceContainerLow = tokens.surface,
            surfaceContainer = tokens.card,
            surfaceContainerHigh = tokens.well,
            surfaceContainerHighest = tokens.well,
            outline = tokens.border,
            outlineVariant = tokens.borderSubtle
        )
    } else {
        lightColorScheme(
            primary = tokens.sage,
            onPrimary = tokens.onSage,
            primaryContainer = tokens.sageSoft,
            onPrimaryContainer = tokens.sageDeep,
            secondary = tokens.ochre,
            onSecondary = tokens.onOchre,
            secondaryContainer = tokens.ochreSoft,
            onSecondaryContainer = tokens.ochre,
            error = tokens.terracotta,
            onError = tokens.onTerracotta,
            errorContainer = tokens.terracottaSoft,
            onErrorContainer = tokens.terracotta,
            background = tokens.canvas,
            onBackground = tokens.ink,
            surface = tokens.surface,
            onSurface = tokens.ink,
            surfaceVariant = tokens.well,
            onSurfaceVariant = tokens.mutedInk,
            surfaceContainerLowest = tokens.card,
            surfaceContainerLow = tokens.surface,
            surfaceContainer = tokens.canvas,
            surfaceContainerHigh = tokens.well,
            surfaceContainerHighest = tokens.well,
            outline = tokens.border,
            outlineVariant = tokens.borderSubtle
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val insetsController = WindowInsetsControllerCompat(window, view)
            insetsController.isAppearanceLightStatusBars = !useDark
            insetsController.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(LocalLiveColors provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LiveTypography,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
