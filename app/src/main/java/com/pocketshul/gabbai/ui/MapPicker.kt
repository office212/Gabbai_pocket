package com.pocketshul.gabbai.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.data.City
import com.pocketshul.gabbai.data.CityIndex
import com.pocketshul.gabbai.data.WorldMap
import com.pocketshul.gabbai.data.formatCoordinates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos

/** Land outlines as ready-made paths in degrees, with a lighter set for when the whole world is in view. */
private class MapShapes(map: WorldMap) {
    class Shape(val path: Path, val lake: Boolean, val west: Float, val east: Float, val south: Float, val north: Float)

    val detailed = map.rings.map { shape(it, 0f) }
    val coarse = map.rings.map { shape(it, 0.35f) }.filter { it.east - it.west > 1.2f || it.north - it.south > 1.2f }

    private fun shape(ring: WorldMap.Ring, tolerance: Float): Shape {
        val path = Path()
        var west = 999f; var east = -999f; var south = 999f; var north = -999f
        var lastX = 999f; var lastY = 999f
        for (i in ring.points.indices step 2) {
            val x = ring.points[i] / 180f
            val y = ring.points[i + 1] / 180f
            west = minOf(west, x); east = maxOf(east, x); south = minOf(south, y); north = maxOf(north, y)
            if (abs(x - lastX) < tolerance && abs(y - lastY) < tolerance) continue
            // y grows downwards on screen
            if (i == 0) path.moveTo(x, -y) else path.lineTo(x, -y)
            lastX = x; lastY = y
        }
        path.close()
        return Shape(path, ring.isLake, west, east, south, north)
    }
}

private const val MIN_ZOOM = 2.2f
private const val MAX_ZOOM = 6_000f

