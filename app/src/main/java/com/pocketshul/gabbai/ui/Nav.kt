package com.pocketshul.gabbai.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.pocketshul.gabbai.data.AppJson
import com.pocketshul.gabbai.design.Surface
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.serializer

@Serializable
sealed interface Screen {
    @Serializable data object Home : Screen
    @Serializable data object Times : Screen
    @Serializable data object Ledger : Screen
    @Serializable data object Board : Screen
    @Serializable data object Settings : Screen

    @Serializable data object Schedule : Screen
    @Serializable data class EditRule(val id: Long) : Screen
    @Serializable data object Places : Screen
    @Serializable data object AddPlace : Screen
    @Serializable data class EditPlace(val id: Long) : Screen
    @Serializable data class Person(val id: Long) : Screen
    @Serializable data class EditPerson(val id: Long) : Screen
    @Serializable data class EditEntry(val personId: Long, val id: Long) : Screen
    @Serializable data class EditEvent(val id: Long, val personId: Long? = null) : Screen
    @Serializable data class EditNotice(val id: Long) : Screen
    @Serializable data object Shul : Screen
    @Serializable data object Minhag : Screen
    @Serializable data object Design : Screen
    @Serializable data class Theme(val id: String) : Screen
    @Serializable data class EditTheme(val id: String) : Screen
    @Serializable data object HomeLayout : Screen
    @Serializable data object Language : Screen
    @Serializable data object ShabbatAndTv : Screen
    @Serializable data object Reminders : Screen
    @Serializable data object Backup : Screen
    @Serializable data object About : Screen
    @Serializable data object ShabbatMode : Screen
    @Serializable data object Tv : Screen

    companion object { val TABS = listOf(Home, Times, Ledger, Board, Settings) }
}

val Screen.isTab: Boolean get() = this in Screen.TABS
val Screen.isFullScreen: Boolean get() = this == Screen.ShabbatMode || this == Screen.Tv
val Screen.surface: Surface
    get() = when (this) {
        Screen.Home -> Surface.HOME
        Screen.ShabbatMode -> Surface.SHABBAT
        Screen.Tv -> Surface.TV
        else -> Surface.APP
    }

/** A plain back stack. Home is always at the bottom. */
class Nav(initial: List<Screen>) {
    private val stack = mutableStateListOf<Screen>().apply { addAll(initial) }
    val current: Screen get() = stack.last()
    val tab: Screen get() = stack.last { it.isTab }
    val depth: Int get() = stack.size
    val screens: List<Screen> get() = stack.toList()

    fun open(screen: Screen) {
        if (screen.isTab) {
            stack.clear()
            if (screen != Screen.Home) stack += Screen.Home
        }
        if (stack.lastOrNull() != screen) stack += screen
    }

    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    /** Leaves a page together with the page before it, for example after deleting what both are about. */
    fun backTo(screen: Screen) { while (stack.size > 1 && stack.last() != screen) stack.removeAt(stack.lastIndex) }

    fun encoded(): String = AppJson.encodeToString(serializer, screens)

    companion object {
        private val serializer = ListSerializer(Screen.serializer())

        fun restore(text: String?): Nav =
            Nav(text?.let { runCatching { AppJson.decodeFromString(serializer, it) }.getOrNull() }?.ifEmpty { null } ?: listOf(Screen.Home))
    }
}

/** Form state that survives rotation and process death. */
@Composable
inline fun <reified T : Any> rememberDraft(key: Any?, noinline initial: () -> T): MutableState<T> = rememberDraft(key, serializer(), initial)

@Composable
fun <T : Any> rememberDraft(key: Any?, serializer: KSerializer<T>, initial: () -> T): MutableState<T> = rememberSaveable(
    key,
    saver = Saver(save = { AppJson.encodeToString(serializer, it.value) }, restore = { mutableStateOf(AppJson.decodeFromString(serializer, it)) }),
) { mutableStateOf(initial()) }
