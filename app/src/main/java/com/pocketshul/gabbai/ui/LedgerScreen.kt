package com.pocketshul.gabbai.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.HebrewDate
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.data.EntryType
import com.pocketshul.gabbai.data.LedgerEntry
import com.pocketshul.gabbai.data.LifeEvent
import com.pocketshul.gabbai.data.LifeEventKind
import com.pocketshul.gabbai.data.LifeEvents
import com.pocketshul.gabbai.data.Money
import com.pocketshul.gabbai.data.Person
import com.pocketshul.gabbai.data.PersonAccount
import com.pocketshul.gabbai.data.Totals
import com.pocketshul.gabbai.data.Tribe
import com.pocketshul.gabbai.data.UpcomingEvent
import kotlinx.serialization.Serializable
import java.text.Collator
import java.time.LocalDate

enum class LedgerTab(val title: Tr) { PEOPLE(T.congregants), EVENTS(T.events), REPORTS(T.reports) }
private enum class Filter(val title: Tr) { ALL(T.all), OPEN(T.open), SETTLED(T.settled) }

@Composable
fun LedgerScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    var tab by rememberSaveable { mutableStateOf(LedgerTab.PEOPLE) }
    val accounts by model.accounts.collectAsStateWithLifecycle()
    val events by model.events.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    val report = rememberReportState()

    Page(
        T.ledger(),
        top = { Segments(LedgerTab.entries, tab, { it.title() }, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) { tab = it } },
        action = when (tab) {
            LedgerTab.PEOPLE -> { { FloatingAction(T.addPerson(), R.drawable.ic_person_add) { nav.open(Screen.EditPerson(0)) } } }
            LedgerTab.EVENTS -> { { FloatingAction(T.addEvent()) { nav.open(Screen.EditEvent(0)) } } }
            LedgerTab.REPORTS -> null
        },
    ) {
        when (tab) {
            LedgerTab.PEOPLE -> people(accounts, query, filter, format.hebrew, { query = it }, { filter = it }) { nav.open(Screen.Person(it)) }
            LedgerTab.EVENTS -> events(events, nav)
            LedgerTab.REPORTS -> reports(report)
        }
    }
}

private fun LazyListScope.people(
    accounts: List<PersonAccount>?, query: String, filter: Filter, hebrew: Boolean, onQuery: (String) -> Unit, onFilter: (Filter) -> Unit, onOpen: (Long) -> Unit,
) {
    if (accounts == null) { item { Loading() }; return }
    if (accounts.isEmpty()) { item { EmptyState(R.drawable.ic_groups, T.noPeople(), T.noPeopleBody()) }; return }
    item("totals") { ShulCard { TotalsView(remember(accounts) { Totals.of(accounts.flatMap { it.entries }) }) } }
    item("search") { SearchField(query, onQuery, T.searchPeople()) }
    item("filter") { Options(null, Filter.entries, filter, { it.title() }, onSelect = onFilter) }
    val collator = Collator.getInstance(if (hebrew) java.util.Locale.forLanguageTag("he") else java.util.Locale.ENGLISH).apply { strength = Collator.PRIMARY }
    val shown = accounts.filter {
        it.person.matches(query) && when (filter) {
            Filter.ALL -> true
            Filter.OPEN -> it.totals.open > 0
            Filter.SETTLED -> it.totals.open == 0L && it.totals.count > 0
        }
    }.sortedWith { a, b -> collator.compare(a.person.name(hebrew), b.person.name(hebrew)) }
    if (shown.isEmpty()) item("none") { EmptyState(R.drawable.ic_search, T.nothingFound(), T.nothingFoundBody()) }
    items(shown, key = { it.person.id }) { account ->
        ShulCard(Modifier.animateItem(), onClick = { onOpen(account.person.id) }) { PersonLine(account) }
    }
}

