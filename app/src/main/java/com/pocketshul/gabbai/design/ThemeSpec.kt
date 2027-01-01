package com.pocketshul.gabbai.design

import com.pocketshul.gabbai.core.Tr
import kotlinx.serialization.Serializable

enum class CardStyle(val title: Tr) {
    ORNATE(Tr("Ornate", "מעוטר")),
    OUTLINED(Tr("Outlined", "קו מתאר")),
    FILLED(Tr("Flat", "שטוח")),
    ELEVATED(Tr("Raised", "מורם")),
}

enum class FontChoice(val title: Tr) {
    CLASSIC(Tr("Classic · Frank Ruhl", "קלאסי · פרנק ריהל")),
    TRADITIONAL(Tr("Traditional · David", "מסורתי · דוד")),
    MODERN(Tr("Modern · Heebo", "מודרני · היבו")),
    ROUNDED(Tr("Friendly · Rubik", "ידידותי · רוביק")),
    CLEAN(Tr("Clean · Assistant", "נקי · אסיסטנט")),
    ELEGANT(Tr("Elegant · Cormorant", "אלגנטי · קורמורן")),
    MONUMENTAL(Tr("Monumental · Suez", "מונומנטלי · סואץ")),
}

enum class Spacing(val title: Tr, val scale: Float) {
    COMPACT(Tr("Compact", "צפוף"), 0.75f),
    COMFORTABLE(Tr("Comfortable", "רגיל"), 1f),
    SPACIOUS(Tr("Spacious", "מרווח"), 1.3f),
}

/** Whether a design is meant for light or dark; [AUTO] follows the device. */
enum class Tone(val title: Tr) {
    AUTO(Tr("Both", "שניהם")),
    LIGHT(Tr("Light", "בהיר")),
    DARK(Tr("Dark", "כהה")),
}

enum class HeaderArt(val title: Tr) {
    ARCH(Tr("Golden arch", "קשת זהב")),
    CANDLES(Tr("Candles", "נרות")),
    PATTERN(Tr("Star pattern", "דגם כוכבים")),
    PLAIN(Tr("Plain color", "צבע חלק")),
}

/** A complete design. Colors are 0xRRGGBB; every shade on screen is derived from these three in [Palette]. */
@Serializable
data class ThemeSpec(
    val id: String,
    val name: String,
    val nameHe: String = "",
    val primary: Int,
    val accent: Int,
    val background: Int,
    val tone: Tone = Tone.AUTO,
    val cardStyle: CardStyle = CardStyle.OUTLINED,
    val cornerRadius: Int = 20,
    val font: FontChoice = FontChoice.CLASSIC,
    val textScale: Float = 1f,
    val spacing: Spacing = Spacing.COMFORTABLE,
    val header: HeaderArt = HeaderArt.PATTERN,
    /** Names of stored images that replace [header] and add a logo. */
    val headerImage: String? = null,
    val logoImage: String? = null,
) {
    val isBuiltIn: Boolean get() = BuiltInThemes.all.any { it.id == id }
    val images: List<String> get() = listOfNotNull(headerImage, logoImage)

    fun title(hebrew: Boolean): String = if (hebrew && nameHe.isNotBlank()) nameHe else name

    fun isDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.THEME -> when (tone) {
            Tone.AUTO -> systemDark
            Tone.LIGHT -> false
            Tone.DARK -> true
        }
    }

    /** Brings values from an imported file into their allowed ranges. */
    fun sanitized(): ThemeSpec = copy(
        name = name.trim().take(MAX_NAME).ifBlank { "Theme" },
        nameHe = nameHe.trim().take(MAX_NAME),
        primary = primary and 0xFFFFFF,
        accent = accent and 0xFFFFFF,
        background = background and 0xFFFFFF,
        cornerRadius = cornerRadius.coerceIn(RADIUS),
        textScale = (if (textScale.isFinite()) textScale else 1f).coerceIn(TEXT_SCALE),
    )

    companion object {
        const val MAX_NAME = 40
        val RADIUS = 0..36
        val TEXT_SCALE = 0.85f..1.5f
    }
}

enum class ThemeMode(val title: Tr) {
    THEME(Tr("As designed", "לפי העיצוב")),
    SYSTEM(Tr("Device", "לפי המכשיר")),
    LIGHT(Tr("Light", "בהיר")),
    DARK(Tr("Dark", "כהה")),
}

