package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SosAlertEntity
import com.example.ui.components.MeshAppHeader
import com.example.ui.components.MeshBottomNavigationBar
import com.example.ui.components.MeshBottomTab
import com.example.ui.theme.MeshTextTokens
import com.example.ui.theme.MeshTheme
import kotlinx.coroutines.delay

@Composable
fun EmergencySosScreen(
    alerts: List<SosAlertEntity>,
    peerCount: Int,
    unreadCount: Int,
    batteryPercent: Int?,
    sosStatusMessage: String?,
    onBroadcastSos: (String) -> Unit,
    onResolveAlert: (SosAlertEntity) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (MeshBottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    val haptics = LocalHapticFeedback.current
    var statusNote by remember { mutableStateOf("") }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isHolding) {
        if (!isHolding) {
            holdProgress = 0f
            return@LaunchedEffect
        }
        val totalMs = 1500
        val stepMs = 30
        var elapsed = 0
        while (isHolding && elapsed < totalMs) {
            delay(stepMs.toLong())
            elapsed += stepMs
            holdProgress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        }
        if (isHolding && holdProgress >= 1f) {
            isHolding = false
            holdProgress = 0f
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            showConfirmDialog = true
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            MeshAppHeader(
                peerCount = peerCount,
                onBrandClick = onOpenProfile,
                onOpenSettings = onOpenSettings
            )
        },
        bottomBar = {
            MeshBottomNavigationBar(
                currentTab = MeshBottomTab.SOS,
                unreadCount = unreadCount,
                onSelectTab = onSelectTab
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.sos_title),
                            style = MeshTextTokens.HeadlineLg,
                            color = colors.onBackground
                        )
                        Text(
                            text = stringResource(R.string.sos_description),
                            style = MeshTextTokens.BodyMd,
                            color = colors.inkSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PRIORITY FLOOD · 0MS JITTER",
                                    style = MeshTextTokens.MetaSm,
                                    color = colors.inkSecondary
                                )
                                Text(
                                    text = "$peerCount NODES · TTL 10",
                                    style = MeshTextTokens.MetaSm,
                                    color = colors.ink
                                )
                            }
                            HorizontalDivider(thickness = 1.dp, color = colors.border)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.sos_note_label),
                                style = MeshTextTokens.LabelMd,
                                color = colors.onBackground
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.background)
                                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                if (statusNote.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.sos_note_hint),
                                        style = MeshTextTokens.BodyMd,
                                        color = colors.inkSecondary
                                    )
                                }
                                BasicTextField(
                                    value = statusNote,
                                    onValueChange = { statusNote = it },
                                    singleLine = true,
                                    textStyle = MeshTextTokens.BodyMd.copy(color = colors.onBackground),
                                    cursorBrush = SolidColor(colors.ink),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sos_note_input")
                                )
                            }
                            val captionText = buildString {
                                append(stringResource(R.string.sos_note_caption))
                                if (batteryPercent != null) {
                                    append(" · BAT $batteryPercent%")
                                }
                            }
                            Text(
                                text = captionText,
                                style = MeshTextTokens.MetaSm,
                                color = colors.inkSecondary
                            )
                        }

                        if (sosStatusMessage != null) {
                            Text(
                                text = sosStatusMessage,
                                style = MeshTextTokens.BodyMd,
                                color = colors.accent
                            )
                        }

                        // Press-and-hold 1.5s arming bar (also supports tap-to-confirm for accessibility)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.background)
                                .border(BorderStroke(1.5.dp, colors.accent), RoundedCornerShape(6.dp))
                                .semantics { role = Role.Button }
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            isHolding = true
                                            tryAwaitRelease()
                                            isHolding = false
                                        },
                                        onTap = { showConfirmDialog = true }
                                    )
                                }
                                .testTag("broadcast_sos_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (holdProgress > 0f) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .fillMaxWidth(holdProgress)
                                        .fillMaxHeight()
                                        .background(colors.accent.copy(alpha = 0.24f))
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                )
                                Text(
                                    text = if (isHolding) {
                                        "ARMING SOS… ${(holdProgress * 100).toInt()}%"
                                    } else {
                                        stringResource(R.string.btn_broadcast_sos)
                                    },
                                    style = MeshTextTokens.LabelMd,
                                    color = colors.ink
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sos_recent_title),
                            style = MeshTextTokens.HeadlineSm,
                            color = colors.onBackground
                        )
                        Text(
                            text = stringResource(R.string.sos_last_24h),
                            style = MeshTextTokens.MetaSm,
                            color = colors.inkSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                }

                items(alerts, key = { it.id }) { alert ->
                    SosAlertRow(
                        alert = alert,
                        onResolve = { onResolveAlert(alert) }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = colors.surface,
            titleContentColor = colors.onSurface,
            textContentColor = colors.inkSecondary,
            title = {
                Text(
                    text = "Confirm SOS broadcast",
                    style = MeshTextTokens.HeadlineMd,
                    color = colors.onSurface
                )
            },
            text = {
                Text(
                    text = "This will sign and flood an unencrypted emergency beacon across $peerCount nearby nodes up to 10 hops away with zero relay delay.",
                    style = MeshTextTokens.BodyMd
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onBroadcastSos(statusNote)
                        statusNote = ""
                        showConfirmDialog = false
                    },
                    modifier = Modifier.testTag("confirm_sos_button")
                ) {
                    Text(
                        text = "Broadcast now",
                        style = MeshTextTokens.LabelMd,
                        color = colors.accent
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text(
                        text = "Cancel",
                        style = MeshTextTokens.LabelMd,
                        color = colors.inkSecondary
                    )
                }
            }
        )
    }
}

@Composable
private fun SosAlertRow(
    alert: SosAlertEntity,
    onResolve: () -> Unit
) {
    val colors = MeshTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = alert.title,
                style = MeshTextTokens.BodyMedium,
                color = if (alert.isOwnBroadcast && !alert.isResolved) colors.accent else colors.onBackground,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            Text(
                text = alert.timeLabel,
                style = MeshTextTokens.MetaSm,
                color = colors.inkSecondary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = alert.metaLine,
                style = MeshTextTokens.MetaSm,
                color = colors.inkSecondary,
                modifier = Modifier.weight(1f)
            )
            if (alert.isOwnBroadcast && !alert.isResolved) {
                Text(
                    text = stringResource(R.string.btn_resolve_sos),
                    style = MeshTextTokens.LabelMd,
                    color = colors.connected,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onResolve)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("resolve_sos_${alert.id}")
                )
            }
        }
    }
}