@Composable
private fun PersonLine(account: PersonAccount) {
    val format = LocalFormat.current
    val colors = LocalColors.current
    val person = account.person
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(person.name(format.hebrew), Modifier.weight(1f, fill = false), color = colors.text, style = MaterialTheme.typography.titleLarge)
                if (person.tribe != Tribe.ISRAEL) Tag(T.tribe(person.tribe)(), modifier = Modifier.padding(start = 8.dp))
            }
            val second = person.hebrewTitle.ifBlank { person.name(!format.hebrew).takeIf { it != person.name(format.hebrew) }.orEmpty() }
            if (second.isNotBlank()) Note(second)
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (account.totals.open > 0) {
                Text(format.money(account.totals.open), color = colors.open, style = MaterialTheme.typography.titleLarge)
                Text(T.open(), color = colors.muted, style = MaterialTheme.typography.labelSmall)
            } else if (account.totals.count > 0) Tag(T.settled(), colors.paidContainer, colors.paid)
        }
    }
}

// ---- One congregant -----------------------------------------------------------------------------------------------

@Composable
fun PersonScreen(id: Long) {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val context = LocalContext.current
    val colors = LocalColors.current
    val accounts by model.accounts.collectAsStateWithLifecycle()
    val events by model.events.collectAsStateWithLifecycle()
    val calendar = shulCalendar
    val today = calendar.today(currentTime()).toEpochDay()
    val account = accounts?.firstOrNull { it.person.id == id }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val person = account?.person
    val linked = remember(events, today, id) { LifeEvents.upcoming(events.orEmpty().filter { it.personId == id }, today, calendar.minhag.adarYahrzeit) }

    Page(
        person?.name(format.hebrew).orEmpty(), nav::back, person?.hebrewTitle?.ifBlank { null },
        actions = {
            if (person != null) {
                IconAction(R.drawable.ic_edit, T.edit(), tint = colors.onHero) { nav.open(Screen.EditPerson(id)) }
                IconAction(R.drawable.ic_delete, T.delete(), tint = colors.onHero) { deleting = true }
            }
        },
        action = { if (person != null) FloatingAction(T.addEntry()) { nav.open(Screen.EditEntry(id, 0)) } },
    ) {
        if (account == null || person == null) { item { Loading() }; return@Page }
        item("totals") {
            ShulCard {
                TotalsView(account.totals)
                if (person.tribe != Tribe.ISRAEL) Tag(T.tribe(person.tribe)(), modifier = Modifier.padding(top = 12.dp))
                if (person.phone.isNotBlank()) ItemRow(format.ltr(person.phone), icon = R.drawable.ic_info, subtitle = T.call(), onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", person.phone, null))) }
                })
                if (person.notes.isNotBlank()) Note(person.notes, Modifier.padding(top = 8.dp))
            }
        }
        item("dates") {
            ShulCard {
                CardTitle(T.events(), R.drawable.ic_event) { LinkButton(T.add()) { nav.open(Screen.EditEvent(0, id)) } }
                if (linked.isEmpty()) Note(T.noEvents())
                linked.forEach { up -> EventLine(up, today, Modifier.clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { nav.open(Screen.EditEvent(up.event.id)) }) }
            }
        }
        item("title") { SectionTitle(T.history()) }
        if (account.entries.isEmpty()) item("none") { Note(T.noEntries()) }
        items(account.entries, key = { it.id }) { entry -> EntryCard(entry, Modifier.animateItem()) { nav.open(Screen.EditEntry(id, entry.id)) } }
    }
    if (deleting && account != null) {
        val n = account.entries.size
        val warning = if (format.hebrew) "גם $n הרישומים שלו יימחקו, ובהם ${format.money(account.totals.open)} פתוחים." else "Also deletes $n entries, of which ${format.money(account.totals.open)} is open."
        Confirm(T.deletePerson(), "${account.person.name(format.hebrew)}. ${if (n > 0) warning else ""}", T.delete(), { deleting = false }) {
            nav.back()
            model.run { val undo = model.repository.delete(account.person); model.say(T.deleted, undo) }
        }
    }
}

