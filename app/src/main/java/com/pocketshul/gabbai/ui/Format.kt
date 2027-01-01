package com.pocketshul.gabbai.ui

import android.content.Context
import com.pocketshul.gabbai.core.Anchor
import com.pocketshul.gabbai.core.HebrewDate
import com.pocketshul.gabbai.core.HebrewText
import com.pocketshul.gabbai.core.HolidayDay
import com.pocketshul.gabbai.core.Holidays
import com.pocketshul.gabbai.core.RestSpan
import com.pocketshul.gabbai.core.ShulCalendar
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.core.ZmanRounding
import com.pocketshul.gabbai.data.DateStyle
import com.pocketshul.gabbai.data.Money
import com.pocketshul.gabbai.data.Settings
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** Turns values into text by the personal language, date, clock and currency settings. Used by screens and widgets alike. */
data class Format(val hebrew: Boolean, val clock24: Boolean, val dateStyle: DateStyle, val currency: String) {

    fun text(tr: Tr): String = tr[hebrew]

    fun time(time: ZonedDateTime?): String {
        if (time == null) return "—"
        val minute = time.minute.toString().padStart(2, '0')
        val text = if (clock24) "${time.hour}:$minute" else "${(time.hour + 11) % 12 + 1}:$minute ${if (time.hour < 12) "AM" else "PM"}"
        return "\u2066$text\u2069"
    }

    /** A zman, rounded to the cautious side for its kind. */
    fun zman(anchor: Anchor, time: Instant?, zone: ZoneId): String = time(time?.atZone(zone)?.let { ZmanRounding.round(anchor, it) })

    fun minuteOfDay(minutes: Int): String = time(LocalDate.ofEpochDay(0).atStartOfDay(ZoneId.of("UTC")).plusMinutes(minutes.toLong()))

    fun weekday(date: LocalDate): String = (if (hebrew) WEEKDAYS_HE else WEEKDAYS_EN)[Holidays.weekday(date.toEpochDay())]

    fun civil(date: LocalDate, withYear: Boolean = true): String {
        val month = (if (hebrew) MONTHS_HE else MONTHS_EN)[date.monthValue - 1]
        return if (hebrew) "${date.dayOfMonth} ב$month" + (if (withYear) " ${date.year}" else "") else "$month ${date.dayOfMonth}" + if (withYear) ", ${date.year}" else ""
    }

    fun monthName(month: Int): String = (if (hebrew) MONTHS_HE else MONTHS_EN)[month - 1]

    fun hebrewDate(date: HebrewDate, withYear: Boolean = true): String = HebrewText.format(date, hebrew, withYear)

    /** Both dates in the preferred order, for places where one line has to do. */
    fun date(date: LocalDate, withYear: Boolean = false): String {
        val hebrewDate = hebrewDate(HebrewDate.of(date), withYear)
        return when (dateStyle) {
            DateStyle.HEBREW_FIRST -> "$hebrewDate · ${civil(date, withYear)}"
            DateStyle.CIVIL_FIRST -> "${civil(date, withYear)} · $hebrewDate"
            DateStyle.HEBREW_ONLY -> hebrewDate
        }
    }

    /** Keeps numbers such as telephone numbers in their own order inside Hebrew text. */
    fun ltr(text: String): String = "\u2066$text\u2069"

    fun money(cents: Long): String = Money.format(cents, currency)

    /** "in 2 h 5 min". Rounded up, so it never claims more time has passed than really has. */
    fun countdown(from: Instant, to: Instant): String {
        val minutes = Math.ceil(Duration.between(from, to).seconds / 60.0).toLong().coerceAtLeast(0)
        val days = minutes / 1440
        val hours = minutes / 60 % 24
        val rest = minutes % 60
        val parts = when {
            days > 1 -> if (hebrew) "$days ימים" else "$days days"
            days == 1L -> if (hebrew) "יום ו־$hours שע׳" else "1 day $hours h"
            hours > 0 -> if (hebrew) "$hours שע׳ ו־$rest דק׳" else "$hours h $rest min"
            else -> if (hebrew) "$rest דק׳" else "$rest min"
        }
        return if (hebrew) "בעוד $parts" else "in $parts"
    }

    fun inDays(from: Long, day: Long): String = when (val n = day - from) {
        0L -> text(T.today)
        1L -> text(T.tomorrow)
        else -> if (hebrew) "בעוד $n ימים" else "in $n days"
    }

    fun offset(minutes: Int, anchor: Tr): String = when {
        minutes == 0 -> text(anchor)
        else -> "${Math.abs(minutes)} ${text(T.minutesShort)} ${text(if (minutes < 0) T.before else T.after)} ${text(anchor)}"
    }

    fun holidays(days: List<HolidayDay>): String = days.joinToString(" · ") { it.label(hebrew) }

    /** "Parashat Bo", or the holiday when Shabbat falls on one. */
    fun spanTitle(span: RestSpan, calendar: ShulCalendar): String {
        val holidays = span.holidays().joinToString(" · ") { if (hebrew) it.he else it.en }
        val reading = span.days.firstNotNullOfOrNull { calendar.readingOn(it) }?.let { "${text(T.parashat)} ${it.name(hebrew)}" }
        return listOfNotNull(holidays.ifBlank { null }, reading).joinToString(" · ").ifBlank { text(T.shabbat) }
    }

    fun spanEnds(span: RestSpan): String = text(if (Holidays.isShabbat(span.last.toEpochDay())) T.shabbatEnds else T.holidayEnds)

    fun greeting(span: RestSpan): String = when {
        span.holidays().isNotEmpty() && span.hasShabbat -> "${text(T.shabbatShalom)} · ${text(T.chagSameach)}"
        span.holidays().isNotEmpty() -> text(T.chagSameach)
        else -> text(T.shabbatShalom)
    }

    companion object {
        private val WEEKDAYS_EN = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Shabbat")
        private val WEEKDAYS_HE = listOf("יום ראשון", "יום שני", "יום שלישי", "יום רביעי", "יום חמישי", "יום שישי", "שבת")
        private val MONTHS_EN = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        private val MONTHS_HE = listOf("ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני", "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר")

        fun of(settings: Settings, context: Context): Format = Format(
            settings.hebrew, settings.clock24 ?: android.text.format.DateFormat.is24HourFormat(context), settings.dateStyle, settings.currency,
        )

    }
}
