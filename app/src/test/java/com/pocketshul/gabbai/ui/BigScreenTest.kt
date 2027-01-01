package com.pocketshul.gabbai.ui

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.pocketshul.gabbai.MainActivity
import com.pocketshul.gabbai.data.TvLayout
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/** A television (960 × 540 dp) and the tablet layout. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestShulApp::class, qualifiers = "w960dp-h540dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BigScreenTest {
    // The v2 rule queues coroutines until the test asks for them, and the splash screen would wait for them for ever.
    @Suppress("DEPRECATION") @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun televisionAndTablet() {
        val app = ApplicationProvider.getApplicationContext<TestShulApp>()
        runBlocking { TestShul.fill(app.repository, hebrew = true) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var activity: MainActivity
            scenario.onActivity { activity = it }
            val model = TestShul.model(activity)
            compose.waitUntil(20_000) { model.board.value != null }
            fun shows(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
            compose.runOnUiThread { model.nav.open(Screen.Ledger) }
            compose.waitForIdle()
            TestShul.snap(activity, "tablet-ledger")
            assertTrue("Home is missing from the side bar", shows("ראשי"))
            compose.runOnUiThread { model.nav.open(Screen.Tv) }
            for (layout in TvLayout.entries) {
                runBlocking { app.repository.update { it.copy(design = it.design.copy(tvLayout = layout)) } }
                compose.waitForIdle()
                Thread.sleep(200)
                compose.waitForIdle()
                TestShul.snap(activity, "tv-${layout.name.lowercase()}")
            }
            assertTrue(shows("12:00") && shows("קידוש השבת"))
            compose.runOnUiThread { model.nav.open(Screen.Home) }
            compose.waitForIdle()
            app.time = Instant.parse("2027-01-09T07:00:00Z")
        }
        // Opened during Shabbat: the still sheet, without a clock.
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var activity: MainActivity
            scenario.onActivity { activity = it }
            val model = TestShul.model(activity)
            compose.waitUntil(20_000) { model.board.value != null }
            compose.runOnUiThread { model.nav.open(Screen.Tv) }
            compose.waitUntil(20_000) { compose.onAllNodesWithText("צאת השבת").fetchSemanticsNodes().isNotEmpty() }
            TestShul.snap(activity, "tv-shabbat")
            assertTrue(compose.onAllNodesWithText("9:00").fetchSemanticsNodes().isEmpty())
        }
    }
}
