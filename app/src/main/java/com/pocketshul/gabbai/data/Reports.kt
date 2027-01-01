package com.pocketshul.gabbai.data

import com.pocketshul.gabbai.core.Tr

/** A printable table. Screen, PDF and CSV all show this same object, so they can never disagree. */
data class Report(val title: String, val subtitle: String, val sections: List<Section>) {
    data class Section(val title: String, val columns: List<String>, val rows: List<List<String>>, val footer: List<String> = emptyList())

    val isEmpty: Boolean get() = sections.all { it.rows.isEmpty() }
}

enum class ReportKind { WEEKLY, OPEN, DONORS }

/** The words and formats a report needs, supplied by the user interface. */
interface ReportText {
    val hebrew: Boolean
    fun money(cents: Long): String
    fun day(epochDay: Long): String
    fun word(tr: Tr): String = tr[hebrew]
}

object Reports {
    private val NAME = Tr("Name", "שם")
    private val DATE = Tr("Date", "תאריך")
    private val FOR = Tr("For", "עבור")
    private val AMOUNT = Tr("Amount", "סכום")
    private val PAID = Tr("Paid", "שולם")
    private val OPEN = Tr("Open", "פתוח")
    private val TOTAL = Tr("Total", "סך הכול")
    private val PHONE = Tr("Phone", "טלפון")
    private val SINCE = Tr("Since", "מאז")
    private val GIFTS = Tr("Entries", "רישומים")
    private val NEW_ENTRIES = Tr("Aliyot and pledges", "עליות ונדרים")
    private val COMING_UP = Tr("Yahrzeits and dates ahead", "ימי זיכרון ותאריכים קרובים")
    val TYPES = mapOf(EntryType.ALIYAH to Tr("Aliyah", "עלייה"), EntryType.PLEDGE to Tr("Pledge", "נדר"), EntryType.DONATION to Tr("Donation", "תרומה"))

    fun describe(entry: LedgerEntry, text: ReportText): String =
        listOf(entry.honor.ifBlank { text.word(TYPES.getValue(entry.type)) }, entry.dedication).filter { it.isNotBlank() }.joinToString(" · ")

    /** What was recorded from [from] to [to], and the dates of the week that follows. */
    fun weekly(title: String, accounts: List<PersonAccount>, events: List<Pair<UpcomingEvent, String>>, from: Long, to: Long, text: ReportText): Report {
        val entries = accounts.flatMap { account -> account.entries.filter { it.day in from..to }.map { account.person to it } }
            .sortedWith(compareBy({ it.second.day }, { it.second.createdAt }))
        val totals = Totals.of(entries.map { it.second })
        return Report(
            title, "${text.day(from)} – ${text.day(to)}",
            listOf(
                Report.Section(
                    text.word(NEW_ENTRIES), listOf(DATE, NAME, FOR, AMOUNT, OPEN).map(text::word),
                    entries.map { (person, e) -> listOf(text.day(e.day), person.name(text.hebrew), describe(e, text), text.money(e.amountCents), text.money(e.openCents)) },
                    listOf(text.word(TOTAL), "", "", text.money(totals.pledged), text.money(totals.open)),
                ),
                Report.Section(text.word(COMING_UP), listOf(DATE, NAME, FOR).map(text::word), events.map { (up, kind) -> listOf(text.day(up.day), up.event.name(text.hebrew), listOf(kind, up.event.relation).filter { it.isNotBlank() }.joinToString(" · ")) }),
            ),
        )
    }

    fun open(title: String, subtitle: String, accounts: List<PersonAccount>, text: ReportText): Report {
        val owing = accounts.filter { it.totals.open > 0 }.sortedByDescending { it.totals.open }
        return Report(
            title, subtitle,
            listOf(
                Report.Section(
                    "", listOf(NAME, PHONE, SINCE, AMOUNT, PAID, OPEN).map(text::word),
                    owing.map { a -> a.entries.filter { it.isOpen }.let { due -> listOf(a.person.name(text.hebrew), a.person.phone, text.day(due.minOf { it.day }), text.money(due.sumOf { it.amountCents }), text.money(due.sumOf { it.paidCents }), text.money(a.totals.open)) } },
                    listOf(text.word(TOTAL), "", "", "", "", text.money(owing.sumOf { it.totals.open })),
                ),
            ),
        )
    }

    /** Ranked by what was actually paid, not by what was promised. */
    fun donors(title: String, subtitle: String, accounts: List<PersonAccount>, from: Long, text: ReportText, limit: Int = 25): Report {
        val ranked = accounts.map { it.copy(entries = it.entries.filter { e -> e.day >= from }) }.filter { it.totals.paid > 0 }.sortedByDescending { it.totals.paid }
        return Report(
            title, subtitle,
            listOf(
                Report.Section(
                    "", listOf("#", text.word(NAME), text.word(GIFTS), text.word(PAID), text.word(OPEN)),
                    ranked.take(limit).mapIndexed { i, a -> listOf("${i + 1}", a.person.name(text.hebrew), "${a.entries.count { it.paidCents > 0 }}", text.money(a.totals.paid), text.money(a.totals.open)) },
                    listOf("", text.word(TOTAL), "", text.money(ranked.take(limit).sumOf { it.totals.paid }), ""),
                ),
            ),
        )
    }
}

object Csv {
    /** UTF-8 with a byte-order mark, so that Excel shows Hebrew correctly. */
    fun encode(report: Report): ByteArray {
        val lines = ArrayList<List<String>>()
        lines += listOf(report.title, report.subtitle)
        report.sections.filter { it.rows.isNotEmpty() }.forEach { section ->
            lines += emptyList<String>()
            if (section.title.isNotBlank()) lines += listOf(section.title)
            lines += section.columns
            lines += section.rows
            if (section.footer.isNotEmpty()) lines += section.footer
        }
        return ("\uFEFF" + lines.joinToString("\r\n") { row -> row.joinToString(",", transform = ::cell) } + "\r\n").encodeToByteArray()
    }

    private val INVISIBLE = Regex("[\u200E\u200F\u202A-\u202E\u2066-\u2069]")

    /** Text that a spreadsheet would run as a formula is made harmless with a leading apostrophe. */
    private fun cell(raw: String): String {
        val plain = raw.replace(INVISIBLE, "")
        val risky = plain.firstOrNull()?.let { it in "=@\t\r" || it in "+-" && plain.drop(1).any { c -> !c.isDigit() && c !in " .-()" } } == true
        val safe = if (risky) "'$plain" else plain
        return if (safe.any { it in ",\"\n\r" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