/** The screens that can each have a design of their own. */
enum class Surface(val title: Tr) {
    APP(Tr("Whole app", "כל האפליקציה")),
    HOME(Tr("Home", "מסך הבית")),
    SHABBAT(Tr("Shabbat Mode", "מצב שבת")),
    TV(Tr("TV display", "תצוגת טלוויזיה")),
}

object BuiltInThemes {
    const val DEFAULT = "navy_gold"

    val all: List<ThemeSpec> = listOf(
        ThemeSpec(DEFAULT, "Navy Gold Sephardic", "כחול וזהב ספרדי", 0x0B1A30, 0xD4AF37, 0xFAF6EE, cardStyle = CardStyle.ORNATE, header = HeaderArt.ARCH),
        ThemeSpec("emerald", "Emerald", "אזמרגד", 0x0B3D2E, 0xD9B44A, 0xF4F8F3, cardStyle = CardStyle.ORNATE),
        ThemeSpec("burgundy", "Burgundy", "בורדו", 0x4A0E1F, 0xD6A84B, 0xFBF5F2, font = FontChoice.ELEGANT, header = HeaderArt.CANDLES),
        ThemeSpec("royal_purple", "Royal Purple", "ארגמן מלכותי", 0x2E1655, 0xC9A24A, 0xF7F4FC, cardStyle = CardStyle.ELEVATED, cornerRadius = 26),
        ThemeSpec("midnight", "Midnight Black", "שחור חצות", 0x101010, 0xE2B84A, 0x000000, tone = Tone.DARK, cornerRadius = 14, font = FontChoice.MODERN, header = HeaderArt.CANDLES),
        ThemeSpec("ivory", "Ivory Light", "שנהב בהיר", 0x5B4636, 0xA67C32, 0xFFFBF0, tone = Tone.LIGHT, cardStyle = CardStyle.ELEVATED, font = FontChoice.ELEGANT),
        ThemeSpec("jerusalem", "Jerusalem Stone", "אבן ירושלמית", 0x6B4F2E, 0xB8742A, 0xF5EBD8, cardStyle = CardStyle.FILLED, cornerRadius = 8, font = FontChoice.TRADITIONAL),
        ThemeSpec("ocean", "Ocean", "אוקיינוס", 0x073B5C, 0x2FB7C4, 0xF1F8FB, cardStyle = CardStyle.ELEVATED, cornerRadius = 28, font = FontChoice.CLEAN),
        ThemeSpec("sunset", "Sunset", "שקיעה", 0x5A1E3A, 0xF08A4B, 0xFFF5EF, cardStyle = CardStyle.FILLED, cornerRadius = 28, font = FontChoice.ROUNDED),
        ThemeSpec("minimal", "Minimal White", "לבן מינימלי", 0x141414, 0x5C5C5C, 0xFFFFFF, tone = Tone.LIGHT, cornerRadius = 12, font = FontChoice.MODERN, header = HeaderArt.PLAIN),
        ThemeSpec("olive", "Olive Grove", "כרם זיתים", 0x39431F, 0xC2A14D, 0xF7F7EC, cardStyle = CardStyle.FILLED, font = FontChoice.TRADITIONAL),
        ThemeSpec("tallit", "Tallit Blue", "תכלת הטלית", 0x12305C, 0x7FA6D6, 0xF5F8FD, cornerRadius = 10, font = FontChoice.MODERN),
        ThemeSpec("djerba", "Djerba", "ג׳רבה", 0x0A4A7A, 0xE8C468, 0xF7FBFF, cardStyle = CardStyle.ORNATE, cornerRadius = 24, font = FontChoice.MONUMENTAL),
        ThemeSpec("copper", "Rose Copper", "נחושת", 0x3B2430, 0xD08C6A, 0xFBF4F1, cardStyle = CardStyle.ELEVATED, cornerRadius = 24, font = FontChoice.CLEAN),
        ThemeSpec("bold", "Bold Contrast", "ניגודיות חזקה", 0x000000, 0xFFD60A, 0x000000, tone = Tone.DARK, cornerRadius = 6, font = FontChoice.MODERN, textScale = 1.1f, header = HeaderArt.PLAIN),
    )
}
