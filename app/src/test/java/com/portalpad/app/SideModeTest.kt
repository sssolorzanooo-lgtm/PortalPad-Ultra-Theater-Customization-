package com.portalpad.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.portalpad.app.data.PreferencesRepository
import com.portalpad.app.data.SideCorner
import com.portalpad.app.data.SideInterface
import com.portalpad.app.data.SideModeConfig
import com.portalpad.app.data.SideModeInterface
import com.portalpad.app.ui.theme.PortalPadTheme
import com.portalpad.app.ui.trackpad.SideModeQuickButton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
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
class SideModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sideModeConfig_allInterfaceHelpersShareSizeAcrossAllPositionsAndPreserveOnDisable() {
        val initial = SideModeConfig(
            airMouse = SideModeInterface(enabled = false, corner = SideCorner.TL, sizeTL = 55),
            trackpad = SideModeInterface(enabled = false, corner = SideCorner.BR, sizeBR = 75),
            remote = SideModeInterface(enabled = false, corner = SideCorner.BL, sizeBL = 80),
        )

        val dockedTC = initial.withAllCorner(SideCorner.TC)
        assertTrue(dockedTC.anyEnabled())
        assertEquals(SideCorner.TC, dockedTC.airMouse.corner)
        assertEquals(SideCorner.TC, dockedTC.trackpad.corner)
        assertEquals(SideCorner.TC, dockedTC.remote.corner)
        assertTrue(dockedTC.airMouse.enabled)
        assertTrue(dockedTC.trackpad.enabled)
        assertTrue(dockedTC.remote.enabled)
        // Switching position keeps each interface's previous active size
        assertEquals(55, dockedTC.airMouse.sizeFor(SideCorner.TC))
        assertEquals(75, dockedTC.trackpad.sizeFor(SideCorner.TC))
        assertEquals(80, dockedTC.remote.sizeFor(SideCorner.TC))

        // Resizing shares the same size across all five positions (TL, TC, TR, BL, BR)
        val resized = dockedTC.withAllSize(SideCorner.TC, 72)
        SideCorner.entries.forEach { pos ->
            assertEquals(72, resized.airMouse.sizeFor(pos))
            assertEquals(72, resized.trackpad.sizeFor(pos))
            assertEquals(72, resized.remote.sizeFor(pos))
        }

        // Switching to another corner preserves the shared 72% size
        val switchedToTR = resized.withAllCorner(SideCorner.TR)
        assertEquals(72, switchedToTR.airMouse.sizeFor(SideCorner.TR))
        assertEquals(72, switchedToTR.trackpad.sizeFor(SideCorner.TR))
        assertEquals(72, switchedToTR.remote.sizeFor(SideCorner.TR))

