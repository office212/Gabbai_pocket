package com.pocketshul.gabbai.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import com.pocketshul.gabbai.data.Report
import java.io.ByteArrayOutputStream

/** Where finished pages go: a PDF file, or pictures in the tests. */
interface Paper {
    fun start(number: Int, width: Int, height: Int): Canvas
    fun finish()
}

private class PdfPaper(private val document: PdfDocument) : Paper {
    private var page: PdfDocument.Page? = null
    override fun start(number: Int, width: Int, height: Int): Canvas = document.startPage(PdfDocument.PageInfo.Builder(width, height, number).create()).also { page = it }.canvas
    override fun finish() = document.finishPage(page)
}

/** Lays a report out on A4 pages, mirrored for Hebrew, repeating the column titles on every page. */
class PdfReport(private val report: Report, private val shul: String, private val rtl: Boolean, private val typeface: Typeface?, private val brand: Int, private val accent: Int) {
    private lateinit var paper: Paper
    private lateinit var canvas: Canvas
    private var number = 0
    private var y = 0f

    private fun paint(size: Float, color: Int = 0x1A1A1A, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = 0xFF000000.toInt() or color
        typeface = Typeface.create(this@PdfReport.typeface ?: Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private val body = paint(9.5f)
    private val strong = paint(9.5f, bold = true)
    private val head = paint(9f, 0x555555, bold = true)

    fun render(): ByteArray {
        val document = PdfDocument()
        try {
            drawOn(PdfPaper(document))
            return ByteArrayOutputStream().also(document::writeTo).toByteArray()
        } finally {
            document.close()
        }
    }

    fun drawOn(paper: Paper) {
        this.paper = paper
        number = 0
        newPage()
        report.sections.filter { it.rows.isNotEmpty() }.forEach(::section)
        finishPage()
    }

    private fun layout(text: String, paint: TextPaint, width: Int, lines: Int = 3): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL).setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
        .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build()

    private fun draw(layout: StaticLayout, x: Float, top: Float) {
        canvas.save()
        canvas.translate(x, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun newPage() {
        number++
        canvas = paper.start(number, WIDTH, HEIGHT)
        y = MARGIN
        if (number == 1) {
            canvas.drawRect(0f, 0f, WIDTH.toFloat(), 96f, Paint().apply { color = 0xFF000000.toInt() or brand })
            canvas.drawRect(0f, 96f, WIDTH.toFloat(), 99f, Paint().apply { color = 0xFF000000.toInt() or accent })
            draw(layout(shul, paint(12f, 0xFFFFFF), CONTENT, 1), MARGIN, 20f)
            draw(layout(report.title, paint(21f, 0xFFFFFF, bold = true), CONTENT, 1), MARGIN, 36f)
            draw(layout(report.subtitle, paint(10.5f, 0xFFFFFF), CONTENT, 1), MARGIN, 68f)
            y = 118f
        }
    }

    private fun finishPage() {
        draw(layout("$number", paint(9f, 0x777777), CONTENT, 1), MARGIN, HEIGHT - 30f)
        paper.finish()
    }

    private fun section(section: Report.Section) {
        if (y > HEIGHT - 140) { finishPage(); newPage() }
        if (section.title.isNotBlank()) {
            layout(section.title, paint(14f, brand, bold = true), CONTENT, 2).let { draw(it, MARGIN, y); y += it.height + 6 }
        }
        val widths = widths(section)
        row(section.columns, widths, head, line = true)
        section.rows.forEachIndexed { i, cells ->
            // The last row stays together with the total below it.
            turnPageIfFull(section, widths, rows = if (i == section.rows.lastIndex && section.footer.isNotEmpty()) 2 else 1)
            row(cells, widths, body, shade = i % 2 == 1)
        }
        if (section.footer.isNotEmpty()) { turnPageIfFull(section, widths); row(section.footer, widths, strong) }
        y += 22
    }

    private fun turnPageIfFull(section: Report.Section, widths: List<Int>, rows: Int = 1) {
        if (y > HEIGHT - 84 - (rows - 1) * 24) { finishPage(); newPage(); row(section.columns, widths, head, line = true) }
    }

    /** Widths follow the longest content, with long text columns giving way first. */
    private fun widths(section: Report.Section): List<Int> {
        val natural = section.columns.indices.map { c ->
            (section.rows + listOf(section.columns, section.footer)).maxOf { row -> row.getOrNull(c)?.let { strong.measureText(it) } ?: 0f } + PAD * 2
        }
        val capped = natural.map { it.coerceIn(28f, CONTENT * 0.42f) }
        val scale = CONTENT / capped.sum()
        return capped.map { (it * scale).toInt() }
    }

    private fun row(cells: List<String>, widths: List<Int>, paint: TextPaint, shade: Boolean = false, line: Boolean = false) {
        val layouts = cells.mapIndexed { i, text -> layout(text, paint, widths[i] - PAD * 2) }
        val height = layouts.maxOf { it.height } + 9f
        if (shade) canvas.drawRect(MARGIN, y, MARGIN + CONTENT, y + height, Paint().apply { color = 0xFFF4F4F2.toInt() })
        var x = if (rtl) MARGIN + CONTENT else MARGIN
        layouts.forEachIndexed { i, layout ->
            if (rtl) x -= widths[i]
            draw(layout, x + PAD, y + 4.5f)
            if (!rtl) x += widths[i]
        }
        y += height
        if (line) canvas.drawLine(MARGIN, y, MARGIN + CONTENT, y, Paint().apply { color = 0xFF000000.toInt() or accent; strokeWidth = 1f })
    }

    private companion object {
        const val WIDTH = 595
        const val HEIGHT = 842
        const val MARGIN = 36f
        const val CONTENT = 523
        const val PAD = 4
    }
}
