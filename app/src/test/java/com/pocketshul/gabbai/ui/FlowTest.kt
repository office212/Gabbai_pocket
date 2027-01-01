package com.pocketshul.gabbai.ui

import android.Manifest
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.pocketshul.gabbai.MainActivity
import com.pocketshul.gabbai.core.PrayerOverride
import com.pocketshul.gabbai.core.ShulCalendar
import com.pocketshul.gabbai.data.Announcement
import com.pocketshul.gabbai.data.Language
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.time.Instant
import java.time.LocalDate

/** Uses the app the way a gabbai does, through what is on screen. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestShulApp::class, qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FlowTest {
    // The v2 rule queues coroutines until the test asks for them, and the splash screen would wait for them for ever.
    @Suppress("DEPRECATION") @get:Rule val compose = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<TestShulApp>()
    private val repository = app.repository
    private lateinit var activity: MainActivity

    private fun launch(filled: Boolean = true, hebrew: Boolean = false, screen: Screen? = null, test: () -> Unit) {
        runBlocking { if (filled) TestShul.fill(repository, hebrew) else repository.update { it.copy(language = Language.ENGLISH, clock24 = false) } }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity = it }
            compose.waitUntil(20_000) { TestShul.model(activity).board.value != null }
            if (screen != null) compose.runOnUiThread { TestShul.model(activity).nav.open(screen) }
            compose.waitForIdle()
            test()
        }
    }

    private fun text(text: String): SemanticsNodeInteraction { waitFor(text); return compose.onAllNodesWithText(text).onFirst() }
    private fun waitFor(text: String, substring: Boolean = false) = compose.waitUntil("\"$text\" on screen", 20_000) { compose.onAllNodesWithText(text, substring).fetchSemanticsNodes().isNotEmpty() }
    private fun shows(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label, substring = true))
    private fun icon(label: String) = compose.onNodeWithContentDescription(label)
    private fun eventually(what: String, check: suspend () -> Boolean) = compose.waitUntil(what, 20_000) { runBlocking { check() } }
    private fun dialog(name: String) { compose.waitForIdle(); ShadowDialog.getLatestDialog()?.window?.decorView?.let { TestShul.snap(it, "dialog-$name") } }

    @Test
    fun onboardingFromEmptyToFirstTimes() = launch(filled = false) {
        TestShul.snap(activity, "onboarding-0")
        text("Continue").performClick()
        waitFor("Use my location")
        TestShul.snap(activity, "onboarding-1")
        field("City, in English or Hebrew").performTextInput("Antwerp")
        text("Antwerp").also { waitFor("Belgium", true) }
        TestShul.snap(activity, "onboarding-2")
        compose.onAllNodesWithText("Antwerp").onLast().performClick()
        waitFor("Your shul and its custom")
        TestShul.snap(activity, "onboarding-3")
        field("Shul name (English)").performTextInput("Shomre Hadas")
        text("Continue").performClick()
        waitFor("Choose your look")
        TestShul.snap(activity, "onboarding-4")
        text("Start").performClick()
        waitFor("Shomre Hadas")
        waitFor("Next prayer")
        runBlocking {
            val board = repository.board.first()
            assertEquals("Europe/Brussels", board.calendar!!.place.zoneId)
            assertTrue(board.calendar.rules.isNotEmpty())
            assertEquals("No demo people or announcements may appear", 0, repository.people.first().size + repository.announcements.first().size)
        }
    }

    @Test
    fun theDevicesOwnLocationIsUsedExactly() {
        val manager = shadowOf(app.getSystemService(LocationManager::class.java))
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        launch(filled = false) {
            text("Continue").performClick()
            text("Use my location").performClick()
            eventually("asked the device") {
                shadowOf(Looper.getMainLooper()).idle()
                manager.simulateLocation(Location(LocationManager.GPS_PROVIDER).apply { latitude = -33.8915; longitude = 151.2767; accuracy = 8f; time = System.currentTimeMillis(); elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() })
                shows("Your shul and its custom")
            }
            text("Continue").performClick()
            text("Start").performClick()
            waitFor("Next prayer")
            runBlocking {
                val place = repository.board.first().places.single()
                assertEquals(-33.8915, place.latitude, 1e-9)
                assertEquals(151.2767, place.longitude, 1e-9)
            }
        }
    }

    @Test
    fun aPinOnTheMapBecomesAPlace() = launch(screen = Screen.AddPlace) {
        text("Pin on the map").performClick()
        waitFor("Jerusalem", true)
        Thread.sleep(500)
        compose.waitForIdle()
        TestShul.snap(activity, "map")
        text("Choose this spot").performClick()
        eventually("a third place") { repository.places.first().size == 3 }
    }

    @Test
    fun switchingPlaceChangesEveryScreenAtOnce() = launch {
        waitFor("4:11 PM", true)
        text("Jerusalem").performClick()
        text("Brooklyn").also { dialog("places") }.performClick()
        waitFor("4:27 PM", true)
        assertFalse("A Jerusalem time is still on screen", shows("4:11 PM"))
        text("Times").performClick()
        waitFor("Zmanim")
        assertTrue(shows("7:20 AM") && !shows("6:40 AM"))
    }

    @Test
    fun addingAPersonAndAPledgeCountsInTheTotals() = launch(screen = Screen.Ledger) {
        text("Add a congregant").performClick()
        text("Save").performClick()
        waitFor("Enter a name in English or Hebrew")
        field("Name (English)").performTextInput("Shimon Peretz")
        text("Save").performClick()
        text("Shimon Peretz").performClick()
        text("Record an aliyah or pledge").performClick()
        text("Maftir").performClick()
        field("Amount (").performTextInput("19.99")
        field("Paid so far").performTextInput("25")
        waitFor("More than the amount")
        field("Paid so far").performTextReplacement("5")
        text("Save").performClick()
        waitFor("Open \u2066\$14.99\u2069")
        runBlocking { assertEquals(1999L, repository.ledger.first().single { it.honor == "Maftir" }.amountCents) }
        text("Mark as paid").performClick()
        eventually("paid") { repository.ledger.first().single { it.honor == "Maftir" }.openCents == 0L }
    }

    @Test
    fun deletingAPersonAsksFirstAndCanBeUndone() = launch(screen = Screen.Person(1)) {
        waitFor("Aliyot and pledges")
        icon("Delete").performClick()
        waitFor("Also deletes 2 entries", true)
        dialog("delete")
        text("Cancel").performClick()
        runBlocking { assertEquals(3, repository.people.first().size) }
        icon("Delete").performClick()
        text("Delete").performClick()
        text("Undo").performClick()
        eventually("everything back") { repository.people.first().size == 3 && repository.ledger.first().count { it.congregantId == 1L } == 2 }
    }

    @Test
    fun unsavedWorkIsNotLostSilently() = launch(screen = Screen.EditNotice(0)) {
        waitFor("New announcement")
        field("Title (English)").performTextInput("Half written")
        compose.waitForIdle()
        compose.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("Discard changes?")
        text("Keep editing").performClick()
        waitFor("Half written")
        compose.runOnUiThread { activity.recreate() }
        waitFor("Half written")
    }

    @Test
    fun aChangeForOneWeekShowsAndEndsByItself() = launch(screen = Screen.Times) {
        text("Mincha").performScrollTo().performClick()
        text("Change for this week only").also { dialog("prayer") }.performClick()
        dialog("time")
        icon("More: Hour").performClick()
        text("Done").performClick()
        waitFor("5:30 PM", true)
        waitFor("Changed this week")
        runBlocking { repository.board.first().calendar!!.let { c ->
            fun mincha(day: String) = c.prayers(LocalDate.parse(day)).first { it.rule.service.name == "MINCHA" }.time!!.hour
            assertEquals(17, mincha("2027-01-07"))
            assertEquals(16, mincha("2027-01-14"))
        } }
    }

    @Test
    fun shabbatModeIsStillShowsAllAndNeedsALongPressToLeave() = launch(screen = Screen.ShabbatMode) {
        waitFor("Kiddush this Shabbat")
        assertFalse("Not meant for Shabbat", shows("Roof fund"))
        val before = TestShul.snap(activity, "shabbat-before")
        app.time = Instant.parse("2027-01-09T09:00:00Z")
        Thread.sleep(300)
        compose.waitForIdle()
        assertTrue("The screen changed during Shabbat", before.sameAs(TestShul.snap(activity, "shabbat-after")))

        compose.onAllNodes(isRoot()).onFirst().performTouchInput { click(center) }
        waitFor("Leave Shabbat Mode?")
        TestShul.snap(activity, "shabbat-exit")
        text("Hold to leave").performClick()
        compose.runOnUiThread { assertEquals(Screen.ShabbatMode, TestShul.model(activity).nav.current) }
        text("Hold to leave").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.runOnUiThread { assertEquals(Screen.Home, TestShul.model(activity).nav.current) }
    }

    @Test
    fun everyAnnouncementFitsInShabbatModeHoweverMany() {
        runBlocking { repeat(24) { repository.save(Announcement(titleEn = "Notice number $it", bodyEn = "Some longer words about the matter, enough to need a second line.".repeat(1 + it % 3), createdAt = 1, updatedAt = 1)) } }
        launch(screen = Screen.ShabbatMode) {
            waitFor("Notice number 23")
            TestShul.snap(activity, "shabbat-full")
            val height = activity.window.decorView.height
            for (i in 0 until 24) {
                val bounds = compose.onNodeWithText("Notice number $i").fetchSemanticsNode().boundsInRoot
                assertTrue("Notice $i is cut off: $bounds", bounds.height > 4 && bounds.top >= 0 && bounds.bottom <= height)
            }
        }
    }

    /** TalkBack needs a name for everything that can be tapped, and fingers need 48 dp. */
    @Test
    fun everythingTappableIsNamedAndLargeEnough() = launch {
        for (screen in listOf(Screen.Home, Screen.Times, Screen.Ledger, Screen.Board, Screen.Settings, Screen.Places, Screen.Schedule, Screen.EditRule(9), Screen.Person(1), Screen.EditEntry(1, 1), Screen.EditNotice(1), Screen.Minhag, Screen.Design, Screen.HomeLayout, Screen.Backup)) {
            compose.runOnUiThread { TestShul.model(activity).nav.open(screen) }
            compose.waitForIdle()
            val root = compose.onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot
            compose.onAllNodes(androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes().forEach { node ->
                val config = node.config
                val name = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString() + config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text } +
                    config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty() + config.getOrNull(SemanticsActions.OnClick)?.label.orEmpty()
                assertTrue("$screen: something without a name at ${node.boundsInRoot}", name.isNotBlank())
                val cut = node.boundsInRoot.let { it.bottom >= root.bottom - 200 || it.top <= root.top + 1 } || node.boundsInRoot.height < node.size.height
                val least = with(node.layoutInfo.density) { 47.dp.toPx() }
                assertTrue("$screen: \"$name\" is only ${node.size} px", cut || node.touchBoundsInRoot.height >= least && node.touchBoundsInRoot.width >= least)
            }
        }
    }

    @Test
    fun overridesAreRemovedWhenTheirWeekIsOver() = launch {
        runBlocking {
            val rule = repository.board.first().calendar!!.rules.first()
            repository.override(PrayerOverride(rule.id, ShulCalendar.weekStart(LocalDate.parse("2026-12-20")), 600))
            repository.expireOverrides(LocalDate.parse("2027-01-07"))
            assertTrue(repository.createBackup(0).overrides.isEmpty())
        }
    }
}
