package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.MeshArcLogo
import com.example.ui.theme.MeshTextTokens
import com.example.ui.theme.MeshTheme

@Composable
fun OnboardingScreen(
    step: Int, // 1, 2, or 3
    onContinue: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeshTheme.colors
    val title = when (step) {
        1 -> stringResource(R.string.onboarding1_title)
        2 -> stringResource(R.string.onboarding2_title)
        else -> stringResource(R.string.onboarding3_title)
    }
    val body = when (step) {
        1 -> stringResource(R.string.onboarding1_body)
        2 -> stringResource(R.string.onboarding2_body)
        else -> stringResource(R.string.onboarding3_body)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Brand Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                Text(
                    text = stringResource(R.string.header_offline_mesh),
                    style = MeshTextTokens.MetaSm,
                    color = colors.inkSecondary
                )
            }

            // Center Illustration & Editorial Copy
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(36.dp)
            ) {
                when (step) {
                    1 -> OnboardingHopDiagram()
                    2 -> OnboardingRelayDiagram()
                    else -> OnboardingPrivateKeysDiagram()
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = title,
                        style = MeshTextTokens.HeadlineLg,
                        color = colors.onBackground
                    )
                    Text(
                        text = body,
                        style = MeshTextTokens.BodyMd,
                        color = colors.inkSecondary
                    )
                }
            }

            // Bottom Controls: 3-dash indicator, Continue button, Skip link
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.semantics { contentDescription = "Slide $step of 3" }
                ) {
                    for (idx in 1..3) {
                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .height(2.dp)
                                .background(if (idx == step) colors.ink else colors.border)
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onContinue,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("onboarding_${step}_continue"),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ink,
                            contentColor = colors.surface
                        ),
                        border = BorderStroke(1.dp, colors.ink)
                    ) {
                        Text(
                            text = stringResource(R.string.btn_continue),
                            style = MeshTextTokens.LabelMd,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onSkip)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("onboarding_${step}_skip"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.btn_skip),
                            style = MeshTextTokens.LabelMd,
                            color = colors.inkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingHopDiagram() {
    val colors = MeshTheme.colors
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(320f / 150f)
            .semantics {
                contentDescription = "Line diagram showing a message hopping across four connected nodes from A to D"
            }
    ) {
        val sx = size.width / 320f
        val sy = size.height / 150f
        fun pt(x: Float, y: Float) = Offset(x * sx, y * sy)

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(3f * sx, 3f * sx))
        val stroke1 = 1f * sx
        val stroke15 = 1.5f * sx

        // Faint dashed lines
        drawLine(colors.border, pt(28f, 110f), pt(118f, 42f), strokeWidth = stroke1, pathEffect = dashEffect)
        drawLine(colors.border, pt(118f, 42f), pt(292f, 38f), strokeWidth = stroke1, pathEffect = dashEffect)

        // Highlighted A -> B -> C -> D relay path
        val path = Path().apply {
            moveTo(28f * sx, 110f * sy)
            lineTo(118f * sx, 42f * sy)
            lineTo(204f * sx, 96f * sy)
            lineTo(292f * sx, 38f * sy)
        }
        drawPath(
            path = path,
            color = colors.accent,
            style = Stroke(width = stroke15, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Nodes A, B, C, D
        val radius = 4.5f * sx
        drawCircle(colors.accent, radius, pt(28f, 110f))

        drawCircle(colors.surface, radius, pt(118f, 42f))
        drawCircle(colors.accent, radius, pt(118f, 42f), style = Stroke(width = stroke15))

        drawCircle(colors.surface, radius, pt(204f, 96f))
        drawCircle(colors.accent, radius, pt(204f, 96f), style = Stroke(width = stroke15))

        drawCircle(colors.accent, radius, pt(292f, 38f))

        drawMonoLabel(textMeasurer, "A", pt(28f, 128f), colors.onBackground)
        drawMonoLabel(textMeasurer, "B", pt(118f, 16f), colors.inkSecondary)
        drawMonoLabel(textMeasurer, "C", pt(204f, 114f), colors.inkSecondary)
        drawMonoLabel(textMeasurer, "D", pt(292f, 14f), colors.onBackground)
    }
}

@Composable
private fun OnboardingRelayDiagram() {
    val colors = MeshTheme.colors
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(320f / 150f)
            .semantics {
                contentDescription = "Line diagram showing a nearby peer relaying packets outward to surrounding devices"
            }
    ) {
        val sx = size.width / 320f
        val sy = size.height / 150f
        fun pt(x: Float, y: Float) = Offset(x * sx, y * sy)

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(3f * sx, 3f * sx))
        val stroke1 = 1f * sx
        val stroke15 = 1.5f * sx

        // Concentric range arc around relay
        drawCircle(
            color = colors.border,
            radius = 56f * sx,
            center = pt(152f, 76f),
            style = Stroke(width = stroke1, pathEffect = dashEffect)
        )

        // Secondary peer links
        drawLine(colors.border, pt(152f, 76f), pt(248f, 34f), strokeWidth = stroke1)
        drawLine(colors.border, pt(152f, 76f), pt(264f, 112f), strokeWidth = stroke1)

        // Highlighted relay path
        val path = Path().apply {
            moveTo(42f * sx, 96f * sy)
            lineTo(152f * sx, 76f * sy)
            lineTo(238f * sx, 68f * sy)
        }
        drawPath(
            path = path,
            color = colors.accent,
            style = Stroke(width = stroke15, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Origin YOU
        drawCircle(colors.accent, 4.5f * sx, pt(42f, 96f))
        drawMonoLabel(textMeasurer, "YOU", pt(42f, 114f), colors.onBackground)

        // Relay node
        drawCircle(colors.surface, 5f * sx, pt(152f, 76f))
        drawCircle(colors.accent, 5f * sx, pt(152f, 76f), style = Stroke(width = stroke15))
        drawMonoLabel(textMeasurer, "RELAY", pt(152f, 50f), colors.inkSecondary)

        // Surrounding peers
        drawCircle(colors.surface, 3.5f * sx, pt(248f, 34f))
        drawCircle(colors.ink, 3.5f * sx, pt(248f, 34f), style = Stroke(width = stroke15))

        drawCircle(colors.accent, 4.5f * sx, pt(238f, 68f))
        drawMonoLabel(textMeasurer, "PEER", pt(276f, 66f), colors.onBackground)

        drawCircle(colors.surface, 3.5f * sx, pt(264f, 112f))
        drawCircle(colors.ink, 3.5f * sx, pt(264f, 112f), style = Stroke(width = stroke15))
    }
}

@Composable
private fun OnboardingPrivateKeysDiagram() {
    val colors = MeshTheme.colors
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(320f / 150f)
            .semantics {
                contentDescription = "Line diagram showing local device keys sealed on each phone with an encrypted link between them"
            }
    ) {
        val sx = size.width / 320f
        val sy = size.height / 150f
        fun pt(x: Float, y: Float) = Offset(x * sx, y * sy)

        val stroke15 = 1.5f * sx
        val corner = CornerRadius(6f * sx, 6f * sx)
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4f * sx, 4f * sx))

        // Left & right phone frames
        drawRoundRect(colors.surface, pt(34f, 34f), Size(60f * sx, 84f * sy), corner)
        drawRoundRect(colors.ink, pt(34f, 34f), Size(60f * sx, 84f * sy), corner, style = Stroke(width = stroke15))

        drawRoundRect(colors.surface, pt(226f, 34f), Size(60f * sx, 84f * sy), corner)
        drawRoundRect(colors.ink, pt(226f, 34f), Size(60f * sx, 84f * sy), corner, style = Stroke(width = stroke15))

        // Key symbols inside phones
        drawCircle(colors.accent, 7f * sx, pt(64f, 68f), style = Stroke(width = stroke15))
        drawLine(colors.accent, pt(64f, 75f), pt(64f, 90f), strokeWidth = stroke15, cap = StrokeCap.Round)
        drawLine(colors.accent, pt(64f, 84f), pt(70f, 84f), strokeWidth = stroke15, cap = StrokeCap.Round)

        drawCircle(colors.ink, 7f * sx, pt(256f, 68f), style = Stroke(width = stroke15))
        drawLine(colors.ink, pt(256f, 75f), pt(256f, 90f), strokeWidth = stroke15, cap = StrokeCap.Round)
        drawLine(colors.ink, pt(256f, 84f), pt(262f, 84f), strokeWidth = stroke15, cap = StrokeCap.Round)

        // Encrypted dashed link between phones
        drawLine(colors.accent, pt(94f, 76f), pt(226f, 76f), strokeWidth = stroke15, pathEffect = dashEffect)
        drawCircle(colors.accent, 3.5f * sx, pt(160f, 76f))

        drawMonoLabel(textMeasurer, "LOCAL KEY", pt(64f, 130f), colors.onBackground)
        drawMonoLabel(textMeasurer, "PEER KEY", pt(256f, 130f), colors.inkSecondary)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMonoLabel(
    textMeasurer: TextMeasurer,
    text: String,
    center: Offset,
    color: androidx.compose.ui.graphics.Color
) {
    val result = textMeasurer.measure(
        text = text,
        style = MeshTextTokens.MetaSm.copy(color = color)
    )
    drawText(
        textLayoutResult = result,
        topLeft = Offset(
            x = center.x - result.size.width / 2f,
            y = center.y - result.size.height / 2f
        )
    )
}
