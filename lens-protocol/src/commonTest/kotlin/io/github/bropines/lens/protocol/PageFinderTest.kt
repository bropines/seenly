package io.github.bropines.lens.protocol

import io.kotest.matchers.ints.shouldBeInRange
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.random.Random
import kotlin.test.Test

/** Readers drawn by hand at a phone's size, 1080x2400; what must not be cut matters most. */
class PageFinderTest {
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val grey = 0xFF2B2B30.toInt()

    private class Screen(val width: Int, val height: Int, background: Int) {
        val argb = IntArray(width * height) { background }

        fun rect(x: IntRange, y: IntRange, colour: Int) {
            for (row in y) for (column in x) argb[row * width + column] = colour
        }

        /** A line of text: strokes with gaps between them. */
        fun text(x: IntRange, y: IntRange, colour: Int) {
            for (column in x step 14) rect(column..minOf(column + 6, x.last), y, colour)
        }

        /** A page with white margins and art inside. */
        fun page(x: IntRange, y: IntRange, paper: Int = -1) {
            rect(x, y, paper)
            val random = Random(7)
            repeat(60) {
                val px = random.nextInt(x.first + 40, x.last - 200)
                val py = random.nextInt(y.first + 40, y.last - 200)
                rect(px..px + 150, py..py + 110, 0xFF000000.toInt() or random.nextInt(0xFFFFFF))
            }
        }

        /** A panel: a black line around paper and art. */
        fun panel(x: IntRange, y: IntRange) {
            rect(x, y, 0xFF000000.toInt())
            page(x.first + 6..x.last - 6, y.first + 6..y.last - 6)
        }

        fun statusBar(colour: Int) {
            text(60..200, 40..70, colour)
            text(860..1020, 40..70, colour)
        }

        /** Every channel of every pixel moved a little, as JPEG does. */
        fun noisy(by: Int): Screen = apply {
            val random = Random(3)
            for (i in argb.indices) {
                val p = argb[i]
                fun channel(shift: Int) = ((p shr shift and 0xFF) + random.nextInt(-by, by + 1)).coerceIn(0, 255) shl shift
                argb[i] = 0xFF000000.toInt() or channel(16) or channel(8) or channel(0)
            }
        }

        fun find(): Region? = PageFinder.find(Raster(width, height, argb))
    }

    private fun phone(background: Int = black) = Screen(1080, 2400, background)

    /** All of the page is kept, with at most [spare] pixels around it. */
    private fun Screen.finds(x: IntRange, y: IntRange, spare: Int = 16) {
        val region = find()
        region shouldNotBe null
        val rect = region!!.toPixels(width, height)
        rect.x.shouldBeInRange(maxOf(0, x.first - spare)..x.first)
        rect.y.shouldBeInRange(maxOf(0, y.first - spare)..y.first)
        (rect.x + rect.width - 1).shouldBeInRange(x.last..minOf(width - 1, x.last + spare))
        (rect.y + rect.height - 1).shouldBeInRange(y.last..minOf(height - 1, y.last + spare))
    }

    @Test
    fun aWhitePageAsWideAsTheScreenOnBlack() = phone().apply {
        statusBar(white)
        page(0..1079, 430..1960)
        text(500..590, 2330..2350, white)
    }.finds(0..1079, 430..1960)

    @Test
    fun theSameThroughNoise() = phone().apply {
        statusBar(white)
        page(0..1079, 430..1960)
    }.noisy(8).finds(0..1079, 430..1960, spare = 24)

    @Test
    fun aPageWithRoomAroundItInADarkGreyReader() = phone(grey).apply {
        statusBar(white)
        page(60..1020, 400..1900)
        text(60..1000, 2290..2310, white)
    }.finds(60..1020, 400..1900)

