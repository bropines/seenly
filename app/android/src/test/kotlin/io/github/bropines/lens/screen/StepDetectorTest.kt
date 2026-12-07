package io.github.bropines.lens.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The game mode's trigger: a new thing that appears and stays, not motion. */
class StepDetectorTest {
    private val scene = page(3)
    /** A game's background animation: a third of the screen, changing on every frame. */
    private val water = block(48..71, 0..39)
    /** A dialogue box: a sixth of the screen. */
    private val dialogue = block(30..41, 2..37)

    private var number = 0L

    /** Feeds [frames] frames 100 ms apart from [from]; true if any fired. Returns the time after. */
    private fun StepDetector.run(from: Long, frames: Int, picture: (Int) -> ByteArray): Pair<Long, Boolean> {
        var at = from
        var fired = false
        repeat(frames) {
            fired = feed(Frame(signature(picture(it)), at, number++), at) || fired
            at += 100
        }
        return at to fired
    }

    @Test
    fun `endless animation never fires`() {
        val detector = StepDetector()
        val (_, fired) = detector.run(0, 100) { scene.scrambled(water, it) }
        assertFalse(fired)
    }

    @Test
    fun `a box that appears and stays fires once, over animation`() {
        val detector = StepDetector()
        var (at, fired) = detector.run(0, 20) { scene.scrambled(water, it) }
        assertFalse(fired)
        val withBox = scene.repainted(dialogue, 1)
        val result = detector.run(at, 20) { withBox.scrambled(water, it + 20) }
        at = result.first
        assertTrue(result.second)
        // It stays: no second trigger for the same box.
        val again = detector.run(at, 30) { withBox.scrambled(water, it + 40) }
        assertFalse(again.second)
    }

    @Test
    fun `the next line in the same box fires again`() {
        val detector = StepDetector()
        var (at, _) = detector.run(0, 10) { scene }
        val first = scene.repainted(dialogue, 1)
        val one = detector.run(at, 20) { first }
        assertTrue(one.second)
        at = one.first
        val second = scene.repainted(dialogue, 2)
        val two = detector.run(at, 20) { second }
        assertTrue(two.second)
    }

    @Test
    fun `a flash shorter than the hold does not fire`() {
        val detector = StepDetector()
        var (at, _) = detector.run(0, 10) { scene }
        val flash = scene.repainted(dialogue, 1)
        val (after, flashed) = detector.run(at, 3) { flash }
        assertFalse(flashed)
        at = after
        val (_, back) = detector.run(at, 20) { scene }
        assertFalse(back)
    }

    @Test
    fun `a small change like a ticking score does not fire`() {
        val detector = StepDetector()
        var (at, _) = detector.run(0, 10) { scene }
        val score = block(0..1, 30..39)
        val (_, fired) = detector.run(at, 30) { scene.repainted(score, it / 5) }
        assertFalse(fired)
        assertEquals(0, detector.stepped.coerceAtMost(StepDetector.STEP_CELLS) / StepDetector.STEP_CELLS)
    }
}
