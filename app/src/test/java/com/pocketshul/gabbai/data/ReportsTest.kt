package com.pocketshul.gabbai.data

import android.graphics.Bitmap
import android.graphics.Canvas
import com.pocketshul.gabbai.ui.Paper
import com.pocketshul.gabbai.ui.PdfReport
import com.pocketshul.gabbai.ui.TestShul
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReportsTest {
    private val text = object : ReportText {
        override val hebrew = true
        override fun money(cents: Long) = Money.format(cents, "₪")
        override fun day(epochDay: Long) = "day $epochDay"
    }
    private fun account(id: Long, name: String, vararg entries: Triple<Long, Long, Long>) =
        PersonAccount(Person(id = id, nameEn = name, createdAt = 0), entries.mapIndexed { i, (day, amount, paid) -> LedgerEntry(id = id * 100 + i, congregantId = id, amountCents = amount, paidCents = paid, day = day, createdAt = 0) })

    private val accounts = listOf(account(1, "Alef", Triple(10, 10_000, 4_000), Triple(3, 500, 500)), account(2, "Bet", Triple(11, 9_000, 9_000)), account(3, "Gimel"))

    @Test
    fun totalsMatchTheLedger() {
        val weekly = Reports.weekly("w", accounts, emptyList(), 5, 11, text).sections.first()
        assertEquals(2, weekly.rows.size)
        assertEquals(text.money(19_000), weekly.footer[3])
        assertEquals(text.money(6_000), weekly.footer[4])
        val open = Reports.open("o", "", accounts, text).sections.single()
        assertEquals(listOf("Alef"), open.rows.map { it[0] })
        assertEquals(text.money(6_000), open.footer.last())
        // By money received: Bet gave 90, Alef 45.
        assertEquals(listOf("Bet", "Alef"), Reports.donors("d", "", accounts, Long.MIN_VALUE, text).sections.single().rows.map { it[1] })
        assertEquals(listOf("Bet"), Reports.donors("d", "", accounts, 11, text).sections.single().rows.map { it[1] })
    }

    @Test
    fun csvOpensInSpreadsheetsAndCannotRunFormulas() {
        val tricky = listOf(account(1, "=HYPERLINK(\"http://x\")", Triple(1, 100, 0)), account(2, "Cohen, \"Dudi\"\nבן אברהם", Triple(1, 100, 0))).map { it.copy(person = it.person.copy(phone = if (it.person.id == 1L) "+972 50-123" else "@SUM(1)")) }
        val csv = Csv.encode(Reports.open("דוח", "", tricky, text)).decodeToString()
        assertTrue(csv.startsWith("\uFEFFדוח"))
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"http://x\"\")\""))
        assertTrue(csv.contains("\"Cohen, \"\"Dudi\"\"\nבן אברהם\""))
        assertTrue("A telephone number is not a formula", csv.contains(",+972 50-123,"))
        assertTrue(csv.contains("'@SUM(1)"))
        assertFalse("Invisible direction marks would break sums", csv.contains('\u2066'))
    }

    @Test
    fun longReportsRunOverSeveralPages() {
        val many = (1L..120L).map { account(it, "מתפלל מספר $it", Triple(1, it * 1000, 0)) }
        val pages = mutableListOf<Bitmap>()
        PdfReport(Reports.open("נדרים פתוחים", "7 בינואר 2027", many, text), "קהילת אוהל יוסף", true, null, 0x0B1A30, 0xD4AF37).drawOn(object : Paper {
            override fun start(number: Int, width: Int, height: Int): Canvas = Canvas(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { it.eraseColor(-1); pages += it })
            override fun finish() = Unit
        })
        assertTrue("${pages.size} pages", pages.size in 4..8)
        pages.forEachIndexed { i, page -> if (i == 0 || i == pages.lastIndex) TestShul.save(page, "report-$i") }
        // Nothing is drawn in the outer margins or between the last row and the page number.
        pages.drop(1).forEach { page -> for (x in 0 until page.width) for (y in listOf(5, 800, 835)) assertEquals(-1, page.getPixel(x, y)) }
    }
}
