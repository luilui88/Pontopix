package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.example.data.MerchantSettings
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType

object ReceiptShareHelper {

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun shareText(context: Context, title: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, title))
    }

    fun buildPixChargeText(
        settings: MerchantSettings,
        amountCents: Long,
        txId: String,
        description: String,
        payload: String
    ): String = buildString {
        val store = settings.merchantName.ifBlank { "Estabelecimento" }
        appendLine("Cobrança Pix — $store")
        appendLine("Valor: ${Formatters.formatBrlFromCents(amountCents)}")
        if (description.isNotBlank()) appendLine("Descrição: $description")
        appendLine("Identificador (TxID): $txId")
        appendLine()
        appendLine("Pix Copia e Cola:")
        append(payload)
    }

    fun buildReceiptText(
        settings: MerchantSettings,
        tx: TransactionEntity
    ): String = buildString {
        val store = settings.merchantName.ifBlank { "PontoPix" }
        if (tx.txType == TransactionType.BANK_TRANSFER) {
            appendLine("COMPROVANTE DE ENVIO AO BANCO")
            appendLine("==============================")
            appendLine("Origem: $store")
            appendLine("Destino: ${tx.destinationSummary.ifBlank { "Conta cadastrada" }}")
            appendLine("Valor: ${Formatters.formatBrlFromCents(tx.grossCents)}")
            appendLine("Autorização: ${if (tx.pinAuthorized) "PIN verificado no aparelho" else "Manual"}")
            appendLine("Status: ${tx.txStatus.label}")
            appendLine("Protocolo: ${tx.txId}")
            appendLine("Data: ${Formatters.formatDateTime(tx.createdAt)}")
            if (tx.description.isNotBlank()) appendLine("Observação: ${tx.description}")
            if (tx.pixPayload.isNotBlank()) {
                appendLine()
                appendLine("Pix de Repasse (Copia e Cola):")
                appendLine(tx.pixPayload)
            }
            appendLine()
            append("Registrado via PontoPix.")
        } else {
            appendLine("COMPROVANTE DE VENDA")
            appendLine("==============================")
            appendLine("Estabelecimento: $store")
            appendLine("Forma: ${tx.txType.label}${if (tx.txType == TransactionType.CREDIT) " (${tx.installments}x)" else ""}")
            appendLine("Valor bruto: ${Formatters.formatBrlFromCents(tx.grossCents)}")
            if (tx.feeCents > 0L) {
                appendLine("Taxa estimada: -${Formatters.formatBrlFromCents(tx.feeCents)}")
                appendLine("Valor líquido: ${Formatters.formatBrlFromCents(tx.netCents)}")
            }
            appendLine("Status: ${tx.txStatus.label}")
            appendLine("Código: ${tx.txId}")
            appendLine("Data: ${Formatters.formatDateTime(tx.createdAt)}")
            if (tx.description.isNotBlank()) appendLine("Descrição: ${tx.description}")
            appendLine()
            append("Obrigado pela preferência!")
        }
    }
}
