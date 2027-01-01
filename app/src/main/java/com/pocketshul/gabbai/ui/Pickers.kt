package com.pocketshul.gabbai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.HebrewDate
import com.pocketshul.gabbai.core.HebrewText
import com.pocketshul.gabbai.core.Holidays
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.data.DateStyle
import com.pocketshul.gabbai.design.Colors
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** A time of day in big, easily tapped steps. Works with touch, keyboard, remote control and TalkBack alike. */
@Composable
fun TimeDialog(title: String, initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val format = LocalFormat.current
    var minutes by rememberSaveable { mutableIntStateOf(Math.floorMod(initial, 1440)) }
    fun move(by: Int) { minutes = Math.floorMod(minutes + by, 1440) }
    ShulDialog(onDismiss, title, buttons = {
        LinkButton(T.cancel(), color = LocalColors.current.text, onClick = onDismiss)
        MainButton(T.done()) { onPick(minutes); onDismiss() }
    }) {
        // A clock reads from left to right in Hebrew too.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.Center, Alignment.CenterVertically) {
                val hour = if (format.clock24) "${minutes / 60}" else "${(minutes / 60 + 11) % 12 + 1}"
                Dial(hour, HOUR(), { move(60) }, { move(-60) })
                Text(":", color = LocalColors.current.text, style = MaterialTheme.typography.displayLarge)
                Dial((minutes % 60).toString().padStart(2, '0'), MINUTE(), { move(5 - minutes % 5) }, { move(-(if (minutes % 5 == 0) 5 else minutes % 5)) })
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                SideButton("−1") { move(-1) }
                SideButton("+1") { move(1) }
                if (!format.clock24) listOf("AM", "PM").forEachIndexed { half, text ->
                    Choice(text, minutes / 720 == half, Role.RadioButton) { if (minutes / 720 != half) move(720) }
                }
            }
        }
    }
}

private val HOUR = Tr("Hour", "שעה")
private val MINUTE = Tr("Minutes", "דקות")

@Composable
private fun Dial(value: String, name: String, up: () -> Unit, down: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconAction(R.drawable.ic_add, "${T.increase()}: $name", Modifier.size(56.dp), onClick = up)
        Text(value, Modifier.widthIn(min = 84.dp), color = LocalColors.current.text, style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center)
        IconAction(R.drawable.ic_remove, "${T.decrease()}: $name", Modifier.size(56.dp), onClick = down)
    }
}

