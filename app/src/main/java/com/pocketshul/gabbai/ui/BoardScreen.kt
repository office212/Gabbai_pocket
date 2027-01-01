package com.pocketshul.gabbai.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.data.Announcement
import com.pocketshul.gabbai.data.BoardLayout
import com.pocketshul.gabbai.data.NoticeCategory
import com.pocketshul.gabbai.data.Notices
import com.pocketshul.gabbai.design.Surface
import java.time.LocalDate

@Composable
fun BoardScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val notices by model.announcements.collectAsStateWithLifecycle()
    val today = shulCalendar.today(currentTime()).toEpochDay()
    val sorted = remember(notices, today) { notices?.let { all -> Notices.sorted(all).sortedByDescending { it.isOn(today) } } }
    Page(T.board(), action = { FloatingAction(T.addNotice()) { nav.open(Screen.EditNotice(0)) } }) {
        item("screens") {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                SideButton(T.shabbatMode(), Modifier.weight(1f), R.drawable.ic_nights_stay) { nav.open(Screen.ShabbatMode) }
                SideButton(T.tvDisplay(), Modifier.weight(1f), R.drawable.ic_tv) { nav.open(Screen.Tv) }
            }
        }
        if (sorted == null) { item { Loading() }; return@Page }
        if (sorted.isEmpty()) item("none") { EmptyState(R.drawable.ic_campaign, T.noNotices(), T.noNoticesBody()) }
        items(sorted, key = { it.id }) { notice ->
            Column(Modifier.animateItem()) { NoticeCard(notice, currentSettings.design.boardLayout, today, showStatus = true) { nav.open(Screen.EditNotice(notice.id)) } }
        }
    }
}

private fun categoryIcon(category: NoticeCategory) = when (category) {
    NoticeCategory.MINYAN -> R.drawable.ic_groups
    NoticeCategory.KIDDUSH -> R.drawable.ic_star
    NoticeCategory.CLASS -> R.drawable.ic_menu_book
    NoticeCategory.SIMCHA -> R.drawable.ic_favorite
    NoticeCategory.COMMUNITY -> R.drawable.ic_campaign
}

@Composable
fun NoticeCard(notice: Announcement, layout: BoardLayout, today: Long = Long.MIN_VALUE, showStatus: Boolean = false, onClick: (() -> Unit)? = null) {
    val format = LocalFormat.current
    val colors = LocalColors.current
    val title = notice.title(format.hebrew)
    val body = notice.body(format.hebrew)
    ShulCard(onClick = onClick) {
        Row(verticalAlignment = if (layout == BoardLayout.COMPACT) Alignment.CenterVertically else Alignment.Top) {
            if (layout == BoardLayout.CARDS) {
                IconBadge(categoryIcon(notice.category))
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = if (layout == BoardLayout.LARGE) colors.accent else colors.text, style = when (layout) {
                    BoardLayout.COMPACT -> MaterialTheme.typography.titleMedium
                    BoardLayout.CARDS -> MaterialTheme.typography.headlineSmall
                    BoardLayout.LARGE -> MaterialTheme.typography.displaySmall
                })
                if (body.isNotBlank()) Text(
                    body, color = if (layout == BoardLayout.COMPACT) colors.muted else colors.text,
                    style = when (layout) {
                        BoardLayout.COMPACT -> MaterialTheme.typography.bodyMedium
                        BoardLayout.CARDS -> MaterialTheme.typography.bodyLarge
                        BoardLayout.LARGE -> MaterialTheme.typography.headlineSmall
                    },
                )
            }
            if (notice.isPinned) Glyph(R.drawable.ic_push_pin, T.pinned(), Modifier.padding(start = 8.dp), size = 20)
        }
        if (showStatus) Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
            when {
                notice.isOn(today) -> Tag(T.showing(), colors.paidContainer, colors.paid)
                (notice.startDay ?: 0) > today -> Tag("${T.scheduled()} · ${format.civil(LocalDate.ofEpochDay(notice.startDay!!), false)}")
                else -> Tag(T.expired(), colors.openContainer, colors.open)
            }
            if (notice.showOnShabbat) Tag(T.onShabbat())
        }
    }
}

