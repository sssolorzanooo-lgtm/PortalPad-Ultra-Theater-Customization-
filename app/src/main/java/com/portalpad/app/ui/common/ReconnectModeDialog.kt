package com.portalpad.app.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.portalpad.app.PortalPadApp
import com.portalpad.app.R
import com.portalpad.app.ui.theme.PhoneOnSurface
import com.portalpad.app.ui.theme.PhoneOnSurfaceMuted
import com.portalpad.app.ui.theme.PhonePrimaryBright
import com.portalpad.app.ui.theme.PhonePrimaryDim
import com.portalpad.app.ui.theme.PhoneSurface
import com.portalpad.app.ui.theme.PhoneSurfaceVariant
import com.portalpad.app.ui.theme.PhoneTeal

@Composable
fun ReconnectModeDialog(
    state: PortalPadApp.ReconnectPromptState,
    onChooseInputOnly: () -> Unit,
    onChoosePortalPad: () -> Unit,
) {
    val progress = (state.remainingSeconds.toFloat() / state.totalSeconds.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    AlertDialog(
        modifier = Modifier
            .testTag("phone_reconnect_mode_dialog")
            .border(1.dp, PhonePrimaryDim, RoundedCornerShape(28.dp)),
        onDismissRequest = {},
        containerColor = PhoneSurface,
        titleContentColor = PhoneOnSurface,
        textContentColor = PhoneOnSurfaceMuted,
        title = {
            Text(
                text = stringResource(R.string.reconnect_mode_title),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.reconnect_mode_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PhoneOnSurfaceMuted,
                )

                ReconnectChoiceCard(
                    title = stringResource(R.string.reconnect_mode_input_only),
                    description = stringResource(R.string.reconnect_mode_input_only_desc),
                    icon = Icons.Rounded.TouchApp,
                    accent = PhoneTeal,
                    testTag = "phone_reconnect_input_only_button",
                    onClick = onChooseInputOnly,
                )

                ReconnectChoiceCard(
                    title = stringResource(R.string.reconnect_mode_portalpad),
                    description = stringResource(R.string.reconnect_mode_portalpad_desc),
                    icon = Icons.Rounded.DesktopWindows,
                    accent = PhonePrimaryBright,
                    testTag = "phone_reconnect_portalpad_button",
                    onClick = onChoosePortalPad,
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp)),
                        color = PhonePrimaryBright,
                        trackColor = PhoneSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.reconnect_mode_countdown, state.remainingSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = PhoneOnSurfaceMuted,
                    )
                }
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun ReconnectChoiceCard(
    title: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = PhoneOnSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = description,
                    color = PhoneOnSurfaceMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