/** A month by the personal calendar preference, each day with both its Hebrew and its civil number. */
@Composable
fun CalendarDialog(initial: LocalDate, onDismiss: () -> Unit, allowClear: Boolean = false, onPick: (LocalDate?) -> Unit) {
    val format = LocalFormat.current
    val colors = LocalColors.current
    val byHebrew = format.dateStyle != DateStyle.CIVIL_FIRST
    var anchor by rememberSaveable { mutableLongStateOf(initial.toEpochDay()) }
    val first = remember(anchor) { monthStart(anchor, byHebrew) }
    val length = remember(first) { monthStart(first + 32, byHebrew) - first }
    val hebrewFirst = HebrewDate.of(first)
    val title = if (byHebrew) {
        "${HebrewText.monthName(hebrewFirst.year, hebrewFirst.month, format.hebrew)} ${if (format.hebrew) HebrewText.year(hebrewFirst.year) else hebrewFirst.year}"
    } else {
        LocalDate.ofEpochDay(first).let { "${format.monthName(it.monthValue)} ${it.year}" }
    }
    ShulDialog(onDismiss, null, buttons = {
        if (allowClear) LinkButton(T.always()) { onPick(null); onDismiss() }
        LinkButton(T.cancel(), color = colors.text, onClick = onDismiss)
    }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(R.drawable.ic_chevron_left, PREVIOUS_MONTH()) { anchor = first - 1 }
            Text(title, Modifier.weight(1f), color = colors.text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            IconAction(R.drawable.ic_chevron_right, NEXT_MONTH()) { anchor = first + length }
        }
        Row {
            (0..6).forEach { day ->
                Text(T.dayFlag(1 shl day)().let { if (day == 6) (if (format.hebrew) "ש׳" else "Sat") else it }, Modifier.weight(1f), color = colors.muted, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
            }
        }
        val lead = Holidays.weekday(first)
        for (week in 0..(lead + length.toInt() - 1) / 7) {
            Row {
                for (cell in week * 7 until week * 7 + 7) {
                    val day = first + cell - lead
                    if (cell < lead || cell >= lead + length) Spacer(Modifier.weight(1f)) else DayCell(day, day == initial.toEpochDay(), Modifier.weight(1f), byHebrew) { onPick(LocalDate.ofEpochDay(day)); onDismiss() }
                }
            }
        }
    }
}

private val PREVIOUS_MONTH = Tr("Previous month", "החודש הקודם")
private val NEXT_MONTH = Tr("Next month", "החודש הבא")

private fun monthStart(day: Long, byHebrew: Boolean): Long =
    if (byHebrew) HebrewDate.of(day).let { day - it.day + 1 } else YearMonth.from(LocalDate.ofEpochDay(day)).atDay(1).toEpochDay()

@Composable
fun DayCell(day: Long, selected: Boolean, modifier: Modifier = Modifier, hebrewFirst: Boolean = true, mark: Boolean = false, onClick: () -> Unit) {
    val colors = LocalColors.current
    val format = LocalFormat.current
    val date = LocalDate.ofEpochDay(day)
    val hebrew = HebrewText.numeral(HebrewDate.of(day).day)
    val civil = "${date.dayOfMonth}"
    val spoken = "${format.weekday(date)}, ${format.date(date)}"
    Column(
        modifier.padding(2.dp).clip(MaterialTheme.shapes.small).background(if (selected) colors.primary else if (Holidays.isShabbat(day)) colors.accentContainer else Color.Transparent)
            .selectable(selected, role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(vertical = 4.dp).semantics(mergeDescendants = true) { contentDescription = spoken },
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        val main = if (selected) colors.onPrimary else colors.text
        Text(if (hebrewFirst) hebrew else civil, color = main, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        Text(if (hebrewFirst) civil else hebrew, color = if (selected) colors.onPrimary else colors.muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        if (mark) Box(Modifier.size(5.dp).clip(CircleShape).background(if (selected) colors.onPrimary else colors.accent))
    }
}

/** Date entry for the far past: a Hebrew date directly, or a civil date with the question whether it was after sunset. */
@Composable
fun HebrewDateDialog(initial: HebrewDate, onDismiss: () -> Unit, onPick: (HebrewDate) -> Unit) {
    val format = LocalFormat.current
    var civil by rememberSaveable { mutableStateOf(format.dateStyle == DateStyle.CIVIL_FIRST) }
    var evening by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableIntStateOf(initial.day) }
    var month by rememberSaveable { mutableIntStateOf(initial.month) }
    var year by rememberSaveable { mutableStateOf("${initial.year}") }
    val start = remember { LocalDate.ofEpochDay(initial.epochDay) }
    var civilDay by rememberSaveable { mutableIntStateOf(start.dayOfMonth) }
    var civilMonth by rememberSaveable { mutableIntStateOf(start.monthValue) }
    var civilYear by rememberSaveable { mutableStateOf("${start.year}") }

    val y = year.toIntOrNull()?.takeIf { it in 5400..5999 }
    val cy = civilYear.toIntOrNull()?.takeIf { it in 1640..2238 }
    val result: HebrewDate? = if (civil) {
        cy?.let { runCatching { LocalDate.of(it, civilMonth, civilDay) }.getOrNull() }?.let { HebrewDate.of(it.toEpochDay() + if (evening) 1 else 0) }
    } else {
        y?.takeIf { month <= HebrewDate.monthsIn(it) && day <= HebrewDate.daysInMonth(it, month) }?.let { HebrewDate(it, month, day) }
    }
    ShulDialog(onDismiss, T.date(), buttons = {
        LinkButton(T.cancel(), color = LocalColors.current.text, onClick = onDismiss)
        MainButton(T.done(), enabled = result != null) { result?.let(onPick); onDismiss() }
    }) {
        Segments(listOf(false, true), civil, { if (it) T.civilDate() else T.hebrewDate() }) { civil = it }
        Spacer(Modifier.height(10.dp))
        if (civil) {
            Field(civilYear, { civilYear = it }, T.year(), keyboard = KeyboardType.Number, limit = 4, error = if (cy == null) T.badNumber() else null)
            Options(T.month(), (1..12).toList(), civilMonth, { format.monthName(it) }) { civilMonth = it }
            NumberGrid(T.day(), 31, civilDay, { "$it" }) { civilDay = it }
            SwitchRow(T.afterSunset(), evening) { evening = it }
        } else {
            Field(year, { year = it }, T.year(), keyboard = KeyboardType.Number, limit = 4, error = if (y == null) T.badNumber() else null, hint = y?.let { HebrewText.year(it) })
            val months = (7..HebrewDate.monthsIn(y ?: 5787)) + (1..6)
            Options(T.month(), months, month, { HebrewText.monthName(y ?: 5787, it, format.hebrew) }) { month = it }
            NumberGrid(T.day(), 30, day, { if (format.hebrew) HebrewText.numeral(it) else "$it" }) { day = it }
        }
        Spacer(Modifier.height(8.dp))
        if (result != null) {
            val text = if (civil) format.hebrewDate(result) else format.civil(LocalDate.ofEpochDay(result.epochDay))
            Text(text, color = LocalColors.current.accent, style = MaterialTheme.typography.titleLarge)
        } else {
            Note(T.badNumber(), color = LocalColors.current.error)
        }
    }
}

@Composable
private fun NumberGrid(title: String, count: Int, selected: Int, label: (Int) -> String, onSelect: (Int) -> Unit) {
    val colors = LocalColors.current
    Text(title, color = colors.text, style = MaterialTheme.typography.titleMedium)
    for (row in 0..(count - 1) / 7) {
        Row {
            for (n in row * 7 + 1..row * 7 + 7) {
                if (n > count) Spacer(Modifier.weight(1f)) else Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).padding(2.dp).clip(MaterialTheme.shapes.small).background(if (n == selected) colors.primary else colors.surfaceVariant)
                        .selectable(n == selected, role = Role.RadioButton) { onSelect(n) },
                    Alignment.Center,
                ) { Text(label(n), color = if (n == selected) colors.onPrimary else colors.text, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

// ---- Colors -------------------------------------------------------------------------------------------------------

private val SWATCHES = listOf(
    0x0B1A30, 0x12305C, 0x073B5C, 0x0B3D2E, 0x39431F, 0x4A0E1F, 0x5A1E3A, 0x2E1655, 0x3B2430, 0x6B4F2E, 0x141414, 0x000000,
    0xD4AF37, 0xE8C468, 0xB8742A, 0xF08A4B, 0xD08C6A, 0xB33838, 0x1B7A54, 0x2FB7C4, 0x7FA6D6, 0x5C5C5C, 0xFAF6EE, 0xFFFFFF,
)

/** Swatches, hue/saturation/brightness sliders and an exact code. */
@Composable
fun ColorDialog(title: String, initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val colors = LocalColors.current
    var color by rememberSaveable { mutableIntStateOf(initial) }
    var hsv by remember { mutableStateOf(hsv(initial)) }
    var code by rememberSaveable { mutableStateOf(hex(initial)) }
    fun set(value: Int, fromSliders: Boolean = false, fromCode: Boolean = false) {
        color = value
        if (!fromSliders) hsv = hsv(value)
        if (!fromCode) code = hex(value)
    }
    ShulDialog(onDismiss, title, buttons = {
        LinkButton(T.cancel(), color = colors.text, onClick = onDismiss)
        MainButton(T.done(), enabled = parseHex(code) != null) { onPick(color); onDismiss() }
    }) {
        Box(
            Modifier.fillMaxWidth().height(56.dp).clip(MaterialTheme.shapes.medium).background(color.color()).border(1.dp, colors.border, MaterialTheme.shapes.medium), Alignment.Center,
        ) { Text("#$code", color = Colors.readable(color, 7.0, color).color(), style = MaterialTheme.typography.titleMedium) }
        Spacer(Modifier.height(10.dp))
        SWATCHES.chunked(6).forEach { row ->
            Row {
                row.forEach { swatch ->
                    val name = "#${hex(swatch)}"
                    Box(
                        Modifier.weight(1f).height(48.dp).padding(3.dp).clip(MaterialTheme.shapes.small).background(swatch.color())
                            .border(if (swatch == color) 3.dp else 1.dp, if (swatch == color) colors.accent else colors.border, MaterialTheme.shapes.small)
                            .selectable(swatch == color, role = Role.RadioButton) { set(swatch) }.semantics { contentDescription = name },
                    )
                }
            }
        }
        listOf(T.hue() to 360f, T.saturation() to 1f, T.brightness() to 1f).forEachIndexed { i, (name, max) ->
            Text(name, color = colors.muted, style = MaterialTheme.typography.labelMedium)
            Slide(hsv[i], 0f..max, name) { v -> hsv = hsv.copyOf().also { it[i] = v }; set(android.graphics.Color.HSVToColor(hsv) and 0xFFFFFF, fromSliders = true) }
        }
        Field(code, { text -> code = text.removePrefix("#").uppercase(Locale.ROOT); parseHex(code)?.let { set(it, fromCode = true) } }, T.colorCode(), error = if (parseHex(code) == null) T.badNumber() else null, limit = 7)
    }
}

@Composable
fun Slide(value: Float, range: ClosedFloatingPointRange<Float>, label: String, modifier: Modifier = Modifier, steps: Int = 0, onChange: (Float) -> Unit) {
    val colors = LocalColors.current
    Slider(
        value, onChange, modifier.fillMaxWidth().semantics { contentDescription = label }, valueRange = range, steps = steps,
        colors = SliderDefaults.colors(thumbColor = colors.primary, activeTrackColor = colors.primary, inactiveTrackColor = colors.surfaceVariant),
    )
}

private fun hsv(color: Int) = FloatArray(3).also { android.graphics.Color.colorToHSV(color or 0xFF000000.toInt(), it) }
private fun hex(color: Int) = String.format(Locale.ROOT, "%06X", color and 0xFFFFFF)
fun parseHex(text: String): Int? = text.takeIf { it.length == 6 }?.toIntOrNull(16)
