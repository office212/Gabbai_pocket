package com.pocketshul.gabbai.design

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Color arithmetic on 0xRRGGBB integers, after the WCAG definitions. */
object Colors {
    const val WHITE = 0xFFFFFF
    const val BLACK = 0x000000

    private fun channel(color: Int, shift: Int) = color shr shift and 0xFF

    fun luminance(color: Int): Double {
        fun linear(c: Int): Double = (c / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * linear(channel(color, 16)) + 0.7152 * linear(channel(color, 8)) + 0.0722 * linear(channel(color, 0))
    }

    fun contrast(a: Int, b: Int): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }

    /** [amount] = 0 gives [from], 1 gives [to]. */
    fun mix(from: Int, to: Int, amount: Double): Int {
        fun c(shift: Int) = (channel(from, shift) + (channel(to, shift) - channel(from, shift)) * amount).roundToInt().coerceIn(0, 255) shl shift
        return c(16) or c(8) or c(0)
    }

    /** The color nearest to [color] that reaches [ratio] against every one of [backgrounds]. */
    fun readable(color: Int, ratio: Double, vararg backgrounds: Int): Int {
        fun worst(c: Int) = backgrounds.minOf { contrast(c, it) }
        if (worst(color) >= ratio) return color
        val target = if (worst(WHITE) >= worst(BLACK)) WHITE else BLACK
        for (step in 1..50) mix(color, target, step / 50.0).let { if (worst(it) >= ratio) return it }
        return target
    }

    fun isLight(color: Int): Boolean = contrast(color, BLACK) > contrast(color, WHITE)
}

/** Every color used on screen. Text colors are guaranteed readable on the surfaces they are named after. */
data class Palette(
    val isDark: Boolean,
    val background: Int,
    val surface: Int,
    val surfaceVariant: Int,
    val text: Int,
    val mutedText: Int,
    val primary: Int,
    val onPrimary: Int,
    val accent: Int,
    val accentContainer: Int,
    val onAccentContainer: Int,
    val border: Int,
    val hero: Int,
    val heroEnd: Int,
    val onHero: Int,
    val heroAccent: Int,
    val paid: Int,
    val paidContainer: Int,
    val open: Int,
    val openContainer: Int,
    val error: Int,
    val onError: Int,
) {
    companion object {
        private const val GREEN = 0x1B7A54
        private const val RED = 0xB33838

        fun of(spec: ThemeSpec, dark: Boolean, highContrast: Boolean): Palette {
            val strong = if (highContrast) 12.0 else 7.0
            val normal = if (highContrast) 7.0 else 4.5
            // A mid-tone background leaves no readable text color, so it is moved towards white or black as needed.
            val background = when {
                highContrast -> if (dark) Colors.BLACK else Colors.WHITE
                dark && Colors.isLight(spec.background) -> Colors.mix(Colors.mix(spec.primary, Colors.BLACK, 0.45), Colors.BLACK, darkening(spec.primary))
                !dark && !Colors.isLight(spec.background) -> Colors.mix(Colors.WHITE, spec.primary, 0.03)
                else -> spec.background
            }.let { Colors.readable(it, 15.0, if (dark) Colors.WHITE else Colors.BLACK) }
            val lift = if (dark) 0.07 else 0.75
            val surface = if (highContrast && !dark) Colors.WHITE else Colors.mix(background, if (dark) Colors.mix(Colors.WHITE, spec.primary, 0.25) else Colors.WHITE, lift)
            val surfaceVariant = Colors.mix(surface, if (dark) Colors.WHITE else spec.primary, if (dark) 0.08 else 0.06)
            val accentContainer = Colors.mix(surface, spec.accent, if (dark) 0.16 else 0.18)
            val all = intArrayOf(background, surface, surfaceVariant)
            val text = Colors.readable(if (dark) Colors.mix(Colors.WHITE, spec.background, 0.12) else Colors.mix(spec.primary, Colors.BLACK, 0.35), strong, *all)

            // A dark brand color disappears on a dark background, so dark mode leads with the accent instead.
            val primary = Colors.readable(if (dark) Colors.mix(spec.accent, Colors.WHITE, 0.15) else spec.primary, if (highContrast) 7.0 else 3.0, background, surface)
            val hero = Colors.readable(if (highContrast) Colors.BLACK else spec.primary, 9.0, Colors.WHITE)
            val heroEnd = Colors.mix(hero, if (Colors.luminance(hero) < 0.004) Colors.WHITE else spec.accent, 0.12).let { Colors.readable(it, 7.5, Colors.WHITE) }

            fun status(color: Int): Pair<Int, Int> {
                val container = Colors.mix(surface, color, if (dark) 0.25 else 0.12)
                return Colors.readable(if (dark) Colors.mix(color, Colors.WHITE, 0.4) else color, normal, container, surface, surfaceVariant) to container
            }
            val (paid, paidContainer) = status(GREEN)
            val (open, openContainer) = status(RED)
            val error = Colors.readable(if (dark) 0xFF8A8A else RED, normal, background, surface, surfaceVariant)
            return Palette(
                isDark = dark,
                background = background,
                surface = surface,
                surfaceVariant = surfaceVariant,
                text = text,
                mutedText = Colors.readable(Colors.mix(text, background, 0.35), normal, *all),
                primary = primary,
                onPrimary = Colors.readable(if (Colors.isLight(primary)) Colors.mix(spec.primary, Colors.BLACK, 0.5) else Colors.WHITE, normal, primary),
                accent = Colors.readable(spec.accent, normal, *all),
                accentContainer = accentContainer,
                onAccentContainer = Colors.readable(Colors.mix(spec.accent, text, 0.5), normal, accentContainer),
                border = if (highContrast) Colors.readable(spec.accent, 4.5, background) else Colors.mix(surface, if (dark) spec.accent else spec.primary, if (dark) 0.25 else 0.14),
                hero = hero,
                heroEnd = heroEnd,
                onHero = Colors.WHITE,
                heroAccent = Colors.readable(spec.accent, 7.0, hero, heroEnd),
                paid = paid, paidContainer = paidContainer, open = open, openContainer = openContainer,
                error = error,
                onError = Colors.readable(Colors.WHITE, 4.5, error),
            )
        }

        /** Shabbat Mode: pure black or white with the theme's accent, always at the highest contrast. */
        fun shabbat(spec: ThemeSpec, dark: Boolean): Palette = of(spec, dark, highContrast = true)

        private fun darkening(primary: Int): Double = (Colors.luminance(primary) * 8).coerceIn(0.1, 0.8)
    }
}
