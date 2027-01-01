package com.pocketshul.gabbai.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.Place
import com.pocketshul.gabbai.core.PlaceSource
import com.pocketshul.gabbai.data.City
import com.pocketshul.gabbai.data.CityIndex
import com.pocketshul.gabbai.data.DeviceLocation
import com.pocketshul.gabbai.data.describe
import com.pocketshul.gabbai.data.formatCoordinates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

@Composable
fun PlacesScreen() {
    val nav = LocalNav.current
    val board = LocalBoard.current
    val format = LocalFormat.current
    val model = LocalModel.current
    val active = board.calendar!!.place
    Page(T.places(), nav::back, T.placesBody(), action = { FloatingAction(T.addPlace()) { nav.open(Screen.AddPlace) } }) {
        items(board.places, key = { it.id }) { place ->
            val home = place.id == board.settings.homePlaceId
            ShulCard(Modifier.animateItem()) {
                ItemRow(
                    place.displayName(format.hebrew), subtitle = formatCoordinates(place.latitude, place.longitude) + " · " + place.zoneId,
                    icon = if (home) R.drawable.ic_home else if (place.followDevice) R.drawable.ic_my_location else R.drawable.ic_location_on, onClick = { nav.open(Screen.EditPlace(place.id)) },
                ) { Glyph(R.drawable.ic_edit, T.edit(), tint = LocalColors.current.muted) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (place.id == active.id) Tag(T.active()) else LinkButton(T.useThis()) { model.use(place) }
                    if (home) Tag(T.homePlace()) else LinkButton(T.setHome()) { model.update { it.copy(homePlaceId = place.id) } }
                }
            }
        }
    }
}

@Composable
fun AddPlaceScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    Column(Modifier.fillMaxSize()) {
        PlacePicker(T.addPlace(), nav::back) { place -> model.add(place) { nav.backTo(nav.tab) } }
    }
}

private enum class PickMode { SEARCH, MAP, MANUAL }

/** Every way to say where: this device, a city, a pin on the map, or exact coordinates. All of them work offline. */
@Composable
fun PlacePicker(title: String, onBack: (() -> Unit)?, subtitle: String? = null, onPick: (Place) -> Unit) {
    val context = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(PickMode.SEARCH) }
    val near = LocalBoard.current.calendar?.place
    val index by produceState<CityIndex?>(null) { value = withContext(Dispatchers.Default) { CityIndex.get(context) } }
    BackHandler(mode != PickMode.SEARCH) { mode = PickMode.SEARCH }
    AnimatedContent(mode, label = "picker") { shown ->
        when (shown) {
            PickMode.SEARCH -> SearchPlaces(title, onBack, subtitle, index, { mode = PickMode.MAP }, { mode = PickMode.MANUAL }, onPick)
            PickMode.MAP -> Column(Modifier.fillMaxSize()) {
                TopBand(T.onMap(), { mode = PickMode.SEARCH }, T.onMapHint())
                MapPicker(index, near?.let { it.latitude to it.longitude }, Modifier.weight(1f)) { lat, lon -> index?.let { onPick(it.describe(lat, lon, PlaceSource.MAP)) } }
            }
            PickMode.MANUAL -> {
                val zone = ZoneId.systemDefault().id
                var place by rememberDraft(Unit) { Place(name = "", latitude = 0.0, longitude = 0.0, zoneId = zone) }
                PlaceForm(T.byHand(), { mode = PickMode.SEARCH }, place, isNew = true, index, { place = it }) { onPick(it) }
            }
        }
    }
}

@Composable
private fun SearchPlaces(title: String, onBack: (() -> Unit)?, subtitle: String?, index: CityIndex?, onMap: () -> Unit, onManual: () -> Unit, onPick: (Place) -> Unit) {
    val format = LocalFormat.current
    val context = LocalContext.current
    val locator = rememberLocator(onPick)
    var query by rememberSaveable { mutableStateOf("") }
    val results by produceState<List<City>?>(null, query, index) {
        if (query.trim().length < 2) { value = null; return@produceState }
        delay(120)
        value = index?.let { withContext(Dispatchers.Default) { it.search(query) } }
    }
    Page(title, onBack, subtitle) {
        item("here") {
            ShulCard(onClick = locator.start) {
                ItemRow(T.useMyLocation(), subtitle = T.useMyLocationBody(), icon = R.drawable.ic_my_location) {
                    if (locator.state == LocateState.SEARCHING) CircularProgressIndicator(Modifier.size(24.dp), color = LocalColors.current.accent)
                }
                locator.state.message?.let { message ->
                    Note(message(), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, if (locator.state == LocateState.SEARCHING) LocalColors.current.muted else LocalColors.current.error)
                }
                if (locator.state == LocateState.DENIED || locator.state == LocateState.OFF) LinkButton(T.openSettings()) {
                    val intent = if (locator.state == LocateState.OFF) Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS) else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    runCatching { context.startActivity(intent) }
                }
            }
        }
        item("search") { SearchField(query, { query = it }, T.searchCityHint()) }
        val found = results
        if (found == null) item("others") {
            ShulCard {
                ItemRow(T.onMap(), subtitle = T.onMapHint(), icon = R.drawable.ic_map, onClick = onMap)
                ItemRow(T.byHand(), icon = R.drawable.ic_public, onClick = onManual)
            }
        } else if (found.isEmpty()) item("none") { EmptyState(R.drawable.ic_search, T.nothingFound(), T.noCity()) { SideButton(T.onMap(), icon = R.drawable.ic_map, onClick = onMap) } }
        else items(found) { city -> ItemRow(city.title(format.hebrew), subtitle = city.subtitle(format.hebrew), icon = R.drawable.ic_location_on, onClick = { onPick(city.toPlace()) }) }
    }
}

