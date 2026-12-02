package io.github.bropines.lens.app.data

import io.github.bropines.lens.protocol.Region
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class AreaToSendTest {
    private val part = Region(0.1f, 0.2f, 0.5f, 0.5f)
    private val page = Region(0f, 0.1f, 1f, 0.8f)

    @Test
    fun aPartChosenByHandIsSentWithTheSettingOff() = runTest {
        cutsOut(part, onlyPage = false, onDevice = false) shouldBe true
        areaToSend(part, onlyPage = false) { error("not looked for") } shouldBe part
    }

    @Test
    fun withNothingChosenAndTheSettingOffAllIsSent() = runTest {
        cutsOut(null, onlyPage = false, onDevice = false) shouldBe false
        areaToSend(null, onlyPage = false) { error("not looked for") } shouldBe null
    }

    @Test
    fun theSettingLooksForThePageUnlessAPartWasChosen() = runTest {
        areaToSend(null, onlyPage = true) { page } shouldBe page
        areaToSend(part, onlyPage = true) { page } shouldBe part
    }

    @Test
    fun theWholePictureChosenSendsAll() = runTest {
        areaToSend(Region.Whole, onlyPage = true) { page } shouldBe null
    }

    @Test
    fun onTheDeviceNothingIsCut() {
        cutsOut(part, onlyPage = true, onDevice = true) shouldBe false
    }
}
