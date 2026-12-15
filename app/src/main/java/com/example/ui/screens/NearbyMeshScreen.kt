package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MeshPeerEntity
import com.example.ui.components.MeshAppHeader
import com.example.ui.components.MeshBottomNavigationBar
import com.example.ui.components.MeshBottomTab
import com.example.ui.components.MonogramAvatar
import com.example.ui.components.SignalStrengthBars
import com.example.ui.theme.MeshTextTokens
import com.example.ui.theme.MeshTheme

@Composable
fun NearbyMeshScreen(
    peers: List<MeshPeerEntity>,
    peerCount: Int,
    unreadCount: Int,
    isScanning: Boolean,
    onToggleScanning: () -> Unit,
    onOpenChat: (String) -> Unit,
    onConnectPeer: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (MeshBottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors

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
                currentTab = MeshBottomTab.NEARBY,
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
                            text = stringResource(R.string.nearby_title),
                            style = MeshTextTokens.HeadlineLg,
                            color = colors.onBackground
                        )
                        Text(
                            text = if (isScanning) {
                                "SCANNING... ${peers.size} DEVICES IN RANGE"
                            } else {
                                "PAUSED · ${peers.size} DEVICES IN RANGE"
                            },
                            style = MeshTextTokens.MetaSm,
                            color = colors.inkSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onToggleScanning)
                                .padding(vertical = 2.dp)
                                .testTag("nearby_scan_toggle")
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    ConcentricHairlineRadar(
                        peers = peers,
                        isScanning = isScanning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                }

                itemsIndexed(peers, key = { _, peer -> peer.id }) { index, peer ->
                    NearbyPeerRow(
                        peer = peer,
                        onOpenChat = { onOpenChat(peer.id) },
                        onConnect = { onConnectPeer(peer.id) }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                }
            }
        }
    }
}

@Composable
private fun ConcentricHairlineRadar(
    peers: List<MeshPeerEntity>,
    isScanning: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_ring_progress"
    )

    Canvas(
        modifier = modifier.semantics {
            contentDescription = "Concentric hairline circles showing ${peers.size} nearby devices"
        }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val scale = size.height / 160f
        val stroke1 = 1.dp.toPx()
        val stroke15 = 1.5.dp.toPx()

        // 3 concentric hairline rings matching SVG radii 74, 50, 26
        listOf(74f, 50f, 26f).forEach { r ->
            drawCircle(
                color = colors.border,
                radius = r * scale,
                center = center,
                style = Stroke(width = stroke1)
            )
        }

        // Subtle expanding scan pulse ring when scanning
        if (isScanning) {
            val pulseRadius = (8f + pulseProgress * 66f) * scale
            val pulseAlpha = (1f - pulseProgress) * 0.35f
            drawCircle(
                color = colors.connected.copy(alpha = pulseAlpha),
                radius = pulseRadius,
                center = center,
                style = Stroke(width = stroke1)
            )
        }

        // Center self dot
        drawCircle(
            color = colors.connected,
            radius = 3.5f * scale,
            center = center
        )

        // Discovered peer dots
        peers.forEach { peer ->
            val dx = (peer.radarXRatio - 0.5f) * (320f * scale)
            val dy = (peer.radarYRatio - 0.5f) * (160f * scale)
            val pt = Offset(center.x + dx, center.y + dy)
            val dotRadius = 3f * scale

            if (peer.hops <= 1) {
                drawCircle(
                    color = colors.ink,
                    radius = dotRadius,
                    center = pt
                )
            } else {
                drawCircle(
                    color = colors.surface,
                    radius = dotRadius,
                    center = pt
                )
                drawCircle(
                    color = colors.ink,
                    radius = dotRadius,
                    center = pt,
                    style = Stroke(width = stroke15)
                )
            }
        }
    }
}

@Composable
private fun NearbyPeerRow(
    peer: MeshPeerEntity,
    onOpenChat: () -> Unit,
    onConnect: () -> Unit
) {
    val colors = MeshTheme.colors
    val hopText = if (peer.hops <= 1) "DIRECT" else "${peer.hops} HOPS"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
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
                    text = hopText,
                    style = MeshTextTokens.MetaSm,
                    color = colors.inkSecondary
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SignalStrengthBars(strength = peer.signalBars)

            when (peer.connectionState) {
                "CONNECTED" -> {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onOpenChat)
                            .padding(horizontal = 6.dp, vertical = 10.dp)
                            .testTag("peer_action_${peer.id}"),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            text = "Message",
                            style = MeshTextTokens.LabelMd,
                            color = colors.onBackground
                        )
                    }
                }
                "REQUESTING" -> {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 6.dp, vertical = 10.dp)
                            .testTag("peer_action_${peer.id}"),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            text = "Requesting",
                            style = MeshTextTokens.LabelMd,
                            color = colors.inkSecondary
                        )
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onConnect)
                            .padding(horizontal = 6.dp, vertical = 10.dp)
                            .testTag("peer_action_${peer.id}"),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            text = "Connect",
                            style = MeshTextTokens.LabelMd,
                            color = colors.onBackground
                        )
                    }
                }
            }
        }
    }
}
