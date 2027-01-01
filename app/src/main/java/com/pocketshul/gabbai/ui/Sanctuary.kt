package com.pocketshul.gabbai.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.Anchor
import com.pocketshul.gabbai.core.HebrewDate
import com.pocketshul.gabbai.core.RestSpan
import com.pocketshul.gabbai.core.ShulCalendar
import com.pocketshul.gabbai.data.Announcement
import com.pocketshul.gabbai.data.Notices
import com.pocketshul.gabbai.data.Settings
import com.pocketshul.gabbai.data.TvLayout
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate

data class SheetRow(val label: String, val value: String, val strong: Boolean = false)
data class SheetSection(val title: String, val rows: List<SheetRow>)
data class SheetNotice(val title: String, val body: String)

/** Everything a sanctuary screen shows, as finished text. It changes only when one of its inputs does. */
data class Sheet(val shul: String, val title: String, val dates: String, val clock: String?, val sections: List<SheetSection>, val notices: List<SheetNotice>, val blessing: String?)

object Sheets {
    private fun notices(list: List<Announcement>, format: Format) = list.map { SheetNotice(it.title(format.hebrew), it.body(format.hebrew)) }

    /** The whole Shabbat or Yom Tov, from candle lighting to its end, on one sheet. */
    fun rest(calendar: ShulCalendar, span: RestSpan, all: List<Announcement>, settings: Settings, format: Format): Sheet {
        val zone = calendar.place.zone
        val times = span.lightings.map { l ->
            val anchor = if (l.afterNightfall) Anchor.SHABBAT_END else Anchor.CANDLES
            val name = format.text(if (l.afterNightfall) T.secondLighting else T.candles) + if (span.lightings.size > 1) " · ${format.weekday(l.forDate.minusDays(1))}" else ""
            SheetRow(name, format.zman(anchor, l.time, zone), strong = true)
        } + SheetRow(format.spanEnds(span), format.zman(Anchor.SHABBAT_END, span.end, zone), strong = true)

        val eve = span.first.minusDays(1)
        val prayers = (listOf(eve) + span.days).mapNotNull { date ->
            val rows = calendar.prayers(date).filter { p ->
                val at = p.time
                !p.cancelled && at != null && (date != eve || at.hour >= 12)
            }.map { SheetRow(format.text(T.name(it.rule, calendar.minhag.nusach)), format.time(it.time)) }
            SheetSection(format.weekday(date) + if (span.days.size > 1 || date == eve) " · ${format.hebrewDate(HebrewDate.of(date.toEpochDay()), false)}" else "", rows).takeIf { rows.isNotEmpty() }
        }
        return Sheet(
            settings.shul(format.hebrew), format.spanTitle(span, calendar),
            if (span.days.size == 1) format.date(span.first, true) else "${format.date(span.first)} – ${format.date(span.last)}", null,
            listOf(SheetSection(format.greeting(span), times)) + prayers, notices(Notices.forShabbat(all, span.days.map { it.toEpochDay() }), format), format.greeting(span),
        )
    }

    fun weekday(calendar: ShulCalendar, now: Instant, all: List<Announcement>, settings: Settings, format: Format): Sheet {
        val today = calendar.today(now)
        val zone = calendar.place.zone
        val zmanim = calendar.zmanim(today)
        val next = calendar.nextPrayer(now)
        val prayers = calendar.prayers(today).filter { !it.cancelled }.map {
            SheetRow(format.text(T.name(it.rule, calendar.minhag.nusach)), format.time(it.time), strong = next != null && it == next.prayer)
        }
        val day = LocalDate.ofEpochDay(calendar.hebrewDate(now).epochDay)
        val holidays = calendar.holidays(day)
        val (_, reading) = calendar.reading(now)
        val span = calendar.restSpan(now)
        val shown = listOf(Anchor.SUNRISE, Anchor.SHEMA_GRA, Anchor.MINCHA_GEDOLA, Anchor.PLAG, Anchor.SUNSET, Anchor.NIGHTFALL)
        return Sheet(
            settings.shul(format.hebrew), if (holidays.isNotEmpty()) format.holidays(holidays) else "${format.text(T.parashat)} ${reading.name(format.hebrew)}",
            "${format.weekday(today)} · ${format.hebrewDate(calendar.hebrewDate(now))} · ${format.civil(today)}", format.time(now.atZone(zone)),
            listOfNotNull(
                SheetSection(format.text(T.prayersToday), prayers).takeIf { prayers.isNotEmpty() },
                SheetSection(format.spanTitle(span, calendar), span.lightings.take(1).map { SheetRow("${format.text(T.candles)} · ${format.weekday(it.forDate.minusDays(1))}", format.zman(Anchor.CANDLES, it.time, zone)) } +
                    SheetRow(format.spanEnds(span), format.zman(Anchor.SHABBAT_END, span.end, zone))),
                SheetSection(format.text(T.zmanim), shown.map { SheetRow(format.text(T.anchor(it)), format.zman(it, zmanim[it], zone)) }),
            ),
            notices(Notices.on(all, today.toEpochDay()), format), null,
        )
    }

