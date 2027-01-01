package com.pocketshul.gabbai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.Anchor
import com.pocketshul.gabbai.core.Holidays
import com.pocketshul.gabbai.core.PrayerTime
import com.pocketshul.gabbai.data.HomeBlockType
import com.pocketshul.gabbai.data.LifeEvents
import com.pocketshul.gabbai.data.Notices
import com.pocketshul.gabbai.data.Totals

@Composable
fun HomeScreen() {
    val blocks = currentSettings.design.homeBlocks.filter { it.visible }.map { it.type }
    val hero = blocks.firstOrNull() == HomeBlockType.HEADER
    Column(Modifier.fillMaxSize().background(LocalColors.current.background)) {
        if (!hero) TopBand(currentSettings.shul(LocalFormat.current.hebrew).ifBlank { T.appName() }, null) { PlaceChip() }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 24.dp + WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(gap(14)), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(blocks, key = { it }) { block ->
                if (block == HomeBlockType.HEADER) HomeHeader(first = hero) else {
                    Box(
                        Modifier.animateItem().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).widthIn(max = MAX_WIDTH).fillMaxWidth()
                            .padding(horizontal = 16.dp).padding(top = if (!hero && block == blocks.first()) 16.dp else 0.dp),
                    ) { HomeBlock(block) }
                }
            }
        }
    }
}

@Composable
private fun HomeBlock(type: HomeBlockType) {
    val nav = LocalNav.current
    when (type) {
        HomeBlockType.HEADER -> Unit
        HomeBlockType.NEXT_PRAYER -> NextPrayerCard()
        HomeBlockType.SHABBAT -> ShabbatCard()
        HomeBlockType.PRAYERS -> TodayPrayersCard()
        HomeBlockType.SHABBAT_MODE -> ShabbatModeCard { nav.open(Screen.ShabbatMode) }
        HomeBlockType.NOTICES -> HomeNotices()
        HomeBlockType.ZMANIM -> HomeZmanim()
        HomeBlockType.EVENTS -> HomeEvents()
        HomeBlockType.LEDGER -> HomeLedger()
    }
}

@Composable
private fun HomeHeader(first: Boolean) {
    val colors = LocalColors.current
    val format = LocalFormat.current
    val calendar = shulCalendar
    val now = currentTime()
    val settings = currentSettings
    val today = calendar.today(now)
    val hebrewDay = calendar.hebrewDate(now)
    HeroBackground(Modifier.fillMaxWidth()) {
        val insets = if (first) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)) else Modifier
        Column(insets.align(Alignment.Center).widthIn(max = MAX_WIDTH).fillMaxWidth().padding(horizontal = 20.dp).padding(top = gap(14), bottom = gap(24))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Logo(44.dp, Modifier.padding(end = 10.dp))
                Text(
                    settings.shul(format.hebrew).ifBlank { T.appName() }, Modifier.weight(1f).semantics { heading() }, color = colors.onHero, style = MaterialTheme.typography.titleLarge,
                )
                PlaceChip()
            }
            Spacer(Modifier.height(gap(26)))
            val civil = "${format.weekday(today)} · ${format.civil(today)}"
            val evening = if (calendar.isAfterSunset(now)) " · ${T.afterSunset()}" else ""
            Text(format.hebrewDate(hebrewDay), color = colors.heroAccent, style = MaterialTheme.typography.displayMedium)
            Text(civil + evening, color = colors.onHero, style = MaterialTheme.typography.titleMedium)
            val day = java.time.LocalDate.ofEpochDay(hebrewDay.epochDay)
            val holidays = calendar.holidays(day)
            if (holidays.isNotEmpty()) Text(format.holidays(holidays), color = colors.heroAccent, style = MaterialTheme.typography.titleLarge)
            Holidays.omer(hebrewDay.epochDay).takeIf { it > 0 }?.let { Text("${T.omer()}: $it", color = colors.onHero, style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(gap(16)))
            val (readingDay, reading) = calendar.reading(now)
            Text("${T.parashat()} ${reading.name(format.hebrew)}", color = colors.onHero, style = MaterialTheme.typography.headlineLarge)
            Holidays.specialShabbat(readingDay.toEpochDay()).forEach { Text(if (format.hebrew) it.second else it.first, color = colors.heroAccent, style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** The active place. Tapping it offers all saved places, so switching takes two taps from anywhere. */
@Composable
fun PlaceChip() {
    val colors = LocalColors.current
    val board = LocalBoard.current
    val format = LocalFormat.current
    val model = LocalModel.current
    val nav = LocalNav.current
    val place = board.calendar!!.place
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.heightIn(min = 48.dp).widthIn(max = 220.dp).clip(RoundedCornerShape(50)).clickable(onClickLabel = T.switchPlace(), role = Role.Button) { open = true }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(if (place.followDevice) R.drawable.ic_my_location else R.drawable.ic_location_on, tint = colors.heroAccent, size = 20)
        Spacer(Modifier.width(6.dp))
        Text(place.displayName(format.hebrew), color = colors.onHero, style = MaterialTheme.typography.labelLarge, maxLines = 2)
    }
    if (open) {
        ShulDialog({ open = false }, T.switchPlace(), buttons = {
            LinkButton(T.addPlace()) { open = false; nav.open(Screen.AddPlace) }
            LinkButton(T.places()) { open = false; nav.open(Screen.Places) }
        }) {
            board.places.forEach { other ->
                ItemRow(
                    other.displayName(format.hebrew), subtitle = if (other.id == board.settings.homePlaceId) T.homePlace() else null,
                    icon = if (other.id == board.settings.homePlaceId) R.drawable.ic_home else R.drawable.ic_location_on,
                    onClick = { open = false; if (other.id != place.id) model.use(other) },
                ) { if (other.id == place.id) Glyph(R.drawable.ic_check, T.active()) }
            }
        }
    }
}

// ---- Cards --------------------------------------------------------------------------------------------------------

@Composable
fun CardTitle(text: String, icon: Int, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp).padding(bottom = gap(6)), verticalAlignment = Alignment.CenterVertically) {
        Glyph(icon, size = 20)
        Spacer(Modifier.width(8.dp))
        Text(text, Modifier.weight(1f).semantics { heading() }, color = LocalColors.current.accent, style = MaterialTheme.typography.titleMedium)
        action()
    }
}

