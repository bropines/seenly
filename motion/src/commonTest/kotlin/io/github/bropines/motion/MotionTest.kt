package io.github.bropines.motion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.random.Random
import kotlin.test.Test

class MotionTest {
    @Test
    fun scrambledKeepsTheSettledPartAndTheSpaces() {
        val text = "Луна сегодня прекрасна"
        val pool = text.filter { !it.isWhitespace() }
        val half = scrambled(text, pool, 0.5f, Random(1))
        half.length shouldBe text.length
        half.substring(0, text.length / 2) shouldBe text.substring(0, text.length / 2)
        text.indices.filter { text[it] == ' ' }.forEach { half[it] shouldBe ' ' }
        // Only letters of the text itself stand in.
        half.all { it == ' ' || it in pool } shouldBe true
        scrambled(text, pool, 1f, Random(1)) shouldBe text
        scrambled(text, pool, 0f, Random(1)) shouldNotBe text
    }

    @Test
    fun theLoupeGoesAboveTheFingerOrBelowItAtTheTop() {
        val size = Size(1000f, 2000f)
        loupeCenter(Offset(500f, 1000f), size, radius = 100f, gap = 50f) shouldBe Offset(500f, 850f)
        loupeCenter(Offset(500f, 120f), size, radius = 100f, gap = 50f) shouldBe Offset(500f, 270f)
        // Kept inside sideways.
        loupeCenter(Offset(20f, 1000f), size, radius = 100f, gap = 50f).x shouldBe 100f
    }
}
