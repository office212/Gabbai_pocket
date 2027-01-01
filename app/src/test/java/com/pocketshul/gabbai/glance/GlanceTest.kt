package com.pocketshul.gabbai.glance

import android.app.AlarmManager
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.pocketshul.gabbai.core.AdarCustom
import com.pocketshul.gabbai.core.Holidays
import com.pocketshul.gabbai.data.LifeEvent
import com.pocketshul.gabbai.data.LifeEventKind
import com.pocketshul.gabbai.data.Reminders
import com.pocketshul.gabbai.ui.TestShul
import com.pocketshul.gabbai.ui.TestShulApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(application = TestShulApp::class, qualifiers = "xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlanceTest {
    private val app = ApplicationProvider.getApplicationContext<TestShulApp>()
    private val manager = AppWidgetManager.getInstance(app)

    @Before
    fun zone() = TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jerusalem"))

    private fun texts(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString()).filter { view.visibility == View.VISIBLE }
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun place(widget: Class<*>, layout: Int): Int = shadowOf(manager).createWidget(widget as Class<out android.appwidget.AppWidgetProvider>, layout)

    private suspend fun render(widget: Class<*>, name: String, width: Int, height: Int): List<String> {
        val board = app.repository.board.first()
        val calendar = board.calendar!!
        val view = Glances.views(app, widget, board, calendar, app.now(), com.pocketshul.gabbai.ui.Format.of(board.settings, app)).apply(app, FrameLayout(app))
        view.measure(View.MeasureSpec.makeMeasureSpec(width * 2, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height * 2, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width * 2, height * 2)
        TestShul.snap(view, "widget-$name")
        return texts(view)
    }

    @Test
    fun widgetsShowThePresentPlaceAndMoment() = runBlocking {
        TestShul.fill(app.repository, hebrew = false)
        assertTrue(render(NextPrayerWidget::class.java, "next", 280, 74).containsAll(listOf("Mincha", "\u20664:30 PM\u2069")))
        assertTrue("\u20664:11 PM\u2069" in render(CandlesWidget::class.java, "candles", 280, 74))
        val shabbat = render(ShabbatWidget::class.java, "shabbat", 300, 170)
        assertTrue(shabbat.containsAll(listOf("Parashat Vaera", "Candle lighting", "Shabbat ends", "\u20665:35 PM\u2069")))

        // During Shabbat the candle widget counts to its end.
        app.time = Instant.parse("2027-01-08T20:00:00Z")
        assertTrue("\u20665:35 PM\u2069" in render(CandlesWidget::class.java, "candles-shabbat", 280, 74))

        app.time = Instant.parse("2027-01-07T10:00:00Z")
        val brooklyn = app.repository.places.first().single { it.name == "Brooklyn" }.id
        app.repository.update { it.copy(activePlaceId = brooklyn) }
        assertTrue("\u20664:27 PM\u2069" in render(CandlesWidget::class.java, "candles-brooklyn", 280, 74))
    }

    @Test
    fun refreshUpdatesPlacedWidgetsAndPlansTheNextChange() = runBlocking {
        val id = place(NextPrayerWidget::class.java, com.pocketshul.gabbai.R.layout.widget_loading)
        Glances.refresh(app)
        assertTrue(texts(shadowOf(manager).getViewFor(id)).single().contains("Open the app"))
        TestShul.fill(app.repository, hebrew = false)
        Glances.refresh(app)
        assertTrue("Mincha" in texts(shadowOf(manager).getViewFor(id)))
        assertEquals(1, manager.getAppWidgetIds(ComponentName(app, NextPrayerWidget::class.java)).size)
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
        // Just after Mincha at 16:30.
        assertEquals(listOf(Instant.parse("2027-01-07T14:30:01Z").toEpochMilli()), alarms.map { it.triggerAtMs })
    }

    @Test
    fun remindersArePostedOnceAndNeverOnShabbat() = runBlocking {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        TestShul.fill(app.repository, hebrew = true)
        app.repository.update { it.copy(reminders = Reminders(enabled = true, daysBefore = 4, hour = 9)) }
        val posted = shadowOf(app.getSystemService(NotificationManager::class.java))
        // 3 Shevat is Monday 11 January; four days before is today, Thursday the 7th.
        Glances.refresh(app)
        assertEquals(1, posted.size())
        assertTrue(shadowOf(posted.allNotifications.single()).contentText.contains("אברהם כהן"))
        app.getSystemService(NotificationManager::class.java).cancelAll()
        Glances.refresh(app)
        assertEquals("Posted twice on one day", 0, posted.size())
        app.time = Instant.parse("2027-01-09T10:00:00Z")
        Glances.refresh(app)
        assertEquals("Posted on Shabbat", 0, posted.size())
        app.time = Instant.parse("2027-01-10T10:00:00Z")
        Glances.refresh(app)
        assertEquals("The day before", 1, posted.size())
    }

    @Test
    fun lockScreenLineFollowsItsSwitch() = runBlocking {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        TestShul.fill(app.repository, hebrew = false)
        val posted = shadowOf(app.getSystemService(NotificationManager::class.java))
        app.repository.update { it.copy(reminders = Reminders(lockScreen = true)) }
        Glances.refresh(app)
        assertEquals("Mincha \u20664:30 PM\u2069", shadowOf(posted.allNotifications.single()).contentTitle)
        app.repository.update { it.copy(reminders = Reminders()) }
        Glances.refresh(app)
        assertEquals(0, posted.size())
    }

    @Test
    fun remindersMoveBackFromRestDays() {
        // Sunday 10 January 2027 is 2 Shevat: the evening before is Shabbat, so the reminder comes on Friday.
        val sunday = LocalDate.parse("2027-01-10").toEpochDay()
        val event = LifeEvent(id = 1, kind = LifeEventKind.YAHRZEIT, name = "x", year = 5780, month = 11, day = 2)
        fun due(day: Long, ahead: Int = 1) = ReminderPlan.due(listOf(event), day, ahead, AdarCustom.SECOND) { Holidays.isRestDay(it.toEpochDay(), false) }.singleOrNull()?.day
        assertNull(due(sunday - 1))
        assertEquals(sunday, due(sunday - 2))
        assertNull(due(sunday - 3))
        assertEquals(sunday, due(sunday - 7, ahead = 7))
        assertNull(ReminderPlan.due(listOf(event.copy(remind = false)), sunday - 2, 1, AdarCustom.SECOND) { false }.firstOrNull())
    }
}
