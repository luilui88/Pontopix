package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.Formatters
import com.example.core.PixPayloadBuilder
import com.example.data.MerchantSettings
import com.example.data.PosRepository
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionStatus
import com.example.data.local.TransactionType
import com.example.data.security.PinSecurityState
import com.example.data.security.PinVerifyResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ChargeMethod(val label: String) {
    PIX("Pix"),
    CREDIT("Crédito"),
    DEBIT("Débito"),
    CASH("Dinheiro")
}

data class ActivePixCharge(
    val transactionId: Long,
    val txId: String,
    val amountCents: Long,
    val description: String,
    val payload: String,
    val isConfirmed: Boolean = false
)

data class ActiveCardCharge(
    val method: ChargeMethod,
    val amountCents: Long,
    val installments: Int,
    val feeCents: Long,
    val netCents: Long,
    val description: String,
    val completedTx: TransactionEntity? = null
)

data class ActiveCashCharge(
    val amountCents: Long,
    val description: String,
    val receivedCents: Long,
    val completedTx: TransactionEntity? = null
) {
    val changeCents: Long
        get() = (receivedCents - amountCents).coerceAtLeast(0L)
}

data class BalanceSummary(
    val availableCents: Long = 0L,
    val todaySalesGrossCents: Long = 0L,
    val todaySalesCount: Int = 0,
    val pendingPixCents: Long = 0L,
    val pendingPixCount: Int = 0,
    val totalTransferredCents: Long = 0L,
    val pendingTransferCents: Long = 0L
)

sealed interface PinModalRequest {
    data class Setup(val title: String = "Criar PIN bancário", val onComplete: () -> Unit = {}) : PinModalRequest
    data class Verify(
        val title: String,
        val subtitle: String,
        val onVerified: () -> Unit
    ) : PinModalRequest
    data object Change : PinModalRequest
}

data class TerminalUiState(
    val rawDigits: String = "",
    val description: String = "",
    val selectedMethod: ChargeMethod = ChargeMethod.PIX,
    val installments: Int = 1,
    val activePixCharge: ActivePixCharge? = null,
    val activeCardCharge: ActiveCardCharge? = null,
    val activeCashCharge: ActiveCashCharge? = null,
    val lastCompletedTransfer: TransactionEntity? = null,
    val pinModalRequest: PinModalRequest? = null,
    val selectedReceipt: TransactionEntity? = null
) {
    val amountCents: Long
        get() = rawDigits.toLongOrNull() ?: 0L
}