/** A label with its time. The name may wrap; the time never does. */
@Composable
fun TimeRow(label: String, time: String, modifier: Modifier = Modifier, strong: Boolean = false, faded: Boolean = false, note: String? = null) {
    val colors = LocalColors.current
    val color = if (faded) colors.muted else colors.text
    Row(modifier.fillMaxWidth().padding(vertical = gap(5)).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = color, style = if (strong) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge)
            if (note != null) Text(note, color = colors.accent, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.width(12.dp))
        Text(time, color = color, style = if (strong) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

@Composable
private fun NextPrayerCard() {
    val calendar = shulCalendar
    val now = currentTime()
    val format = LocalFormat.current
    val nav = LocalNav.current
    val next = remember(calendar, now) { calendar.nextPrayer(now) }
    if (next == null) {
        NoPrayers()
        return
    }
    ShulCard(onClick = { nav.open(Screen.Times) }) {
        CardTitle(T.nextPrayer(), R.drawable.ic_schedule)
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(format.text(T.name(next.prayer.rule, calendar.minhag.nusach)), color = LocalColors.current.text, style = MaterialTheme.typography.displaySmall)
                val day = if (next.prayer.date == calendar.today(now)) "" else format.weekday(next.prayer.date) + " · "
                Note(day + format.countdown(now, next.at))
            }
            Text(format.time(next.prayer.time), color = LocalColors.current.accent, style = MaterialTheme.typography.displayMedium)
        }
    }
}

@Composable
fun NoPrayers() {
    val model = LocalModel.current
    val nav = LocalNav.current
    val place = shulCalendar.place
    ShulCard {
        EmptyState(R.drawable.ic_schedule, T.noPrayers(), T.noPrayersBody()) {
            MainButton(T.useSuggested()) { model.run { model.repository.suggestSchedule(place.id) } }
            LinkButton(T.prayerSchedule()) { nav.open(Screen.Schedule) }
        }
    }
}

@Composable
private fun ShabbatCard() {
    val calendar = shulCalendar
    val now = currentTime()
    val format = LocalFormat.current
    val span = remember(calendar, now) { calendar.restSpan(now) }
    val zone = calendar.place.zone
    val colors = LocalColors.current
    ShulCard {
        CardTitle(format.spanTitle(span, calendar), R.drawable.ic_local_fire_department)
        span.lightings.forEach { lighting ->
            val eve = lighting.forDate.minusDays(1)
            val anchor = if (lighting.afterNightfall) Anchor.SHABBAT_END else Anchor.CANDLES
            val passed = lighting.time != null && lighting.time <= now
            TimeRow(
                "${T.candles()} · ${format.weekday(eve)}", (if (lighting.afterNightfall) "${T.after()} " else "") + format.zman(anchor, lighting.time, zone), strong = true, faded = passed,
                note = lighting.time?.takeIf { it > now && it.epochSecond - now.epochSecond < 2 * 86_400 }?.let { format.countdown(now, it) },
            )
        }
        TimeRow(
            format.spanEnds(span) + if (span.last.dayOfWeek == java.time.DayOfWeek.SATURDAY) "" else " · ${format.weekday(span.last)}", format.zman(Anchor.SHABBAT_END, span.end, zone), strong = true,
            note = span.end?.takeIf { calendar.isRestTime(now) }?.let { format.countdown(now, it) },
        )
        if (span.lightings.any { it.time == null } || span.end == null) Note(NO_SUN(), color = colors.error)
    }
}

private val NO_SUN = com.pocketshul.gabbai.core.Tr(
    "The sun does not set or rise here on these days. Ask your rabbi when to begin and end.", "בימים אלה השמש אינה שוקעת או זורחת כאן. שאלו רב מתי להתחיל ומתי לסיים.",
)

