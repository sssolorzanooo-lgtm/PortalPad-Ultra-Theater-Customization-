package com.portalpad.app.presentation

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.portalpad.app.PortalPadApp
import com.portalpad.app.R
import com.portalpad.app.ui.theme.AbOnSurface
import com.portalpad.app.ui.theme.AbOnSurfaceMuted
import com.portalpad.app.ui.theme.AbPrimaryDim
import com.portalpad.app.ui.theme.AbSurface
import com.portalpad.app.ui.theme.AbSurfaceVariant
import com.portalpad.app.ui.theme.PhonePrimaryBright
import com.portalpad.app.ui.theme.PhoneTeal
import com.portalpad.app.ui.theme.PortalPadTheme

object ReconnectModeOverlay {
    private const val TAG = "ReconnectModeOverlay"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeSession: OverlaySession? = null

    fun show(serviceContext: Context, display: Display) {
        val appCtx = serviceContext.applicationContext
        val action = { showOnMain(appCtx, display) }
        if (Looper.myLooper() == Looper.getMainLooper()) action() else mainHandler.post(action)
    }

    fun dismiss() {
        val action = {
            activeSession?.dismissNow()
            activeSession = null
        }
        if (Looper.myLooper() == Looper.getMainLooper()) action() else mainHandler.post(action)
    }

    private fun showOnMain(serviceContext: Context, display: Display) {
        if (activeSession?.displayId == display.displayId && activeSession?.attached == true) {
            return
        }
        activeSession?.dismissNow()
        activeSession = null

        val primaryAttempt = OverlaySession(serviceContext, display, force2038 = false)
        if (primaryAttempt.attach()) {
            activeSession = primaryAttempt
            return
        }
        primaryAttempt.dismissNow()

        val fallbackAttempt = OverlaySession(serviceContext, display, force2038 = true)
        if (fallbackAttempt.attach()) {
            activeSession = fallbackAttempt
            return
        }
        fallbackAttempt.dismissNow()
        Log.w(TAG, "Unable to attach ReconnectModeOverlay on display=${display.displayId}")
    }

    private class OverlaySession(
        serviceContext: Context,
        display: Display,
        force2038: Boolean,
    ) : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        val displayId: Int = display.displayId
        private val overlayHost = OverlayHost.forDisplay(display, serviceContext, force2038 = force2038)
        private val lifecycleRegistry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = lifecycleRegistry
        private val savedStateController = SavedStateRegistryController.create(this)
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
        private val _viewModelStore = ViewModelStore()
        override val viewModelStore: ViewModelStore get() = _viewModelStore

        private var composeView: ComposeView? = null
        var attached: Boolean = false
            private set

        fun attach(): Boolean {
            return try {
                savedStateController.performRestore(null)
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
                val cv = ComposeView(overlayHost.context).apply {
                    setViewTreeLifecycleOwner(this@OverlaySession)
                    setViewTreeSavedStateRegistryOwner(this@OverlaySession)
                    setViewTreeViewModelStoreOwner(this@OverlaySession)
                    setContent {
                        PortalPadTheme(phoneTheme = false) {
                            val prompt by PortalPadApp.instance.reconnectModePrompt.collectAsState()
                            prompt?.let { state ->
                                ReconnectOverlayCard(
                                    state = state,
                                    onChooseInputOnly = {
                                        PortalPadApp.instance.resolveReconnectPrompt(useInputOnly = true)
                                    },
                                    onChoosePortalPad = {
                                        PortalPadApp.instance.resolveReconnectPrompt(useInputOnly = false)
                                    },
                                )
                            }
                        }
                    }
                }
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    overlayHost.windowType,
                    WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.CENTER
                    dimAmount = 0.55f
                    title = "PortalPad-ReconnectMode"
                }
                overlayHost.windowManager.addView(cv, params)
                composeView = cv
                attached = true
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
                true
            } catch (t: Throwable) {
                Log.w(TAG, "attach failed on display=$displayId type=${overlayHost.windowType}", t)
                false
            }
        }

        fun dismissNow() {
            if (attached) {
                runCatching {
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                }
            }
            composeView?.let { v ->
                runCatching { overlayHost.windowManager.removeViewImmediate(v) }
            }
            composeView = null
            attached = false
            runCatching { _viewModelStore.clear() }
        }
    }
}

@Composable
private fun ReconnectOverlayCard(
    state: PortalPadApp.ReconnectPromptState,
    onChooseInputOnly: () -> Unit,
    onChoosePortalPad: () -> Unit,
) {
    val progress = (state.remainingSeconds.toFloat() / state.totalSeconds.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(28.dp),
            color = AbSurface,
            border = BorderStroke(1.5.dp, AbPrimaryDim),
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.reconnect_mode_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = AbOnSurface,
                    )
                    Text(
                        text = stringResource(R.string.reconnect_mode_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AbOnSurfaceMuted,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OverlayReconnectChoiceButton(
                        title = stringResource(R.string.reconnect_mode_input_only),
                        description = stringResource(R.string.reconnect_mode_input_only_desc),
                        icon = Icons.Rounded.TouchApp,
                        accent = PhoneTeal,
                        testTag = "external_reconnect_input_only_button",
                        onClick = onChooseInputOnly,
                        modifier = Modifier.weight(1f),
                    )
                    OverlayReconnectChoiceButton(
                        title = stringResource(R.string.reconnect_mode_portalpad),
                        description = stringResource(R.string.reconnect_mode_portalpad_desc),
                        icon = Icons.Rounded.DesktopWindows,
                        accent = PhonePrimaryBright,
                        testTag = "external_reconnect_portalpad_button",
                        onClick = onChoosePortalPad,
                        modifier = Modifier.weight(1f),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp)),
                        color = PhonePrimaryBright,
                        trackColor = AbSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.reconnect_mode_countdown, state.remainingSeconds),
                        style = MaterialTheme.typography.labelLarge,
                        color = AbOnSurfaceMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayReconnectChoiceButton(
    title: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AbOnSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = AbOnSurfaceMuted,
                )
            }
        }
    }
}
