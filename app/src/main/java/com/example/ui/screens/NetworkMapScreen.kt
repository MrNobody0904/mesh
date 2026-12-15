package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MeshPeerEntity
import com.example.mesh.MeshRouterStats
import com.example.ui.components.MeshAppHeader
import com.example.ui.components.MeshBottomNavigationBar
import com.example.ui.components.MeshBottomTab
import com.example.ui.components.MonogramAvatar
import com.example.ui.theme.MeshTextTokens
import com.example.ui.theme.MeshTheme
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun NetworkMapScreen(
    peers: List<MeshPeerEntity>,
    peerCount: Int,
    unreadCount: Int,
    routerStats: MeshRouterStats,
    onOpenChat: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (MeshBottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    var selectedPeer by remember(peers) { mutableStateOf(peers.firstOrNull()) }

    val directPeers = remember(peers) { peers.filter { it.hops <= 1 } }
    val multiHopPeers = remember(peers) { peers.filter { it.hops > 1 } }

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
                currentTab = MeshBottomTab.MAP,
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.map_title),
                        style = MeshTextTokens.HeadlineLg,
                        color = colors.onBackground
                    )
                    Text(
                        text = "${directPeers.size} DIRECT · ${multiHopPeers.size} RELAYED · ${routerStats.relayedCount} PKTS FORWARDED",
                        style = MeshTextTokens.MetaSm,
                        color = colors.inkSecondary
                    )
                }

                // Topology Graph Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                ) {
                    MeshTopologyCanvas(
                        peers = peers,
                        selectedPeerId = selectedPeer?.id,
                        onSelectPeer = { selectedPeer = it },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Legend Overlay
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        LegendPill(dotColor = colors.connected, label = "DIRECT")
                        LegendPill(dotColor = colors.accent, label = "RELAY")
                    }
                }

                // Selected Peer Inspector
                val inspected = selectedPeer
                if (inspected != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MonogramAvatar(initials = inspected.initials, size = 38.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = inspected.name,
                                        style = MeshTextTokens.BodyMedium,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = "${inspected.hops} HOP${if (inspected.hops > 1) "S" else ""} · ${inspected.rssiDbm} DBM · ${inspected.connectionState}",
                                        style = MeshTextTokens.MetaSm,
                                        color = colors.inkSecondary
                                    )
                                }
                            }

                            Button(
                                onClick = { onOpenChat(inspected.id) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.ink,
                                    contentColor = colors.surface
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Open Thread",
                                    style = MeshTextTokens.LabelMd
                                )
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = colors.border)
                        Text(
                            text = "KEY: ${inspected.keyFingerprint} · ${if (inspected.isVerified) "VERIFIED" else "UNVERIFIED"}",
                            style = MeshTextTokens.MetaSm,
                            color = if (inspected.isVerified) colors.connected else colors.accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendPill(dotColor: androidx.compose.ui.graphics.Color, label: String) {
    val colors = MeshTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(colors.background.copy(alpha = 0.9f))
            .border(1.dp, colors.border, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MeshTextTokens.MetaSm,
            color = colors.inkSecondary
        )
    }
}

@Composable
private fun MeshTopologyCanvas(
    peers: List<MeshPeerEntity>,
    selectedPeerId: String?,
    onSelectPeer: (MeshPeerEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    val infinite = rememberInfiniteTransition(label = "topology_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_t"
    )

    var nodeOffsets by remember { mutableStateOf<Map<String, Offset>>(emptyMap()) }

    Canvas(
        modifier = modifier
            .semantics { contentDescription = "Live mesh topology graph of ${peers.size} nodes" }
            .pointerInput(peers) {
                detectTapGestures { tap ->
                    val hit = nodeOffsets.entries.minByOrNull { (_, pos) ->
                        hypot(pos.x - tap.x, pos.y - tap.y)
                    }
                    if (hit != null && hypot(hit.value.x - tap.x, hit.value.y - tap.y) <= 44.dp.toPx()) {
                        peers.firstOrNull { it.id == hit.key }?.let(onSelectPeer)
                    }
                }
            }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val directRadius = minOf(size.width, size.height) * 0.27f
        val relayRadius = minOf(size.width, size.height) * 0.43f

        // Background range rings
        val ringStroke = Stroke(width = 1.dp.toPx())
        drawCircle(color = colors.border, radius = directRadius, center = center, style = ringStroke)
        drawCircle(
            color = colors.border,
            radius = relayRadius,
            center = center,
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )
        )

        val directPeers = peers.filter { it.hops <= 1 }
        val relayPeers = peers.filter { it.hops > 1 }
        val positions = LinkedHashMap<String, Offset>()

        directPeers.forEachIndexed { idx, peer ->
            val angle = (idx.toFloat() / maxOf(directPeers.size, 1)) * (2f * Math.PI.toFloat()) - (Math.PI.toFloat() / 2f)
            val pos = Offset(
                center.x + directRadius * cos(angle),
                center.y + directRadius * sin(angle)
            )
            positions[peer.id] = pos
            val lineColor = if (peer.connectionState == "CONNECTED") colors.connected else colors.border
            drawLine(
                color = lineColor,
                start = center,
                end = pos,
                strokeWidth = if (peer.connectionState == "CONNECTED") 2.dp.toPx() else 1.dp.toPx()
            )
        }

        relayPeers.forEachIndexed { idx, peer ->
            val anchor = directPeers.getOrNull(idx % maxOf(directPeers.size, 1))
            val anchorPos = anchor?.let { positions[it.id] } ?: center
            val angle = (idx.toFloat() / maxOf(relayPeers.size, 1)) * (2f * Math.PI.toFloat()) + 0.6f
            val pos = Offset(
                center.x + relayRadius * cos(angle),
                center.y + relayRadius * sin(angle)
            )
            positions[peer.id] = pos
            drawLine(
                color = colors.accent.copy(alpha = 0.7f),
                start = anchorPos,
                end = pos,
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), phase = -pulse * 36f)
            )
        }

        nodeOffsets = positions

        // Local self node
        drawCircle(color = colors.ink, radius = 10.dp.toPx(), center = center)
        drawCircle(color = colors.connected, radius = 4.dp.toPx(), center = center)

        // Peer nodes
        peers.forEach { peer ->
            val pos = positions[peer.id] ?: return@forEach
            val isSelected = peer.id == selectedPeerId
            if (isSelected) {
                drawCircle(
                    color = colors.accent.copy(alpha = 0.25f),
                    radius = 18.dp.toPx(),
                    center = pos
                )
            }
            val nodeColor = when {
                peer.hops > 1 -> colors.accent
                peer.connectionState == "CONNECTED" -> colors.connected
                else -> colors.inkSecondary
            }
            drawCircle(color = colors.surface, radius = 10.dp.toPx(), center = pos)
            drawCircle(
                color = nodeColor,
                radius = 10.dp.toPx(),
                center = pos,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(color = nodeColor, radius = 4.dp.toPx(), center = pos)
        }
    }
}
