package com.pocketshul.gabbai.glance

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.pocketshul.gabbai.MainActivity
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.ShulApp
import com.pocketshul.gabbai.core.Anchor
import com.pocketshul.gabbai.core.ShulCalendar
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.data.Board
import com.pocketshul.gabbai.design.Palette
import com.pocketshul.gabbai.design.Surface
import com.pocketshul.gabbai.ui.Format
import com.pocketshul.gabbai.ui.T
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** One line of text with the moment it counts down to. */
data class Glance(val label: String, val title: String, val time: String, val detail: String, val target: Instant?)

data class GlanceRow(val label: String, val value: String)

/** What the widgets and the lock screen say. Plain data, so it can be tested without a launcher. */
object GlanceText {
    fun nextPrayer(calendar: ShulCalendar, now: Instant, format: Format): Glance {
        val next = calendar.nextPrayer(now)
        val place = calendar.place.displayName(format.hebrew)
        if (next == null) return Glance(format.text(T.nextPrayer), format.text(T.noPrayers), "", place, null)
        val day = if (next.prayer.date == calendar.today(now)) "" else "${format.weekday(next.prayer.date)} · "
        return Glance(format.text(T.nextPrayer), format.text(T.name(next.prayer.rule, calendar.minhag.nusach)), format.time(next.prayer.time), day + place, next.at)
    }

    /** Counts to candle lighting, and during Shabbat or Yom Tov to its end or the next lighting, whichever is first. */
    fun candles(calendar: ShulCalendar, now: Instant, format: Format): Glance {
        val span = calendar.restSpan(now)
        val zone = calendar.place.zone
        val title = format.spanTitle(span, calendar)
        val upcoming = span.lightings.firstOrNull { it.time != null && it.time > now }
        return if (upcoming != null) {
            val label = format.text(if (upcoming.afterNightfall) T.secondLighting else T.candles)
            Glance("$label · ${format.weekday(upcoming.forDate.minusDays(1))}", title, format.zman(if (upcoming.afterNightfall) Anchor.SHABBAT_END else Anchor.CANDLES, upcoming.time, zone), calendar.place.displayName(format.hebrew), upcoming.time)
        } else {
            Glance(format.spanEnds(span), title, format.zman(Anchor.SHABBAT_END, span.end, zone), calendar.place.displayName(format.hebrew), span.end)
        }
    }

    fun shabbat(calendar: ShulCalendar, now: Instant, format: Format): Pair<String, List<GlanceRow>> {
        val span = calendar.restSpan(now)
        val zone = calendar.place.zone
        val rows = span.lightings.take(2).map {
            GlanceRow(format.text(if (it.afterNightfall) T.secondLighting else T.candles), format.zman(if (it.afterNightfall) Anchor.SHABBAT_END else Anchor.CANDLES, it.time, zone))
        } + calendar.prayers(span.first).filter { !it.cancelled && it.time != null }.take(3).map { GlanceRow(format.text(T.name(it.rule, calendar.minhag.nusach)), format.time(it.time)) } +
            GlanceRow(format.spanEnds(span), format.zman(Anchor.SHABBAT_END, span.end, zone))
        return format.spanTitle(span, calendar) to rows
    }

    /** The next moment anything above changes. */
    fun nextChange(calendar: ShulCalendar, now: Instant): Instant {
        val today = calendar.today(now)
        val midnight = today.plusDays(1).atStartOfDay(calendar.place.zone).toInstant()
        val span = calendar.restSpan(now)
        return (listOf(calendar.nextPrayer(now)?.at, span.end, midnight) + span.lightings.map { it.time }).filterNotNull().filter { it > now }.min()
    }
}

/** Keeps widgets, the lock screen line and reminders up to date, without a service running in the background. */
object Glances {
    private const val LOCK_CHANNEL = "lock_screen"
    private const val REMINDER_CHANNEL = "reminders"
    private const val LOCK_ID = 1
    private const val REMINDER_ID = 2
    private val WIDGETS = listOf(NextPrayerWidget::class.java, CandlesWidget::class.java, ShabbatWidget::class.java)