        val disabled = switchedToTR.withAllDisabled()
        assertFalse(disabled.anyEnabled())
        assertFalse(disabled.airMouse.enabled)
        assertFalse(disabled.trackpad.enabled)
        assertFalse(disabled.remote.enabled)
        // Preserves position & shared size across all three interfaces
        assertEquals(SideCorner.TR, disabled.airMouse.corner)
        assertEquals(72, disabled.airMouse.sizeFor(SideCorner.TC))
        assertEquals(72, disabled.trackpad.sizeFor(SideCorner.BR))
        assertEquals(72, disabled.remote.sizeFor(SideCorner.TR))
    }

    @Test
    fun sideModeInterface_computeScreenTransform_positionsTopCenterAndCorners() {
        val tc = SideModeInterface(enabled = true, corner = SideCorner.TC).withSize(SideCorner.TC, 60)
        val (sTc, oxTc, oyTc) = tc.computeScreenTransform()
        assertEquals(0.60f, sTc, 0.0001f)
        assertEquals(0.0f, oxTc, 0.0001f)
        assertEquals(0.40f, oyTc, 0.0001f)

        val tl = SideModeInterface(enabled = true, corner = SideCorner.TL).withSize(SideCorner.TL, 60)
        val (_, oxTl, oyTl) = tl.computeScreenTransform()
        assertEquals(-0.40f, oxTl, 0.0001f)
        assertEquals(0.40f, oyTl, 0.0001f)

        val br = SideModeInterface(enabled = true, corner = SideCorner.BR).withSize(SideCorner.BR, 60)
        val (_, oxBr, oyBr) = br.computeScreenTransform()
        assertEquals(0.40f, oxBr, 0.0001f)
        assertEquals(-0.40f, oyBr, 0.0001f)
    }

    @Test
    fun sideModeConfig_decodesLegacyJsonWithoutSizeTc() {
        val legacyJson = """{"airMouse":{"enabled":true,"corner":"BR","sizeTL":60,"sizeTR":60,"sizeBL":60,"sizeBR":74}}"""
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val decoded = json.decodeFromString<SideModeConfig>(legacyJson)
        assertTrue(decoded.airMouse.enabled)
        assertEquals(SideCorner.BR, decoded.airMouse.corner)
        assertEquals(74, decoded.airMouse.sizeFor(SideCorner.BR))
        assertEquals(60, decoded.airMouse.sizeTC)
        // Switching to TC propagates the active 74% size
        val switched = decoded.airMouse.withCorner(SideCorner.TC)
        assertEquals(74, switched.sizeFor(SideCorner.TC))
    }

    @Test
    fun preferencesRepository_resetSideModeEnabledForAllInterfaces_disablesAllThreeAndKeepsSavedSizes() =
        runBlocking {
            val context: Context = ApplicationProvider.getApplicationContext()
            val prefs = PreferencesRepository(context)
            prefs.clearAllForFactoryReset()

            val active = SideModeConfig()
                .withAllCorner(SideCorner.TC)
                .withAllSize(SideCorner.TC, 68)
            prefs.setSideModeConfig(active)
            assertTrue(prefs.sideModeConfig.first().anyEnabled())

            prefs.resetSideModeEnabledForAllInterfaces()

            val afterReset = prefs.sideModeConfig.first()
            assertFalse(afterReset.anyEnabled())
            assertFalse(afterReset.airMouse.enabled)
            assertFalse(afterReset.trackpad.enabled)
            assertFalse(afterReset.remote.enabled)
            assertEquals(SideCorner.TC, afterReset.airMouse.corner)
            assertEquals(SideCorner.TC, afterReset.trackpad.corner)
            assertEquals(SideCorner.TC, afterReset.remote.corner)
            assertEquals(68, afterReset.airMouse.sizeFor(SideCorner.TC))
            assertEquals(68, afterReset.trackpad.sizeFor(SideCorner.TC))
            assertEquals(68, afterReset.remote.sizeFor(SideCorner.TC))
        }

    @Test
    fun sideModeQuickButton_displaysAllOptionsIncludingTopCenterAndSwitchesOffAndSize() {
        var config by mutableStateOf(SideModeConfig().withAllSize(SideCorner.BR, 64, enable = false))
        var expanded by mutableStateOf(false)

        composeRule.setContent {
            PortalPadTheme {
                SideModeQuickButton(
                    config = config,
                    activeInterface = SideInterface.TRACKPAD,
                    expanded = expanded,
                    onToggleMenu = { expanded = !expanded },
                    onDismissMenu = { expanded = false },
                    onSelectOff = {
                        config = config.withAllDisabled()
                        expanded = false
                    },
                    onSelectCorner = { corner ->
                        config = config.withAllCorner(corner)
                    },
                    onChangeSize = { corner, pct ->
                        config = config.withAllSize(corner, pct, enable = true)
                    },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("side_mode_quick_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Quick menu reveals Off (Regular fullscreen), all 5 dock positions, and size slider
        composeRule.onNodeWithTag("side_mode_quick_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("side_mode_off_option").assertIsDisplayed()
        composeRule.onNodeWithTag("side_mode_corner_tl").assertIsDisplayed()
        composeRule.onNodeWithTag("side_mode_corner_tc").assertIsDisplayed()
        composeRule.onNodeWithTag("side_mode_corner_tr").assertIsDisplayed()
        composeRule.onNodeWithTag("side_mode_corner_bl").assertIsDisplayed()
        composeRule.onNodeWithTag("side_mode_corner_br").assertIsDisplayed()
        composeRule.onNodeWithTag("side_mode_size_slider").assertIsDisplayed()

        // Select Top Center -> enables TC across all three interfaces and keeps shared 64% size
        composeRule.onNodeWithTag("side_mode_corner_tc").performClick()
        composeRule.waitForIdle()
        assertTrue(config.airMouse.enabled)
        assertTrue(config.trackpad.enabled)
        assertTrue(config.remote.enabled)
        assertEquals(SideCorner.TC, config.airMouse.corner)
        assertEquals(SideCorner.TC, config.trackpad.corner)
        assertEquals(SideCorner.TC, config.remote.corner)
        assertEquals(64, config.trackpad.sizeFor(SideCorner.TC))
        val tcBadges = composeRule.onAllNodesWithText("TC 64%")
        tcBadges.assertCountEquals(2)
        tcBadges[0].assertIsDisplayed()
        tcBadges[1].assertIsDisplayed()

        // Select Off (Regular fullscreen) -> disables all three interfaces and closes menu
        composeRule.onNodeWithTag("side_mode_off_option").performClick()
        composeRule.waitForIdle()
        assertFalse(config.anyEnabled())
        assertFalse(expanded)
    }
}

