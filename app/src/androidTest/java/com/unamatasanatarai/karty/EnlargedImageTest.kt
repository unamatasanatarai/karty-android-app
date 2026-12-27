package com.unamatasanatarai.karty

import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Pinch zooms the enlarged image without closing it; a tap closes it. */
@RunWith(AndroidJUnit4::class)
class EnlargedImageTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var closed = 0

    // On-screen width of the image including the zoom transform. Unmerged tree, because
    // the clickable parent merges the image into itself; corner maths, because
    // boundsInRoot is clipped to the screen.
    private fun imageWidth(): Float {
        val c = composeRule.onNodeWithContentDescription("Enlarged image", useUnmergedTree = true)
            .fetchSemanticsNode().layoutInfo.coordinates
        return c.localToRoot(Offset(c.size.width.toFloat(), 0f)).x - c.localToRoot(Offset.Zero).x
    }

    @Before
    fun showImage() {
        val pkg = InstrumentationRegistry.getInstrumentation().targetContext.packageName
        val uri = Uri.parse("android.resource://$pkg/${R.drawable.ic_folder}")
        composeRule.setContent { EnlargedImage(uri, onClose = { closed++ }) }
    }

    @Test
    fun pinchZoomsWithoutClosing() {
        val before = imageWidth()
        composeRule.onRoot().performTouchInput {
            pinch(
                start0 = center - Offset(50f, 0f), end0 = center - Offset(300f, 0f),
                start1 = center + Offset(50f, 0f), end1 = center + Offset(300f, 0f),
            )
        }
        composeRule.waitForIdle()
        val after = imageWidth()
        assertTrue("image should grow after pinch ($before -> $after)", after > before * 1.5f)
        assertEquals("pinch must not close the view", 0, closed)
    }

    @Test
    fun tapCloses() {
        composeRule.onRoot().performTouchInput { click(Offset(20f, 20f)) }
        composeRule.waitForIdle()
        assertEquals(1, closed)
    }
}