@Composable
fun PrayerRow(prayer: PrayerTime, now: java.time.Instant, modifier: Modifier = Modifier) {
    val format = LocalFormat.current
    TimeRow(
        format.text(T.name(prayer.rule, shulCalendar.minhag.nusach)), if (prayer.cancelled) "—" else format.time(prayer.time), modifier,
        faded = prayer.cancelled || prayer.time?.toInstant()?.let { it <= now } == true,
        note = if (prayer.cancelled) T.cancelledThisWeek() else if (prayer.changedThisWeek) T.changedThisWeek() else null,
    )
}

@Composable
private fun TodayPrayersCard() {
    val calendar = shulCalendar
    if (calendar.rules.isEmpty()) return
    val now = currentTime()
    val nav = LocalNav.current
    val today = calendar.today(now)
    val prayers = remember(calendar, today) { calendar.prayers(today) }
    ShulCard(onClick = { nav.open(Screen.Times) }) {
        CardTitle(T.prayersToday(), R.drawable.ic_today)
        if (prayers.isEmpty()) Note(T.noPrayersToday())
        prayers.forEach { PrayerRow(it, now) }
    }
}

@Composable
private fun ShabbatModeCard(onClick: () -> Unit) {
    val colors = LocalColors.current
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = onClick)) {
        HeroBackground(Modifier.matchParentSize(), picture = false) {}
        Row(Modifier.padding(horizontal = gap(18), vertical = gap(18)), verticalAlignment = Alignment.CenterVertically) {
            Glyph(R.drawable.ic_nights_stay, tint = colors.heroAccent, size = 34)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(T.enterShabbatMode(), color = colors.heroAccent, style = MaterialTheme.typography.headlineSmall)
                Text(T.shabbatModeBody(), color = colors.onHero, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun HomeNotices() {
    val model = LocalModel.current
    val nav = LocalNav.current
    val all by model.announcements.collectAsStateWithLifecycle()
    val today = shulCalendar.today(currentTime()).toEpochDay()
    val notices = remember(all, today) { Notices.on(all.orEmpty(), today).take(4) }
    Column(verticalArrangement = Arrangement.spacedBy(gap(8))) {
        SectionTitle(T.announcements()) { LinkButton(if (notices.isEmpty()) T.addNotice() else T.seeAll()) { nav.open(if (notices.isEmpty()) Screen.EditNotice(0) else Screen.Board) } }
        if (notices.isEmpty()) ShulCard { Note(T.noNotices()) }
        notices.forEach { NoticeCard(it, currentSettings.design.boardLayout) { nav.open(Screen.EditNotice(it.id)) } }
    }
}

@Composable
private fun HomeZmanim() {
    val nav = LocalNav.current
    val now = currentTime()
    ShulCard(onClick = { nav.open(Screen.Times) }) {
        CardTitle(T.zmanim(), R.drawable.ic_wb_sunny)
        ZmanimList(shulCalendar.today(now), now)
    }
}

@Composable
private fun HomeEvents() {
    val model = LocalModel.current
    val nav = LocalNav.current
    val calendar = shulCalendar
    val events by model.events.collectAsStateWithLifecycle()
    val today = calendar.today(currentTime()).toEpochDay()
    val soon = remember(events, today, calendar) { LifeEvents.upcoming(events.orEmpty(), today, calendar.minhag.adarYahrzeit).takeWhile { it.day - today <= 30 }.take(4) }
    if (soon.isEmpty()) return
    ShulCard(onClick = { nav.open(Screen.Ledger) }) {
        CardTitle(T.upcomingYahrzeits(), R.drawable.ic_event)
        soon.forEach { EventLine(it, today) }
    }
}

@Composable
private fun HomeLedger() {
    val nav = LocalNav.current
    val accounts by LocalModel.current.accounts.collectAsStateWithLifecycle()
    val totals = remember(accounts) { Totals.of(accounts.orEmpty().flatMap { it.entries }) }
    ShulCard(onClick = { nav.open(Screen.Ledger) }) { TotalsView(totals) }
}

/** Pledged, paid and open, with a bar showing how much has come in. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.TotalsView(totals: Totals) {
    val colors = LocalColors.current
    val format = LocalFormat.current
    // Three across when they fit; with large text or large sums they wrap as a whole, never inside a number.
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(24.dp), Arrangement.spacedBy(6.dp)) {
        listOf(Triple(T.pledged(), totals.pledged, colors.text), Triple(T.paid(), totals.paid, colors.paid), Triple(T.open(), totals.open, colors.open)).forEach { (name, cents, color) ->
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(name, color = colors.muted, style = MaterialTheme.typography.labelMedium)
                Text(format.money(cents), color = color, style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(if (totals.pledged == 0L) colors.surfaceVariant else colors.openContainer)) {
        Box(Modifier.fillMaxWidth(totals.paidFraction).fillMaxHeight().background(colors.paid))
    }
}

