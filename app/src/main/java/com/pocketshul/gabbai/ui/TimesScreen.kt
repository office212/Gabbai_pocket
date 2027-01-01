package com.pocketshul.gabbai.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.Anchor
import com.pocketshul.gabbai.core.Days
import com.pocketshul.gabbai.core.HebrewDate
import com.pocketshul.gabbai.core.PrayerOverride
import com.pocketshul.gabbai.core.PrayerRule
import com.pocketshul.gabbai.core.PrayerTime
import com.pocketshul.gabbai.core.Service
import com.pocketshul.gabbai.core.ShulCalendar
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.data.DateStyle
import java.time.Instant
import java.time.LocalDate

@Composable
fun TimesScreen() {
    val nav = LocalNav.current
    val format = LocalFormat.current
    val calendar = shulCalendar
    val now = currentTime()
    val today = calendar.today(now)
    // Null follows today, so the page moves on by itself at midnight and when switching to another time zone.
    var chosen by rememberSaveable { mutableStateOf<Long?>(null) }
    val date = chosen?.let(LocalDate::ofEpochDay) ?: today
    fun go(day: LocalDate) { chosen = day.toEpochDay().takeIf { it != today.toEpochDay() } }
    var picking by rememberSaveable { mutableStateOf(false) }
    var changing by remember { mutableStateOf<PrayerTime?>(null) }

    Page(
        T.times(), actions = { PlaceChip() },
        top = {
            Column(Modifier.padding(horizontal = 12.dp).padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconAction(R.drawable.ic_chevron_left, T.previousDay()) { go(date.minusDays(1)) }
                    Column(
                        Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable(onClickLabel = T.chooseDate()) { picking = true }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("${format.weekday(date)}${if (date == today) " · ${T.today()}" else ""}", color = LocalColors.current.text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                        Text(format.date(date, withYear = true), color = LocalColors.current.muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                    IconAction(R.drawable.ic_chevron_right, T.nextDay()) { go(date.plusDays(1)) }
                }
                Row {
                    val sunday = ShulCalendar.weekStart(date)
                    for (day in sunday..sunday + 6) {
                        DayCell(day, day == date.toEpochDay(), Modifier.weight(1f), format.dateStyle != DateStyle.CIVIL_FIRST, mark = calendar.holidays(LocalDate.ofEpochDay(day)).isNotEmpty()) { go(LocalDate.ofEpochDay(day)) }
                    }
                }
            }
        },
    ) {
        if (date != today) item("today") { LinkButton(T.today()) { chosen = null } }
        val holidays = calendar.holidays(date)
        val reading = calendar.readingOn(date)
        if (holidays.isNotEmpty() || reading != null) item("holiday") {
            ShulCard {
                if (reading != null) Text("${T.parashat()} ${reading.name(format.hebrew)}", color = LocalColors.current.text, style = MaterialTheme.typography.headlineSmall)
                if (holidays.isNotEmpty()) Text(format.holidays(holidays), color = LocalColors.current.accent, style = MaterialTheme.typography.titleLarge)
            }
        }
        item("prayers") {
            val prayers = remember(calendar, date) { calendar.prayers(date) }
            if (calendar.rules.isEmpty()) NoPrayers() else ShulCard {
                CardTitle(T.prayers(), R.drawable.ic_groups) { LinkButton(T.prayerSchedule()) { nav.open(Screen.Schedule) } }
                if (prayers.isEmpty()) Note(T.noPrayersToday())
                prayers.forEach { prayer ->
                    PrayerRow(prayer, if (date == today) now else Instant.MIN, Modifier.clip(MaterialTheme.shapes.small).clickable(onClickLabel = T.changeThisWeek()) { changing = prayer }.padding(vertical = gap(6)))
                }
            }
        }
        item("zmanim") {
            ShulCard {
                CardTitle(T.zmanim(), R.drawable.ic_wb_sunny)
                ZmanimList(date, now)
            }
        }
    }
    if (picking) CalendarDialog(date, { picking = false }) { it?.let(::go) }
    changing?.let { PrayerDialog(it) { changing = null } }
}

private val DAILY = listOf(
    Anchor.DAWN, Anchor.MISHEYAKIR, Anchor.SUNRISE, Anchor.SHEMA_MGA, Anchor.SHEMA_GRA, Anchor.TEFILA_MGA, Anchor.TEFILA_GRA, Anchor.MIDDAY,
    Anchor.MINCHA_GEDOLA, Anchor.MINCHA_KETANA, Anchor.PLAG, Anchor.CANDLES, Anchor.SUNSET, Anchor.NIGHTFALL, Anchor.SHABBAT_END, Anchor.RABBENU_TAM, Anchor.MIDNIGHT,
)

/** All zmanim of [date]; those already past are faded and the next one stands out. */
@Composable
fun ZmanimList(date: LocalDate, now: Instant) {
    val calendar = shulCalendar
    val format = LocalFormat.current
    val rest = calendar.isRestDay(date)
    val eve = calendar.isRestDay(date.plusDays(1))
    val zmanim = calendar.zmanim(date)
    val shown = DAILY.filter { (it != Anchor.CANDLES || eve && !rest) && (it != Anchor.SHABBAT_END || rest) }
    val next = if (date == calendar.today(now)) shown.firstOrNull { zmanim[it]?.let { time -> time > now } == true } else null
    shown.forEach { anchor ->
        val time = zmanim[anchor]
        val name = if (anchor == Anchor.SHABBAT_END && date.dayOfWeek != java.time.DayOfWeek.SATURDAY) T.holidayEnds else T.anchor(anchor)
        if (time == null) TimeRow(name(), T.doesNotOccur(), faded = true)
        else TimeRow(name(), format.zman(anchor, time, calendar.place.zone), faded = next != null && time <= now, note = if (anchor == next) format.countdown(now, time) else null)
    }
}

/** Change one prayer for the week it falls in, or go on to the regular rule. */
@Composable
private fun PrayerDialog(prayer: PrayerTime, onDismiss: () -> Unit) {
    val model = LocalModel.current
    val nav = LocalNav.current
    val format = LocalFormat.current
    val name = format.text(T.name(prayer.rule, shulCalendar.minhag.nusach))
    val week = ShulCalendar.weekStart(prayer.date)
    var picking by rememberSaveable { mutableStateOf(false) }
    if (picking) {
        TimeDialog("$name · ${format.weekday(prayer.date)}", prayer.time?.let { it.hour * 60 + it.minute } ?: 720, onDismiss) {
            model.run(T.changedThisWeek) { model.repository.override(PrayerOverride(prayer.rule.id, week, it)) }
        }
        return
    }
    ShulDialog(onDismiss, name, buttons = { LinkButton(T.close(), color = LocalColors.current.text, onClick = onDismiss) }) {
        Text("${format.weekday(prayer.date)} · ${format.time(prayer.time)}", color = LocalColors.current.accent, style = MaterialTheme.typography.titleLarge)
        ItemRow(T.changeThisWeek(), subtitle = T.changeThisWeekBody(), icon = R.drawable.ic_schedule, onClick = { picking = true })
        if (!prayer.cancelled) ItemRow(T.cancelThisWeek(), icon = R.drawable.ic_close, onClick = { onDismiss(); model.run(T.cancelledThisWeek) { model.repository.override(PrayerOverride(prayer.rule.id, week, null)) } })
        if (prayer.changedThisWeek) ItemRow(T.backToRegular(), icon = R.drawable.ic_undo, onClick = { onDismiss(); model.run(T.saved) { model.repository.clearOverride(prayer.rule.id, week) } })
        ItemRow(T.editRule(), icon = R.drawable.ic_edit, onClick = { onDismiss(); nav.open(Screen.EditRule(prayer.rule.id)) })
    }
}

// ---- Regular schedule ---------------------------------------------------------------------------------------------

@Composable
fun ruleTime(rule: PrayerRule): String {
    val format = LocalFormat.current
    if (rule.anchor == Anchor.FIXED) return format.minuteOfDay(rule.minutes)
    val own = when (rule.anchor) {
        Anchor.MINCHA_RULE -> shulCalendar.minhag.mincha
        Anchor.MAARIV_RULE -> shulCalendar.minhag.maariv
        else -> null
    }
    val text = format.offset(rule.minutes, T.anchor(rule.anchor))
    return if (own == null) text else "$text: ${format.offset(own.offset, T.anchor(own.anchor))}"
}

@Composable
fun ScheduleScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val calendar = shulCalendar
    val format = LocalFormat.current
    val board = LocalBoard.current
    val groups = remember(calendar) { calendar.rules.groupBy { it.service }.toSortedMap() }
    var copying by rememberSaveable { mutableStateOf(false) }
    var replacing by rememberSaveable { mutableStateOf<Long?>(null) }
    val others = board.places.filter { it.id != calendar.place.id }

    Page(T.prayerSchedule(), nav::back, calendar.place.displayName(format.hebrew), action = { FloatingAction(T.addPrayer()) { nav.open(Screen.EditRule(0)) } }) {
        if (groups.isEmpty()) item { NoPrayers() } else item { Note(T.specialDaysHint()) }
        items(groups.entries.toList(), key = { it.key }) { (service, rules) ->
            ShulCard(Modifier.animateItem()) {
                CardTitle(format.text(T.service(service, calendar.minhag.nusach)), serviceIcon(service))
                rules.sortedBy { it.days }.forEach { rule ->
                    val title = ruleTime(rule)
                    val own = if (rule.label.isBlank() && rule.labelHe.isBlank()) "" else format.text(T.name(rule, calendar.minhag.nusach)) + " · "
                    ItemRow(title, subtitle = own + format.text(T.days(rule.days)), onClick = { nav.open(Screen.EditRule(rule.id)) })
                }
            }
        }
        if (groups.isNotEmpty()) item { LinkButton(T.useSuggested()) { replacing = 0 } }
        if (others.isNotEmpty()) item { LinkButton(T.copyFrom()) { copying = true } }
    }
    if (copying) ShulDialog({ copying = false }, T.copyFrom(), buttons = { LinkButton(T.cancel()) { copying = false } }) {
        others.forEach { place -> ItemRow(place.displayName(format.hebrew), icon = R.drawable.ic_location_on, onClick = { copying = false; replacing = place.id }) }
    }
    replacing?.let { source ->
        fun replace() = model.run(T.saved) { if (source == 0L) model.repository.suggestSchedule(calendar.place.id) else model.repository.copySchedule(source, calendar.place.id) }
        Confirm(T.replaceTimesTitle(), T.replaceTimesBody(), T.replace(), { replacing = null }) { replace() }
    }
}

private fun serviceIcon(service: Service): Int = when (service) {
    Service.SHACHARIT, Service.SELICHOT -> R.drawable.ic_wb_twilight
    Service.MUSAF, Service.MINCHA -> R.drawable.ic_wb_sunny
    Service.ARVIT -> R.drawable.ic_nights_stay
    Service.KABBALAT_SHABBAT -> R.drawable.ic_local_fire_department
    Service.SHIUR, Service.TEHILLIM -> R.drawable.ic_menu_book
    else -> R.drawable.ic_groups
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditRuleScreen(id: Long) {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val calendar = shulCalendar
    val stored = calendar.rules.firstOrNull { it.id == id }
    val initial = stored ?: PrayerRule(placeId = calendar.place.id, service = Service.SHACHARIT, days = Days.WEEKDAYS, minutes = 7 * 60)
    var rule by rememberDraft(id) { initial }
    val back = rememberGuardedBack(rule != initial)
    var picking by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    Page(
        if (stored == null) T.addPrayer() else T.editRule(), back,
        actions = { if (stored != null) IconAction(R.drawable.ic_delete, T.delete(), tint = LocalColors.current.onHero) { deleting = true } },
        footer = {
            MainButton(T.save(), Modifier.fillMaxWidth(), enabled = rule.days != 0) {
                model.run(T.saved) { model.repository.save(rule.copy(label = rule.label.trim(), labelHe = rule.labelHe.trim())) }
                nav.back()
            }
        },
    ) {
        item {
            ShulCard {
                Options(T.prayer(), Service.entries, rule.service, { format.text(T.service(it, calendar.minhag.nusach)) }) { rule = rule.copy(service = it) }
                Field(rule.label, { rule = rule.copy(label = it) }, "${T.customName()} · ${T.optional()}", limit = 60)
                Field(rule.labelHe, { rule = rule.copy(labelHe = it) }, "${T.customNameHe()} · ${T.optional()}", limit = 60)
            }
        }
        item {
            ShulCard {
                Text(T.whichDays(), color = LocalColors.current.text, style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Days.ALL.forEach { flag -> Choice(format.text(T.dayFlag(flag)), rule.days and flag != 0) { rule = rule.copy(days = rule.days xor flag) } }
                }
                Note(T.specialDaysHint())
            }
        }
        item {
            ShulCard {
                val fixed = rule.anchor == Anchor.FIXED
                Segments(listOf(true, false), fixed, { if (it) T.fixedTime() else T.byZman() }) {
                    if (it != fixed) rule = if (it) rule.copy(anchor = Anchor.FIXED, minutes = 7 * 60) else rule.copy(anchor = Anchor.SUNSET, minutes = -15)
                }
                Spacer(Modifier.size(8.dp))
                if (fixed) ItemRow(format.minuteOfDay(rule.minutes), subtitle = T.pickTime(), icon = R.drawable.ic_schedule, onClick = { picking = true })
                else AnchorFields(rule.anchor, rule.minutes, { choosing = true }) { rule = rule.copy(minutes = it) }
            }
        }
        item { RulePreview(rule) }
    }
    if (picking) TimeDialog(T.pickTime(), rule.minutes, { picking = false }) { rule = rule.copy(minutes = it) }
    if (choosing) AnchorDialog(rule.anchor, { choosing = false }) { rule = rule.copy(anchor = it) }
    if (deleting) Confirm("${T.delete()}?", format.text(T.name(rule, calendar.minhag.nusach)) + " · " + format.text(T.days(rule.days)), T.delete(), { deleting = false }) {
        model.run(T.deleted) { model.repository.delete(stored!!) }
        nav.back()
    }
}

/** "20 min before Sunset": the zman and the distance from it. */
@Composable
fun AnchorFields(anchor: Anchor, minutes: Int, onChoose: () -> Unit, onMinutes: (Int) -> Unit) {
    val format = LocalFormat.current
    ItemRow(format.text(T.anchor(anchor)), subtitle = T.countedFrom(), icon = R.drawable.ic_wb_twilight, onClick = onChoose)
    val side = if (minutes < 0) T.before() else if (minutes > 0) T.after() else T.atTime()
    Stepper(side, minutes, "${Math.abs(minutes)} ${T.minutesShort()}", -180..180, step = 1, onChange = onMinutes)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(-10, 10).forEach { by -> SideButton(if (by < 0) "−10" else "+10") { onMinutes((minutes + by).coerceIn(-180, 180)) } } }
}

@Composable
fun AnchorDialog(selected: Anchor, onDismiss: () -> Unit, allowRules: Boolean = true, onPick: (Anchor) -> Unit) {
    val format = LocalFormat.current
    ShulDialog(onDismiss, T.countedFrom(), buttons = { LinkButton(T.cancel(), onClick = onDismiss) }) {
        Anchor.entries.filter { it != Anchor.FIXED && (allowRules || it != Anchor.MINCHA_RULE && it != Anchor.MAARIV_RULE) }.forEach { anchor ->
            ItemRow(format.text(T.anchor(anchor)), onClick = { onPick(anchor); onDismiss() }) { if (anchor == selected) Glyph(R.drawable.ic_check, T.active()) }
        }
    }
}

private val COMING = Tr("The next times by this rule", "הזמנים הקרובים לפי כלל זה")

/** The next few days this rule would apply to, calculated live while editing. */
@Composable
private fun RulePreview(rule: PrayerRule) {
    val calendar = shulCalendar
    val format = LocalFormat.current
    val today = calendar.today(currentTime())
    // A lone rule with an id of its own, so nothing else on the schedule gets in the way.
    val times = remember(calendar, rule, today) {
        val only = ShulCalendar(calendar.place, calendar.minhag, listOf(rule.copy(enabled = true)))
        (0L..400L).asSequence().flatMap { only.prayers(today.plusDays(it)) }.take(4).toList()
    }
    ShulCard {
        CardTitle(COMING(), R.drawable.ic_visibility)
        if (times.isEmpty()) Note(T.noPrayersToday())
        times.forEach { TimeRow("${format.weekday(it.date)} · ${format.hebrewDate(HebrewDate.of(it.date.toEpochDay()), false)}", format.time(it.time)) }
    }
}
