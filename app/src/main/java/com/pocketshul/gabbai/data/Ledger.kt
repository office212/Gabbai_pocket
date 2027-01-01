package com.pocketshul.gabbai.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pocketshul.gabbai.core.AdarCustom
import com.pocketshul.gabbai.core.Anniversaries
import com.pocketshul.gabbai.core.HebrewDate
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

enum class Tribe { ISRAEL, KOHEN, LEVI }

@Serializable
@Entity(tableName = "congregants")
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameEn: String,
    val nameHe: String = "",
    /** The name used to call him up, e.g. "David ben Avraham". */
    val hebrewTitle: String = "",
    val phone: String = "",
    val notes: String = "",
    val createdAt: Long,
    val tribe: Tribe = Tribe.ISRAEL,
) {
    fun name(hebrew: Boolean): String = if (hebrew) nameHe.ifBlank { nameEn } else nameEn.ifBlank { nameHe }

    fun matches(query: String): Boolean {
        val words = query.trim().split(' ').filter { it.isNotBlank() }
        return words.all { word -> listOf(nameEn, nameHe, hebrewTitle, phone, notes).any { it.contains(word, ignoreCase = true) } }
    }
}

enum class EntryType { ALIYAH, PLEDGE, DONATION }

/** One honor, pledge or donation. Amounts are whole cents, so totals never drift. */
@Serializable
@Entity(
    tableName = "ledger",
    foreignKeys = [ForeignKey(Person::class, ["id"], ["congregantId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("congregantId")],
)
data class LedgerEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val congregantId: Long,
    val type: EntryType = EntryType.ALIYAH,
    val honor: String = "",
    val parasha: String = "",
    val amountCents: Long = 0,
    val paidCents: Long = 0,
    val dedication: String = "",
    /** Civil day the honor or pledge took place. */
    val day: Long,
    val paidAt: Long? = null,
    val createdAt: Long,
) {
    val openCents: Long get() = (amountCents - paidCents).coerceAtLeast(0)
    val isOpen: Boolean get() = openCents > 0
}

data class Totals(val pledged: Long = 0, val paid: Long = 0, val open: Long = 0, val count: Int = 0) {
    val paidFraction: Float get() = if (pledged > 0) (paid.toDouble() / pledged).toFloat().coerceIn(0f, 1f) else 0f

    companion object {
        fun of(entries: Collection<LedgerEntry>): Totals =
            Totals(entries.sumOf { it.amountCents }, entries.sumOf { it.paidCents }, entries.sumOf { it.openCents }, entries.size)
    }
}

data class PersonAccount(val person: Person, val entries: List<LedgerEntry>) {
    val totals: Totals = Totals.of(entries)
}

enum class NoticeCategory { MINYAN, KIDDUSH, CLASS, SIMCHA, COMMUNITY }

@Serializable
@Entity(tableName = "announcements")
data class Announcement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titleEn: String,
    val bodyEn: String,
    val titleHe: String = "",
    val bodyHe: String = "",
    val category: NoticeCategory = NoticeCategory.COMMUNITY,
    val isPinned: Boolean = false,
    val showOnShabbat: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    /** First and last civil day on display; null leaves that side open. */
    val startDay: Long? = null,
    val endDay: Long? = null,
) {
    fun title(hebrew: Boolean): String = if (hebrew) titleHe.ifBlank { titleEn } else titleEn.ifBlank { titleHe }
    fun body(hebrew: Boolean): String = if (hebrew) bodyHe.ifBlank { bodyEn } else bodyEn.ifBlank { bodyHe }
    fun isOn(day: Long): Boolean = (startDay == null || day >= startDay) && (endDay == null || day <= endDay)
}

object Notices {
    private val ORDER = compareByDescending<Announcement> { it.isPinned }.thenByDescending { it.updatedAt }

    fun sorted(all: List<Announcement>): List<Announcement> = all.sortedWith(ORDER)

    /** What the board shows on civil [day]. */
    fun on(all: List<Announcement>, day: Long): List<Announcement> = sorted(all.filter { it.isOn(day) })

    /** What Shabbat Mode shows: marked for Shabbat and scheduled for at least one of [days]. */
    fun forShabbat(all: List<Announcement>, days: List<Long>): List<Announcement> =
        sorted(all.filter { notice -> notice.showOnShabbat && days.any(notice::isOn) })
}

enum class LifeEventKind { YAHRZEIT, BIRTHDAY, ANNIVERSARY }

/** A yahrzeit, birthday or anniversary, kept by its Hebrew date. */
@Serializable
@Entity(
    tableName = "life_events",
    foreignKeys = [ForeignKey(Person::class, ["id"], ["personId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("personId")],
)
data class LifeEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: LifeEventKind,
    val name: String,
    val nameHe: String = "",
    /** The congregant it concerns, if any. */
    val personId: Long? = null,
    val relation: String = "",
    val year: Int,
    val month: Int,
    val day: Int,
    val remind: Boolean = true,
) {
    fun name(hebrew: Boolean): String = if (hebrew) nameHe.ifBlank { name } else name.ifBlank { nameHe }

    /** Epoch day of the next occurrence on or after [from]. It begins the evening before. */
    fun next(from: Long, adar: AdarCustom): Long {
        val origin = HebrewDate(year, month, day)
        return Anniversaries.next(from, year) {
            if (kind == LifeEventKind.YAHRZEIT) Anniversaries.yahrzeit(origin, it, adar) else Anniversaries.birthday(origin, it)
        }
    }
}

data class UpcomingEvent(val event: LifeEvent, val day: Long, val years: Int)

object LifeEvents {
    fun upcoming(events: List<LifeEvent>, from: Long, adar: AdarCustom): List<UpcomingEvent> = events
        .map { event -> event.next(from, adar).let { UpcomingEvent(event, it, HebrewDate.of(it).year - event.year) } }
        .sortedBy { it.day }
}

object Money {
    const val MAX_CENTS = 100_000_000_00L

    /** Parses what people type ("1,234.50", "12,5", "₪ 180"); null when it is not a sensible amount. */
    fun parse(text: String): Long? {
        var number = text.filter { it.isDigit() || it in ".,-" }.map { c -> if (c.isDigit()) '0' + Character.digit(c, 10) else c }.joinToString("")
        if (number.isEmpty()) return if (text.isBlank()) 0 else null
        if (text.any { it.isLetter() } || '-' in number) return null
        val comma = number.lastIndexOf(',')
        val dot = number.lastIndexOf('.')
        number = when {
            comma > dot && dot >= 0 -> number.replace(".", "").replace(',', '.')
            comma >= 0 && dot < 0 && number.count { it == ',' } == 1 && number.length - comma - 1 != 3 -> number.replace(',', '.')
            else -> number.replace(",", "")
        }
        val cents = number.toBigDecimalOrNull()?.movePointRight(2)?.setScale(0, RoundingMode.HALF_UP) ?: return null
        return if (cents <= BigDecimal(MAX_CENTS)) cents.toLong() else null
    }

    /** For editing and CSV: no symbol, no grouping. */
    fun plain(cents: Long): String =
        if (cents % 100 == 0L) "${cents / 100}" else "${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"

    fun format(cents: Long, symbol: String): String {
        val whole = (cents / 100).toString().reversed().chunked(3).joinToString(",").reversed()
        val rest = if (cents % 100 == 0L) "" else ".${(cents % 100).toString().padStart(2, '0')}"
        // Isolated left-to-right, so the symbol stays put inside Hebrew text.
        return "\u2066$symbol$whole$rest\u2069"
    }
}
