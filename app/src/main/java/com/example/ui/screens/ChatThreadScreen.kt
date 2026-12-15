package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.MeshAttachmentEntity
import com.example.data.local.MeshPeerEntity
import com.example.ui.components.MeshBackIconButton
import com.example.ui.components.MeshBottomNavigationBar
import com.example.ui.components.MeshBottomTab
import com.example.ui.theme.MeshTextTokens
import com.example.ui.theme.MeshTheme
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    peer: MeshPeerEntity?,
    messages: List<ChatMessageEntity>,
    attachments: List<MeshAttachmentEntity>,
    groupMembers: List<GroupMemberEntity>,
    allDirectPeers: List<MeshPeerEntity>,
    unreadCount: Int,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSendAttachment: (Uri) -> Unit,
    onToggleVerification: () -> Unit,
    onAcknowledgeKeyChange: () -> Unit,
    onAddGroupMember: (String) -> Unit,
    onRemoveGroupMemberAndRotateKey: (String) -> Unit,
    onSelectTab: (MeshBottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val colors = MeshTheme.colors
    var draft by remember { mutableStateOf("") }
    var showVerifyDialog by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showGroupSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val attachmentsById = remember(attachments) {
        attachments.associateBy { it.id }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSendAttachment(uri)
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSendAttachment(uri)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val peerName = peer?.name ?: "Mesh Peer"
    val hops = peer?.hops ?: 1
    val rssi = peer?.rssiDbm ?: -58
    val peerId = peer?.id ?: "7F3A·9C12"
    val fingerprint = peer?.keyFingerprint ?: "A49E·81C0·2F11"
    val isVerified = peer?.isVerified ?: true
    val isChannel = peer?.isChannel == true

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = colors.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MeshBackIconButton(
                            contentDescription = "Back to messages",
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = peerName,
                                style = MeshTextTokens.HeadlineSm,
                                color = colors.onBackground
                            )
                            Text(
                                text = if (isChannel) {
                                    "GROUP · EPOCH ${peer?.groupKeyEpoch ?: 1} · ${groupMembers.size} MEMBERS"
                                } else {
                                    "$hops HOP${if (hops > 1) "S" else ""} · $rssi DBM · $peerId"
                                },
                                style = MeshTextTokens.MetaSm,
                                color = colors.inkSecondary
                            )
                        }
                    }

                    if (isChannel) {
                        IconButton(
                            onClick = { showGroupSheet = true },
                            modifier = Modifier.testTag("group_members_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Group,
                                contentDescription = "Group members & sender keys",
                                tint = colors.onBackground
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(colors.connected)
                            )
                            Text(
                                text = if (hops <= 1) "DIRECT" else "RELAYED",
                                style = MeshTextTokens.MetaSm,
                                color = colors.inkSecondary
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = colors.border)

                if (peer?.keyChangedWarning == true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.accent.copy(alpha = 0.14f))
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "SECURITY KEY CHANGED FOR $peerName",
                                style = MeshTextTokens.MetaMd,
                                color = colors.accent
                            )
                        }
                        Text(
                            text = "This peer's EC P-256 public key changed since last verification. Verify in person before trusting messages.",
                            style = MeshTextTokens.BodyMd,
                            color = colors.onBackground
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TextButton(onClick = onAcknowledgeKeyChange) {
                                Text("Acknowledge", style = MeshTextTokens.LabelMd, color = colors.inkSecondary)
                            }
                            TextButton(onClick = { showVerifyDialog = true }) {
                                Text("Inspect Fingerprint", style = MeshTextTokens.LabelMd, color = colors.accent)
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = colors.accent)
                }

                // Key Verification Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .clickable { showVerifyDialog = true }
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                        .testTag("key_verification_banner"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "KEY: $fingerprint",
                            style = MeshTextTokens.MetaSm,
                            color = colors.inkSecondary
                        )
                    }
                    Text(
                        text = if (isVerified) "VERIFIED" else "VERIFY",
                        style = MeshTextTokens.MetaSm,
                        color = if (isVerified) colors.connected else colors.accent
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = colors.border)
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 1.dp, color = colors.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { showAttachMenu = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = "Attach photo or file",
                            tint = colors.inkSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.background)
                            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = stringResource(R.string.chat_input_hint),
                                style = MeshTextTokens.BodyMd,
                                color = colors.inkSecondary
                            )
                        }
                        BasicTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            textStyle = MeshTextTokens.BodyMd.copy(color = colors.onBackground),
                            cursorBrush = SolidColor(colors.ink),
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_message_input")
                        )
                    }

                    Button(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSendMessage(draft)
                                draft = ""
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_send_button"),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ink,
                            contentColor = colors.surface
                        ),
                        border = BorderStroke(1.dp, colors.ink),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.btn_send),
                            style = MeshTextTokens.LabelMd
                        )
                    }
                }

                MeshBottomNavigationBar(
                    currentTab = MeshBottomTab.MESSAGES,
                    unreadCount = unreadCount,
                    onSelectTab = onSelectTab
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "TODAY · ECDH + AES-256-GCM SESSION",
                            style = MeshTextTokens.MetaSm,
                            color = colors.inkSecondary
                        )
                    }
                }

                if (messages.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "End-to-end encrypted session ready. Send a packet below.",
                                style = MeshTextTokens.BodyMd,
                                color = colors.inkSecondary
                            )
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { message ->
                        val attachment = message.attachmentId?.let { attachmentsById[it] }
                        MessagePillBubble(
                            message = message,
                            attachment = attachment
                        )
                    }
                }
            }
        }
    }

    if (showAttachMenu) {
        ModalBottomSheet(
            onDismissRequest = { showAttachMenu = false },
            containerColor = colors.background,
            contentColor = colors.onBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Attach Encrypted File",
                    style = MeshTextTokens.HeadlineMd,
                    color = colors.onBackground
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                        .clickable {
                            showAttachMenu = false
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = colors.onSurface)
                    Text("Choose Photo (Zero-Permission Picker)", style = MeshTextTokens.BodyMedium)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                        .clickable {
                            showAttachMenu = false
                            docPicker.launch(arrayOf("*/*"))
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.InsertDriveFile, contentDescription = null, tint = colors.onSurface)
                    Text("Choose Document (Up to 10 MB)", style = MeshTextTokens.BodyMedium)
                }
            }
        }
    }

    if (showGroupSheet && isChannel) {
        ModalBottomSheet(
            onDismissRequest = { showGroupSheet = false },
            containerColor = colors.background,
            contentColor = colors.onBackground
        ) {
            val memberIds = groupMembers.map { it.peerId }.toSet()
            val addable = allDirectPeers.filter { !it.isChannel && !memberIds.contains(it.id) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "$peerName · Epoch ${peer?.groupKeyEpoch ?: 1}",
                    style = MeshTextTokens.HeadlineMd,
                    color = colors.onBackground
                )
                Text(
                    text = "Removing a member immediately rotates the AES-256-GCM group sender key.",
                    style = MeshTextTokens.BodyMd,
                    color = colors.inkSecondary
                )
                HorizontalDivider(thickness = 1.dp, color = colors.border)
                groupMembers.forEach { member ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(member.displayName, style = MeshTextTokens.BodyMedium)
                        TextButton(onClick = { onRemoveGroupMemberAndRotateKey(member.peerId) }) {
                            Text("Remove & Rotate", style = MeshTextTokens.LabelMd, color = colors.accent)
                        }
                    }
                }
                if (addable.isNotEmpty()) {
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                    Text("ADD PEER TO GROUP", style = MeshTextTokens.MetaSm, color = colors.inkSecondary)
                    addable.forEach { candidate ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(candidate.name, style = MeshTextTokens.BodyMd)
                            TextButton(onClick = { onAddGroupMember(candidate.id) }) {
                                Text("Add", style = MeshTextTokens.LabelMd, color = colors.connected)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showVerifyDialog) {
        AlertDialog(
            onDismissRequest = { showVerifyDialog = false },
            containerColor = colors.surface,
            titleContentColor = colors.onSurface,
            textContentColor = colors.inkSecondary,
            title = {
                Text(
                    text = "Verify key in person",
                    style = MeshTextTokens.HeadlineMd,
                    color = colors.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Compare this public key fingerprint with $peerName's handset:",
                        style = MeshTextTokens.BodyMd
                    )
                    Text(
                        text = fingerprint,
                        style = MeshTextTokens.MetaMd,
                        color = colors.onSurface
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onToggleVerification()
                        showVerifyDialog = false
                    }
                ) {
                    Text(
                        text = if (isVerified) "Mark unverified" else "Mark verified",
                        style = MeshTextTokens.LabelMd,
                        color = colors.accent
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showVerifyDialog = false }) {
                    Text(
                        text = "Close",
                        style = MeshTextTokens.LabelMd,
                        color = colors.inkSecondary
                    )
                }
            }
        )
    }
}

@Composable
private fun MessagePillBubble(
    message: ChatMessageEntity,
    attachment: MeshAttachmentEntity?
) {
    val colors = MeshTheme.colors
    val alignment = if (message.isOutgoing) Alignment.End else Alignment.Start
    val bubbleShape = RoundedCornerShape(24.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (message.senderLabel != null && !message.isOutgoing) {
            Text(
                text = message.senderLabel,
                style = MeshTextTokens.MetaSm,
                color = colors.inkSecondary,
                modifier = Modifier.padding(start = 12.dp)
            )
        }

        if (attachment != null) {
            AttachmentPreviewCard(attachment = attachment)
        }

        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(bubbleShape)
                .background(if (message.isOutgoing) colors.ink else colors.surface)
                .then(
                    if (message.isOutgoing) {
                        Modifier
                    } else {
                        Modifier.border(1.dp, colors.border, bubbleShape)
                    }
                )
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = message.body,
                style = MeshTextTokens.BodyMd,
                color = if (message.isOutgoing) colors.surface else colors.onSurface
            )
        }

        Text(
            text = "${message.timestampLabel} · ${message.hopInfo}",
            style = MeshTextTokens.MetaSm,
            color = colors.inkSecondary,
            modifier = Modifier.padding(
                start = if (message.isOutgoing) 0.dp else 12.dp,
                end = if (message.isOutgoing) 12.dp else 0.dp
            )
        )
    }
}

@Composable
private fun AttachmentPreviewCard(attachment: MeshAttachmentEntity) {
    val colors = MeshTheme.colors
    val isImage = attachment.mimeType.startsWith("image/")
    val file = File(attachment.localPath)

    Column(
        modifier = Modifier
            .widthIn(max = 260.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isImage && file.exists()) {
            AsyncImage(
                model = file,
                contentDescription = attachment.fileName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
        }
        Text(
            text = attachment.fileName,
            style = MeshTextTokens.LabelMd,
            color = colors.onSurface
        )
        Text(
            text = "${(attachment.byteSize / 1024).coerceAtLeast(1)} KB · ${attachment.transferStatus} · SHA ${attachment.sha256Hex.take(8)}",
            style = MeshTextTokens.MetaSm,
            color = if (attachment.transferStatus == "VERIFIED") colors.connected else colors.inkSecondary
        )
        if (attachment.transferStatus == "TRANSFERRING") {
            LinearProgressIndicator(
                progress = { attachment.progress },
                modifier = Modifier.fillMaxWidth(),
                color = colors.connected,
                trackColor = colors.border
            )
        }
    }
}
