package com.pocketshul.gabbai.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shows all [items] at once, in as many columns and at the largest size that fits the space without scrolling
 * or cutting anything off. Used for screens that nobody may touch on Shabbat.
 */
@Composable
fun FitColumns(
    items: List<Any>, modifier: Modifier = Modifier, maxColumns: Int = 3, minColumnWidth: Dp = 250.dp, maxScale: Float = 5f, onScale: (Float) -> Unit = {}, item: @Composable (Int) -> Unit,
) {
    val density = LocalDensity.current
    val count = items.size
    // The first pass tries sizes; the second keeps only the winner, so the trials do not stay in memory.
    var best by remember(items, maxColumns, minColumnWidth, maxScale, density) { mutableStateOf<Fit?>(null) }
    SubcomposeLayout(modifier) { constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if (count == 0 || width == 0 || height == 0) return@SubcomposeLayout layout(width, height) {}

        fun measure(slot: Any, columns: Int, scale: Float): Placeable = subcompose(slot) {
            CompositionLocalProvider(LocalDensity provides Density(density.density * scale, 1f)) { Columns(columns) { repeat(count) { Box { item(it) } } } }
        }.single().measure(Constraints.fixedWidth(width))

        val known = best
        if (known != null && known.width == width && known.height == height) {
            val placed = measure("shown", known.columns, known.scale)
            return@SubcomposeLayout layout(width, height) { placed.place(0, ((height - placed.height) / 2).coerceAtLeast(0)) }
        }

        var trial = 0
        fun height(columns: Int, scale: Float) = measure(trial++, columns, scale).height
        var bestColumns = 1
        var bestScale = 0f
        for (columns in 1..minOf(maxColumns, count)) {
            // Past this, words would be broken to fit their column.
            var high = minOf(maxScale, width / columns / (minColumnWidth.value * density.density))
            if (high <= bestScale * 1.04f) break
            var low = bestScale * 1.04f
            // Only worth trying if it beats the narrower arrangement at all.
            if (low > 0f && height(columns, low) > height) continue
            if (height(columns, high) <= height) low = high else repeat(8) {
                val middle = (low + high) / 2
                if (height(columns, middle) <= height) low = middle else high = middle
            }
            if (low > bestScale) { bestScale = low; bestColumns = columns }
        }
        val placed = measure("shown", bestColumns, bestScale)
        best = Fit(width, height, bestColumns, bestScale)
        onScale(bestScale)
        layout(width, height) { placed.place(0, ((height - placed.height) / 2).coerceAtLeast(0)) }
    }
}

private data class Fit(val width: Int, val height: Int, val columns: Int, val scale: Float)

/** Fills columns in reading order, keeping them as even as possible. */
@Composable
private fun Columns(columns: Int, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val gutter = if (columns == 1) 0 else 22.dp.roundToPx()
        val between = 14.dp.roundToPx()
        val columnWidth = (constraints.maxWidth - gutter * (columns - 1)) / columns
        val items = measurables.map { it.measure(Constraints.fixedWidth(columnWidth.coerceAtLeast(0))) }

        fun breaks(limit: Int): List<List<Placeable>>? {
            val result = ArrayList<MutableList<Placeable>>()
            var used = Int.MAX_VALUE
            for (item in items) {
                if (item.height > limit) return null
                if (used == Int.MAX_VALUE || used + between + item.height > limit) {
                    result += ArrayList<Placeable>()
                    used = item.height
                } else used += between + item.height
                result.last() += item
            }
            return result.takeIf { it.size <= columns }
        }
        var low = items.maxOf { it.height }
        var high = items.sumOf { it.height } + between * (items.size - 1)
        while (low < high) {
            val middle = low + (high - low) / 2
            if (breaks(middle) != null) high = middle else low = middle + 1
        }
        val arranged = breaks(low)!!
        layout(constraints.maxWidth, low) {
            arranged.forEachIndexed { c, column ->
                var y = 0
                column.forEach { it.placeRelative(c * (columnWidth + gutter), y); y += it.height + between }
            }
        }
    }
}