@Composable
private fun EntryCard(entry: LedgerEntry, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalColors.current
    val format = LocalFormat.current
    val model = LocalModel.current
    ShulCard(modifier, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.honor.ifBlank { T.entry(entry.type)() }, color = colors.text, style = MaterialTheme.typography.titleMedium)
                Note(listOf(format.date(LocalDate.ofEpochDay(entry.day), true), entry.parasha).filter { it.isNotBlank() }.joinToString(" · "))
                if (entry.dedication.isNotBlank()) Note(entry.dedication, color = colors.accent)
            }
            Spacer(Modifier.width(10.dp))
            Text(format.money(entry.amountCents), color = colors.text, style = MaterialTheme.typography.titleLarge)
        }
        if (entry.amountCents > 0) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (entry.isOpen) Tag("${T.open()} ${format.money(entry.openCents)}", colors.openContainer, colors.open) else Tag(T.paid(), colors.paidContainer, colors.paid)
            Spacer(Modifier.weight(1f))
            LinkButton(if (entry.isOpen) T.markPaid() else T.markOpen()) {
                model.run {
                    model.repository.save(entry.copy(paidCents = if (entry.isOpen) entry.amountCents else 0, paidAt = if (entry.isOpen) model.app.now().toEpochMilli() else null))
                    model.say(T.saved) { model.repository.save(entry) }
                }
            }
        }
    }
}

@Composable
fun EditPersonScreen(id: Long) {
    val nav = LocalNav.current
    val model = LocalModel.current
    val accounts by model.accounts.collectAsStateWithLifecycle()
    val stored = accounts?.firstOrNull { it.person.id == id }?.person
    if (id != 0L && stored == null) { Page(T.editPerson(), nav::back) { item { Loading() } }; return }
    val initial = remember(id) { stored ?: Person(nameEn = "", createdAt = model.app.now().toEpochMilli()) }
    var person by rememberDraft(id) { initial }
    var tried by rememberSaveable { mutableStateOf(false) }
    val back = rememberGuardedBack(person.copy(createdAt = 0) != initial.copy(createdAt = 0))
    val named = person.nameEn.isNotBlank() || person.nameHe.isNotBlank()
    Page(if (id == 0L) T.addPerson() else T.editPerson(), back, footer = {
        MainButton(T.save(), Modifier.fillMaxWidth()) {
            tried = true
            if (!named) return@MainButton
            val clean = person.copy(nameEn = person.nameEn.trim(), nameHe = person.nameHe.trim(), hebrewTitle = person.hebrewTitle.trim(), phone = person.phone.trim(), notes = person.notes.trim())
            model.run(T.saved) { model.repository.save(clean) }
            nav.back()
        }
    }) {
        item {
            ShulCard {
                val error = if (tried && !named) T.needNameEither() else null
                Field(person.nameEn, { person = person.copy(nameEn = it) }, T.nameEn(), error = error)
                Field(person.nameHe, { person = person.copy(nameHe = it) }, T.nameHe(), error = error)
                Field(person.hebrewTitle, { person = person.copy(hebrewTitle = it) }, "${T.calledUpAs()} · ${T.optional()}", hint = T.calledUpHint())
                Options(null, Tribe.entries, person.tribe, { T.tribe(it)() }) { person = person.copy(tribe = it) }
                Field(person.phone, { person = person.copy(phone = it) }, "${T.phone()} · ${T.optional()}", keyboard = KeyboardType.Phone, limit = 40)
                Field(person.notes, { person = person.copy(notes = it) }, "${T.notes()} · ${T.optional()}", lines = 3, limit = 2000)
            }
        }
    }
}

