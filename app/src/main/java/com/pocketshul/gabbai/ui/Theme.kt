package com.pocketshul.gabbai.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.data.DateStyle
import com.pocketshul.gabbai.data.Design
import com.pocketshul.gabbai.design.BuiltInThemes
import com.pocketshul.gabbai.design.FontChoice
import com.pocketshul.gabbai.design.Palette
import com.pocketshul.gabbai.design.Surface
import com.pocketshul.gabbai.design.ThemeSpec

/** The palette as Compose colors. */
class ShulColors(val palette: Palette) {
    val background = palette.background.color()
    val surface = palette.surface.color()
    val surfaceVariant = palette.surfaceVariant.color()
    val text = palette.text.color()
    val muted = palette.mutedText.color()
    val primary = palette.primary.color()
    val onPrimary = palette.onPrimary.color()
    val accent = palette.accent.color()
    val accentContainer = palette.accentContainer.color()
    val onAccentContainer = palette.onAccentContainer.color()
    val border = palette.border.color()
    val hero = palette.hero.color()
    val heroEnd = palette.heroEnd.color()
    val onHero = palette.onHero.color()
    val heroAccent = palette.heroAccent.color()
    val paid = palette.paid.color()
    val paidContainer = palette.paidContainer.color()
    val open = palette.open.color()
    val openContainer = palette.openContainer.color()
    val error = palette.error.color()
    val onError = palette.onError.color()
}

fun Int.color(): Color = Color(0xFF000000.toInt() or this)

private val Default = BuiltInThemes.all.first()
val LocalColors = staticCompositionLocalOf { ShulColors(Palette.of(Default, dark = false, highContrast = false)) }
val LocalSpec = staticCompositionLocalOf { Default }
val LocalFormat = staticCompositionLocalOf { Format(hebrew = false, clock24 = true, DateStyle.HEBREW_FIRST, "$") }

/** The device's text size, before a theme scales it. Keeps nested themes from scaling twice. */
private val LocalBaseTextSize = staticCompositionLocalOf<Float?> { null }

/** Lays [content] out on a canvas of its own and draws it [scale] times as large, regardless of the device's text size. */
@Composable
fun Miniature(scale: Float, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * scale, 1f), LocalBaseTextSize provides 1f, content = content)
}

/** The text in the current language. */
@Composable
@ReadOnlyComposable
operator fun Tr.invoke(): String = this[LocalFormat.current.hebrew]

/** Standard gaps, scaled by the theme's spacing. */
@Composable
@ReadOnlyComposable
fun gap(base: Int): Dp = (base * LocalSpec.current.spacing.scale).dp

@OptIn(ExperimentalTextApi::class)
private fun variable(resource: Int, vararg weights: Int): FontFamily = FontFamily(
    weights.map { w ->
        if (Build.VERSION.SDK_INT >= 26) Font(resource, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
        else Font(resource, FontWeight(w))
    },
)

object Fonts {
    val frankRuhl by lazy { variable(R.font.frank_ruhl_libre, 400, 500, 700) }
    val heebo by lazy { variable(R.font.heebo, 400, 500, 700) }
    val rubik by lazy { variable(R.font.rubik, 400, 500, 700) }
    val assistant by lazy { variable(R.font.assistant, 400, 600, 800) }
    val cormorant by lazy { variable(R.font.cormorant_garamond, 500, 700) }
    val david by lazy { FontFamily(Font(R.font.david_libre_regular, FontWeight.Normal), Font(R.font.david_libre_bold, FontWeight.Bold)) }
    val suez by lazy { FontFamily(Font(R.font.suez_one, FontWeight.Normal)) }

    fun display(choice: FontChoice, hebrew: Boolean): FontFamily = when (choice) {
        FontChoice.CLASSIC -> frankRuhl
        FontChoice.TRADITIONAL -> david
        FontChoice.MODERN -> heebo
        FontChoice.ROUNDED -> rubik
        FontChoice.CLEAN -> assistant
        // Cormorant has no Hebrew letters; Frank Ruhl is its natural partner.
        FontChoice.ELEGANT -> if (hebrew) frankRuhl else cormorant
        FontChoice.MONUMENTAL -> suez
    }

    fun body(choice: FontChoice): FontFamily = when (choice) {
        FontChoice.TRADITIONAL -> david
        FontChoice.ROUNDED -> rubik
        FontChoice.CLEAN, FontChoice.ELEGANT -> assistant
        else -> heebo
    }
}

private fun typography(choice: FontChoice, hebrew: Boolean): Typography {
    val display = Fonts.display(choice, hebrew)
    val body = Fonts.body(choice)
    val heavy = if (choice == FontChoice.MONUMENTAL) FontWeight.Normal else FontWeight.Bold
    fun style(family: FontFamily, weight: FontWeight, size: Int, line: Int) =
        TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, textDirection = TextDirection.ContentOrLtr.takeIf { !hebrew } ?: TextDirection.ContentOrRtl)
    return Typography(
        displayLarge = style(display, heavy, 44, 50),
        displayMedium = style(display, heavy, 34, 40),
        displaySmall = style(display, heavy, 28, 34),
        headlineLarge = style(display, heavy, 26, 32),
        headlineMedium = style(display, heavy, 22, 28),
        headlineSmall = style(display, heavy, 19, 25),
        titleLarge = style(body, FontWeight.Bold, 18, 24),
        titleMedium = style(body, FontWeight.Medium, 16, 22),
        titleSmall = style(body, FontWeight.Medium, 14, 20),
        bodyLarge = style(body, FontWeight.Normal, 16, 23),
        bodyMedium = style(body, FontWeight.Normal, 14, 20),
        bodySmall = style(body, FontWeight.Normal, 13, 18),
        labelLarge = style(body, FontWeight.Medium, 14, 18),
        labelMedium = style(body, FontWeight.Medium, 13, 17),
        labelSmall = style(body, FontWeight.Medium, 12, 16),
    )
}