    /** What the big screen shows at [now]: the still Shabbat sheet during Shabbat and Yom Tov, otherwise today. */
    fun tv(calendar: ShulCalendar, now: Instant, all: List<Announcement>, settings: Settings, format: Format): Sheet =
        if (calendar.isRestTime(now)) rest(calendar, calendar.restSpan(now), all, settings, format) else weekday(calendar, now, all, settings, format)
}

// ---- Full-screen modes --------------------------------------------------------------------------------------------

@Composable
fun ShabbatModeScreen() {
    val sheet = restSheet() ?: return Box(Modifier.fillMaxSize().background(LocalColors.current.background))
    val settings = currentSettings
    FullScreen(lockOrientation = settings.lockOrientation, keepAwake = settings.keepAwake, landscape = false)
    ExitGuard(T.exitShabbatMode()) { SheetView(sheet, TvLayout.BALANCED, still = true) }
}

/** Recalculated only once the running Shabbat or Yom Tov has ended, so nothing moves in between. */
@Composable
private fun restSheet(): Sheet? {
    val model = LocalModel.current
    val calendar = shulCalendar
    val settings = currentSettings
    val format = LocalFormat.current
    val notices by model.announcements.collectAsStateWithLifecycle()
    val now = currentTime()
    val span = remember(calendar, now) { calendar.restSpan(now) }
    return notices?.let { all -> remember(calendar, settings, format, all, span) { Sheets.rest(calendar, span, all, settings, format) } }
}

@Composable
fun TvScreen() {
    val model = LocalModel.current
    val calendar = shulCalendar
    val settings = currentSettings
    val format = LocalFormat.current
    val notices by model.announcements.collectAsStateWithLifecycle()
    val now = currentTime()
    val all = notices ?: return Box(Modifier.fillMaxSize().background(LocalColors.current.background))
    val sheet = remember(calendar, settings, format, all, now) { Sheets.tv(calendar, now, all, settings, format) }
    FullScreen(lockOrientation = true, keepAwake = true, landscape = true)
    ExitGuard(T.exitTv()) { SheetView(sheet, settings.design.tvLayout, still = calendar.isRestTime(now)) }
}

