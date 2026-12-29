package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.QrCodeRenderer
import com.example.data.local.TransactionStatus
import com.example.data.security.PinManager
import com.example.data.security.PinSecurityState
import com.example.data.security.PinVerifyResult
import com.example.ui.PinModalRequest
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Clean vector mark inspired by the Pix diamond icon. */
@Composable
fun PixDiamondIcon(
    modifier: Modifier = Modifier,
    color: Color = EmeraldPrimary
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val stroke = w * 0.11f
        rotate(45f, Offset(cx, cy)) {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.2f, h * 0.2f),
                size = Size(w * 0.6f, h * 0.6f),
                cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                style = Stroke(width = stroke)
            )
        }
        val path = Path().apply {
            moveTo(cx, h * 0.34f)
            lineTo(cx, h * 0.66f)
            moveTo(w * 0.34f, cy)
            lineTo(w * 0.66f, cy)
        }
        drawPath(path, color = color, style = Stroke(width = stroke * 0.85f))
    }
}

@Composable
fun StatusBadge(
    status: TransactionStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        TransactionStatus.CONFIRMED, TransactionStatus.SETTLED_BANK -> EmeraldSoft to EmeraldPrimary
        TransactionStatus.PENDING -> AmberContainer to AmberWarning
        TransactionStatus.CANCELLED, TransactionStatus.REFUNDED -> CoralContainer to CoralError
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun QrCodeCard(
    payload: String,
    size: Dp = 228.dp,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(payload) {
        QrCodeRenderer.generateQrBitmap(payload, sizePx = 768)
    }
    Surface(
        modifier = modifier,
        color = Color.White,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 0.dp,
        shadowElevation = 2.dp
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(14.dp)
                .size(size)
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "QR Code Pix real para pagamento instantâneo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(size)
                )
            } else {
                Text(
                    text = "Erro ao gerar QR Code",
                    color = CoralError,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinModalSheet(
    request: PinModalRequest,
    securityState: PinSecurityState,
    onDismiss: () -> Unit,
    onVerify: (String) -> PinVerifyResult,
    onSavePin: (String) -> Result<Unit>,
    onIsWeakPin: (String) -> Boolean
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var pinInput by remember(request) { mutableStateOf("") }
    var firstSetupPin by remember(request) { mutableStateOf<String?>(null) }
    var oldPinVerified by remember(request) { mutableStateOf(request !is PinModalRequest.Change) }
    var errorMessage by remember(request) { mutableStateOf<String?>(null) }
    var weakWarning by remember(request) { mutableStateOf(false) }
    var lockoutSeconds by remember(securityState) {
        mutableIntStateOf(securityState.remainingLockoutSeconds())
    }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1_000L)
            lockoutSeconds = securityState.remainingLockoutSeconds()
        }
    }

    fun triggerShake() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            for (delta in listOf(-18f, 18f, -12f, 12f, -6f, 0f)) {
                shakeOffset.animateTo(delta, spring(stiffness = 2200f))
            }
        }
    }

    val isSetupStep = request is PinModalRequest.Setup || (request is PinModalRequest.Change && oldPinVerified)
    val headerTitle = when {
        request is PinModalRequest.Verify -> request.title
        request is PinModalRequest.Change && !oldPinVerified -> "Confirme o PIN atual"
        isSetupStep && firstSetupPin == null -> if (request is PinModalRequest.Setup) request.title else "Defina o novo PIN"
        else -> "Confirme o novo PIN"
    }
    val headerSubtitle = when {
        request is PinModalRequest.Verify -> request.subtitle
        request is PinModalRequest.Change && !oldPinVerified -> "Por segurança, digite sua senha atual antes de alterar."
        isSetupStep && firstSetupPin == null -> "Use de 4 a 6 dígitos para autorizar envios ao banco."
        else -> "Digite o mesmo PIN novamente para confirmar."
    }

    val maxDigits = PinManager.MAX_LENGTH

    fun handleSubmit() {
        if (lockoutSeconds > 0) return
        if (!isSetupStep) {
            when (val res = onVerify(pinInput)) {
                PinVerifyResult.Success -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    errorMessage = null
                    pinInput = ""
                    when (request) {
                        is PinModalRequest.Verify -> request.onVerified()
                        is PinModalRequest.Change -> oldPinVerified = true
                        else -> Unit
                    }
                }
                is PinVerifyResult.WrongPin -> {
                    errorMessage = "PIN incorreto. Restam ${res.remainingAttempts} tentativa(s)."
                    pinInput = ""
                    triggerShake()
                }
                is PinVerifyResult.LockedOut -> {
                    lockoutSeconds = res.secondsRemaining
                    errorMessage = "Muitas tentativas. Aguarde ${res.secondsRemaining}s."
                    pinInput = ""
                    triggerShake()
                }
                PinVerifyResult.NotConfigured -> {
                    errorMessage = "PIN ainda não configurado."
                }
            }
        } else {
            if (firstSetupPin == null) {
                if (pinInput.length < PinManager.MIN_LENGTH) {
                    errorMessage = "Digite pelo menos 4 dígitos."
                    triggerShake()
                    return
                }
                weakWarning = onIsWeakPin(pinInput)
                firstSetupPin = pinInput
                pinInput = ""
                errorMessage = null
            } else {
                if (pinInput != firstSetupPin) {
                    errorMessage = "Os PINs não coincidem. Tente novamente."
                    firstSetupPin = null
                    pinInput = ""
                    weakWarning = false
                    triggerShake()
                    return
                }
                onSavePin(pinInput).onSuccess {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    when (request) {
                        is PinModalRequest.Setup -> {
                            onDismiss()
                            request.onComplete()
                        }
                        is PinModalRequest.Change -> onDismiss()
                        else -> onDismiss()
                    }
                }.onFailure {
                    errorMessage = it.message ?: "Não foi possível salvar o PIN."
                    triggerShake()
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSetupStep) Icons.Rounded.Shield else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("pin_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fechar"
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = headerTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = headerSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Masked PIN dots
            Row(
                modifier = Modifier
                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dotCount = if (isSetupStep && firstSetupPin != null) firstSetupPin!!.length else maxDigits
                for (index in 0 until dotCount) {
                    val filled = index < pinInput.length
                    Box(
                        modifier = Modifier
                            .size(if (filled) 18.dp else 16.dp)
                            .clip(CircleShape)
                            .background(
                                if (filled) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                            .border(
                                width = 2.dp,
                                color = if (filled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                    )
                }
            }

            if (weakWarning && firstSetupPin != null && errorMessage == null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Atenção: sequência fácil de adivinhar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberWarning
                )
            }

            if (errorMessage != null || lockoutSeconds > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (lockoutSeconds > 0) "Bloqueado temporariamente: aguarde ${lockoutSeconds}s."
                    else errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = CoralError,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Numeric PIN Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("C", "0", "DEL")
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEach { key ->
                            PinKeyButton(
                                label = key,
                                enabled = lockoutSeconds == 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    errorMessage = null
                                    when (key) {
                                        "C" -> pinInput = ""
                                        "DEL" -> if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                        else -> {
                                            val limit = if (isSetupStep && firstSetupPin != null) {
                                                firstSetupPin!!.length
                                            } else {
                                                maxDigits
                                            }
                                            if (pinInput.length < limit) pinInput += key
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = { handleSubmit() },
                enabled = lockoutSeconds == 0 && pinInput.length >= PinManager.MIN_LENGTH,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("pin_confirm_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        !isSetupStep -> "Confirmar PIN"
                        firstSetupPin == null -> "Continuar"
                        else -> "Salvar PIN"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (isSetupStep && firstSetupPin != null) {
                TextButton(
                    onClick = {
                        firstSetupPin = null
                        pinInput = ""
                        weakWarning = false
                        errorMessage = null
                    }
                ) {
                    Text("Redigitar primeiro PIN")
                }
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSpecial = label == "C" || label == "DEL"
    val bgColor = if (isSpecial) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    else MaterialTheme.colorScheme.surfaceVariant

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                onClick = onClick
            )
            .testTag("pin_key_$label"),
        color = bgColor,
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (label == "DEL") {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "Apagar dígito",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontSize = if (isSpecial) 16.sp else 22.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (label == "C") MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
