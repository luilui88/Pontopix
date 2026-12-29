package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.ReceiptShareHelper
import com.example.data.MerchantSettings
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionStatus
import com.example.data.local.TransactionType
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoContainer
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptDetailSheet(
    tx: TransactionEntity,
    settings: MerchantSettings,
    isFreshTransfer: Boolean = false,
    onDismiss: () -> Unit,
    onCopied: (String) -> Unit,
    onReopenPix: () -> Unit = {},
    onConfirmPending: () -> Unit = {},
    onCancelPending: () -> Unit = {},
    onMarkTransferSettled: () -> Unit = {},
    onRefund: () -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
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
                Text(
                    text = when {
                        isFreshTransfer -> "Envio autorizado por PIN"
                        tx.txType == TransactionType.BANK_TRANSFER -> "Comprovante de repasse"
                        else -> "Comprovante de venda"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fechar")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            StatusBadge(status = tx.txStatus)
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = Formatters.formatBrlFromCents(tx.grossCents),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = if (tx.isIncomingSale) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryRow("Modalidade", tx.txType.label + if (tx.txType == TransactionType.CREDIT) " (${tx.installments}x)" else "")
                    SummaryRow("Data", Formatters.formatDateTime(tx.createdAt))
                    SummaryRow("Código", tx.txId)
                    if (tx.destinationSummary.isNotBlank()) {
                        SummaryRow("Destino", tx.destinationSummary)
                    }
                    if (tx.pinAuthorized) {
                        SummaryRow("Autorização", "PIN verificado")
                    }
                    if (tx.description.isNotBlank()) {
                        SummaryRow("Descrição", tx.description)
                    }
                    if (tx.feeCents > 0L) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SummaryRow("Taxa estimada", "- ${Formatters.formatBrlFromCents(tx.feeCents)}")
                        SummaryRow("Líquido", Formatters.formatBrlFromCents(tx.netCents), emphasize = true)
                    }
                }
            }

            // If this is a bank transfer with a valid Pix de Repasse QR Code, display it!
            if (tx.txType == TransactionType.BANK_TRANSFER && tx.pixPayload.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "QR Code Pix de repasse",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                QrCodeCard(payload = tx.pixPayload, size = 188.dp)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        ReceiptShareHelper.copyToClipboard(context, "Pix de Repasse", tx.pixPayload)
                        onCopied("Pix de repasse copiado!")
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copiar Pix de repasse")
                }
            }

            if (tx.txType == TransactionType.BANK_TRANSFER && tx.txStatus == TransactionStatus.PENDING) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = InfoContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ordem autorizada localmente por PIN. Conclua a transferência no app do seu banco e marque como concluído abaixo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InfoBlue
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onMarkTransferSettled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("mark_transfer_settled_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Marcar como concluído no banco")
                }
            }

            if (tx.txType == TransactionType.PIX && tx.txStatus == TransactionStatus.PENDING) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onReopenPix,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Reabrir QR Code Pix")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onConfirmPending,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Confirmar recebimento")
                }
                TextButton(onClick = onCancelPending) {
                    Text("Cancelar cobrança", color = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    ReceiptShareHelper.shareText(
                        context,
                        "Comprovante PontoPix",
                        ReceiptShareHelper.buildReceiptText(settings, tx)
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("share_receipt_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Compartilhar comprovante")
            }

            if (tx.isIncomingSale && tx.txStatus == TransactionStatus.CONFIRMED) {
                TextButton(
                    onClick = onRefund,
                    modifier = Modifier.testTag("refund_sale_button")
                ) {
                    Text("Estornar venda", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
