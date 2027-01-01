package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.AppThemeMode

data class SanctuaryExtraColors(
    val goldAccent: Color,
    val goldContainer: Color,
    val cardBorder: Color,
    val paidText: Color,
    val paidContainer: Color,
    val openText: Color,
    val openContainer: Color,
    val heroScrimStart: Color,
    val heroScrimEnd: Color
)

val LocalSanctuaryColors = staticCompositionLocalOf {
    SanctuaryExtraColors(
        goldAccent = AntiqueGoldDark,
        goldContainer = AntiqueGoldTint,
        cardBorder = WarmBorder,
        paidText = StatusPaidGreen,
        paidContainer = StatusPaidBgLight,
        openText = StatusOpenCrimson,
        openContainer = StatusOpenBgLight,
        heroScrimStart = Color(0xCC07111F),
        heroScrimEnd = Color(0x590B1A30)
    )
}

private val LightColorScheme: ColorScheme = lightColorScheme(
    primary = SanctuaryNavy,
    onPrimary = Color.White,
    primaryContainer = SanctuaryNavySoft,
    onPrimaryContainer = SanctuaryNavy,
    secondary = AntiqueGoldDark,
    onSecondary = Color.White,
    secondaryContainer = AntiqueGoldTint,
    onSecondaryContainer = SanctuaryNavy,
    tertiary = AntiqueGold,
    onTertiary = SanctuaryNavyDeep,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = IvorySurface,
    onSurface = InkPrimary,
    surfaceVariant = IvoryVariant,
    onSurfaceVariant = InkSecondary,
    outline = WarmBorder,
    outlineVariant = Color(0xFFECE3D3),
    error = StatusOpenCrimson,
    onError = Color.White
)

private val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = AntiqueGoldLight,
    onPrimary = SanctuaryNavyDeep,
    primaryContainer = SanctuaryNavySurface,
    onPrimaryContainer = CreamText,
    secondary = AntiqueGold,
    onSecondary = SanctuaryNavyDeep,
    secondaryContainer = Color(0xFF2B2413),
    onSecondaryContainer = AntiqueGoldLight,
    tertiary = AntiqueGoldLight,
    onTertiary = SanctuaryNavyDeep,
    background = SanctuaryNavyDeep,
    onBackground = CreamText,
    surface = SanctuaryNavyElevated,
    onSurface = CreamText,
    surfaceVariant = SanctuaryNavySurface,
    onSurfaceVariant = SilverBlueText,
    outline = DarkBorder,
    outlineVariant = Color(0xFF1D3352),
    error = Color(0xFFFF8A8A),
    onError = SanctuaryNavyDeep
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PocketShulTheme(
    language: AppLanguage = AppLanguage.EN,
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (isDark) DarkColorScheme else LightColorScheme
    val extras = if (isDark) {
        SanctuaryExtraColors(
            goldAccent = AntiqueGoldLight,
            goldContainer = Color(0xFF2E2510),
            cardBorder = DarkBorder,
            paidText = Color(0xFF6AD5A4),
            paidContainer = StatusPaidBgDark,
            openText = Color(0xFFFF9696),
            openContainer = StatusOpenBgDark,
            heroScrimStart = Color(0xDD07111F),
            heroScrimEnd = Color(0x6607111F)
        )
    } else {
        SanctuaryExtraColors(
            goldAccent = AntiqueGoldDark,
            goldContainer = AntiqueGoldTint,
            cardBorder = WarmBorder,
            paidText = StatusPaidGreen,
            paidContainer = StatusPaidBgLight,
            openText = StatusOpenCrimson,
            openContainer = StatusOpenBgLight,
            heroScrimStart = Color(0xCC07111F),
            heroScrimEnd = Color(0x4D0B1A30)
        )
    }

    val direction = if (language == AppLanguage.HE) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalLayoutDirection provides direction,
        LocalSanctuaryColors provides extras
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = buildAppTypography(isHebrew = language == AppLanguage.HE),
            shapes = AppShapes,
            content = content
        )
    }
}
