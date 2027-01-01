package com.pocketshul.gabbai

import android.app.Application
import com.pocketshul.gabbai.data.DeviceLocation
import com.pocketshul.gabbai.data.Repository
import com.pocketshul.gabbai.data.ShulDatabase
import com.pocketshul.gabbai.data.openSettings
import com.pocketshul.gabbai.glance.Glances
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import java.time.Instant

open class ShulApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    open val repository: Repository by lazy { Repository(this, ShulDatabase.open(this), openSettings(this)) }
    val location: DeviceLocation by lazy { DeviceLocation(this) }

    /** The time everything is calculated for. Tests replace it. */
    open fun now(): Instant = Instant.now()

    override fun onCreate() {
        super.onCreate()
        watchForChanges()
    }

    /** Any change of place, custom or design reaches the widgets, lock screen and reminders right away. */
    @OptIn(FlowPreview::class)
    protected open fun watchForChanges() {
        scope.launch { repository.board.debounce(400).collect { Glances.refresh(this@ShulApp) } }
    }
}
