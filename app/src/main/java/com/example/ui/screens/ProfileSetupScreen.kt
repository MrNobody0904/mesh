package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.DeviceTelemetryHelper
import com.example.data.MeshRadioStatus
import com.example.data.local.LocalProfileEntity
import com.example.ui.components.MeshArcLogo
import com.example.ui.components.MeshBackIconButton
import com.example.ui.components.MonogramAvatar
import com.example.ui.theme.MeshTextTokens
import com.example.ui.theme.MeshTheme

@Composable
fun ProfileSetupScreen(
    profile: LocalProfileEntity?,
    radioStatus: MeshRadioStatus,
    isEditingExisting: Boolean,
    onBack: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onSaveIdentity: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val colors = MeshTheme.colors
    var displayName by remember(profile?.displayName) {
        mutableStateOf(profile?.displayName ?: "Clara Lindqvist")
    }
    val deviceId = profile?.deviceId ?: "7F3A 91C2 E04B 58D6"
    val initials = remember(displayName) { computeInitials(displayName) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshPermissions()
    }

    LaunchedEffect(Unit) {
        onRefreshPermissions()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Contextual Header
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
                        modifier = Modifier.testTag("profile_back_button")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MeshArcLogo(color = colors.onBackground, size = 20.dp)
                        Text(
                            text = stringResource(R.string.brand_name),
                            style = MeshTextTokens.LabelMd,
                            color = colors.onBackground
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.header_local_identity),
                    style = MeshTextTokens.MetaSm,
                    color = colors.inkSecondary
                )
            }
            HorizontalDivider(thickness = 1.dp, color = colors.border)
        }

        // Main Content
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MeshTextTokens.HeadlineLg,
                    color = colors.onBackground
                )

                // Monogram Avatar & Display Name
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    MonogramAvatar(
                        initials = initials,
                        size = 56.dp,
                        useHeadlineFont = true
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.profile_display_name_label),
                            style = MeshTextTokens.LabelMd,
                            color = colors.onBackground
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (displayName.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.profile_display_name_hint),
                                    style = MeshTextTokens.BodyMd,
                                    color = colors.inkSecondary
                                )
                            }
                            BasicTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                singleLine = true,
                                textStyle = MeshTextTokens.BodyMd.copy(color = colors.onBackground),
                                cursorBrush = SolidColor(colors.ink),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("display_name_input")
                            )
                        }
                    }
                }

                // Read-only Device ID Block
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.profile_device_id_label),
                        style = MeshTextTokens.MetaSm,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = deviceId,
                        style = MeshTextTokens.MetaMd,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.profile_device_id_caption),
                        style = MeshTextTokens.BodyMd,
                        color = colors.inkSecondary
                    )
                }

                // Permissions Needed Section
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.profile_permissions_label),
                            style = MeshTextTokens.MetaSm,
                            color = colors.inkSecondary
                        )
                        val allGranted = radioStatus.bluetoothPermGranted &&
                            radioStatus.nearbyWifiPermGranted &&
                            radioStatus.notificationsPermGranted
                        Text(
                            text = if (allGranted) "READY" else "TAP TO GRANT",
                            style = MeshTextTokens.MetaSm,
                            color = if (allGranted) colors.connected else colors.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    val perms = DeviceTelemetryHelper.requiredRuntimePermissions()
                                    if (perms.isNotEmpty()) {
                                        permissionLauncher.launch(perms.toTypedArray())
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("request_permissions_action")
                        )
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 1.dp, color = colors.border)
                        PermissionItemRow(
                            title = "Bluetooth",
                            description = "Discovers and exchanges packets with nearby handsets.",
                            granted = radioStatus.bluetoothPermGranted,
                            onClick = {
                                val perms = DeviceTelemetryHelper.requiredRuntimePermissions()
                                if (perms.isNotEmpty()) permissionLauncher.launch(perms.toTypedArray())
                            }
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.border)
                        PermissionItemRow(
                            title = "Nearby devices",
                            description = "Establishes direct Wi-Fi links for multi-hop relay.",
                            granted = radioStatus.nearbyWifiPermGranted,
                            onClick = {
                                val perms = DeviceTelemetryHelper.requiredRuntimePermissions()
                                if (perms.isNotEmpty()) permissionLauncher.launch(perms.toTypedArray())
                            }
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.border)
                        PermissionItemRow(
                            title = "Notifications",
                            description = "Alerts you when an offline message or SOS arrives.",
                            granted = radioStatus.notificationsPermGranted,
                            onClick = {
                                val perms = DeviceTelemetryHelper.requiredRuntimePermissions()
                                if (perms.isNotEmpty()) permissionLauncher.launch(perms.toTypedArray())
                            }
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.border)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Primary Action
            Button(
                onClick = { onSaveIdentity(displayName) },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("create_identity_button"),
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.ink,
                    contentColor = colors.surface
                ),
                border = BorderStroke(1.dp, colors.ink)
            ) {
                Text(
                    text = if (isEditingExisting) {
                        stringResource(R.string.btn_save_identity)
                    } else {
                        stringResource(R.string.btn_create_identity)
                    },
                    style = MeshTextTokens.LabelMd,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun PermissionItemRow(
    title: String,
    description: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val colors = MeshTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MeshTextTokens.BodyMedium,
                color = colors.onBackground
            )
            if (granted) {
                Text(
                    text = "GRANTED",
                    style = MeshTextTokens.MetaSm,
                    color = colors.connected
                )
            }
        }
        Text(
            text = description,
            style = MeshTextTokens.BodyMd,
            color = colors.inkSecondary
        )
    }
}

private fun computeInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "MC"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts.first().first()}${parts.last().first()}".uppercase()
    }
}
