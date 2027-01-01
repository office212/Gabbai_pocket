package com.pocketshul.gabbai.ui

import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.pocketshul.gabbai.ShulApp
import com.pocketshul.gabbai.core.Place
import com.pocketshul.gabbai.core.ShulCalendar
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.data.Announcement
import com.pocketshul.gabbai.data.BackupError
import com.pocketshul.gabbai.data.Board
import com.pocketshul.gabbai.data.CityIndex
import com.pocketshul.gabbai.data.Design
import com.pocketshul.gabbai.data.LifeEvent
import com.pocketshul.gabbai.data.PersonAccount
import com.pocketshul.gabbai.data.Repository
import com.pocketshul.gabbai.data.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneOffset

class Message(val text: Tr, val undo: (suspend () -> Unit)? = null)

class AppModel(val app: ShulApp, state: SavedStateHandle) : ViewModel() {
    /** Where the user is. Kept across rotation and when Android ends the app in the background. */
    val nav: Nav = Nav.restore(state.get<Bundle>("nav")?.getString("screens")).also { nav ->
        state.setSavedStateProvider("nav") { Bundle().apply { putString("screens", nav.encoded()) } }
    }

    val repository: Repository = app.repository

    /** Null only until the stored data has been read. */
    val board: StateFlow<Board?> = repository.board.state(null)

    /** Ticks at the start of every minute while a screen is visible, so countdowns and dates never go stale. */
    val now: StateFlow<Instant> = flow {
        while (true) {
            val now = app.now()
            emit(now)
            delay(60_010 - Math.floorMod(now.toEpochMilli(), 60_000L))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), app.now())

    val accounts: StateFlow<List<PersonAccount>?> = combine(repository.people, repository.ledger) { people, ledger ->
        val byPerson = ledger.groupBy { it.congregantId }
        people.map { PersonAccount(it, byPerson[it.id].orEmpty()) }
    }.flowOn(Dispatchers.Default).state(null)

    val announcements: StateFlow<List<Announcement>?> = repository.announcements.state(null)
    val events: StateFlow<List<LifeEvent>?> = repository.events.state(null)

    private val outbox = Channel<Message>(Channel.BUFFERED)
    val messages = outbox.receiveAsFlow()

    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T?): StateFlow<T?> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    fun say(text: Tr, undo: (suspend () -> Unit)? = null) { outbox.trySend(Message(text, undo)) }

    /** Runs a change. A failure is reported on screen instead of crashing or passing silently. */
    fun run(done: Tr? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                done?.let(::say)
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupError) {
                say(e.text)
            } catch (e: Exception) {
                Log.e("Shul", "Action failed", e)
                say(T.failed)
            }
        }
    }

    fun update(change: (Settings) -> Settings) = run { repository.update(change) }
    fun design(change: (Design) -> Design) = update { it.copy(design = change(it.design)) }

    fun use(place: Place) = run(switched(place)) { repository.update { it.copy(activePlaceId = place.id) } }

    fun add(place: Place, suggestTimes: Boolean = false, then: () -> Unit = {}) = run(switched(place)) {
        repository.save(place, suggestTimes)
        then()
    }

    private fun switched(place: Place) = Tr("${T.placeChanged.en} ${place.displayName(false)}", "${T.placeChanged.he} ${place.displayName(true)}")

    /** Called whenever the app comes to the front. */
    fun onVisible() {
        run {
            repository.expireOverrides(app.now().atZone(ZoneOffset.UTC).toLocalDate())
            if (repository.follow(app.location) { CityIndex.get(app) }) {
                repository.board.first().calendar?.let { say(switched(it.place)) }
            }
        }
    }

    // ---- Files chosen by the user -------------------------------------------------------------------------------

    suspend fun read(uri: Uri, limit: Int): ByteArray = withContext(Dispatchers.IO) {
        try {
            app.contentResolver.openInputStream(uri)!!.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    if (out.size() > limit) throw BackupError(T.fileUnreadable)
                }
                out.toByteArray()
            }
        } catch (e: BackupError) {
            throw e
        } catch (_: Exception) {
            throw BackupError(T.fileUnreadable)
        }
    }

    suspend fun write(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        try {
            // "wt" truncates: without it, a shorter backup written over a longer one would keep the old tail.
            app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
        } catch (_: Exception) {
            throw BackupError(T.fileUnwritable)
        }
    }

    object Factory : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return AppModel(extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ShulApp, extras.createSavedStateHandle()) as T
        }
    }
}

val LocalModel = staticCompositionLocalOf<AppModel> { error("No model") }
val LocalNav = staticCompositionLocalOf<Nav> { error("No navigation") }
val LocalBoard = compositionLocalOf<Board> { error("No board") }

/** The calendar of the active place. Only for screens behind onboarding, where a place always exists. */
val shulCalendar: ShulCalendar @Composable get() = LocalBoard.current.calendar!!
val currentSettings: Settings @Composable get() = LocalBoard.current.settings

@Composable
fun currentTime(): Instant {
    val now by LocalModel.current.now.collectAsStateWithLifecycle()
    return now
}
