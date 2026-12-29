package com.example.core

import java.text.Normalizer
import java.util.Locale
import java.util.UUID

enum class PixKeyType(val label: String, val hint: String) {
    CPF("CPF", "000.000.000-00"),
    CNPJ("CNPJ", "00.000.000/0000-00"),
    EMAIL("E-mail", "loja@exemplo.com.br"),
    PHONE("Celular", "(11) 99999-9999"),
    EVP("Aleatória", "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx")
}

sealed interface PixKeyValidation {
    data class Valid(val normalized: String) : PixKeyValidation
    data class Invalid(val message: String) : PixKeyValidation
}

/**
 * Generates genuine Banco Central do Brasil (BCB) EMVCo QRCPS BR Code payloads
 * ("Pix Copia e Cola") with ISO/IEC 13239 CRC16-CCITT (FALSE) checksum.
 */
object PixPayloadBuilder {

    private const val PAYLOAD_FORMAT_INDICATOR = "01"
    private const val POINT_OF_INITIATION_STATIC = "11"
    private const val PIX_GUI = "br.gov.bcb.pix"
    private const val MERCHANT_CATEGORY_CODE = "0000"
    private const val CURRENCY_BRL = "986"
    private const val COUNTRY_BR = "BR"

    fun validateAndNormalizeKey(type: PixKeyType, rawKey: String): PixKeyValidation {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            return PixKeyValidation.Invalid("Informe uma chave Pix")
        }
        return when (type) {
            PixKeyType.CPF -> {
                val digits = trimmed.filter { it.isDigit() }
                if (digits.length != 11 || digits.all { it == digits[0] } || !isValidCpf(digits)) {
                    PixKeyValidation.Invalid("CPF inválido. Verifique os 11 dígitos.")
                } else {
                    PixKeyValidation.Valid(digits)
                }
            }
            PixKeyType.CNPJ -> {
                val digits = trimmed.filter { it.isDigit() }
                if (digits.length != 14 || digits.all { it == digits[0] } || !isValidCnpj(digits)) {
                    PixKeyValidation.Invalid("CNPJ inválido. Verifique os 14 dígitos.")
                } else {
                    PixKeyValidation.Valid(digits)
                }
            }
            PixKeyType.EMAIL -> {
                val email = trimmed.lowercase(Locale.ROOT)
                val valid = email.length in 5..77 &&
                    Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$").matches(email)
                if (valid) {
                    PixKeyValidation.Valid(email)
                } else {
                    PixKeyValidation.Invalid("E-mail inválido.")
                }
            }
            PixKeyType.PHONE -> {
                var digits = trimmed.filter { it.isDigit() }
                if (digits.startsWith("55") && (digits.length == 12 || digits.length == 13)) {
                    digits = digits.drop(2)
                }
                if (digits.length !in 10..11) {
                    PixKeyValidation.Invalid("Informe DDD + número (ex.: 11999999999).")
                } else {
                    PixKeyValidation.Valid("+55$digits")
                }
            }
            PixKeyType.EVP -> {
                val evp = trimmed.lowercase(Locale.ROOT)
                val uuidRegex = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
                if (uuidRegex.matches(evp)) {
                    PixKeyValidation.Valid(evp)
                } else {
                    PixKeyValidation.Invalid("Chave aleatória deve estar no formato UUID.")
                }
            }
        }
    }

    fun buildPayload(
        pixKeyType: PixKeyType,
        pixKey: String,
        merchantName: String,
        merchantCity: String,
        amountCents: Long,
        txId: String,
        description: String = ""
    ): Result<String> {
        val keyValidation = validateAndNormalizeKey(pixKeyType, pixKey)
        if (keyValidation is PixKeyValidation.Invalid) {
            return Result.failure(IllegalArgumentException(keyValidation.message))
        }
        val normalizedKey = (keyValidation as PixKeyValidation.Valid).normalized

        val cleanName = sanitizeAscii(merchantName, 25).ifEmpty { "RECEBEDOR" }
        val cleanCity = sanitizeAscii(merchantCity, 15).ifEmpty { "BRASIL" }
        val cleanTxId = sanitizeTxId(txId)
        val cleanDesc = sanitizeAscii(description, 40)

        // Field 26 must stay <= 99 chars total
        val guiField = tlv("00", PIX_GUI)
        val keyField = tlv("01", normalizedKey)
        val maxDescLen = (99 - guiField.length - keyField.length - 4).coerceAtLeast(0)
        val descField = if (cleanDesc.isNotEmpty() && maxDescLen >= 4) {
            tlv("02", cleanDesc.take(maxDescLen))
        } else {
            ""
        }
        val merchantAccountInfo = tlv("26", guiField + keyField + descField)

        val amountField = if (amountCents > 0L) {
            val formatted = String.format(Locale.US, "%.2f", amountCents / 100.0)
            tlv("54", formatted)
        } else {
            ""
        }

        val additionalData = tlv("62", tlv("05", cleanTxId))

        val payloadWithoutCrc = buildString {
            append(tlv("00", PAYLOAD_FORMAT_INDICATOR))
            append(tlv("01", POINT_OF_INITIATION_STATIC))
            append(merchantAccountInfo)
            append(tlv("52", MERCHANT_CATEGORY_CODE))
            append(tlv("53", CURRENCY_BRL))
            append(amountField)
            append(tlv("58", COUNTRY_BR))
            append(tlv("59", cleanName))
            append(tlv("60", cleanCity))
            append(additionalData)
            append("6304")
        }

        val crc = computeCrc16Ccitt(payloadWithoutCrc)
        return Result.success(payloadWithoutCrc + crc)
    }

    fun generateTxId(prefix: String = "PXP"): String {
        val raw = prefix + UUID.randomUUID().toString().replace("-", "").uppercase(Locale.ROOT)
        return raw.take(20)
    }

    fun sanitizeAscii(input: String, maxLength: Int): String {
        val normalized = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
        val noDiacritics = normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        val clean = noDiacritics
            .uppercase(Locale.ROOT)
            .replace(Regex("[^A-Z0-9 .\\-/]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return clean.take(maxLength)
    }

    private fun sanitizeTxId(txId: String): String {
        val clean = txId.filter { it.isLetterOrDigit() }.uppercase(Locale.ROOT).take(25)
        return clean.ifEmpty { "***" }
    }

    private fun tlv(id: String, value: String): String {
        val len = value.toByteArray(Charsets.UTF_8).size
        return "$id${len.toString().padStart(2, '0')}$value"
    }

    /**
     * Standard CRC16-CCITT (FALSE): polynomial 0x1021, initial value 0xFFFF.
     * Verified against "123456789" -> "29B1".
     */
    fun computeCrc16Ccitt(input: String): String {
        var crc = 0xFFFF
        val bytes = input.toByteArray(Charsets.UTF_8)
        for (b in bytes) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            for (i in 0 until 8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
        }
        return crc.toString(16).uppercase(Locale.ROOT).padStart(4, '0')
    }

    private fun isValidCpf(digits: String): Boolean {
        if (digits.length != 11) return false
        val nums = digits.map { it.digitToInt() }
        var sum1 = 0
        for (i in 0..8) sum1 += nums[i] * (10 - i)
        val d1 = ((sum1 * 10) % 11).let { if (it == 10) 0 else it }
        if (d1 != nums[9]) return false

        var sum2 = 0
        for (i in 0..9) sum2 += nums[i] * (11 - i)
        val d2 = ((sum2 * 10) % 11).let { if (it == 10) 0 else it }
        return d2 == nums[10]
    }

    private fun isValidCnpj(digits: String): Boolean {
        if (digits.length != 14) return false
        val nums = digits.map { it.digitToInt() }
        val w1 = intArrayOf(5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2)
        val w2 = intArrayOf(6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2)
        val r1 = w1.indices.sumOf { nums[it] * w1[it] } % 11
        val d1 = if (r1 < 2) 0 else 11 - r1
        if (d1 != nums[12]) return false
        val r2 = w2.indices.sumOf { nums[it] * w2[it] } % 11
        val d2 = if (r2 < 2) 0 else 11 - r2
        return d2 == nums[13]
    }
}
