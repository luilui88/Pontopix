package com.example.data

import com.example.data.local.TransactionDao
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionStatus
import com.example.data.security.PinManager
import com.example.data.security.PinSecurityState
import com.example.data.security.PinVerifyResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class PosRepository(
    private val transactionDao: TransactionDao,
    private val settingsStore: SettingsStore,
    private val pinManager: PinManager
) {
    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val settings: StateFlow<MerchantSettings> = settingsStore.settings
    val pinSecurityState: StateFlow<PinSecurityState> = pinManager.state

    suspend fun insertTransaction(entity: TransactionEntity): Long {
        return transactionDao.insert(entity)
    }

    suspend fun updateTransactionStatus(id: Long, status: TransactionStatus) {
        transactionDao.updateStatus(id, status.name)
    }

    suspend fun deleteTransaction(id: Long) {
        transactionDao.deleteById(id)
    }

    fun updateSettings(transform: (MerchantSettings) -> MerchantSettings) {
        settingsStore.update(transform)
    }

    fun setPin(pin: String): Result<Unit> = pinManager.setPin(pin)

    fun verifyPin(pin: String): PinVerifyResult = pinManager.verifyPin(pin)

    fun isWeakPin(pin: String): Boolean = pinManager.isWeakPin(pin)
}
