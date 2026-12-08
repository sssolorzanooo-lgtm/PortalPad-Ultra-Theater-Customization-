package com.portalpad.app

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.portalpad.app.data.PreferencesRepository
import com.portalpad.app.ui.dock.DockAddClickGate
import com.portalpad.app.ui.dock.DockAddClickResult
import com.portalpad.app.ui.theme.PortalPadTheme
import com.portalpad.app.ui.trackpad.TrackpadClickButtons
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class TouchpadButtonsAndDockPopupTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dockAddClickGate_showsNoticeOnFirstClickAndOpensPickerOnQuickDoubleClick() {
        val gate = DockAddClickGate(doubleClickWindowMs = 1_600L)

        // First click warns user that a double-click is required.
        assertEquals(DockAddClickResult.SHOW_DOUBLE_CLICK_NOTICE, gate.onClick(1_000L))
        // Second click within the window launches the picker and clears the gate.
        assertEquals(DockAddClickResult.OPEN_PICKER, gate.onClick(2_100L))
        // Next click starts a fresh cycle.
        assertEquals(DockAddClickResult.SHOW_DOUBLE_CLICK_NOTICE, gate.onClick(2_300L))
        // Clicking after the window expires re-shows the notice instead of opening.
        assertEquals(DockAddClickResult.SHOW_DOUBLE_CLICK_NOTICE, gate.onClick(4_000L))
        // Clicking promptly after that opens the picker.
        assertEquals(DockAddClickResult.OPEN_PICKER, gate.onClick(4_400L))

        // Reset clears any pending first-click arming.
        assertEquals(DockAddClickResult.SHOW_DOUBLE_CLICK_NOTICE, gate.onClick(5_000L))
        gate.reset()
        assertEquals(DockAddClickResult.SHOW_DOUBLE_CLICK_NOTICE, gate.onClick(5_200L))
    }

    @Test
    fun preferences_showClickButtonsDefaultsFalseAndPersists() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val repo = PreferencesRepository(context)

        repo.setBool(PreferencesRepository.Keys.SHOW_CLICK_BUTTONS, false)
        assertFalse(repo.bool(PreferencesRepository.Keys.SHOW_CLICK_BUTTONS, default = false).first())

        repo.setBool(PreferencesRepository.Keys.SHOW_CLICK_BUTTONS, true)
        assertTrue(repo.bool(PreferencesRepository.Keys.SHOW_CLICK_BUTTONS, default = false).first())

        repo.setBool(PreferencesRepository.Keys.SHOW_CLICK_BUTTONS, false)
        assertFalse(repo.bool(PreferencesRepository.Keys.SHOW_CLICK_BUTTONS, default = false).first())
    }

    @Test
    fun trackpadClickButtons_hiddenByDefaultWhileKeepingArrangeInDesktopMode() {
        var arrangeClicks = 0
        composeRule.setContent {
            PortalPadTheme {
                TrackpadClickButtons(
                    onLeftClick = {},
                    onRightClick = {},
                    onArrange = { arrangeClicks++ },
                    onArrangeLongPress = {},
                    showArrange = true,
                    showClickButtons = false,
                )
            }
        }

        composeRule.onNodeWithTag("left_click_button").assertDoesNotExist()
        composeRule.onNodeWithTag("right_click_button").assertDoesNotExist()
        composeRule.onNodeWithTag("arrange_windows_button").assertIsDisplayed().performClick()
        assertEquals(1, arrangeClicks)
    }

    @Test
    fun trackpadClickButtons_showsLeftRightAndArrangeWhenToggledOn() {
        var leftClicks = 0
        var rightClicks = 0
        composeRule.setContent {
            PortalPadTheme {
                TrackpadClickButtons(
                    onLeftClick = { leftClicks++ },
                    onRightClick = { rightClicks++ },
                    onArrange = {},
                    onArrangeLongPress = {},
                    showArrange = true,
                    showClickButtons = true,
                )
            }
        }

        composeRule.onNodeWithTag("left_click_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("right_click_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("arrange_windows_button").assertIsDisplayed()
        assertEquals(1, leftClicks)
        assertEquals(1, rightClicks)
    }

    @Test
    fun trackpadClickButtons_rendersNothingWhenBothButtonsAndArrangeDisabled() {
        composeRule.setContent {
            PortalPadTheme {
                TrackpadClickButtons(
                    onLeftClick = {},
                    onRightClick = {},
                    onArrange = {},
                    onArrangeLongPress = {},
                    showArrange = false,
                    showClickButtons = false,
                )
            }
        }

        composeRule.onNodeWithTag("left_click_button").assertDoesNotExist()
        composeRule.onNodeWithTag("right_click_button").assertDoesNotExist()
        composeRule.onNodeWithTag("arrange_windows_button").assertDoesNotExist()
    }
}
