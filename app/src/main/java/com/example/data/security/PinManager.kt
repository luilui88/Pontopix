package com.example.data.security

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PinSecurityState(
    val isPinConfigured: Boolean = false,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L
) {
    fun remainingLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val diff = lockoutUntilMillis - nowMillis
        return if (diff > 0) ((diff + 999L) / 1000L).toInt() else 0
    }
}

sealed interface PinVerifyResult {
    data object Success : PinVerifyResult
    data class WrongPin(val remainingAttempts: Int) : PinVerifyResult
    data class LockedOut(val secondsRemaining: Int) : PinVerifyResult
    data object NotConfigured : PinVerifyResult
}

/**
 * Stores only a salted PBKDF2-HMAC-SHA256 hash of the merchant's bank transfer PIN
 * inside a backup-excluded SharedPreferences file. Never stores plaintext PINs or defaults.
 */
class PinManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<PinSecurityState> = _state.asStateFlow()

    fun setPin(pin: String): Result<Unit> {
        if (!pin.all { it.isDigit() } || pin.length !in MIN_LENGTH..MAX_LENGTH) {
            return Result.failure(
                IllegalArgumentException("O PIN deve ter entre $MIN_LENGTH e $MAX_LENGTH dígitos.")
            )
        }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = deriveHash(pin, salt)
        prefs.edit()
            .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putInt(KEY_FAILED, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
        _state.value = readState()
        return Result.success(Unit)
    }

    fun verifyPin(pin: String, nowMillis: Long = System.currentTimeMillis()): PinVerifyResult {
        val current = readState()
        if (!current.isPinConfigured) return PinVerifyResult.NotConfigured

        val lockRemaining = current.remainingLockoutSeconds(nowMillis)
        if (lockRemaining > 0) {
            _state.value = current
            return PinVerifyResult.LockedOut(lockRemaining)
        }

        val storedHashB64 = prefs.getString(KEY_HASH, null) ?: return PinVerifyResult.NotConfigured
        val storedSaltB64 = prefs.getString(KEY_SALT, null) ?: return PinVerifyResult.NotConfigured

        val storedHash = Base64.decode(storedHashB64, Base64.NO_WRAP)
        val salt = Base64.decode(storedSaltB64, Base64.NO_WRAP)
        val candidateHash = deriveHash(pin, salt)

        return if (MessageDigest.isEqual(storedHash, candidateHash)) {
            prefs.edit()
                .putInt(KEY_FAILED, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .apply()
            _state.value = readState()
            PinVerifyResult.Success
        } else {
            val attempts = current.failedAttempts + 1
            if (attempts >= MAX_ATTEMPTS) {
                val lockoutUntil = nowMillis + LOCKOUT_DURATION_MS
                prefs.edit()
                    .putInt(KEY_FAILED, 0)
                    .putLong(KEY_LOCKOUT_UNTIL, lockoutUntil)
                    .apply()
                _state.value = readState()
                PinVerifyResult.LockedOut((LOCKOUT_DURATION_MS / 1000L).toInt())
            } else {
                prefs.edit().putInt(KEY_FAILED, attempts).apply()
                _state.value = readState()
                PinVerifyResult.WrongPin(MAX_ATTEMPTS - attempts)
            }
        }
    }

    fun isWeakPin(pin: String): Boolean {
        if (pin.length < MIN_LENGTH) return true
        if (pin.all { it == pin[0] }) return true
        val ascending = "0123456789"
        val descending = "9876543210"
        return ascending.contains(pin) || descending.contains(pin)
    }

    private fun readState(): PinSecurityState {
        val hasHash = !prefs.getString(KEY_HASH, null).isNullOrEmpty()
        val hasSalt = !prefs.getString(KEY_SALT, null).isNullOrEmpty()
        return PinSecurityState(
            isPinConfigured = hasHash && hasSalt,
            failedAttempts = prefs.getInt(KEY_FAILED, 0),
            lockoutUntilMillis = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        )
    }

    private fun deriveHash(pin: String, salt: ByteArray): ByteArray {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        chars.fill('\u0000')
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec)
            .encoded
    }

    companion object {
        const val MIN_LENGTH = 4
        const val MAX_LENGTH = 6
        const val MAX_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 30_000L
        private const val ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
        private const val SALT_BYTES = 16

        private const val PREFS_NAME = "pontopix_security"
        private const val KEY_HASH = "pin_hash_b64"
        private const val KEY_SALT = "pin_salt_b64"
        private const val KEY_FAILED = "pin_failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "pin_lockout_until"
    }
}