class PosViewModel(private val repository: PosRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(TerminalUiState())
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    val settings: StateFlow<MerchantSettings> = repository.settings
    val pinSecurityState: StateFlow<PinSecurityState> = repository.pinSecurityState

    val transactions: StateFlow<List<TransactionEntity>> = repository.transactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val balanceSummary: StateFlow<BalanceSummary> = transactions
        .combine(settings) { list, _ -> computeBalance(list) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BalanceSummary())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // --- Terminal Keypad ---

    fun appendDigit(digit: String) {
        _uiState.update { state ->
            val clean = (state.rawDigits + digit).trimStart('0')
            // Max R$ 999.999,99 (8 digits)
            if (clean.length > 8) return@update state
            state.copy(rawDigits = clean)
        }
    }

    fun backspace() {
        _uiState.update { state ->
            if (state.rawDigits.isEmpty()) state
            else state.copy(rawDigits = state.rawDigits.dropLast(1))
        }
    }

    fun clearAmount() {
        _uiState.update { it.copy(rawDigits = "", description = "") }
    }

    fun setDescription(desc: String) {
        _uiState.update { it.copy(description = desc.take(60)) }
    }

    fun selectMethod(method: ChargeMethod) {
        _uiState.update { it.copy(selectedMethod = method) }
    }

    fun selectInstallments(count: Int) {
        _uiState.update { it.copy(installments = count.coerceIn(1, 12)) }
    }

    // --- Start Charge Flows ---

    fun startCharge(onNeedPixSetup: () -> Unit) {
        val state = _uiState.value
        val cents = state.amountCents
        if (cents <= 0L) {
            emitMessage("Digite um valor maior que R$ 0,00")
            return
        }
        val currentSettings = settings.value
        when (state.selectedMethod) {
            ChargeMethod.PIX -> {
                if (!currentSettings.isPixConfigured) {
                    emitMessage("Configure sua chave Pix real em Ajustes para gerar QR Codes.")
                    onNeedPixSetup()
                    return
                }
                val txId = PixPayloadBuilder.generateTxId("PXP")
                val payloadResult = PixPayloadBuilder.buildPayload(
                    pixKeyType = currentSettings.pixKeyType,
                    pixKey = currentSettings.pixKey,
                    merchantName = currentSettings.merchantName.ifBlank { "LOJA PONTOPIX" },
                    merchantCity = currentSettings.merchantCity,
                    amountCents = cents,
                    txId = txId,
                    description = state.description
                )
                payloadResult.onSuccess { payload ->
                    viewModelScope.launch {
                        val id = repository.insertTransaction(
                            TransactionEntity(
                                txId = txId,
                                type = TransactionType.PIX.name,
                                status = TransactionStatus.PENDING.name,
                                grossCents = cents,
                                feeCents = 0L,
                                netCents = cents,
                                description = state.description.trim(),
                                pixPayload = payload
                            )
                        )
                        _uiState.update {
                            it.copy(
                                activePixCharge = ActivePixCharge(
                                    transactionId = id,
                                    txId = txId,
                                    amountCents = cents,
                                    description = state.description.trim(),
                                    payload = payload
                                )
                            )
                        }
                    }
                }.onFailure { err ->
                    emitMessage(err.message ?: "Chave Pix inválida.")
                    onNeedPixSetup()
                }
            }
            ChargeMethod.CREDIT -> {
                val feeBps = currentSettings.feeBpsForCredit(state.installments)
                val fee = Formatters.computeFeeCents(cents, feeBps)
                val net = Formatters.computeNetCents(cents, feeBps)
                _uiState.update {
                    it.copy(
                        activeCardCharge = ActiveCardCharge(
                            method = ChargeMethod.CREDIT,
                            amountCents = cents,
                            installments = state.installments,
                            feeCents = fee,
                            netCents = net,
                            description = state.description.trim()
                        )
                    )
                }
            }
            ChargeMethod.DEBIT -> {
                val fee = Formatters.computeFeeCents(cents, currentSettings.debitFeeBps)
                val net = Formatters.computeNetCents(cents, currentSettings.debitFeeBps)
                _uiState.update {
                    it.copy(
                        activeCardCharge = ActiveCardCharge(
                            method = ChargeMethod.DEBIT,
                            amountCents = cents,
                            installments = 1,
                            feeCents = fee,
                            netCents = net,
                            description = state.description.trim()
                        )
                    )
                }
            }
            ChargeMethod.CASH -> {
                _uiState.update {
                    it.copy(
                        activeCashCharge = ActiveCashCharge(
                            amountCents = cents,
                            description = state.description.trim(),
                            receivedCents = cents
                        )
                    )
                }
            }
        }
    }

    fun confirmActivePix() {
        val active = _uiState.value.activePixCharge ?: return
        viewModelScope.launch {
            repository.updateTransactionStatus(active.transactionId, TransactionStatus.CONFIRMED)
            _uiState.update {
                it.copy(
                    rawDigits = "",
                    description = "",
                    activePixCharge = active.copy(isConfirmed = true)
                )
            }
            emitMessage("Pagamento Pix confirmado no caixa!")
        }
    }

    fun cancelActivePix() {
        val active = _uiState.value.activePixCharge ?: return
        if (!active.isConfirmed) {
            viewModelScope.launch {
                repository.updateTransactionStatus(active.transactionId, TransactionStatus.CANCELLED)
            }
        }
        _uiState.update { it.copy(activePixCharge = null) }
    }

    fun dismissActivePix() {
        _uiState.update { it.copy(activePixCharge = null) }
    }

    fun reopenPendingPix(tx: TransactionEntity) {
        if (tx.txType == TransactionType.PIX && tx.pixPayload.isNotBlank()) {
            _uiState.update {
                it.copy(
                    selectedReceipt = null,
                    activePixCharge = ActivePixCharge(
                        transactionId = tx.id,
                        txId = tx.txId,
                        amountCents = tx.grossCents,
                        description = tx.description,
                        payload = tx.pixPayload,
                        isConfirmed = tx.txStatus == TransactionStatus.CONFIRMED
                    )
                )
            }
        }
    }

    fun confirmCardCharge() {
        val active = _uiState.value.activeCardCharge ?: return
        viewModelScope.launch {
            val type = if (active.method == ChargeMethod.CREDIT) TransactionType.CREDIT else TransactionType.DEBIT
            val entity = TransactionEntity(
                txId = PixPayloadBuilder.generateTxId("CRD"),
                type = type.name,
                status = TransactionStatus.CONFIRMED.name,
                grossCents = active.amountCents,
                feeCents = active.feeCents,
                netCents = active.netCents,
                installments = active.installments,
                description = active.description
            )
            val id = repository.insertTransaction(entity)
            _uiState.update {
                it.copy(
                    rawDigits = "",
                    description = "",
                    activeCardCharge = active.copy(completedTx = entity.copy(id = id))
                )
            }
            emitMessage("Venda no ${type.label} registrada!")
        }
    }

    fun dismissCardCharge() {
        _uiState.update { it.copy(activeCardCharge = null) }
    }

    fun updateCashReceived(receivedCents: Long) {
        _uiState.update { state ->
            state.copy(activeCashCharge = state.activeCashCharge?.copy(receivedCents = receivedCents.coerceAtLeast(0L)))
        }
    }

    fun confirmCashCharge() {
        val active = _uiState.value.activeCashCharge ?: return
        viewModelScope.launch {
            val entity = TransactionEntity(
                txId = PixPayloadBuilder.generateTxId("DIN"),
                type = TransactionType.CASH.name,
                status = TransactionStatus.CONFIRMED.name,
                grossCents = active.amountCents,
                feeCents = 0L,
                netCents = active.amountCents,
                description = active.description
            )
            val id = repository.insertTransaction(entity)
            _uiState.update {
                it.copy(
                    rawDigits = "",
                    description = "",
                    activeCashCharge = active.copy(completedTx = entity.copy(id = id))
                )
            }
            emitMessage("Venda em dinheiro registrada!")
        }
    }

    fun dismissCashCharge() {
        _uiState.update { it.copy(activeCashCharge = null) }
    }

    // --- Bank Transfer & PIN Security ---

    fun requestPinSetup(onComplete: () -> Unit = {}) {
        _uiState.update { it.copy(pinModalRequest = PinModalRequest.Setup(onComplete = onComplete)) }
    }

    fun requestPinChange() {
        _uiState.update { it.copy(pinModalRequest = PinModalRequest.Change) }
    }

    fun requestPinVerify(title: String, subtitle: String, onVerified: () -> Unit) {
        _uiState.update {
            it.copy(pinModalRequest = PinModalRequest.Verify(title, subtitle, onVerified))
        }
    }

    fun dismissPinModal() {
        _uiState.update { it.copy(pinModalRequest = null) }
    }

    fun saveNewPin(pin: String): Result<Unit> = repository.setPin(pin)

    fun verifyPin(pin: String): PinVerifyResult = repository.verifyPin(pin)

    fun isWeakPin(pin: String): Boolean = repository.isWeakPin(pin)

    fun initiateBankTransfer(
        amountCents: Long,
        note: String,
        onNeedBankConfig: () -> Unit
    ) {
        val s = settings.value
        if (!s.isBankDestinationConfigured) {
            emitMessage("Cadastre a conta bancária ou chave Pix de destino primeiro.")
            onNeedBankConfig()
            return
        }
        val available = balanceSummary.value.availableCents
        if (amountCents <= 0L) {
            emitMessage("Informe um valor válido para envio.")
            return
        }
        if (amountCents > available) {
            emitMessage("Saldo disponível insuficiente (${Formatters.formatBrlFromCents(available)}).")
            return
        }

        val proceedAfterPin: () -> Unit = {
            requestPinVerify(
                title = "Autorizar envio ao banco",
                subtitle = "${Formatters.formatBrlFromCents(amountCents)} para ${s.bankName}"
            ) {
                executeBankTransferOrder(amountCents, note)
            }
        }

        if (!pinSecurityState.value.isPinConfigured) {
            _uiState.update {
                it.copy(
                    pinModalRequest = PinModalRequest.Setup(
                        title = "Crie seu PIN bancário",
                        onComplete = proceedAfterPin
                    )
                )
            }
        } else {
            proceedAfterPin()
        }
    }

    private fun executeBankTransferOrder(amountCents: Long, note: String) {
        val s = settings.value
        val txId = PixPayloadBuilder.generateTxId("REP")
        val transferPixPayload = if (s.isBankPixValid) {
            PixPayloadBuilder.buildPayload(
                pixKeyType = s.bankPixKeyType,
                pixKey = s.bankPixKey,
                merchantName = s.bankHolder.ifBlank { s.merchantName.ifBlank { "TITULAR" } },
                merchantCity = s.merchantCity,
                amountCents = amountCents,
                txId = txId,
                description = note.ifBlank { "REPASSE PONTOPIX" }
            ).getOrDefault("")
        } else {
            ""
        }

        val entity = TransactionEntity(
            txId = txId,
            type = TransactionType.BANK_TRANSFER.name,
            status = TransactionStatus.PENDING.name,
            grossCents = amountCents,
            feeCents = 0L,
            netCents = amountCents,
            description = note.trim(),
            pixPayload = transferPixPayload,
            destinationSummary = s.destinationSummary(),
            pinAuthorized = true
        )
        viewModelScope.launch {
            val id = repository.insertTransaction(entity)
            _uiState.update {
                it.copy(
                    pinModalRequest = null,
                    lastCompletedTransfer = entity.copy(id = id)
                )
            }
            emitMessage("Ordem autorizada por PIN! Conclua no app do seu banco.")
        }
    }

    fun dismissTransferReceipt() {
        _uiState.update { it.copy(lastCompletedTransfer = null) }
    }

    fun markBankTransferSettled(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransactionStatus(tx.id, TransactionStatus.SETTLED_BANK)
            _uiState.update { state ->
                val updatedTx = tx.copy(status = TransactionStatus.SETTLED_BANK.name)
                state.copy(
                    selectedReceipt = if (state.selectedReceipt?.id == tx.id) updatedTx else state.selectedReceipt,
                    lastCompletedTransfer = if (state.lastCompletedTransfer?.id == tx.id) updatedTx else state.lastCompletedTransfer
                )
            }
            emitMessage("Repasse marcado como concluído no banco.")
        }
    }

    // --- Ledger / Receipts ---

    fun openReceipt(tx: TransactionEntity) {
        _uiState.update { it.copy(selectedReceipt = tx) }
    }

    fun dismissReceipt() {
        _uiState.update { it.copy(selectedReceipt = null) }
    }

    fun confirmPendingTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransactionStatus(tx.id, TransactionStatus.CONFIRMED)
            _uiState.update {
                it.copy(selectedReceipt = tx.copy(status = TransactionStatus.CONFIRMED.name))
            }
            emitMessage("Recebimento confirmado!")
        }
    }

    fun cancelTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransactionStatus(tx.id, TransactionStatus.CANCELLED)
            _uiState.update {
                it.copy(selectedReceipt = tx.copy(status = TransactionStatus.CANCELLED.name))
            }
            emitMessage("Registro cancelado.")
        }
    }

    fun requestRefund(tx: TransactionEntity) {
        val requirePin = settings.value.requirePinForRefund && pinSecurityState.value.isPinConfigured
        val performRefund = {
            viewModelScope.launch {
                repository.updateTransactionStatus(tx.id, TransactionStatus.REFUNDED)
                _uiState.update {
                    it.copy(
                        pinModalRequest = null,
                        selectedReceipt = tx.copy(status = TransactionStatus.REFUNDED.name)
                    )
                }
                emitMessage("Venda estornada no caixa local.")
            }
            Unit
        }
        if (requirePin) {
            requestPinVerify(
                title = "Estornar venda",
                subtitle = "Confirme seu PIN para estornar ${Formatters.formatBrlFromCents(tx.grossCents)}"
            ) { performRefund() }
        } else {
            performRefund()
        }
    }

    // --- Settings ---

    fun updateSettings(transform: (MerchantSettings) -> MerchantSettings) {
        repository.updateSettings(transform)
    }

    fun toggleHideBalance() {
        repository.updateSettings { it.copy(hideBalance = !it.hideBalance) }
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch { _messages.emit(msg) }
    }

    private fun computeBalance(list: List<TransactionEntity>): BalanceSummary {
        val now = System.currentTimeMillis()
        var confirmedInCents = 0L
        var todayGross = 0L
        var todayCount = 0
        var pendingPix = 0L
        var pendingPixCount = 0
        var transferredCents = 0L
        var pendingTransfer = 0L

        for (tx in list) {
            val status = tx.txStatus
            when (tx.txType) {
                TransactionType.BANK_TRANSFER -> {
                    when (status) {
                        TransactionStatus.PENDING -> {
                            pendingTransfer += tx.grossCents
                            transferredCents += tx.grossCents
                        }
                        TransactionStatus.SETTLED_BANK, TransactionStatus.CONFIRMED -> {
                            transferredCents += tx.grossCents
                        }
                        else -> Unit
                    }
                }
                else -> {
                    when (status) {
                        TransactionStatus.CONFIRMED -> {
                            confirmedInCents += tx.netCents
                            if (Formatters.isSameDay(tx.createdAt, now)) {
                                todayGross += tx.grossCents
                                todayCount += 1
                            }
                        }
                        TransactionStatus.PENDING -> {
                            if (tx.txType == TransactionType.PIX) {
                                pendingPix += tx.grossCents
                                pendingPixCount += 1
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
        return BalanceSummary(
            availableCents = (confirmedInCents - transferredCents).coerceAtLeast(0L),
            todaySalesGrossCents = todayGross,
            todaySalesCount = todayCount,
            pendingPixCents = pendingPix,
            pendingPixCount = pendingPixCount,
            totalTransferredCents = transferredCents,
            pendingTransferCents = pendingTransfer
        )
    }

    class Factory(private val repository: PosRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PosViewModel(repository) as T
        }
    }
}