@Composable
fun Design.isDark(spec: ThemeSpec): Boolean = spec.isDark(mode, isSystemInDarkTheme())

/** Applies the design chosen for [surface]. */
@Composable
fun ShulTheme(design: Design, surface: Surface, format: Format, content: @Composable () -> Unit) {
    val spec = design.theme(surface)
    val dark = if (surface == Surface.SHABBAT) design.shabbatDark else design.isDark(spec)
    ShulTheme(spec, dark, design.highContrast || surface == Surface.SHABBAT, format, design.textScale, content)
}

@Composable
fun ShulTheme(spec: ThemeSpec, dark: Boolean, highContrast: Boolean, format: Format, textScale: Float = 1f, content: @Composable () -> Unit) {
    val colors = remember(spec, dark, highContrast) { ShulColors(Palette.of(spec, dark, highContrast)) }
    val scheme = remember(colors) {
        with(colors) {
            (if (dark) darkColorScheme() else lightColorScheme()).copy(
                primary = primary, onPrimary = onPrimary, primaryContainer = accentContainer, onPrimaryContainer = onAccentContainer,
                secondary = accent, onSecondary = surface, secondaryContainer = accentContainer, onSecondaryContainer = onAccentContainer,
                tertiary = accent, onTertiary = surface, tertiaryContainer = accentContainer, onTertiaryContainer = onAccentContainer,
                background = background, onBackground = text, surface = surface, onSurface = text, surfaceVariant = surfaceVariant, onSurfaceVariant = muted,
                surfaceContainerLowest = background, surfaceContainerLow = surface, surfaceContainer = surface, surfaceContainerHigh = surface,
                surfaceContainerHighest = surfaceVariant, surfaceTint = surface, outline = muted, outlineVariant = border, error = error, onError = onError,
                inverseSurface = text, inverseOnSurface = background, inversePrimary = accentContainer,
            )
        }
    }
    val type = remember(spec.font, format.hebrew) { typography(spec.font, format.hebrew) }
    val shapes = remember(spec.cornerRadius) {
        val r = spec.cornerRadius
        Shapes(
            RoundedCornerShape((r * 0.3f).dp), RoundedCornerShape((r * 0.5f).dp), RoundedCornerShape((r * 0.75f).dp), RoundedCornerShape(r.dp), RoundedCornerShape((r * 1.2f).coerceAtMost(28f).dp),
        )
    }
    val density = LocalDensity.current
    val base = LocalBaseTextSize.current ?: density.fontScale
    val scale = (spec.textScale * textScale).coerceIn(0.8f, 1.8f)
    CompositionLocalProvider(
        LocalColors provides colors,
        LocalSpec provides spec,
        LocalFormat provides format,
        LocalLayoutDirection provides if (format.hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalDensity provides Density(density.density, base * scale),
        LocalBaseTextSize provides base,
    ) {
        MaterialTheme(colorScheme = scheme, typography = type, shapes = shapes, content = content)
    }
}
