package com.example.data

import android.content.Context
import com.example.core.PixKeyType
import com.example.core.PixKeyValidation
import com.example.core.PixPayloadBuilder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MerchantSettings(
    val merchantName: String = "",
    val merchantCity: String = "SAO PAULO",
    val pixKeyType: PixKeyType = PixKeyType.CPF,
    val pixKey: String = "",
    val bankName: String = "",
    val bankAgency: String = "",
    val bankAccount: String = "",
    val bankAccountType: String = "Conta Corrente",
    val bankHolder: String = "",
    val bankPixKeyType: PixKeyType = PixKeyType.CPF,
    val bankPixKey: String = "",
    val debitFeeBps: Int = 139,          // 1.39%
    val creditSpotFeeBps: Int = 319,     // 3.19%
    val creditInstallmentStepBps: Int = 149, // +1.49% per extra installment
    val requirePinForRefund: Boolean = true,
    val hideBalance: Boolean = false
) {
    val isPixConfigured: Boolean
        get() = PixPayloadBuilder.validateAndNormalizeKey(pixKeyType, pixKey) is PixKeyValidation.Valid

    val isBankDestinationConfigured: Boolean
        get() = bankName.isNotBlank() && (
            bankAccount.isNotBlank() ||
                PixPayloadBuilder.validateAndNormalizeKey(bankPixKeyType, bankPixKey) is PixKeyValidation.Valid
            )

    val isBankPixValid: Boolean
        get() = PixPayloadBuilder.validateAndNormalizeKey(bankPixKeyType, bankPixKey) is PixKeyValidation.Valid

    fun feeBpsForCredit(installments: Int): Int {
        val extra = (installments - 1).coerceAtLeast(0)
        return (creditSpotFeeBps + extra * creditInstallmentStepBps).coerceAtMost(4999)
    }

    fun destinationSummary(): String {
        val bankPart = bankName.trim().ifEmpty { "Banco não informado" }
        val accountPart = if (bankAgency.isNotBlank() && bankAccount.isNotBlank()) {
            "Ag. ${bankAgency.trim()} · Cc. ${bankAccount.trim()}"
        } else if (bankPixKey.isNotBlank()) {
            "Pix ${bankPixKeyType.label}: ${bankPixKey.trim()}"
        } else {
            "Destino pendente"
        }
        return "$bankPart — $accountPart"
    }
}

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<MerchantSettings> = _settings.asStateFlow()

    fun update(transform: (MerchantSettings) -> MerchantSettings) {
        val updated = transform(_settings.value)
        save(updated)
        _settings.value = updated
    }

    private fun load(): MerchantSettings {
        val pixType = runCatching {
            PixKeyType.valueOf(prefs.getString(KEY_PIX_TYPE, PixKeyType.CPF.name)!!)
        }.getOrDefault(PixKeyType.CPF)

        val bankPixType = runCatching {
            PixKeyType.valueOf(prefs.getString(KEY_BANK_PIX_TYPE, PixKeyType.CPF.name)!!)
        }.getOrDefault(PixKeyType.CPF)

        return MerchantSettings(
            merchantName = prefs.getString(KEY_MERCHANT_NAME, "").orEmpty(),
            merchantCity = prefs.getString(KEY_MERCHANT_CITY, "SAO PAULO").orEmpty().ifBlank { "SAO PAULO" },
            pixKeyType = pixType,
            pixKey = prefs.getString(KEY_PIX_KEY, "").orEmpty(),
            bankName = prefs.getString(KEY_BANK_NAME, "").orEmpty(),
            bankAgency = prefs.getString(KEY_BANK_AGENCY, "").orEmpty(),
            bankAccount = prefs.getString(KEY_BANK_ACCOUNT, "").orEmpty(),
            bankAccountType = prefs.getString(KEY_BANK_ACCOUNT_TYPE, "Conta Corrente").orEmpty(),
            bankHolder = prefs.getString(KEY_BANK_HOLDER, "").orEmpty(),
            bankPixKeyType = bankPixType,
            bankPixKey = prefs.getString(KEY_BANK_PIX_KEY, "").orEmpty(),
            debitFeeBps = prefs.getInt(KEY_DEBIT_FEE, 139),
            creditSpotFeeBps = prefs.getInt(KEY_CREDIT_FEE, 319),
            creditInstallmentStepBps = prefs.getInt(KEY_CREDIT_STEP_FEE, 149),
            requirePinForRefund = prefs.getBoolean(KEY_REQUIRE_PIN_REFUND, true),
            hideBalance = prefs.getBoolean(KEY_HIDE_BALANCE, false)
        )
    }

    private fun save(s: MerchantSettings) {
        prefs.edit()
            .putString(KEY_MERCHANT_NAME, s.merchantName.trim())
            .putString(KEY_MERCHANT_CITY, s.merchantCity.trim())
            .putString(KEY_PIX_TYPE, s.pixKeyType.name)
            .putString(KEY_PIX_KEY, s.pixKey.trim())
            .putString(KEY_BANK_NAME, s.bankName.trim())
            .putString(KEY_BANK_AGENCY, s.bankAgency.trim())
            .putString(KEY_BANK_ACCOUNT, s.bankAccount.trim())
            .putString(KEY_BANK_ACCOUNT_TYPE, s.bankAccountType.trim())
            .putString(KEY_BANK_HOLDER, s.bankHolder.trim())
            .putString(KEY_BANK_PIX_TYPE, s.bankPixKeyType.name)
            .putString(KEY_BANK_PIX_KEY, s.bankPixKey.trim())
            .putInt(KEY_DEBIT_FEE, s.debitFeeBps)
            .putInt(KEY_CREDIT_FEE, s.creditSpotFeeBps)
            .putInt(KEY_CREDIT_STEP_FEE, s.creditInstallmentStepBps)
            .putBoolean(KEY_REQUIRE_PIN_REFUND, s.requirePinForRefund)
            .putBoolean(KEY_HIDE_BALANCE, s.hideBalance)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "pontopix_settings"
        private const val KEY_MERCHANT_NAME = "merchant_name"
        private const val KEY_MERCHANT_CITY = "merchant_city"
        private const val KEY_PIX_TYPE = "pix_type"
        private const val KEY_PIX_KEY = "pix_key"
        private const val KEY_BANK_NAME = "bank_name"
        private const val KEY_BANK_AGENCY = "bank_agency"
        private const val KEY_BANK_ACCOUNT = "bank_account"
        private const val KEY_BANK_ACCOUNT_TYPE = "bank_account_type"
        private const val KEY_BANK_HOLDER = "bank_holder"
        private const val KEY_BANK_PIX_TYPE = "bank_pix_type"
        private const val KEY_BANK_PIX_KEY = "bank_pix_key"
        private const val KEY_DEBIT_FEE = "debit_fee_bps"
        private const val KEY_CREDIT_FEE = "credit_fee_bps"
        private const val KEY_CREDIT_STEP_FEE = "credit_step_fee_bps"
        private const val KEY_REQUIRE_PIN_REFUND = "require_pin_refund"
        private const val KEY_HIDE_BALANCE = "hide_balance"
    }
}
