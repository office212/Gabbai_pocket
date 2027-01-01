package com.pocketshul.gabbai.ui

import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.HebrewDate
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.data.Csv
import com.pocketshul.gabbai.data.LifeEvents
import com.pocketshul.gabbai.data.Report
import com.pocketshul.gabbai.data.ReportKind
import com.pocketshul.gabbai.data.ReportText
import com.pocketshul.gabbai.data.Reports
import com.pocketshul.gabbai.design.FontChoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

private enum class Period(val title: Tr) { MONTH(T.last30), YEAR(T.thisYear), ALL(T.allTime) }

class ReportState(val report: Report?, val kind: ReportKind, val selector: @Composable () -> Unit, val savePdf: () -> Unit, val saveCsv: () -> Unit)

private fun title(kind: ReportKind) = when (kind) {
    ReportKind.WEEKLY -> T.weekly
    ReportKind.OPEN -> T.openPledges
    ReportKind.DONORS -> T.topDonors
}

/** Kept outside the list, so that returning from the file picker finds the same report. */
@Composable
fun rememberReportState(): ReportState {
    val model = LocalModel.current
    val format = LocalFormat.current
    val calendar = shulCalendar
    val settings = currentSettings
    val spec = LocalSpec.current
    val palette = LocalColors.current.palette
    val accounts by model.accounts.collectAsStateWithLifecycle()
    val events by model.events.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(ReportKind.WEEKLY) }
    var period by rememberSaveable { mutableStateOf(Period.YEAR) }
    val today = calendar.today(currentTime()).toEpochDay()

    val report = remember(accounts, events, kind, period, today, format, calendar) {
        val people = accounts ?: return@remember null
        val text = object : ReportText {
            override val hebrew = format.hebrew
            override fun money(cents: Long) = format.money(cents)
            override fun day(epochDay: Long) = format.civil(LocalDate.ofEpochDay(epochDay))
        }
        val heading = format.text(title(kind))
        when (kind) {
            ReportKind.WEEKLY -> Reports.weekly(
                heading, people, LifeEvents.upcoming(events.orEmpty(), today, calendar.minhag.adarYahrzeit).takeWhile { it.day <= today + 14 }.map { it to format.text(T.event(it.event.kind)) }, today - 6, today, text,
            )
            ReportKind.OPEN -> Reports.open(heading, text.day(today), people, text)
            ReportKind.DONORS -> {
                val from = when (period) {
                    Period.MONTH -> today - 29
                    Period.YEAR -> HebrewDate.newYear(HebrewDate.of(today).year)
                    Period.ALL -> Long.MIN_VALUE
                }
                Reports.donors(heading, format.text(period.title), people, from, text)
            }
        }
    }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && report != null) model.run(T.exported) {
            val bytes = withContext(Dispatchers.Default) {
                val font = ResourcesCompat.getFont(model.app, if (spec.font == FontChoice.TRADITIONAL) R.font.david_libre_regular else R.font.heebo) ?: Typeface.DEFAULT
                PdfReport(report, settings.shul(format.hebrew).ifBlank { format.text(T.appName) }, format.hebrew, font, palette.hero, spec.accent).render()
            }
            model.write(uri, bytes)
        }
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null && report != null) model.run(T.exported) { model.write(uri, Csv.encode(report)) }
    }
    val file = "${kind.name.lowercase()}-${LocalDate.ofEpochDay(today)}"
    return ReportState(
        report, kind,
        selector = {
            ShulCard {
                Options(null, ReportKind.entries, kind, { title(it)() }) { kind = it }
                if (kind == ReportKind.DONORS) Options(null, Period.entries, period, { it.title() }) { period = it }
            }
        },
        savePdf = { runCatching { pdf.launch("$file.pdf") }.onFailure { model.say(T.failed) } },
        saveCsv = { runCatching { csv.launch("$file.csv") }.onFailure { model.say(T.failed) } },
    )
}

fun LazyListScope.reports(state: ReportState) {
    item("choose") { state.selector() }
    val report = state.report
    if (report == null) { item { Loading() }; return }
    if (report.isEmpty) { item { EmptyState(R.drawable.ic_receipt_long, T.nothingToReport(), T.noPeopleBody()) }; return }
    item("save") {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            MainButton(T.exportPdf(), Modifier.weight(1f), R.drawable.ic_picture_as_pdf, onClick = state.savePdf)
            SideButton(T.exportCsv(), Modifier.weight(1f), R.drawable.ic_table_view, onClick = state.saveCsv)
        }
    }
    report.sections.filter { it.rows.isNotEmpty() }.forEachIndexed { i, section ->
        item("section$i") {
            ShulCard {
                Text(section.title.ifBlank { report.title }, color = LocalColors.current.accent, style = MaterialTheme.typography.titleLarge)
                Note(report.subtitle)
                section.rows.forEach { ReportRow(section.columns, it) }
                if (section.footer.isNotEmpty()) {
                    Divider()
                    ReportRow(section.columns, section.footer, strong = true)
                }
            }
        }
    }
}

/** On a phone a table row reads as a name with its details below and its amount at the side. */
@Composable
private fun ReportRow(columns: List<String>, cells: List<String>, strong: Boolean = false) {
    val colors = LocalColors.current
    val name = columns.indexOf(T.name()).coerceAtLeast(0)
    val last = cells.lastIndex.takeIf { it != name } ?: return
    Row(Modifier.fillMaxWidth().padding(vertical = gap(6)).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            val title = cells[name].ifBlank { cells.first { it.isNotBlank() } }
            Text(title, color = colors.text, style = if (strong) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
            val details = cells.indices.filter { it != name && it != last && cells[it].isNotBlank() && cells[it] != title }.joinToString(" · ") { if (columns[it] == "#") "#${cells[it]}" else if (it > name && columns.size > 4 && !strong) "${columns[it]}: ${cells[it]}" else cells[it] }
            if (details.isNotBlank()) Note(details)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(cells[last], color = colors.text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
            if (!strong) Text(columns[last], color = colors.muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}