// ---- Editor -------------------------------------------------------------------------------------------------------

private enum class Target(val title: Tr) { PHONE(T.onPhone), SHABBAT(T.shabbatMode), TV(T.onTv) }

@Composable
fun EditNoticeScreen(id: Long) {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val notices by model.announcements.collectAsStateWithLifecycle()
    val stored = notices?.firstOrNull { it.id == id }
    if (notices == null || id != 0L && stored == null) { Page(T.editNotice(), nav::back) { item { Loading() } }; return }
    val initial = remember(id) { stored ?: Announcement(titleEn = "", bodyEn = "", createdAt = 0, updatedAt = 0) }
    var notice by rememberDraft(id) { initial }
    val back = rememberGuardedBack(notice != initial)
    var tried by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val titled = notice.titleEn.isNotBlank() || notice.titleHe.isNotBlank()
    val ordered = (notice.startDay ?: Long.MIN_VALUE) <= (notice.endDay ?: Long.MAX_VALUE)
    val today = shulCalendar.today(model.app.now())

    Page(
        if (id == 0L) T.addNotice() else T.editNotice(), back, actions = { if (stored != null) IconAction(R.drawable.ic_delete, T.delete(), tint = LocalColors.current.onHero) { deleting = true } },
        footer = {
            MainButton(T.save(), Modifier.fillMaxWidth(), enabled = ordered) {
                tried = true
                if (!titled) return@MainButton
                val now = model.app.now().toEpochMilli()
                val clean = notice.copy(
                    titleEn = notice.titleEn.trim(), titleHe = notice.titleHe.trim(), bodyEn = notice.bodyEn.trim(), bodyHe = notice.bodyHe.trim(), updatedAt = now, createdAt = if (id == 0L) now else notice.createdAt,
                )
                model.run(T.saved) { model.repository.save(clean) }
                nav.back()
            }
        },
    ) {
        item {
            ShulCard {
                val error = if (tried && !titled) T.needTitle() else null
                // The language in use comes first.
                for (hebrew in listOf(format.hebrew, !format.hebrew)) {
                    if (hebrew) {
                        Field(notice.titleHe, { notice = notice.copy(titleHe = it) }, T.titleHe(), error = error, limit = 120)
                        Field(notice.bodyHe, { notice = notice.copy(bodyHe = it) }, T.bodyHe(), lines = 3, limit = 1500)
                    } else {
                        Field(notice.titleEn, { notice = notice.copy(titleEn = it) }, T.titleEn(), error = error, limit = 120)
                        Field(notice.bodyEn, { notice = notice.copy(bodyEn = it) }, T.bodyEn(), lines = 3, limit = 1500)
                    }
                }
                Options(T.category(), NoticeCategory.entries, notice.category, { T.category(it)() }) { notice = notice.copy(category = it) }
            }
        }
        item {
            ShulCard {
                SwitchRow(T.pin(), notice.isPinned, icon = R.drawable.ic_push_pin) { notice = notice.copy(isPinned = it) }
                SwitchRow(T.showOnShabbat(), notice.showOnShabbat, icon = R.drawable.ic_nights_stay) { notice = notice.copy(showOnShabbat = it) }
                SwitchRow(T.schedule(), notice.startDay != null || notice.endDay != null, subtitle = T.scheduleBody(), icon = R.drawable.ic_calendar_month) {
                    notice = if (it) notice.copy(startDay = today.toEpochDay(), endDay = today.toEpochDay() + 7) else notice.copy(startDay = null, endDay = null)
                }
                if (notice.startDay != null || notice.endDay != null) {
                    ItemRow(notice.startDay?.let { format.date(LocalDate.ofEpochDay(it)) } ?: T.always(), subtitle = T.from(), onClick = { picking = true })
                    ItemRow(notice.endDay?.let { format.date(LocalDate.ofEpochDay(it)) } ?: T.always(), subtitle = T.until(), onClick = { picking = false })
                    if (!ordered) Note(T.endBeforeStart(), color = LocalColors.current.error)
                }
            }
        }
        item { NoticePreview(notice) }
    }
    picking?.let { start ->
        val shown = (if (start) notice.startDay else notice.endDay)?.let(LocalDate::ofEpochDay) ?: today
        CalendarDialog(shown, { picking = null }, allowClear = true) { day -> notice = if (start) notice.copy(startDay = day?.toEpochDay()) else notice.copy(endDay = day?.toEpochDay()) }
    }
    if (deleting && stored != null) Confirm(T.deleteNotice(), stored.title(format.hebrew), T.delete(), { deleting = false }) {
        nav.back()
        model.run { model.repository.delete(stored); model.say(T.deleted) { model.repository.save(stored) } }
    }
}

