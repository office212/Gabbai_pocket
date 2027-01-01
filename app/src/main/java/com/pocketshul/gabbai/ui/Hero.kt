package com.pocketshul.gabbai.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.data.ImageStore
import com.pocketshul.gabbai.design.HeaderArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin
import java.util.concurrent.ConcurrentHashMap

/** The theme's colored background: gradient, star pattern or picture. Text on it stays readable in every case. */
@Composable
fun HeroBackground(modifier: Modifier = Modifier, picture: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val colors = LocalColors.current
    val spec = LocalSpec.current
    Box(modifier.clipToBounds().background(Brush.linearGradient(listOf(colors.hero, colors.heroEnd)))) {
        val image = if (!picture) null else when {
            spec.headerImage != null -> storedImage(spec.headerImage)
            spec.header == HeaderArt.ARCH -> bundledImage(R.drawable.img_shul_arch_hero)
            spec.header == HeaderArt.CANDLES -> bundledImage(R.drawable.img_shabbat_candles)
            else -> null
        }
        if (image != null) {
            Image(image, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(colors.hero.copy(alpha = 0.72f), colors.hero.copy(alpha = 0.90f)))))
        } else if (spec.header != HeaderArt.PLAIN) {
            Box(Modifier.matchParentSize().starPattern(colors.heroAccent.copy(alpha = 0.13f)))
        }
        content()
    }
}

/** A lattice of eight-pointed stars, as in the woodwork and tiles of old Sephardic synagogues. */
fun Modifier.starPattern(color: Color, cell: Dp = 56.dp): Modifier = drawWithCache {
    val step = cell.toPx()
    val star = Path()
    val columns = (size.width / step).toInt() + 1
    val rows = (size.height / step).toInt() + 1
    for (row in 0..rows) for (column in 0..columns) {
        val cx = column * step
        val cy = row * step
        for (i in 0..16) {
            val angle = Math.PI / 8 * i
            val r = step * if (i % 2 == 0) 0.5f else 0.365f
            val x = cx + (r * sin(angle)).toFloat()
            val y = cy - (r * cos(angle)).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
    }
    val stroke = Stroke(1.dp.toPx())
    onDrawBehind { drawPath(star, color, style = stroke) }
}

@Composable
private fun bundledImage(resource: Int): ImageBitmap? {
    val resources = LocalResources.current
    val image by produceState(BundledImages[resource], resource) {
        if (value == null) value = withContext(Dispatchers.IO) { BitmapFactory.decodeResource(resources, resource)?.asImageBitmap() }?.also { BundledImages[resource] = it }
    }
    return image
}

/** The two small header pictures, kept so that returning to Home does not flash. */
private object BundledImages {
    private val loaded = ConcurrentHashMap<Int, ImageBitmap>()
    operator fun get(id: Int) = loaded[id]
    operator fun set(id: Int, image: ImageBitmap) { loaded[id] = image }
}

@Composable
fun storedImage(name: String?): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    val image by produceState<ImageBitmap?>(null, name) {
        value = name?.let { withContext(Dispatchers.IO) { ImageStore(context).load(it)?.asImageBitmap() } }
    }
    return image
}

@Composable
fun Logo(size: Dp, modifier: Modifier = Modifier) {
    val image = storedImage(LocalSpec.current.logoImage)
    if (image != null) Image(image, null, modifier.size(size).clip(RoundedCornerShape(size / 6)), contentScale = ContentScale.Fit)
}
