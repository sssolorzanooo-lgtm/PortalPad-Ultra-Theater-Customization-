package com.portalpad.app

import android.app.Application
import android.content.Intent
import com.portalpad.app.data.OverlayWidget
import com.portalpad.app.data.Placement
import com.portalpad.app.data.WidgetOverlayConfig
import com.portalpad.app.ui.preview.DesktopPreviewFocus
import com.portalpad.app.ui.preview.PreviewCursorState
import com.portalpad.app.ui.preview.resolvePreviewWidgets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PreviewModeAndDesktopCanvasTest {

    @Test
    fun previewCursorState_movesClampsClicksAndRecentersCleanly() {
        val state = PreviewCursorState()
        assertEquals(0.5f, state.x, 0.0001f)
        assertEquals(0.5f, state.y, 0.0001f)

        // Move right by half the virtual 1920px canvas -> x becomes ~1.0 clamped to 0.99f.
        state.moveByVirtualDelta(dx = 1200f, dy = -600f)
        assertEquals(0.99f, state.x, 0.0001f)
        assertEquals(0.01f, state.y, 0.0001f)

        // Left, right, double click advance pulse counter and update action feedback.
        state.triggerLeftClick()
        assertEquals(1, state.clickPulseId)
        assertEquals("Left", state.lastClickKind)
        assertTrue(state.feedbackMessage?.startsWith("Left click") == true)

        state.triggerRightClick()
        assertEquals(2, state.clickPulseId)
        assertEquals("Right", state.lastClickKind)
        assertTrue(state.feedbackMessage?.startsWith("Right click") == true)

        state.triggerDoubleClick("Double-tap test")
        assertEquals(3, state.clickPulseId)
        assertEquals("Double", state.lastClickKind)
        assertEquals("Double-tap test", state.feedbackMessage)

        // Scroll feedback
        state.triggerScroll(dx = 0f, dy = 48f)
        assertEquals("Scroll down", state.feedbackMessage)

        // Recenter returns cursor to (0.5, 0.5)
        state.recenter()
        assertEquals(0.5f, state.x, 0.0001f)
        assertEquals(0.5f, state.y, 0.0001f)
    }

    @Test
    fun resolvePreviewWidgets_honors1920x1080PlacementsSkipsHiddenAndAvoidsConflicts() {
        val wPlaced = OverlayWidget(
            id = "w1",
            provider = "com.example/.WidgetA",
            label = "Weather",
            appWidgetId = 101,
            col = 0,
            row = 0,
            spanW = 4,
            spanH = 2,
            placements = mapOf(
                "1920x1080" to Placement(col = 1, row = 1, spanW = 4, spanH = 2),
            ),
        )
        val wHidden = OverlayWidget(
            id = "w2",
            provider = "com.example/.WidgetB",
            label = "HiddenWidget",
            appWidgetId = 102,
            col = 0,
            row = 0,
            spanW = 2,
            spanH = 2,
            placements = mapOf(
                "1920x1080" to Placement(col = 0, row = 0, spanW = 2, spanH = 2, hidden = true),
            ),
        )
        val wNoFit = OverlayWidget(
            id = "w3",
            provider = "com.example/.WidgetC",
            label = "NoFitWidget",
            appWidgetId = 103,
            col = 0,
            row = 0,
            spanW = 2,
            spanH = 2,
            placements = mapOf(
                "1920x1080" to Placement(col = Placement.NO_FIT, row = 0, spanW = 2, spanH = 2),
            ),
        )
        // Unplaced at 1920x1080 with overlapping seed (1,1) should shift to free cell cleanly.
        val wSeedOverlap = OverlayWidget(
            id = "w4",
            provider = "com.example/.WidgetD",
            label = "Calendar",
            appWidgetId = 104,
            col = 1,
            row = 1,
            spanW = 3,
            spanH = 2,
        )

        val resolved = resolvePreviewWidgets(
            config = WidgetOverlayConfig(widgets = listOf(wPlaced, wHidden, wNoFit, wSeedOverlap)),
            resKey = "1920x1080",
            cols = 18,
            rows = 9,
        )

        assertEquals(2, resolved.size)
        val first = resolved[0]
        val second = resolved[1]
        assertEquals("Weather", first.widget.label)
        assertEquals(1, first.col)
        assertEquals(1, first.row)

        assertEquals("Calendar", second.widget.label)
        val overlaps = first.col < second.col + second.spanW &&
            first.col + first.spanW > second.col &&
            first.row < second.row + second.spanH &&
            first.row + first.spanH > second.row
        assertTrue("Expected resolved widgets not to overlap", !overlaps)
    }

    @Test
    fun trackpadActivityPreviewExtra_andDesktopPreviewFocusValuesExist() {
        val intent = Intent().putExtra(TrackpadActivity.EXTRA_PREVIEW_MODE, true)
        assertTrue(intent.getBooleanExtra(TrackpadActivity.EXTRA_PREVIEW_MODE, false))
        assertEquals(5, DesktopPreviewFocus.entries.size)
    }
}