/** Amounts stay as typed text while editing, so an unreadable amount is pointed out instead of becoming zero. */
@Serializable
private data class EntryDraft(val entry: LedgerEntry, val amount: String, val paid: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditEntryScreen(personId: Long, id: Long) {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val calendar = shulCalendar
    val accounts by model.accounts.collectAsStateWithLifecycle()
    val account = accounts?.firstOrNull { it.person.id == personId }
    val stored = account?.entries?.firstOrNull { it.id == id }
    if (account == null || id != 0L && stored == null) { Page(T.editEntry(), nav::back) { item { Loading() } }; return }
    val today = calendar.today(model.app.now())
    fun readingFor(day: Long) = calendar.readingOn(LocalDate.ofEpochDay(day))?.name(format.hebrew).orEmpty()
    val initial = remember(id) {
        val entry = stored ?: LedgerEntry(congregantId = personId, day = today.toEpochDay(), parasha = readingFor(today.toEpochDay()), createdAt = model.app.now().toEpochMilli())
        EntryDraft(entry, if (entry.amountCents == 0L) "" else Money.plain(entry.amountCents), if (entry.paidCents == 0L) "" else Money.plain(entry.paidCents))
    }
    var draft by rememberDraft(id) { initial }
    val back = rememberGuardedBack(draft.copy(entry = draft.entry.copy(createdAt = 0)) != initial.copy(entry = initial.entry.copy(createdAt = 0)))
    var picking by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val entry = draft.entry
    val amount = Money.parse(draft.amount)
    val paid = Money.parse(draft.paid)
    val amountError = if (amount == null) T.badNumber() else null
    val paidError = when {
        paid == null -> T.badNumber()
        amount != null && paid > amount -> T.moreThanAmount()
        else -> null
    }
    Page(
        if (id == 0L) T.addEntry() else T.editEntry(), back, account.person.name(format.hebrew),
        actions = { if (stored != null) IconAction(R.drawable.ic_delete, T.delete(), tint = LocalColors.current.onHero) { deleting = true } },
        footer = {
            MainButton(T.save(), Modifier.fillMaxWidth(), enabled = amountError == null && paidError == null) {
                val paidAt = if (paid!! > 0) entry.paidAt.takeIf { paid == initial.entry.paidCents } ?: model.app.now().toEpochMilli() else null
                val clean = entry.copy(honor = entry.honor.trim(), dedication = entry.dedication.trim(), parasha = entry.parasha.trim(), amountCents = amount!!, paidCents = paid, paidAt = paidAt)
                model.run(T.saved) { model.repository.save(clean) }
                nav.back()
            }
        },
    ) {
        item {
            ShulCard {
                Segments(EntryType.entries, entry.type, { T.entry(it)() }) { draft = draft.copy(entry = entry.copy(type = it)) }
                if (entry.type == EntryType.ALIYAH) FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    T.honors(calendar.minhag.nusach).forEach { honor ->
                        val text = honor()
                        Choice(text, entry.honor == text, Role.RadioButton) { draft = draft.copy(entry = entry.copy(honor = text)) }
                    }
                }
                Field(entry.honor, { draft = draft.copy(entry = entry.copy(honor = it)) }, "${T.honor()} · ${T.optional()}")
            }
        }
        item {
            ShulCard {
                Field(draft.amount, { draft = draft.copy(amount = it) }, "${T.amount()} (${currentSettings.currency})", keyboard = KeyboardType.Decimal, error = amountError, limit = 16)
                Field(draft.paid, { draft = draft.copy(paid = it) }, "${T.amountPaid()} (${currentSettings.currency})", keyboard = KeyboardType.Decimal, error = paidError, limit = 16)
                if (amount != null && amount > 0 && paid != amount) LinkButton(T.paidInFull()) { draft = draft.copy(paid = Money.plain(amount)) }
                if (amount != null && paid != null && amount > paid) Text("${T.open()}: ${format.money(amount - paid)}", color = LocalColors.current.open, style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            ShulCard {
                ItemRow(format.date(LocalDate.ofEpochDay(entry.day), true), subtitle = T.date(), icon = R.drawable.ic_calendar_month, onClick = { picking = true })
                Field(entry.parasha, { draft = draft.copy(entry = entry.copy(parasha = it)) }, "${T.parashaBy()} · ${T.optional()}", limit = 80)
                Field(entry.dedication, { draft = draft.copy(entry = entry.copy(dedication = it)) }, "${T.dedication()} · ${T.optional()}", lines = 2, limit = 500)
            }
        }
    }
    if (picking) CalendarDialog(LocalDate.ofEpochDay(entry.day), { picking = false }) { day -> day?.let { draft = draft.copy(entry = entry.copy(day = it.toEpochDay(), parasha = readingFor(it.toEpochDay()))) } }
    if (deleting && stored != null) Confirm(T.deleteEntry(), "${stored.honor.ifBlank { T.entry(stored.type)() }} · ${format.money(stored.amountCents)}", T.delete(), { deleting = false }) {
        nav.back()
        model.run { model.repository.delete(stored); model.say(T.deleted) { model.repository.save(stored) } }
    }
}

// ---- Yahrzeits, birthdays and anniversaries -----------------------------------------------------------------------

private fun LazyListScope.events(events: List<LifeEvent>?, nav: Nav) {
    if (events == null) { item { Loading() }; return }
    if (events.isEmpty()) { item { EmptyState(R.drawable.ic_event, T.noEvents(), T.noEventsBody()) }; return }
    item("list") {
        val calendar = shulCalendar
        val today = calendar.today(currentTime()).toEpochDay()
        val upcoming = remember(events, today, calendar) { LifeEvents.upcoming(events, today, calendar.minhag.adarYahrzeit) }
        Column(verticalArrangement = Arrangement.spacedBy(gap(12))) {
            upcoming.forEach { up -> ShulCard(onClick = { nav.open(Screen.EditEvent(up.event.id)) }) { EventLine(up, today) } }
        }
    }
}

@Composable
fun EventLine(up: UpcomingEvent, today: Long, modifier: Modifier = Modifier) {
    val format = LocalFormat.current
    val colors = LocalColors.current
    val date = LocalDate.ofEpochDay(up.day)
    Row(modifier.fillMaxWidth().padding(vertical = gap(5)), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(eventIcon(up.event.kind))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(up.event.name(format.hebrew), color = colors.text, style = MaterialTheme.typography.titleMedium)
            val years = if (up.years > 0) " · ${up.years}" else ""
            Note(listOf(T.event(up.event.kind)() + years, up.event.relation).filter { it.isNotBlank() }.joinToString(" · "))
            Note("${format.hebrewDate(HebrewDate.of(up.day), false)} · ${format.weekday(date)} ${format.civil(date, false)}")
        }
        val soon = up.day - today <= 7
        Tag(format.inDays(today, up.day), if (soon) colors.accentContainer else colors.surfaceVariant, if (soon) colors.onAccentContainer else colors.text)
    }
}

private fun eventIcon(kind: LifeEventKind) = when (kind) {
    LifeEventKind.YAHRZEIT -> R.drawable.ic_local_fire_department
    LifeEventKind.BIRTHDAY -> R.drawable.ic_cake
    LifeEventKind.ANNIVERSARY -> R.drawable.ic_favorite
}

@Composable
fun EditEventScreen(id: Long, personId: Long?) {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val calendar = shulCalendar
    val events by model.events.collectAsStateWithLifecycle()
    val accounts by model.accounts.collectAsStateWithLifecycle()
    val stored = events?.firstOrNull { it.id == id }
    if (id != 0L && stored == null) { Page(T.editEvent(), nav::back) { item { Loading() } }; return }
    val now = remember { calendar.hebrewDate(model.app.now()) }
    val initial = remember(id) { stored ?: LifeEvent(kind = LifeEventKind.YAHRZEIT, name = "", personId = personId, year = now.year, month = now.month, day = now.day) }
    var event by rememberDraft(id) { initial }
    val back = rememberGuardedBack(event != initial)
    var tried by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val named = event.name.isNotBlank() || event.nameHe.isNotBlank()
    val date = HebrewDate(event.year, event.month, event.day)

    Page(
        if (id == 0L) T.addEvent() else T.editEvent(), back, actions = { if (stored != null) IconAction(R.drawable.ic_delete, T.delete(), tint = LocalColors.current.onHero) { deleting = true } },
        footer = {
            MainButton(T.save(), Modifier.fillMaxWidth()) {
                tried = true
                if (!named) return@MainButton
                model.run(T.saved) { model.repository.save(event.copy(name = event.name.trim(), nameHe = event.nameHe.trim(), relation = event.relation.trim())) }
                nav.back()
            }
        },
    ) {
        item {
            ShulCard {
                Segments(LifeEventKind.entries, event.kind, { T.event(it)() }) { event = event.copy(kind = it) }
                Spacer(Modifier.size(8.dp))
                val error = if (tried && !named) T.needNameEither() else null
                Field(event.name, { event = event.copy(name = it) }, T.whoseName(), error = error)
                Field(event.nameHe, { event = event.copy(nameHe = it) }, T.whoseNameHe(), error = error)
                Field(event.relation, { event = event.copy(relation = it) }, "${T.relation()} · ${T.optional()}", hint = T.relationHint())
                ItemRow(accounts?.firstOrNull { it.person.id == event.personId }?.person?.name(format.hebrew) ?: T.nobody(), subtitle = T.linkedPerson(), icon = R.drawable.ic_groups, onClick = { choosing = true })
            }
        }
        item {
            ShulCard {
                ItemRow(format.hebrewDate(date), subtitle = format.civil(LocalDate.ofEpochDay(date.epochDay)), icon = R.drawable.ic_calendar_month, onClick = { picking = true })
                val next = remember(event, calendar) { event.next(calendar.today(model.app.now()).toEpochDay(), calendar.minhag.adarYahrzeit) }
                Note("${NEXT_TIME()}: ${format.weekday(LocalDate.ofEpochDay(next))} ${format.civil(LocalDate.ofEpochDay(next))}, ${T.beginsEvening()}")
                SwitchRow(T.remindMe(), event.remind, subtitle = if (currentSettings.reminders.enabled) null else REMINDERS_OFF()) { event = event.copy(remind = it) }
                if (!currentSettings.reminders.enabled) LinkButton(T.reminders()) { nav.open(Screen.Reminders) }
            }
        }
    }
    if (picking) HebrewDateDialog(date, { picking = false }) { event = event.copy(year = it.year, month = it.month, day = it.day) }
    if (choosing) PersonDialog(accounts.orEmpty(), event.personId, { choosing = false }) { event = event.copy(personId = it) }
    if (deleting && stored != null) Confirm(T.deleteEvent(), stored.name(format.hebrew), T.delete(), { deleting = false }) {
        nav.back()
        model.run { model.repository.delete(stored); model.say(T.deleted) { model.repository.save(stored) } }
    }
}

private val NEXT_TIME = Tr("Next", "הבא")
private val REMINDERS_OFF = Tr("Reminders are switched off in Settings", "התזכורות כבויות בהגדרות")

@Composable
private fun PersonDialog(accounts: List<PersonAccount>, selected: Long?, onDismiss: () -> Unit, onPick: (Long?) -> Unit) {
    val format = LocalFormat.current
    var query by rememberSaveable { mutableStateOf("") }
    ShulDialog(onDismiss, T.linkedPerson(), buttons = { LinkButton(T.cancel(), onClick = onDismiss) }) {
        SearchField(query, { query = it }, T.searchPeople())
        ItemRow(T.nobody(), onClick = { onPick(null); onDismiss() }) { if (selected == null) Glyph(R.drawable.ic_check, T.active()) }
        accounts.filter { it.person.matches(query) }.sortedBy { it.person.name(format.hebrew) }.take(40).forEach { account ->
            ItemRow(account.person.name(format.hebrew), onClick = { onPick(account.person.id); onDismiss() }) { if (account.person.id == selected) Glyph(R.drawable.ic_check, T.active()) }
        }
    }
}
