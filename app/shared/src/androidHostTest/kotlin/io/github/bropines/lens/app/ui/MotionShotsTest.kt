package io.github.bropines.lens.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.bropines.lens.app.readme.Demo
import io.github.bropines.lens.app.ui.components.CopyIcon
import io.github.bropines.lens.app.ui.components.ScrambleText
import io.github.bropines.lens.app.ui.viewer.AreaEditorContent
import io.github.bropines.lens.overlay.OverlayMode
import io.github.bropines.lens.overlay.OverlayStyle
import io.github.bropines.lens.overlay.TranslatedImage
import io.github.bropines.lens.protocol.Region
import io.github.bropines.lens.protocol.ScanResult
import io.github.bropines.motion.DustSwipeToDelete
import io.github.bropines.motion.LockOnBrackets
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The :motion pieces as the app uses them, caught half way: each test leaves
 * a strip of frames in build/viewer-shots/motion-*.png to look at.
 */
class MotionShotsTest : ScreenTest() {
    /** Frames every [every] ms for [frames] frames, the clock held still in between. */
    private fun frames(name: String, frames: Int, every: Long) {
        for (i in 0 until frames) {
            snap("motion-$name-%02d".format(i))
            step(every)
            Thread.sleep(20)
        }
    }

    @Test
    fun aTranslationWashesInOverThePage() {
        val image = BitmapFactory.decodeFile(Demo.image("manga.png").path).asImageBitmap()
        val scan = Demo.scan("manga.png", "en")
        var result by mutableStateOf<ScanResult?>(null)
        show { TranslatedImage(image, result, OverlayMode.Translated, OverlayStyle(), Modifier.fillMaxSize()) }
        settle(3)
        compose.mainClock.autoAdvance = false
        result = scan
        // The patches decode and the scene is laid out on other threads, in real time.
        repeat(30) {
            step(16)
            Thread.sleep(60)
        }
        compose.waitForIdle()
        frames("wash", 8, 90)
    }

    @Test
    fun aHistoryCardCrumblesToDust() {
        var deleted = false
        show {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                DustSwipeToDelete(
                    onDelete = { deleted = true },
                    modifier = Modifier.testTag("card"),
                    background = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer)) },
                ) {
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(64.dp).background(MaterialTheme.colorScheme.primary))
                            Column {
                                Text("The moon is beautiful tonight", style = MaterialTheme.typography.bodyLarge)
                                Text("Japanese → English · 5 min ago", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
        settle(3)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("card").performTouchInput {
            down(centerRight - Offset(20f, 0f))
            for (i in 1..12) {
                moveBy(Offset(-40f, 0f))
                advanceEventTime(16)
            }
        }
        step(16)
        snap("motion-dust-pulled")
        compose.onNodeWithTag("card").performTouchInput { up() }
        // Capturing the card for the dust takes a turn of the main thread.
        repeat(3) { step(16); Thread.sleep(50) }
        frames("dust", 8, 120)
        compose.mainClock.autoAdvance = true
        settle(5)
        assertTrue("the card was not deleted", deleted)
    }

    @Test
    fun bracketsLockOnToACode() {
        var target by mutableStateOf<Rect?>(null)
        show {
            Box(Modifier.fillMaxSize().background(Color(0xFF202020))) {
                LockOnBrackets(target, Color(0xFFFFD54F), Modifier.fillMaxSize())
            }
        }
        settle(2)
        compose.mainClock.autoAdvance = false
        target = Rect(300f, 700f, 800f, 1200f)
        step(16)
        frames("lock", 6, 100)
        // The code moves; the brackets follow.
        target = Rect(380f, 820f, 860f, 1300f)
        frames("lock-move", 4, 80)
    }

    @Test
    fun aLoupeShowsTheCornerUnderTheFinger() {
        val image = BitmapFactory.decodeFile(Demo.image("manga.png").path).asImageBitmap()
        show { AreaEditorContent(image, Region(0.2f, 0.2f, 0.6f, 0.6f), byHand = false, onDismiss = {}, onChoose = {}) }
        settle(3)
        val editor = compose.onNodeWithContentDescription("Part to translate")
        val bounds = editor.fetchSemanticsNode().size
        editor.performTouchInput {
            // The frame's bottom right corner: at 80% of the picture, which is fitted into the editor.
            val scale = minOf(bounds.width.toFloat() / image.width, bounds.height.toFloat() / image.height)
            val shown = Offset(image.width * scale, image.height * scale)
            val origin = Offset((bounds.width - shown.x) / 2, (bounds.height - shown.y) / 2)
            down(origin + Offset(shown.x * 0.8f, shown.y * 0.8f))
            moveBy(Offset(-40f, -40f))
        }
        settle(5)
        snap("motion-loupe")
        editor.performTouchInput { up() }
    }

    @Test
    fun aTranslationIsDecodedAndTheCopyIconTicks() {
        var text by mutableStateOf("")
        var copied by mutableStateOf(false)
        show {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                ScrambleText(text, MaterialTheme.typography.headlineSmall)
                CopyIcon(copied, null)
            }
        }
        settle(2)
        compose.mainClock.autoAdvance = false
        text = "Луна сегодня прекрасна, не правда ли?"
        copied = true
        step(16)
        frames("scramble", 6, 80)
    }
}
