package io.github.bropines.lens.app.ui.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.bropines.lens.app.data.AppSettings
import io.github.bropines.lens.app.data.scanSpec
import io.github.bropines.lens.app.data.turned
import io.github.bropines.lens.protocol.Region
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class AreaTest {
    private val area = Region(0.1f, 0.2f, 0.5f, 0.6f)
    private val frame = Rect(100f, 100f, 500f, 900f)

    private fun assertNear(expected: Region, actual: Region) {
        assertEquals(expected.left, actual.left, 1e-5f)
        assertEquals(expected.top, actual.top, 1e-5f)
        assertEquals(expected.width, actual.width, 1e-5f)
        assertEquals(expected.height, actual.height, 1e-5f)
    }

    @Test
    fun anAreaTurnsWithThePicture() {
        // What was at the left is at the top after a quarter turn clockwise, what was at the bottom at the left.
        assertNear(Region(0.2f, 0.1f, 0.6f, 0.5f), area.turned(1))
        assertNear(Region(0.4f, 0.2f, 0.5f, 0.6f), area.turned(2))
        assertNear(area, area.turned(1).turned(3))
        assertNear(area.turned(3), area.turned(-1))
        assertEquals(Region.Whole, Region.Whole.turned(1))
    }

    @Test
    fun historyTellsScansOfDifferentPartsApart() {
        val settings = AppSettings()
        val whole = scanSpec(settings, device = false)
        assertEquals(whole, scanSpec(settings.copy(onlyPage = true), device = false))
        assertNotEquals(whole, scanSpec(settings, device = false, area))
        assertNotEquals(scanSpec(settings, device = false, area), scanSpec(settings, device = false, area.turned(1)))
    }

    @Test
    fun aFingerTakesASideACornerOrTheWholeFrame() {
        assertEquals(Grip(left = true, top = true, right = false, bottom = false), gripAt(frame, Offset(90f, 110f), 30f))
        assertEquals(Grip(left = false, top = false, right = true, bottom = false), gripAt(frame, Offset(510f, 500f), 30f))
        assertEquals(Grip(left = true, top = true, right = true, bottom = true), gripAt(frame, Offset(300f, 500f), 30f))
        assertNull(gripAt(frame, Offset(20f, 500f), 30f))
    }

    @Test
    fun theFrameStaysInThePictureAndDoesNotVanish() {
        val all = Grip(left = true, top = true, right = true, bottom = true)
        assertNear(Region(0.5f, 0f, 0.5f, 0.6f), area.dragged(all, Offset(2f, -2f)))
        val corner = Grip(left = true, top = true, right = false, bottom = false)
        assertNear(Region(0f, 0f, 0.6f, 0.8f), area.dragged(corner, Offset(-1f, -1f)))
        assertNear(Region(0.5f, 0.7f, 0.1f, 0.1f), area.dragged(corner, Offset(1f, 1f)))
        val right = Grip(left = false, top = false, right = true, bottom = false)
        assertNear(Region(0.1f, 0.2f, 0.9f, 0.6f), area.dragged(right, Offset(1f, 1f)))
    }
}