    @Test
    fun aLightBackgroundCouldBeThePagesOwnPaper() {
        for (paper in listOf(white, 0xFFF4ECD8.toInt(), 0xFF9A9A9A.toInt())) {
            // Panels, the first as wide as the screen, with a word in the page's margin under them.
            phone(paper).apply {
                statusBar(black)
                panel(0..1079, 400..900)
                panel(50..520, 930..1400)
                panel(560..1030, 930..1400)
                panel(50..1030, 1430..2250)
                text(60..200, 2270..2300, black)
            }.find() shouldBe null
            // A picture alone: a page, or the only panel of one.
            phone(paper).apply {
                statusBar(black)
                page(60..1020, 400..1900, paper = grey)
            }.find() shouldBe null
        }
    }

    @Test
    fun panelsOnABlackPageAreNotPages() {
        phone().apply {
            statusBar(white)
            page(50..1030, 400..900)
            page(50..520, 930..1400)
            page(560..1030, 930..1400)
            page(50..1030, 1430..2250)
            text(60..200, 2270..2300, white)
        }.find() shouldBe null
    }

    @Test
    fun aSpreadOnASidewaysScreen() = Screen(2400, 1080, black).apply {
        text(60..300, 20..40, white)
        page(500..1900, 110..1000)
        text(1150..1230, 1040..1060, white)
    }.finds(500..1900, 110..1000)

    @Test
    fun twoPagesAboveEachOtherAreSentTogetherWithWhatIsBetween() = phone().apply {
        statusBar(white)
        page(0..1079, 200..1200)
        text(300..800, 1230..1260, white)
        page(0..1079, 1290..2399)
    }.finds(0..1079, 200..2399)

    @Test
    fun aBarTouchingThePageStaysWithIt() {
        val region = phone().apply {
            statusBar(white)
            rect(0..1079, 130..270, grey)
            page(0..1079, 271..1960)
        }.find()
        // Too much, never too little.
        if (region != null) {
            val rect = region.toPixels(1080, 2400)
            (rect.y <= 271 && rect.y + rect.height >= 1960) shouldBe true
        }
    }

    @Test
    fun narrationAboveAPanelIsNotCutOff() {
        phone().apply {
            statusBar(white)
            text(300..800, 190..220, white)
            page(0..1079, 430..1960)
        }.find() shouldBe null
    }

    @Test
    fun narrationFartherInIsNotCutOff() {
        phone().apply {
            statusBar(white)
            page(0..1079, 600..1960)
            text(60..500, 400..440, white)
        }.find() shouldBe null
    }

    @Test
    fun aPictureInAChatIsNotAPage() {
        phone(white).apply {
            statusBar(black)
            for (line in 0 until 5) text(60..900, 200 + line * 60..230 + line * 60, black)
            page(60..1000, 700..1900, paper = grey)
            for (line in 0 until 4) text(60..700, 1950 + line * 60..1980 + line * 60, black)
        }.find() shouldBe null
    }

    @Test
    fun aWhitePageInAWhiteReaderIsSentWhole() {
        phone(white).apply {
            statusBar(black)
            page(0..1079, 430..1960)
        }.find() shouldBe null
    }

    @Test
    fun artWithNoStraightEdgeIsSentWhole() {
        phone().apply {
            statusBar(white)
            // Dark art running into the dark reader: only a staircase of it shows.
            for (step in 0 until 15) rect(step * 60..minOf(1079, 400 + step * 60), 400 + step * 100..499 + step * 100, white)
        }.find() shouldBe null
    }

    @Test
    fun textBesideThePageIsNotCutOff() {
        Screen(2400, 1080, black).apply {
            text(60..300, 20..40, white)
            page(800..1900, 110..1000)
            text(100..600, 500..530, white)
        }.find() shouldBe null
    }

    @Test
    fun aPageAloneHasNothingToLeaveOut() {
        phone().apply { page(0..1079, 430..1960) }.find() shouldBe null
        phone(white).apply { page(0..1079, 0..2399) }.find() shouldBe null
        phone().find() shouldBe null
    }

    @Test
    fun aStripAndAnIconAreLeftAlone() {
        Screen(400, 2000, black).find() shouldBe null
        Screen(200, 200, black).find() shouldBe null
    }
}
