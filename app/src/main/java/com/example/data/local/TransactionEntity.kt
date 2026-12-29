package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TransactionType(val label: String) {
    PIX("Pix"),
    CREDIT("Crédito"),
    DEBIT("Débito"),
    CASH("Dinheiro"),
    BANK_TRANSFER("Envio ao Banco")
}

enum class TransactionStatus(val label: String) {
    PENDING("Aguardando"),
    CONFIRMED("Confirmado"),
    SETTLED_BANK("Concluído"),
    CANCELLED("Cancelado"),
    REFUNDED("Estornado")
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val txId: String,
    val type: String,
    val status: String,
    val grossCents: Long,
    val feeCents: Long,
    val netCents: Long,
    val installments: Int = 1,
    val description: String = "",
    val pixPayload: String = "",
    val destinationSummary: String = "",
    val pinAuthorized: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val txType: TransactionType
        get() = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.PIX)

    val txStatus: TransactionStatus
        get() = runCatching { TransactionStatus.valueOf(status) }.getOrDefault(TransactionStatus.PENDING)

    val isIncomingSale: Boolean
        get() = txType != TransactionType.BANK_TRANSFER
}