enum class LocateState(val message: com.pocketshul.gabbai.core.Tr?) {
    IDLE(null), SEARCHING(T.locating), DENIED(T.locationDenied), OFF(T.locationOff), NOT_FOUND(T.locationNotFound)
}

class Locator(val state: LocateState, val start: () -> Unit)

@Composable
fun rememberLocator(onFound: (Place) -> Unit): Locator {
    val model = LocalModel.current
    val scope = rememberCoroutineScope()
    var state by rememberSaveable { mutableStateOf(LocateState.IDLE) }
    fun search() {
        val location = model.app.location
        if (!location.isSwitchedOn) { state = LocateState.OFF; return }
        state = LocateState.SEARCHING
        scope.launch {
            val fix = runCatching { location.current() }.getOrNull()
            if (fix == null) { state = LocateState.NOT_FOUND; return@launch }
            val place = withContext(Dispatchers.Default) { CityIndex.get(model.app).describe(fix.latitude, fix.longitude, PlaceSource.GPS, ZoneId.systemDefault().id) }
            state = LocateState.IDLE
            onFound(place.copy(followDevice = true))
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) search() else state = LocateState.DENIED
    }
    // A search cut short by rotation would otherwise show its spinner forever.
    LaunchedEffect(Unit) { if (state == LocateState.SEARCHING) state = LocateState.IDLE }
    return Locator(state) { if (state != LocateState.SEARCHING) { if (model.app.location.hasPermission) search() else permission.launch(DeviceLocation.PERMISSIONS) } }
}

@Composable
fun EditPlaceScreen(id: Long) {
    val nav = LocalNav.current
    val model = LocalModel.current
    val board = LocalBoard.current
    val context = LocalContext.current
    val stored = board.places.firstOrNull { it.id == id } ?: return
    var draft by rememberDraft(id) { stored }
    val back = rememberGuardedBack(draft != stored)
    var deleting by rememberSaveable { mutableStateOf(false) }
    var map by rememberSaveable { mutableStateOf(false) }
    val index by produceState<CityIndex?>(null) { value = withContext(Dispatchers.Default) { CityIndex.get(context) } }
    if (map) {
        BackHandler { map = false }
        Column(Modifier.fillMaxSize()) {
            TopBand(T.onMap(), { map = false }, T.onMapHint())
            MapPicker(index, draft.latitude to draft.longitude, Modifier.weight(1f)) { lat, lon ->
                index?.let { found -> draft = found.describe(lat, lon, PlaceSource.MAP).copy(id = draft.id, name = draft.name, nameHe = draft.nameHe) }
                map = false
            }
        }
        return
    }
    PlaceForm(
        stored.displayName(LocalFormat.current.hebrew), back, draft, isNew = false, index, { draft = it },
        onMap = { map = true }, onDelete = if (board.places.size > 1) { { deleting = true } } else null,
    ) { place -> model.run(T.saved) { model.repository.save(place) }; nav.back() }
    if (deleting) Confirm(T.deletePlace(), T.deletePlaceBody(), T.delete(), { deleting = false }) { nav.back(); model.run(T.deleted) { model.repository.delete(stored) } }
}