private val TOO_SMALL = Tr("There is a lot on this screen, so the text is small. Shorten something or take an announcement off Shabbat.", "יש הרבה על המסך ולכן הטקסט קטן. קצרו משהו, או הסירו הודעה מהתצוגה בשבת.")
private val NOT_ON_SHABBAT = Tr("Not shown in Shabbat Mode", "לא תוצג במצב שבת")

/** Uses the real phone, Shabbat and TV screens, together with the other announcements, so it cannot differ from them. */
@Composable
private fun NoticePreview(notice: Announcement) {
    val model = LocalModel.current
    val format = LocalFormat.current
    val calendar = shulCalendar
    val settings = currentSettings
    val stored by model.announcements.collectAsStateWithLifecycle()
    var target by rememberSaveable { mutableStateOf(Target.PHONE) }
    val now = currentTime()
    val shown = if (notice.title(format.hebrew).isBlank()) notice.copy(titleEn = T.sample.en, titleHe = T.sample.he) else notice
    val all = stored.orEmpty().filter { it.id != notice.id } + shown.copy(updatedAt = Long.MAX_VALUE)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(T.preview())
        Segments(Target.entries, target, { it.title() }) { target = it }
        when (target) {
            Target.PHONE -> NoticeCard(shown, settings.design.boardLayout)
            Target.SHABBAT -> {
                val sheet = remember(calendar, all, settings, format, now) { Sheets.rest(calendar, calendar.restSpan(now), all, settings, format) }
                if (!shown.showOnShabbat) Note(NOT_ON_SHABBAT(), color = LocalColors.current.error)
                var scale by remember { mutableFloatStateOf(1f) }
                SheetPreview(sheet, Surface.SHABBAT, 411, 800, still = true) { scale = it }
                if (scale < 0.6f && shown.showOnShabbat) Note(TOO_SMALL(), color = LocalColors.current.error)
            }
            Target.TV -> {
                val sheet = remember(calendar, all, settings, format, now) { Sheets.weekday(calendar, now, all, settings, format) }
                SheetPreview(sheet, Surface.TV, 960, 540, still = true)
            }
        }
    }
}

/** A full [width] × [height] dp screen, drawn smaller. */
@Composable
fun SheetPreview(sheet: Sheet, surface: Surface, width: Int, height: Int, still: Boolean, modifier: Modifier = Modifier, onScale: (Float) -> Unit = {}) {
    val settings = currentSettings
    val format = LocalFormat.current
    val label = (listOf(sheet.title) + sheet.notices.map { it.title }).joinToString(", ")
    val share = if (width < height) 0.62f else 1f
    Box(modifier.fillMaxWidth(), Alignment.Center) {
        BoxWithConstraints(
            Modifier.fillMaxWidth(share).aspectRatio(width.toFloat() / height).clip(MaterialTheme.shapes.medium).border(2.dp, LocalColors.current.border, MaterialTheme.shapes.medium)
                .clearAndSetSemantics { contentDescription = label },
        ) {
            Miniature(maxWidth.value / width) {
                ShulTheme(settings.design.copy(textScale = 1f), surface, format) { SheetView(sheet, settings.design.tvLayout, still, Modifier.requiredSize(width.dp, height.dp), onScale) }
            }
        }
    }
}

@Composable
fun Gap(height: Int) = Spacer(Modifier.height(height.dp))