/** An offline world map with a fixed pin in the middle; the map moves underneath it. */
@Composable
fun MapPicker(index: CityIndex?, start: Pair<Double, Double>?, modifier: Modifier = Modifier, onPick: (Double, Double) -> Unit) {
    val colors = LocalColors.current
    val format = LocalFormat.current
    val context = LocalContext.current
    val shapes by produceState<MapShapes?>(null) { value = withContext(Dispatchers.Default) { MapShapes(WorldMap.load(context)) } }
    var latitude by rememberSaveable { mutableDoubleStateOf(start?.first ?: 31.0) }
    var longitude by rememberSaveable { mutableDoubleStateOf(start?.second ?: 20.0) }
    // Pixels per degree of latitude.
    var zoom by rememberSaveable { mutableFloatStateOf(if (start != null) 400f else 5f) }
    var size by remember { mutableStateOf(Size(1f, 1f)) }

    fun move(dx: Float, dy: Float) {
        latitude = (latitude + dy / zoom).coerceIn(-85.0, 85.0)
        longitude = Math.floorMod(((longitude - dx / (zoom * stretch(latitude))) * 1e6).toLong() + 180_000_000L, 360_000_000L) / 1e6 - 180
    }
    fun zoomBy(factor: Float) { zoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM) }

    val cities by produceState(emptyList<City>(), index, latitude, longitude, zoom, size) {
        delay(80)
        val dx = size.width / 2 / (zoom * stretch(latitude))
        val dy = size.height / 2 / zoom
        value = index?.let { withContext(Dispatchers.Default) { it.within(latitude - dy, latitude + dy, longitude - dx, longitude + dx, 14) } }.orEmpty()
    }
    val nearest by produceState<Pair<City, Double>?>(null, index, latitude, longitude) {
        delay(80)
        value = index?.let { withContext(Dispatchers.Default) { it.nearest(latitude, longitude) } }
    }
    val spoken = nearest?.first?.title(format.hebrew).orEmpty() + " " + formatCoordinates(latitude, longitude)
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = colors.text)

    Box(modifier.fillMaxWidth().clipToBounds().background(colors.surfaceVariant)) {
        Canvas(
            Modifier.fillMaxSize().onSizeChanged { size = Size(it.width.toFloat(), it.height.toFloat()) }
                .semantics { contentDescription = spoken }
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val step = 60f
                    when (event.key) {
                        Key.DirectionLeft -> move(step, 0f)
                        Key.DirectionRight -> move(-step, 0f)
                        Key.DirectionUp -> move(0f, step)
                        Key.DirectionDown -> { if (latitude <= -85) return@onKeyEvent false; move(0f, -step) }
                        Key.Plus, Key.ZoomIn -> zoomBy(1.6f)
                        Key.Minus, Key.ZoomOut -> zoomBy(1 / 1.6f)
                        else -> return@onKeyEvent false
                    }
                    true
                }.focusable()
                .pointerInput(Unit) { detectTransformGestures { _, pan, scale, _ -> zoomBy(scale); move(pan.x, pan.y) } },
        ) {
            val map = shapes ?: return@Canvas
            val sx = zoom * stretch(latitude)
            val halfX = this.size.width / 2 / sx
            val halfY = this.size.height / 2 / zoom
            val set = if (zoom < 14f) map.coarse else map.detailed
            // Drawn up to three times, so the map continues across the date line.
            for (wrap in listOf(-360f, 0f, 360f)) {
                val center = (longitude + wrap).toFloat()
                if (center + halfX < -180 || center - halfX > 180) continue
                withTransform({
                    translate(this@Canvas.size.width / 2, this@Canvas.size.height / 2)
                    scale(sx, zoom, Offset.Zero)
                    translate(-center, latitude.toFloat())
                }) {
                    for (shape in set) {
                        if (shape.east < center - halfX || shape.west > center + halfX || shape.north < latitude - halfY || shape.south > latitude + halfY) continue
                        drawPath(shape.path, if (shape.lake) colors.surfaceVariant else colors.surface)
                        drawPath(shape.path, colors.accent.copy(alpha = 0.7f), style = Stroke(1.2f / zoom))
                    }
                }
            }
            val taken = ArrayList<Rect>()
            for (city in cities) {
                val x = ((city.longitude - longitude) * sx).toFloat() + this.size.width / 2
                val y = ((latitude - city.latitude) * zoom).toFloat() + this.size.height / 2
                val text = measurer.measure(city.title(format.hebrew), labelStyle)
                val box = Rect(Offset(x + 6.dp.toPx(), y - text.size.height / 2f), Size(text.size.width.toFloat(), text.size.height.toFloat()))
                drawCircle(colors.accent, 3.dp.toPx(), Offset(x, y))
                if (taken.none { it.overlaps(box) } && box.right < this.size.width) {
                    drawText(text, topLeft = box.topLeft)
                    taken += box
                }
            }
        }
        // The tip of the pin, not its middle, marks the spot.
        Glyph(R.drawable.ic_location_on, tint = colors.error, size = 48, modifier = Modifier.align(Alignment.Center).offset(y = (-20).dp))
        Column(Modifier.align(Alignment.CenterEnd).padding(12.dp)) {
            MapButton(R.drawable.ic_add, T.zoomIn()) { zoomBy(2f) }
            MapButton(R.drawable.ic_remove, T.zoomOut()) { zoomBy(0.5f) }
        }
        if (shapes == null) Loading(Modifier.align(Alignment.TopCenter))
        Column(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)) {
            ShulCard {
                Text(nearest?.let { (city, km) -> city.title(format.hebrew) + if (km >= 2) " · ${km.toInt()} ${KM()}" else "" } ?: T.loading(), color = colors.text, style = MaterialTheme.typography.titleLarge)
                Note(formatCoordinates(latitude, longitude))
                MainButton(T.chooseHere(), Modifier.fillMaxWidth().padding(top = 8.dp), enabled = index != null) { onPick(latitude, longitude) }
            }
        }
    }
}

private val KM = com.pocketshul.gabbai.core.Tr("km away", "ק״מ מכאן")

private fun stretch(latitude: Double): Float = cos(Math.toRadians(latitude)).toFloat().coerceAtLeast(0.08f)

@Composable
private fun MapButton(icon: Int, label: String, onClick: () -> Unit) {
    Box(Modifier.padding(4.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(LocalColors.current.surface)) { IconAction(icon, label, onClick = onClick) }
}
