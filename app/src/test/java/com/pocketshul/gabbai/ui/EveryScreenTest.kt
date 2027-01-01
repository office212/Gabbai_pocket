package com.pocketshul.gabbai.ui

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.pocketshul.gabbai.MainActivity
import com.pocketshul.gabbai.data.Settings
import com.pocketshul.gabbai.design.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Opens every screen of the app in each setting below. A crash anywhere fails the build; the pictures go to build/screens. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(application = TestShulApp::class, qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EveryScreenTest(private val look: Look) {
    enum class Look(val hebrew: Boolean, val change: (Settings) -> Settings) {
        HEBREW(true, { it }),
        ENGLISH_DARK(false, { it.copy(design = it.design.copy(mode = ThemeMode.DARK)) }),
        HEBREW_LARGE(true, { it.copy(design = it.design.copy(textScale = 1.5f, highContrast = true)) }),
    }

    // The v2 rule queues coroutines until the test asks for them, and the splash screen would wait for them for ever.
    @Suppress("DEPRECATION") @get:Rule val compose = createEmptyComposeRule()

    private val screens = listOf(
        Screen.Home, Screen.Times, Screen.Ledger, Screen.Board, Screen.Settings, Screen.Schedule, Screen.EditRule(0), Screen.EditRule(9), Screen.Places, Screen.AddPlace, Screen.EditPlace(1),
        Screen.Person(1), Screen.EditPerson(1), Screen.EditEntry(1, 0), Screen.EditEntry(1, 1), Screen.EditEvent(0), Screen.EditEvent(1), Screen.EditNotice(0), Screen.EditNotice(1),
        Screen.Shul, Screen.Minhag, Screen.Design, Screen.Theme("emerald"), Screen.EditTheme("mine"), Screen.HomeLayout, Screen.Language, Screen.ShabbatAndTv, Screen.Reminders, Screen.Backup, Screen.About,
        Screen.ShabbatMode, Screen.Tv,
    )

    @Test
    fun everyScreenOpens() {
        val app = ApplicationProvider.getApplicationContext<TestShulApp>()
        runBlocking {
            TestShul.fill(app.repository, look.hebrew)
            app.repository.update { s -> look.change(s).let { it.copy(design = it.design.withSaved(it.design.allThemes.first().copy(id = "mine", name = "Mine"))) } }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var activity: MainActivity
            scenario.onActivity { activity = it }
            compose.waitUntil(20_000) { TestShul.model(activity).board.value != null }
            screens.forEachIndexed { i, screen ->
                compose.runOnUiThread { TestShul.model(activity).nav.open(screen) }
                compose.waitForIdle()
                Thread.sleep(60)
                compose.waitForIdle()
                val picture = TestShul.snap(activity, "%s-%02d-%s".format(look.name.lowercase(), i, screen.toString().replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')))
                val first = picture.getPixel(3, picture.height / 2)
                assertTrue("$screen is blank", (0 until picture.height step 7).any { y -> (0 until picture.width step 7).any { x -> picture.getPixel(x, y) != first } })
            }
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun looks() = Look.entries.map { arrayOf<Any>(it) }
    }
}
