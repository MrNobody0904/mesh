package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.local.MeshPeerEntity
import com.example.ui.components.MeshAppHeader
import com.example.ui.components.MeshBottomNavigationBar
import com.example.ui.components.MeshBottomTab
import com.example.ui.components.MonogramAvatar
import com.example.ui.theme.MeshTextTokens
import com.example.ui.theme.MeshTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    conversations: List<MeshPeerEntity>,
    allPeers: List<MeshPeerEntity>,
    searchQuery: String,
    unreadCount: Int,
    peerCount: Int,
    onSearchQueryChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onCreateGroup: (name: String, memberIds: List<String>) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (MeshBottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    var showNewMessageSheet by remember { mutableStateOf(false) }
    var createGroupMode by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    var selectedGroupMembers by remember { mutableStateOf(setOf<String>()) }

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
                currentTab = MeshBottomTab.MESSAGES,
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.messages_title),
                                style = MeshTextTokens.HeadlineLg,
                                color = colors.onBackground
                            )
                            Text(
                                text = "$unreadCount UNREAD · E2EE OFFLINE RELAY",
                                style = MeshTextTokens.MetaSm,
                                color = colors.inkSecondary
                            )
                        }

                        Surface(
                            onClick = {
                                createGroupMode = false
                                newGroupName = ""
                                selectedGroupMembers = emptySet()
                                showNewMessageSheet = true
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .testTag("new_message_button"),
                            shape = RoundedCornerShape(6.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New message or group",
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.messages_filter_hint),
                                    style = MeshTextTokens.BodyMd,
                                    color = colors.inkSecondary
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = MeshTextTokens.BodyMd.copy(color = colors.onBackground),
                                cursorBrush = SolidColor(colors.ink),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("messages_filter_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear filter",
                                    tint = colors.inkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                }

                if (conversations.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No matching conversations",
                                style = MeshTextTokens.HeadlineSm,
                                color = colors.onBackground
                            )
                            Text(
                                text = "Try a different peer name or tap + to message a peer or create an encrypted group.",
                                style = MeshTextTokens.BodyMd,
                                color = colors.inkSecondary
                            )
                        }
                        HorizontalDivider(thickness = 1.dp, color = colors.border)
                    }
                } else {
                    items(conversations, key = { it.id }) { peer ->
                        ConversationRow(
                            peer = peer,
                            onClick = { onOpenChat(peer.id) }
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.border)
                    }
                }
            }
        }
    }

    if (showNewMessageSheet) {
        val directCandidates = remember(allPeers) { allPeers.filter { !it.isChannel } }
        ModalBottomSheet(
            onDismissRequest = { showNewMessageSheet = false },
            containerColor = colors.background,
            contentColor = colors.onBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModeTabPill(
                        label = "Direct Thread",
                        selected = !createGroupMode,
                        onClick = { createGroupMode = false },
                        modifier = Modifier.weight(1f)
                    )
                    ModeTabPill(
                        label = "Encrypted Group",
                        selected = createGroupMode,
                        onClick = { createGroupMode = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("switch_create_group_tab")
                    )
                }

                if (!createGroupMode) {
                    Text(
                        text = "SELECT A REACHABLE PEER OR GROUP",
                        style = MeshTextTokens.MetaSm,
                        color = colors.inkSecondary
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                    allPeers.forEach { peer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showNewMessageSheet = false
                                    onOpenChat(peer.id)
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MonogramAvatar(initials = peer.initials, size = 36.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = peer.name,
                                        style = MeshTextTokens.BodyMedium,
                                        color = colors.onBackground
                                    )
                                    Text(
                                        text = "${peer.hops} HOP${if (peer.hops > 1) "S" else ""} · ${peer.id}",
                                        style = MeshTextTokens.MetaSm,
                                        color = colors.inkSecondary
                                    )
                                }
                            }
                            Text(
                                text = "Open",
                                style = MeshTextTokens.LabelMd,
                                color = colors.onBackground
                            )
                        }
                        HorizontalDivider(thickness = 1.dp, color = colors.border)
                    }
                } else {
                    Text(
                        text = "CREATE ENCRYPTED GROUP",
                        style = MeshTextTokens.MetaSm,
                        color = colors.inkSecondary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (newGroupName.isEmpty()) {
                            Text(
                                text = "Group name (e.g. Ridge Alpha)",
                                style = MeshTextTokens.BodyMd,
                                color = colors.inkSecondary
                            )
                        }
                        BasicTextField(
                            value = newGroupName,
                            onValueChange = { newGroupName = it },
                            singleLine = true,
                            textStyle = MeshTextTokens.BodyMd.copy(color = colors.onSurface),
                            cursorBrush = SolidColor(colors.ink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_group_name_input")
                        )
                    }

                    Text(
                        text = "SELECT MEMBERS (SHARED AES-256-GCM SENDER KEY)",
                        style = MeshTextTokens.MetaSm,
                        color = colors.inkSecondary
                    )
                    directCandidates.forEach { peer ->
                        val checked = selectedGroupMembers.contains(peer.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedGroupMembers = if (checked) {
                                        selectedGroupMembers - peer.id
                                    } else {
                                        selectedGroupMembers + peer.id
                                    }
                                }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MonogramAvatar(initials = peer.initials, size = 34.dp)
                                Column {
                                    Text(
                                        text = peer.name,
                                        style = MeshTextTokens.BodyMedium,
                                        color = colors.onBackground
                                    )
                                    Text(
                                        text = if (peer.isVerified) "VERIFIED KEY" else "UNVERIFIED",
                                        style = MeshTextTokens.MetaSm,
                                        color = if (peer.isVerified) colors.connected else colors.inkSecondary
                                    )
                                }
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedGroupMembers = if (isChecked) {
                                        selectedGroupMembers + peer.id
                                    } else {
                                        selectedGroupMembers - peer.id
                                    }
                                }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onCreateGroup(newGroupName, selectedGroupMembers.toList())
                            showNewMessageSheet = false
                        },
                        enabled = newGroupName.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("confirm_create_group_button"),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ink,
                            contentColor = colors.surface
                        )
                    ) {
                        Text(
                            text = "Create Encrypted Group",
                            style = MeshTextTokens.LabelMd
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) colors.ink else colors.surface)
            .border(1.dp, if (selected) colors.ink else colors.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MeshTextTokens.LabelMd,
            color = if (selected) colors.surface else colors.onSurface
        )
    }
}

@Composable
private fun ConversationRow(
    peer: MeshPeerEntity,
    onClick: () -> Unit
) {
    val colors = MeshTheme.colors
    val hopMeta = buildString {
        if (peer.isChannel) append("GROUP · ")
        append(peer.hops)
        append(if (peer.hops == 1) " HOP" else " HOPS")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp)
            .testTag("conversation_${peer.id}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = peer.name,
                    style = MeshTextTokens.BodyMedium,
                    color = colors.onBackground
                )
                Text(
                    text = hopMeta,
                    style = MeshTextTokens.MetaSm,
                    color = colors.inkSecondary
                )
            }
            Text(
                text = peer.lastMessageText,
                style = MeshTextTokens.BodyMd,
                color = colors.inkSecondary
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = peer.lastMessageTime,
                style = MeshTextTokens.MetaSm,
                color = colors.inkSecondary
            )
            if (peer.unreadCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                    Text(
                        text = peer.unreadCount.toString(),
                        style = MeshTextTokens.MetaSm,
                        color = colors.ink
                    )
                }
            }
        }
    }
}
