package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MeshTextTokens
import com.example.ui.theme.MeshTheme
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrIdentityAndVerifySheet(
    displayName: String,
    fingerprint: String,
    qrPayload: String,
    onVerifyPeerQr: (String, (Result<String>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MeshTheme.colors
    val clipboard = LocalClipboardManager.current
    var peerQrInput by remember { mutableStateOf("") }
    var statusFeedback by remember { mutableStateOf<String?>(null) }
    var isErrorFeedback by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Identity QR & Key Verification",
                    style = MeshTextTokens.HeadlineMd,
                    color = colors.onBackground
                )
                Text(
                    text = "Share your Keystore EC P-256 identity in person or paste a peer's QR URI to bind and verify their public key.",
                    style = MeshTextTokens.BodyMd,
                    color = colors.inkSecondary
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QrMatrixCanvas(
                        payload = qrPayload,
                        modifier = Modifier.size(184.dp)
                    )
                    Text(
                        text = displayName,
                        style = MeshTextTokens.BodyMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = fingerprint,
                        style = MeshTextTokens.MetaMd,
                        color = colors.inkSecondary
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(qrPayload))
                    statusFeedback = "Copied local MeshConnect QR URI."
                    isErrorFeedback = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("copy_qr_uri_button"),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, colors.border)
            ) {
                Text(
                    text = "Copy My Identity QR URI",
                    style = MeshTextTokens.LabelMd,
                    color = colors.onBackground
                )
            }

            HorizontalDivider(thickness = 1.dp, color = colors.border)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "VERIFY PEER KEY BY QR URI",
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
                    if (peerQrInput.isEmpty()) {
                        Text(
                            text = "meshconnect://id/v1?name=...&pk=...",
                            style = MeshTextTokens.BodyMd,
                            color = colors.inkSecondary
                        )
                    }
                    BasicTextField(
                        value = peerQrInput,
                        onValueChange = {
                            peerQrInput = it
                            statusFeedback = null
                        },
                        textStyle = MeshTextTokens.MetaMd.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.ink),
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_qr_input")
                    )
                }

                if (statusFeedback != null) {
                    Text(
                        text = statusFeedback!!,
                        style = MeshTextTokens.BodyMd,
                        color = if (isErrorFeedback) colors.accent else colors.connected
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            if (pasted.isNotBlank()) {
                                peerQrInput = pasted
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = "Paste",
                            style = MeshTextTokens.LabelMd,
                            color = colors.onBackground
                        )
                    }

                    Button(
                        onClick = {
                            onVerifyPeerQr(peerQrInput) { result ->
                                result.onSuccess { msg ->
                                    statusFeedback = msg
                                    isErrorFeedback = false
                                    peerQrInput = ""
                                }.onFailure { err ->
                                    statusFeedback = err.message ?: "Invalid identity QR."
                                    isErrorFeedback = true
                                }
                            }
                        },
                        enabled = peerQrInput.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("verify_qr_submit_button"),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ink,
                            contentColor = colors.surface
                        )
                    ) {
                        Text(
                            text = "Verify Key",
                            style = MeshTextTokens.LabelMd
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
fun QrMatrixCanvas(
    payload: String,
    modifier: Modifier = Modifier
) {
    val matrix = remember(payload) {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        runCatching {
            QRCodeWriter().encode(
                payload.ifBlank { "meshconnect://id/v1" },
                BarcodeFormat.QR_CODE,
                64,
                64,
                hints
            )
        }.getOrNull()
    }

    Canvas(
        modifier = modifier
            .background(Color.White, RoundedCornerShape(4.dp))
            .padding(8.dp)
            .semantics { contentDescription = "MeshConnect public key QR code" }
    ) {
        val m = matrix ?: return@Canvas
        val cols = m.width
        val rows = m.height
        val cellW = size.width / cols.toFloat()
        val cellH = size.height / rows.toFloat()
        for (y in 0 until rows) {
            for (x in 0 until cols) {
                if (m.get(x, y)) {
                    drawRect(
                        color = Color(0xFF1A1916),
                        topLeft = Offset(x * cellW, y * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f)
                    )
                }
            }
        }
    }
}
