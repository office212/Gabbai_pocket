package com.pocketshul.gabbai.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PaletteTest {

    private fun check(spec: ThemeSpec) {
        for (dark in listOf(true, false)) for (high in listOf(true, false)) {
            val p = Palette.of(spec, dark, high)
            val normal = if (high) 7.0 else 4.5
            fun need(name: String, ratio: Double, text: Int, vararg on: Int) = on.forEach {
                val actual = Colors.contrast(text, it)
                assertTrue("${spec.id} dark=$dark high=$high: $name is %.2f, needs $ratio".format(actual), actual >= ratio - 0.001)
            }
            need("text", if (high) 12.0 else 7.0, p.text, p.background, p.surface, p.surfaceVariant)
            need("muted", normal, p.mutedText, p.background, p.surface, p.surfaceVariant)
            need("accent", normal, p.accent, p.background, p.surface, p.surfaceVariant)
            need("accent chip", normal, p.onAccentContainer, p.accentContainer)
            need("button", normal, p.onPrimary, p.primary)
            need("button edge", 3.0, p.primary, p.background, p.surface)
            need("hero", 7.0, p.onHero, p.hero, p.heroEnd)
            need("hero accent", 7.0, p.heroAccent, p.hero, p.heroEnd)
            need("paid", normal, p.paid, p.paidContainer, p.surface)
            need("open", normal, p.open, p.openContainer, p.surface)
            need("error", normal, p.error, p.background, p.surface)
            need("on error", 4.5, p.onError, p.error)
            assertEquals("${spec.id} dark=$dark", dark, !Colors.isLight(p.background))
        }
    }

    @Test
    fun `every built-in design is readable in light, dark and high contrast`() = BuiltInThemes.all.forEach(::check)

    @Test
    fun `any colors a user can pick stay readable`() {
        val random = Random(613)
        repeat(3000) {
            check(ThemeSpec("random $it", "", primary = random.nextInt(0x1000000), accent = random.nextInt(0x1000000), background = random.nextInt(0x1000000)))
        }
        for (a in EXTREMES) for (b in EXTREMES) for (c in EXTREMES) check(ThemeSpec("%06x %06x %06x".format(a, b, c), "", primary = a, accent = b, background = c))
    }

    @Test
    fun `built-in designs are distinct and complete`() {
        assertTrue(BuiltInThemes.all.size >= 10)
        assertEquals(BuiltInThemes.all.size, BuiltInThemes.all.map { it.id }.toSet().size)
        assertTrue(BuiltInThemes.all.all { it.nameHe.isNotBlank() && it == it.sanitized() })
    }

    @Test
    fun `imported values are brought into range`() {
        val spec = ThemeSpec("x", "  ", primary = -1, accent = 0x7F123456, background = 0, cornerRadius = 900, textScale = Float.NaN).sanitized()
        assertEquals(36, spec.cornerRadius)
        assertEquals(1f, spec.textScale)
        assertEquals(0x123456, spec.accent)
        assertEquals("Theme", spec.name)
    }

    private companion object {
        val EXTREMES = intArrayOf(0x000000, 0xFFFFFF, 0xFF0000, 0x00FF00, 0x0000FF, 0xFFFF00, 0x777777)
    }
}
