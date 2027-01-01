package com.pocketshul.gabbai.data

import android.content.Context
import com.pocketshul.gabbai.core.Minhag
import com.pocketshul.gabbai.core.Place
import com.pocketshul.gabbai.core.PlaceSource
import java.io.DataInputStream
import java.lang.ref.SoftReference
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class City(
    val name: String,
    val nameHe: String,
    val region: String,
    val country: String,
    val zoneId: String,
    val latitude: Double,
    val longitude: Double,
    val elevation: Int,
) {
    fun title(hebrew: Boolean): String = if (hebrew && nameHe.isNotBlank()) nameHe else name

    fun subtitle(hebrew: Boolean): String {
        val land = if (country.isEmpty()) "" else Locale.Builder().setRegion(country).build().getDisplayCountry(if (hebrew) Locale.forLanguageTag("he") else Locale.ENGLISH)
        return listOf(region, land).filter { it.isNotBlank() }.joinToString(", ")
    }

    fun toPlace(): Place = Place(
        name = name, nameHe = nameHe, latitude = latitude, longitude = longitude, elevation = elevation.toDouble(), zoneId = zoneId, source = PlaceSource.CITY,
    ).let { it.copy(candleMinutes = Minhag.localCandleMinutes(it)) }
}

/** The bundled list of some 66,000 places, largest first. Held only while it is being used. */
class CityIndex private constructor(private val text: String) {
    private val starts: IntArray
    private val lat: FloatArray
    private val lon: FloatArray
    val size: Int get() = starts.size

    init {
        var count = 0
        for (c in text) if (c == '\n') count++
        starts = IntArray(count)
        lat = FloatArray(count)
        lon = FloatArray(count)
        var position = 0
        for (i in 0 until count) {
            starts[i] = position
            var tab = position
            repeat(6) { tab = text.indexOf('\t', tab) + 1 }
            val lonStart = text.indexOf('\t', tab) + 1
            lat[i] = text.substring(tab, lonStart - 1).toFloat()
            lon[i] = text.substring(lonStart, text.indexOf('\t', lonStart)).toFloat()
            position = text.indexOf('\n', lonStart) + 1
        }
    }

    operator fun get(index: Int): City {
        val f = text.substring(starts[index], text.indexOf('\n', starts[index])).split('\t')
        return City(f[0], f[2], f[3], f[4], f[5], f[6].toDouble(), f[7].toDouble(), f[8].toInt())
    }

    /** Names that start with [query] first, then names with a later word that does; larger places first. */
    fun search(query: String, limit: Int = 40): List<City> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val starting = ArrayList<Int>()
        val inside = ArrayList<Int>()
        var at = text.indexOf(q, 0, ignoreCase = true)
        var line = 0
        while (at >= 0 && (starting.size < limit || inside.size < limit) && starting.size + inside.size < 4000) {
            line = lineAt(at, line)
            val before = if (at == 0) '\n' else text[at - 1]
            val field = (starts[line] until at).count { text[it] == '\t' }
            when {
                field > 2 -> Unit
                before == '\n' || before == '\t' -> starting += line
                !before.isLetterOrDigit() -> inside += line
            }
            at = text.indexOf(q, if (field > 2 || before == '\n') text.indexOf('\n', at) else at + 1, ignoreCase = true)
        }
        return (starting + inside).distinct().take(limit).map { this[it] }
    }

    private fun lineAt(offset: Int, from: Int): Int {
        val found = starts.binarySearch(offset, from)
        return if (found >= 0) found else -found - 2
    }

    /** The place whose name and time zone fit these coordinates, and how many kilometres away it is. */
    fun nearest(latitude: Double, longitude: Double): Pair<City, Double> {
        val first = nearestWhere(latitude, longitude) { true }
        if (first.first.zoneId !in NEIGHBOUR_ZONES) return first
        // Towns on either side of Jerusalem keep different clock-change dates. Near an Israeli-time place, use its clock.
        return nearestWhere(latitude, longitude) { this[it].zoneId == "Asia/Jerusalem" }.takeIf { it.second < 15 } ?: first
    }

    private fun nearestWhere(latitude: Double, longitude: Double, accept: (Int) -> Boolean): Pair<City, Double> {
        val scale = cos(Math.toRadians(latitude)).coerceAtLeast(0.05)
        var best = 0
        var bestDistance = Double.MAX_VALUE
        for (i in starts.indices) {
            val dy = lat[i] - latitude
            var dx = Math.abs(lon[i] - longitude)
            if (dx > 180) dx = 360 - dx
            dx *= scale
            val d = dx * dx + dy * dy
            if (d < bestDistance && accept(i)) { bestDistance = d; best = i }
        }
        return this[best].let { it to distanceKm(latitude, longitude, it.latitude, it.longitude) }
    }

    /** The largest places inside a box, for labelling the map. */
    fun within(south: Double, north: Double, west: Double, east: Double, limit: Int): List<City> {
        val found = ArrayList<City>()
        for (i in starts.indices) {
            if (lat[i] in south..north && lon[i] in west..east) {
                found += this[i]
                if (found.size == limit) break
            }
        }
        return found
    }

    companion object {
        private val NEIGHBOUR_ZONES = setOf("Asia/Hebron", "Asia/Gaza")
        private var cached = SoftReference<CityIndex>(null)

        @Synchronized
        fun get(context: Context): CityIndex = cached.get()
            ?: context.assets.open("places.bin").use { parse(it.readBytes()) }.also { cached = SoftReference(it) }

        fun parse(gzipped: ByteArray): CityIndex = CityIndex(GZIPInputStream(gzipped.inputStream()).use { it.readBytes().decodeToString() })

        fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val a = sin(Math.toRadians(lat2 - lat1) / 2)
            val b = sin(Math.toRadians(lon2 - lon1) / 2)
            val h = a * a + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * b * b
            return 12_742 * asin(sqrt(h.coerceIn(0.0, 1.0)))
        }
    }
}

/** Builds a place from bare coordinates: name, zone and, if unknown, elevation come from the nearest listed place. */
fun CityIndex.describe(latitude: Double, longitude: Double, source: PlaceSource, zoneId: String? = null, elevation: Double? = null): Place {
    val (city, km) = nearest(latitude, longitude)
    val named = km < 60
    val coordinates = formatCoordinates(latitude, longitude)
    val place = Place(
        name = if (named) city.name else coordinates,
        nameHe = if (named) city.nameHe else "",
        latitude = (latitude * 1e5).roundToInt() / 1e5,
        longitude = (longitude * 1e5).roundToInt() / 1e5,
        elevation = elevation ?: if (named) city.elevation.toDouble() else 0.0,
        zoneId = zoneId ?: city.zoneId,
        source = source,
    )
    return place.copy(candleMinutes = Minhag.localCandleMinutes(place))
}

fun formatCoordinates(latitude: Double, longitude: Double): String = String.format(
    Locale.ROOT, "\u2066%.4f°%s %.4f°%s\u2069", Math.abs(latitude), if (latitude < 0) "S" else "N", Math.abs(longitude), if (longitude < 0) "W" else "E",
)

/** Land and lake outlines; coordinates are degrees × 180. */
class WorldMap(val rings: List<Ring>) {
    class Ring(val isLake: Boolean, val points: ShortArray)

    companion object {
        fun load(context: Context): WorldMap = DataInputStream(GZIPInputStream(context.assets.open("world.bin")).buffered()).use { data ->
            WorldMap(List(data.readUnsignedShort()) {
                val lake = data.readUnsignedByte() == 1
                Ring(lake, ShortArray(data.readUnsignedShort() * 2) { data.readShort() })
            })
        }
    }
}