    suspend fun refresh(app: ShulApp) {
        val board = app.repository.board.first()
        val now = app.now()
        val format = Format.of(board.settings, app)
        val manager: AppWidgetManager? = AppWidgetManager.getInstance(app)
        val placed = manager?.let { m -> WIDGETS.associateWith { m.getAppWidgetIds(ComponentName(app, it)) }.filterValues { it.isNotEmpty() } }.orEmpty()
        val calendar = board.calendar?.takeIf { board.settings.onboarded }
        placed.forEach { (widget, ids) -> manager?.updateAppWidget(ids, if (calendar == null) setUpFirst(app, format) else views(app, widget, board, calendar, now, format)) }

        val lock = calendar != null && board.settings.reminders.lockScreen
        if (lock) postLockScreen(app, calendar, now, format) else NotificationManagerCompat.from(app).cancel(LOCK_ID)
        val tick = if (calendar != null && (placed.isNotEmpty() || lock)) GlanceText.nextChange(calendar, now).plusSeconds(1) else null
        val reminder = if (calendar != null && board.settings.reminders.enabled) remind(app, board, calendar, now, format) else null
        schedule(app, 1, tick, wake = false)
        schedule(app, 2, reminder, wake = true)
    }

    // Exact alarms need a permission only from Android 12 on, where a window of ten minutes is asked for instead.
    @SuppressLint("MissingPermission")
    private fun schedule(context: Context, code: Int, at: Instant?, wake: Boolean) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(context, code, Intent(context, GlanceReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        alarms.cancel(intent)
        if (at == null) return
        if (wake) alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), intent)
        else if (Build.VERSION.SDK_INT < 31) alarms.setExact(AlarmManager.RTC, at.toEpochMilli(), intent)
        else alarms.setWindow(AlarmManager.RTC, at.toEpochMilli(), 10 * 60_000L, intent)
    }

    private fun open(context: Context): PendingIntent = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    // ---- Widgets ------------------------------------------------------------------------------------------------

    private fun palette(context: Context, board: Board): Palette {
        val design = board.settings.design
        val spec = design.theme(Surface.HOME)
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        return Palette.of(spec, spec.isDark(design.mode, night), design.highContrast)
    }

    private fun opaque(color: Int) = color or 0xFF000000.toInt()

    private fun setUpFirst(context: Context, format: Format) = RemoteViews(context.packageName, R.layout.widget_loading).apply {
        setTextViewText(R.id.widget_title, format.text(SET_UP))
        setOnClickPendingIntent(R.id.widget_root, open(context))
    }

    private val SET_UP = Tr("Open the app to choose your place", "פתחו את האפליקציה לבחירת מקום")

    fun views(context: Context, widget: Class<*>, board: Board, calendar: ShulCalendar, now: Instant, format: Format): RemoteViews {
        val colors = palette(context, board)
        val views = when (widget) {
            ShabbatWidget::class.java -> RemoteViews(context.packageName, R.layout.widget_shabbat).apply {
                val (title, rows) = GlanceText.shabbat(calendar, now, format)
                setTextViewText(R.id.widget_title, title)
                setTextColor(R.id.widget_title, opaque(colors.heroAccent))
                removeAllViews(R.id.widget_rows)
                rows.forEach { row ->
                    addView(R.id.widget_rows, RemoteViews(context.packageName, R.layout.widget_row).apply {
                        setTextViewText(R.id.widget_label, row.label)
                        setTextViewText(R.id.widget_time, row.value)
                        setTextColor(R.id.widget_label, opaque(colors.onHero))
                        setTextColor(R.id.widget_time, opaque(colors.onHero))
                    })
                }
            }
            else -> RemoteViews(context.packageName, R.layout.widget_single).apply {
                val glance = if (widget == CandlesWidget::class.java) GlanceText.candles(calendar, now, format) else GlanceText.nextPrayer(calendar, now, format)
                setTextViewText(R.id.widget_label, glance.label)
                setTextViewText(R.id.widget_title, glance.title)
                setTextViewText(R.id.widget_time, glance.time)
                setTextViewText(R.id.widget_detail, glance.detail)
                setTextColor(R.id.widget_label, opaque(colors.heroAccent))
                listOf(R.id.widget_title, R.id.widget_time, R.id.widget_detail, R.id.widget_countdown).forEach { setTextColor(it, opaque(colors.onHero)) }
                // The system itself moves the countdown, so it is right to the second and costs no battery.
                val left = glance.target?.let { Duration.between(now, it) }
                if (left != null && left < Duration.ofHours(24)) {
                    setViewVisibility(R.id.widget_countdown, View.VISIBLE)
                    setChronometerCountDown(R.id.widget_countdown, true)
                    setChronometer(R.id.widget_countdown, SystemClock.elapsedRealtime() + left.toMillis(), null, true)
                } else {
                    setViewVisibility(R.id.widget_countdown, View.GONE)
                }
            }
        }
        return views.apply {
            setInt(R.id.widget_background, "setColorFilter", opaque(colors.hero))
            setInt(R.id.widget_root, "setLayoutDirection", if (format.hebrew) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR)
            setOnClickPendingIntent(R.id.widget_root, open(context))
        }
    }

    // ---- Notifications ------------------------------------------------------------------------------------------

    private fun channel(context: Context, id: String, name: String, importance: Int) {
        if (Build.VERSION.SDK_INT < 26) return
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(id, name, importance).apply {
                setShowBadge(false)
                lockscreenVisibility = if (id == LOCK_CHANNEL) Notification.VISIBILITY_PUBLIC else Notification.VISIBILITY_PRIVATE
            },
        )
    }

    private fun post(context: Context, id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    private fun postLockScreen(context: Context, calendar: ShulCalendar, now: Instant, format: Format) {
        channel(context, LOCK_CHANNEL, format.text(T.lockScreen), NotificationManager.IMPORTANCE_LOW)
        val next = GlanceText.nextPrayer(calendar, now, format)
        val candles = GlanceText.candles(calendar, now, format)
        post(
            context, LOCK_ID,
            NotificationCompat.Builder(context, LOCK_CHANNEL).setSmallIcon(R.drawable.ic_notification).setContentTitle("${next.title} ${next.time}".trim())
                .setContentText("${candles.label} ${candles.time}").setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setOngoing(true).setSilent(true)
                .setShowWhen(next.target != null).apply { next.target?.let { setWhen(it.toEpochMilli()); setUsesChronometer(true); setChronometerCountDown(true) } }
                .setContentIntent(open(context)).setCategory(NotificationCompat.CATEGORY_STATUS).build(),
        )
    }

    /** Posts today's reminder if its hour has come, and returns when to look again. Silent on Shabbat and Yom Tov. */
    private suspend fun remind(app: ShulApp, board: Board, calendar: ShulCalendar, now: Instant, format: Format): Instant {
        val settings = board.settings.reminders
        val local = now.atZone(ZoneId.systemDefault())
        val at: ZonedDateTime = local.toLocalDate().atTime(settings.hour.coerceIn(0, 23), 0).atZone(local.zone)
        if (local < at) return at.toInstant()
        val seen = app.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        val day = local.toLocalDate().toEpochDay()
        if (seen.getLong("day", 0) != day && !calendar.isRestDay(local.toLocalDate()) && !calendar.isRestTime(now)) {
            seen.edit { putLong("day", day) }
            val due = ReminderPlan.due(app.repository.events.first(), day, settings.daysBefore, calendar.minhag.adarYahrzeit) { calendar.isRestDay(it) }
            if (due.isNotEmpty()) {
                channel(app, REMINDER_CHANNEL, format.text(T.yahrzeitReminders), NotificationManager.IMPORTANCE_DEFAULT)
                val lines = due.map { "${format.text(T.event(it.event.kind))}: ${it.event.name(format.hebrew)} · ${format.inDays(day, it.day)}" }
                post(
                    app, REMINDER_ID,
                    NotificationCompat.Builder(app, REMINDER_CHANNEL).setSmallIcon(R.drawable.ic_notification).setContentTitle(format.text(T.upcomingYahrzeits)).setContentText(lines.first())
                        .setStyle(NotificationCompat.InboxStyle().also { style -> lines.forEach(style::addLine) }).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .setAutoCancel(true).setContentIntent(open(app)).build(),
                )
            }
        }
        return at.plusDays(1).toInstant()
    }
}