@Composable
private fun PlaceForm(
    title: String, onBack: () -> Unit, place: Place, isNew: Boolean, index: CityIndex?, onChange: (Place) -> Unit, onMap: (() -> Unit)? = null, onDelete: (() -> Unit)? = null, onSave: (Place) -> Unit,
) {
    val format = LocalFormat.current
    // Kept as typed text, so that "-", "40." or an empty field can exist while typing.
    var latitude by rememberSaveable(place.source, place.id) { mutableStateOf(if (isNew && place.latitude == 0.0) "" else "${place.latitude}") }
    var longitude by rememberSaveable(place.source, place.id) { mutableStateOf(if (isNew && place.longitude == 0.0) "" else "${place.longitude}") }
    var elevation by rememberSaveable(place.source, place.id) { mutableStateOf("${place.elevation.toInt()}") }
    var zones by rememberSaveable { mutableStateOf(false) }
    val lat = latitude.decimal()?.takeIf { it in -90.0..90.0 }
    val lon = longitude.decimal()?.takeIf { it in -180.0..180.0 }
    val height = elevation.decimal()?.takeIf { it in -430.0..9000.0 }
    fun moved(a: Double?, b: Double?, h: Double?) { if (a != null && b != null && h != null) onChange(place.copy(latitude = a, longitude = b, elevation = h, source = place.source, followDevice = false)) }
    val valid = lat != null && lon != null && height != null && (place.name.isNotBlank() || place.nameHe.isNotBlank() || isNew)

    Page(
        title, onBack, actions = { if (onDelete != null) IconAction(R.drawable.ic_delete, T.delete(), tint = LocalColors.current.onHero, onClick = onDelete) },
        footer = {
            MainButton(T.save(), Modifier.fillMaxWidth(), enabled = valid) {
                val named = if (place.name.isBlank() && place.nameHe.isBlank()) (index?.describe(lat!!, lon!!, PlaceSource.MANUAL)?.let { place.copy(name = it.name, nameHe = it.nameHe) } ?: place.copy(name = formatCoordinates(lat!!, lon!!))) else place
                onSave(named.copy(name = named.name.trim().ifBlank { named.nameHe.trim() }, nameHe = named.nameHe.trim(), latitude = lat!!, longitude = lon!!, elevation = height!!))
            }
        },
    ) {
        item {
            ShulCard {
                Field(place.name, { onChange(place.copy(name = it)) }, T.placeName(), limit = 80, hint = if (isNew) T.optional() else null)
                Field(place.nameHe, { onChange(place.copy(nameHe = it)) }, T.placeNameHe(), limit = 80, hint = T.optional())
            }
        }
        item {
            ShulCard {
                Field(latitude, { latitude = it; moved(it.decimal(), lon, height) }, T.latitude(), keyboard = KeyboardType.Text, ltr = true, limit = 20, error = if (lat == null && latitude.isNotEmpty()) T.badNumber() else null)
                Field(longitude, { longitude = it; moved(lat, it.decimal(), height) }, T.longitude(), keyboard = KeyboardType.Text, ltr = true, limit = 20, error = if (lon == null && longitude.isNotEmpty()) T.badNumber() else null)
                Field(elevation, { elevation = it; moved(lat, lon, it.decimal()) }, T.elevation(), keyboard = KeyboardType.Text, ltr = true, limit = 6, error = if (height == null) T.badNumber() else null)
                ItemRow(place.zoneId, subtitle = T.timeZone(), icon = R.drawable.ic_schedule, onClick = { zones = true })
                if (onMap != null) ItemRow(T.onMap(), icon = R.drawable.ic_map, onClick = onMap)
            }
        }
        item {
            ShulCard {
                if (!isNew) SwitchRow(T.followDevice(), place.followDevice, subtitle = T.followDeviceBody()) { onChange(place.copy(followDevice = it)) }
                SwitchRow(T.localCandles(), place.candleMinutes != null, subtitle = T.localCandlesBody()) { onChange(place.copy(candleMinutes = if (it) 40 else null)) }
                place.candleMinutes?.let { minutes -> Stepper(T.candleMinutes(), minutes, "$minutes ${T.minutesShort()}", 0..90) { onChange(place.copy(candleMinutes = it)) } }
            }
        }
    }
    if (zones) ZoneDialog(place.zoneId, { zones = false }) { onChange(place.copy(zoneId = it)) }
}

private fun String.decimal(): Double? = trim().replace(',', '.').replace('−', '-').toDoubleOrNull()?.takeIf { it.isFinite() }

@Composable
private fun ZoneDialog(selected: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val all = remember { ZoneId.getAvailableZoneIds().filter { '/' in it && !it.startsWith("Etc") && !it.startsWith("SystemV") }.sorted() }
    val found = remember(query) { all.filter { it.replace('_', ' ').contains(query.trim().replace('_', ' '), ignoreCase = true) }.take(30) }
    ShulDialog(onDismiss, T.timeZone(), buttons = { LinkButton(T.cancel(), onClick = onDismiss) }) {
        SearchField(query, { query = it }, T.search())
        (if (query.isBlank()) listOf(selected) else found).forEach { zone -> ItemRow(zone, onClick = { onPick(zone); onDismiss() }) { if (zone == selected) Glyph(R.drawable.ic_check, T.active()) } }
        if (query.isNotBlank() && found.isEmpty()) Note(T.nothingFound())
    }
}
