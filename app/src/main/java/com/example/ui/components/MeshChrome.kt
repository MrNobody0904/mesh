package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MeshTextTokens
import com.example.ui.theme.MeshTheme

import androidx.compose.material.icons.outlined.Settings

enum class MeshBottomTab {
    MESSAGES,
    NEARBY,
    MAP,
    SOS
}

@Composable
fun MeshArcLogo(
    modifier: Modifier = Modifier,
    color: Color = MeshTheme.colors.onBackground,
    size: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = (1.5f / 24f) * w
        val cx = (18f / 24f) * w
        val cy = (18f / 24f) * h
        val radii = listOf(13f / 24f, 9f / 24f, 5f / 24f)

        radii.forEach { rNorm ->
            val r = rNorm * w
            drawArc(
                color = color,
                startAngle = 180f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun MeshAppHeader(
    peerCount: Int,
    onBrandClick: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onBrandClick)
                    .padding(vertical = 4.dp, horizontal = 2.dp)
                    .testTag("header_brand_button"),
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                        text = "$peerCount PEERS",
                        style = MeshTextTokens.MetaSm,
                        color = colors.inkSecondary
                    )
                }

                if (onOpenSettings != null) {
                    Surface(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .testTag("header_settings_button"),
                        shape = RoundedCornerShape(6.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.settings_title),
                                tint = colors.onSurface,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border)
    }
}

@Composable
fun MeshBackIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(34.dp),
        shape = RoundedCornerShape(6.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = contentDescription,
                tint = colors.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun SignalStrengthBars(
    strength: Int, // 1..4
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    val activeColor = colors.ink
    val inactiveColor = colors.border
    val clamped = strength.coerceIn(0, 4)

    Canvas(
        modifier = modifier
            .size(16.dp)
            .semantics { contentDescription = "Signal $clamped of 4" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val stroke = (1.5f / 16f) * w
        val xPositions = listOf(2.5f, 6f, 9.5f, 13f)
        val topYPositions = listOf(10.5f, 8f, 5.5f, 3f)
        val bottomY = (13f / 16f) * h

        for (i in 0 until 4) {
            val x = (xPositions[i] / 16f) * w
            val topY = (topYPositions[i] / 16f) * h
            drawLine(
                color = if (i < clamped) activeColor else inactiveColor,
                start = Offset(x, bottomY),
                end = Offset(x, topY),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun MeshBottomNavigationBar(
    currentTab: MeshBottomTab,
    unreadCount: Int,
    onSelectTab: (MeshBottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                label = stringResource(R.string.nav_messages),
                selected = currentTab == MeshBottomTab.MESSAGES,
                showUnreadDot = unreadCount > 0,
                testTag = "nav_messages",
                onClick = { onSelectTab(MeshBottomTab.MESSAGES) }
            )
            BottomNavItem(
                label = stringResource(R.string.nav_nearby),
                selected = currentTab == MeshBottomTab.NEARBY,
                showUnreadDot = false,
                testTag = "nav_nearby",
                onClick = { onSelectTab(MeshBottomTab.NEARBY) }
            )
            BottomNavItem(
                label = stringResource(R.string.nav_map),
                selected = currentTab == MeshBottomTab.MAP,
                showUnreadDot = false,
                testTag = "nav_map",
                onClick = { onSelectTab(MeshBottomTab.MAP) }
            )
            BottomNavItem(
                label = stringResource(R.string.nav_sos),
                selected = currentTab == MeshBottomTab.SOS,
                showUnreadDot = false,
                testTag = "nav_sos",
                onClick = { onSelectTab(MeshBottomTab.SOS) }
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    selected: Boolean,
    showUnreadDot: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = MeshTheme.colors
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = label,
                    style = MeshTextTokens.LabelMd,
                    color = if (selected) colors.onBackground else colors.inkSecondary
                )
                if (showUnreadDot) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .width(if (showUnreadDot) 64.dp else 46.dp)
                    .height(2.dp)
                    .background(if (selected) colors.accent else Color.Transparent)
            )
        }
    }
}

@Composable
fun MonogramAvatar(
    initials: String,
    size: Dp = 36.dp,
    useHeadlineFont: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.surface)
            .border(1.dp, colors.ink, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = if (useHeadlineFont) MeshTextTokens.HeadlineSm else MeshTextTokens.LabelMd,
            color = colors.onSurface
        )
    }
}
