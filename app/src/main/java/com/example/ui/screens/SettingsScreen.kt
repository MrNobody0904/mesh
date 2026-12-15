package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LocalProfileEntity
import com.example.data.local.MeshSettingsEntity
import com.example.ui.components.MeshBackIconButton
import com.example.ui.components.QrIdentityAndVerifySheet
import com.example.ui.theme.MeshTextTokens
import com.example.ui.theme.MeshTheme

@Composable
fun SettingsScreen(
    profile: LocalProfileEntity?,
    localFingerprint: String,
    settings: MeshSettingsEntity,
    outboxCount: Int,
    seenCacheCount: Int,
    attachmentBytes: Long,
    onBack: () -> Unit,
    onEditIdentity: () -> Unit,
    onBuildQrPayload: (onReady: (String) -> Unit) -> Unit,
    onVerifyPeerQr: (String, (Result<String>) -> Unit) -> Unit,
    onThemeChange: (String) -> Unit,
    onRelayToggle: (Boolean) -> Unit,
    onBatteryModeChange: (String) -> Unit,
    onClearRelayCache: () -> Unit,
    onPanicWipe: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val colors = MeshTheme.colors
    var qrPayloadToShow by remember { mutableStateOf<String?>(null) }
    var showPanicDialog by remember { mutableStateOf(false) }
    var cacheClearedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MeshBackIconButton(
                        contentDescription = "Back",
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    )
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MeshTextTokens.HeadlineSm,
                        color = colors.onBackground
                    )
                }
                Text(
                    text = "KEYSTORE · E2EE",
                    style = MeshTextTokens.MetaSm,
                    color = colors.connected
                )
            }
            HorizontalDivider(thickness = 1.dp, color = colors.border)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Identity & Keystore Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "IDENTITY & HARDWARE KEYSTORE",
                    style = MeshTextTokens.MetaSm,
                    color = colors.inkSecondary
                )
                Text(
                    text = profile?.displayName ?: "Mesh Node",
                    style = MeshTextTokens.HeadlineMd,
                    color = colors.onSurface
                )
                Text(
                    text = "FP: $localFingerprint",
                    style = MeshTextTokens.MetaMd,
                    color = colors.ink
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onEditIdentity,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = "Edit Name",
                            style = MeshTextTokens.LabelMd,
                            color = colors.onSurface
                        )
                    }
                    Button(
                        onClick = { onBuildQrPayload { qrPayloadToShow = it } },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_qr_button"),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ink,
                            contentColor = colors.surface
                        )
                    ) {
                        Text(
                            text = "QR & Verify",
                            style = MeshTextTokens.LabelMd
                        )
                    }
                }
            }

            // Theme Selection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "APPEARANCE",
                    style = MeshTextTokens.MetaSm,
                    color = colors.inkSecondary
                )
                SegmentedOptionRow(
                    options = listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark"),
                    selected = settings.themeMode,
                    onSelect = onThemeChange
                )
            }

            // Radio & Relay Configuration
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "MESH RADIO & RELAY",
                    style = MeshTextTokens.MetaSm,
                    color = colors.inkSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Relay messages for peers",
                            style = MeshTextTokens.BodyMedium,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Carry encrypted store-and-forward frames for out-of-range devices.",
                            style = MeshTextTokens.BodyMd,
                            color = colors.inkSecondary
                        )
                    }
                    Switch(
                        checked = settings.relayEnabled,
                        onCheckedChange = onRelayToggle
                    )
                }

                Text(
                    text = "BATTERY DUTY CYCLE",
                    style = MeshTextTokens.MetaSm,
                    color = colors.inkSecondary
                )
                SegmentedOptionRow(
                    options = listOf(
                        "AGGRESSIVE" to "Aggressive",
                        "BALANCED" to "Balanced",
                        "LOW_POWER" to "Low Power"
                    ),
                    selected = settings.batteryMode,
                    onSelect = onBatteryModeChange
                )
            }

            // Storage & Cache Management
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "STORAGE & CACHE LIFECYCLE",
                    style = MeshTextTokens.MetaSm,
                    color = colors.inkSecondary
                )
                Text(
                    text = "Outbox: $outboxCount pkts · Dedup LRU: $seenCacheCount IDs · Files: ${attachmentBytes / 1024} KB",
                    style = MeshTextTokens.MetaMd,
                    color = colors.onSurface
                )
                if (cacheClearedBanner) {
                    Text(
                        text = "Cleared relay outbox and deduplication cache.",
                        style = MeshTextTokens.BodyMd,
                        color = colors.connected
                    )
                }
                OutlinedButton(
                    onClick = {
                        onClearRelayCache()
                        cacheClearedBanner = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("clear_relay_cache_button"),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Text(
                        text = "Clear Relay Outbox & Seen Cache",
                        style = MeshTextTokens.LabelMd,
                        color = colors.onSurface
                    )
                }
            }

            // Panic Wipe
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.accent, RoundedCornerShape(6.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "PANIC WIPE",
                    style = MeshTextTokens.MetaSm,
                    color = colors.accent
                )
                Text(
                    text = "Permanently destroys Android Keystore keys, contacts, group keys, and message history.",
                    style = MeshTextTokens.BodyMd,
                    color = colors.inkSecondary
                )
                Button(
                    onClick = { showPanicDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("panic_wipe_button"),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.surface
                    )
                ) {
                    Text(
                        text = "Erase All Keys & Messages",
                        style = MeshTextTokens.LabelMd
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (qrPayloadToShow != null) {
        QrIdentityAndVerifySheet(
            displayName = profile?.displayName ?: "Mesh Node",
            fingerprint = localFingerprint,
            qrPayload = qrPayloadToShow!!,
            onVerifyPeerQr = onVerifyPeerQr,
            onDismiss = { qrPayloadToShow = null }
        )
    }

    if (showPanicDialog) {
        PanicWipeConfirmationDialog(
            onConfirm = {
                showPanicDialog = false
                onPanicWipe()
            },
            onDismiss = { showPanicDialog = false }
        )
    }
}

@Composable
private fun SegmentedOptionRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val colors = MeshTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (key, label) ->
            val active = key == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (active) colors.ink else colors.surface)
                    .border(1.dp, if (active) colors.ink else colors.border, RoundedCornerShape(6.dp))
                    .clickable { onSelect(key) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MeshTextTokens.LabelMd,
                    color = if (active) colors.surface else colors.onSurface
                )
            }
        }
    }
}

@Composable
private fun PanicWipeConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MeshTheme.colors
    var confirmText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "Confirm Permanent Wipe",
                style = MeshTextTokens.HeadlineMd,
                color = colors.accent
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Type WIPE below to permanently erase your private keys, identity, contacts, and all messages.",
                    style = MeshTextTokens.BodyMd,
                    color = colors.inkSecondary
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.background)
                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (confirmText.isEmpty()) {
                        Text(
                            text = "WIPE",
                            style = MeshTextTokens.MetaMd,
                            color = colors.inkSecondary
                        )
                    }
                    BasicTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it },
                        singleLine = true,
                        textStyle = MeshTextTokens.MetaMd.copy(color = colors.onBackground),
                        cursorBrush = SolidColor(colors.ink),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("panic_wipe_confirm_input")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = confirmText.trim().equals("WIPE", ignoreCase = false),
                onClick = onConfirm
            ) {
                Text(
                    text = "Erase Everything",
                    style = MeshTextTokens.LabelMd,
                    color = colors.accent
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancel",
                    style = MeshTextTokens.LabelMd,
                    color = colors.inkSecondary
                )
            }
        }
    )
}