/** Hides the system bars, keeps the screen on and holds its orientation; everything is put back on leaving. */
@Composable
private fun FullScreen(lockOrientation: Boolean, keepAwake: Boolean, landscape: Boolean) {
    val activity: Activity = LocalActivity.current ?: return
    DisposableEffect(activity, lockOrientation, keepAwake) {
        val window = activity.window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        if (keepAwake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        activity.requestedOrientation = when {
            landscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            lockOrientation -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            // A rotation destroys and recreates the screen; releasing the lock then would only cause another one.
            if (!activity.isChangingConfigurations) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                bars.show(WindowInsetsCompat.Type.systemBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
}

/** A touch or Back only brings up a question, which goes away by itself. Leaving takes a deliberate long press. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExitGuard(question: String, content: @Composable () -> Unit) {
    val nav = LocalNav.current
    val colors = LocalColors.current
    var asking by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    BackHandler { asking = !asking }
    if (asking) LaunchedEffect(Unit) { delay(10_000); asking = false }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClickLabel = question) { asking = true }) { content() }
        AnimatedVisibility(asking, Modifier.align(Alignment.Center), fadeIn(), fadeOut()) {
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            Column(
                Modifier.padding(24.dp).widthIn(max = 460.dp).clip(MaterialTheme.shapes.extraLarge).background(colors.surface).border(2.dp, colors.accent, MaterialTheme.shapes.extraLarge).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(question, Modifier.semantics { heading() }, color = colors.text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Text(T.exitShabbatBody(), Modifier.padding(vertical = 12.dp), color = colors.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val fill by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 450 else 150), label = "hold")
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium).border(2.dp, colors.accent, MaterialTheme.shapes.medium)
                        .combinedClickable(source, null, role = Role.Button, onLongClickLabel = question, onLongClick = { nav.back() }) {},
                    Alignment.Center,
                ) {
                    Box(Modifier.matchParentSize()) { Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(colors.accentContainer)) }
                    Text(T.holdToExit(), Modifier.padding(12.dp), color = colors.text, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                MainButton(T.stay(), Modifier.fillMaxWidth().focusRequester(focus).focusable()) { asking = false }
            }
        }
    }
}

// ---- The sheet itself ---------------------------------------------------------------------------------------------

private val NOTICE_PAGE_SECONDS = 15L

/**
 * One screen that always holds everything. During Shabbat it is completely still. On weekdays, announcements that
 * would become too small to read from a distance take turns instead.
 */
@Composable
fun SheetView(sheet: Sheet, layout: TvLayout, still: Boolean, modifier: Modifier = Modifier, onScale: (Float) -> Unit = {}) {
    val colors = LocalColors.current
    BoxWithConstraints(modifier.fillMaxSize().background(colors.background).clipToBounds()) {
        val wide = maxWidth > maxHeight
        val edge = minOf(maxWidth, maxHeight) * 0.045f
        Column(Modifier.fillMaxSize().border(edge * 0.09f, colors.accent).padding(edge)) {
            FitColumns(listOf(sheet), Modifier.fillMaxWidth().weight(if (wide) 0.2f else 0.15f), minColumnWidth = if (wide) 620.dp else 330.dp) { SheetHeader(sheet) }
            Box(Modifier.padding(vertical = edge / 2).fillMaxWidth().height(edge * 0.06f).background(colors.accent))
            val share = when {
                sheet.notices.isEmpty() -> 1f
                layout == TvLayout.TIMES -> 0.62f
                layout == TvLayout.NOTICES -> 0.3f
                else -> if (wide) 0.44f else 0.5f
            }
            val times: @Composable (Modifier) -> Unit = { m -> FitColumns(sheet.sections, m, minColumnWidth = if (wide) 175.dp else 250.dp) { SheetTimes(sheet.sections[it]) } }
            val notices: @Composable (Modifier) -> Unit = { m -> SheetNotices(sheet.notices, still, m, onScale) }
            if (wide) Row(Modifier.fillMaxWidth().weight(0.8f)) {
                times(Modifier.fillMaxHeight().weight(share))
                if (sheet.notices.isNotEmpty()) {
                    Box(Modifier.padding(horizontal = edge).fillMaxHeight().width(edge * 0.04f).background(colors.border))
                    notices(Modifier.fillMaxHeight().weight(1 - share))
                }
            } else Column(Modifier.fillMaxWidth().weight(0.85f)) {
                times(Modifier.fillMaxWidth().weight(share))
                if (sheet.notices.isNotEmpty()) {
                    Box(Modifier.padding(vertical = edge / 2).fillMaxWidth().height(edge * 0.04f).background(colors.border))
                    notices(Modifier.fillMaxWidth().weight(1 - share))
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(sheet: Sheet) {
    val colors = LocalColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Logo(64.dp, Modifier.padding(end = 14.dp))
        Column(Modifier.weight(1f)) {
            if (sheet.shul.isNotBlank()) Text(sheet.shul, color = colors.text, style = MaterialTheme.typography.titleLarge)
            Text(sheet.title, Modifier.semantics { heading() }, color = colors.accent, style = MaterialTheme.typography.displayMedium)
            Text(sheet.dates, color = colors.text, style = MaterialTheme.typography.titleMedium)
        }
        if (sheet.clock != null) Text(sheet.clock, Modifier.padding(start = 14.dp), color = colors.text, style = MaterialTheme.typography.displayLarge)
    }
}

@Composable
private fun SheetTimes(section: SheetSection) {
    val colors = LocalColors.current
    Column {
        Text(section.title, Modifier.semantics { heading() }, color = colors.accent, style = MaterialTheme.typography.headlineSmall)
        section.rows.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                Text(row.label, Modifier.weight(1f), color = colors.text, style = if (row.strong) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(10.dp))
                Text(row.value, color = if (row.strong) colors.accent else colors.text, style = if (row.strong) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge, maxLines = 1)
            }
        }
    }
}

/** At this size a line of text is about a thirtieth of the screen's height. */
private const val READABLE_FROM_FAR = 0.9f

@Composable
private fun SheetNotices(notices: List<SheetNotice>, still: Boolean, modifier: Modifier, onScale: (Float) -> Unit) {
    val colors = LocalColors.current
    BoxWithConstraints(modifier) {
        val readable = READABLE_FROM_FAR * maxHeight.value / 480f
        var perPage by remember(notices, still) { mutableIntStateOf(notices.size) }
        val pages = if (still) listOf(notices) else notices.chunked(perPage.coerceAtLeast(1))
        var page by remember(pages.size) { mutableIntStateOf(0) }
        if (pages.size > 1) LaunchedEffect(pages.size) {
            while (true) { delay(NOTICE_PAGE_SECONDS * 1000); page = (page + 1) % pages.size }
        }
        Crossfade(pages[page.coerceIn(pages.indices)], label = "notices", animationSpec = tween(if (still) 0 else 600)) { shown ->
            FitColumns(shown, Modifier.fillMaxSize(), minColumnWidth = 190.dp, maxScale = 5f, onScale = { scale ->
                onScale(scale)
                if (!still && scale < readable && perPage > 1) perPage = (perPage + 1) / 2
            }) { i ->
                val notice = shown[i]
                Column(Modifier.fillMaxWidth()) {
                    Text(notice.title, Modifier.semantics { heading() }, color = colors.accent, style = MaterialTheme.typography.headlineSmall)
                    if (notice.body.isNotBlank()) Text(notice.body, color = colors.text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal))
                }
            }
        }
    }
}

