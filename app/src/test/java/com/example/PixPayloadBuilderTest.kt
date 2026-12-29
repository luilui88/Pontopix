package com.example

import com.example.core.Formatters
import com.example.core.PixKeyType
import com.example.core.PixKeyValidation
import com.example.core.PixPayloadBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixPayloadBuilderTest {

    @Test
    fun crc16Ccitt_matchesStandardTestVector() {
        assertEquals("29B1", PixPayloadBuilder.computeCrc16Ccitt("123456789"))
    }

    @Test
    fun buildPayload_producesValidEmvCoBrCodeWithMatchingCrc() {
        val result = PixPayloadBuilder.buildPayload(
            pixKeyType = PixKeyType.EMAIL,
            pixKey = "LOJA@EXEMPLO.COM.BR",
            merchantName = "Café da Praça Ltda.",
            merchantCity = "São Paulo",
            amountCents = 12550L,
            txId = "PXP2026122901",
            description = "Pedido 42"
        )
        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()

        assertTrue(payload.startsWith("000201"))
        assertTrue(payload.contains("br.gov.bcb.pix"))
        assertTrue(payload.contains("loja@exemplo.com.br"))
        assertTrue(payload.contains("5303986"))
        assertTrue(payload.contains("5406125.50"))
        assertTrue(payload.contains("5802BR"))
        assertTrue(payload.contains("CAFE DA PRACA LTDA."))
        assertTrue(payload.contains("SAO PAULO"))
        assertTrue(payload.contains("6304"))

        val bodyWithoutCrcValue = payload.dropLast(4)
        val trailingCrc = payload.takeLast(4)
        assertEquals(PixPayloadBuilder.computeCrc16Ccitt(bodyWithoutCrcValue), trailingCrc)
    }

    @Test
    fun validatePhoneKey_normalizesBrazilianCountryCode() {
        val res = PixPayloadBuilder.validateAndNormalizeKey(PixKeyType.PHONE, "(11) 98765-4321")
        assertTrue(res is PixKeyValidation.Valid)
        assertEquals("+5511987654321", (res as PixKeyValidation.Valid).normalized)
    }

    @Test
    fun validateCpf_rejectsInvalidAndRepeatedDigits() {
        assertTrue(PixPayloadBuilder.validateAndNormalizeKey(PixKeyType.CPF, "111.111.111-11") is PixKeyValidation.Invalid)
        assertTrue(PixPayloadBuilder.validateAndNormalizeKey(PixKeyType.CPF, "123.456.789-00") is PixKeyValidation.Invalid)
        // Valid structural CPF check digits: 52998224725
        val valid = PixPayloadBuilder.validateAndNormalizeKey(PixKeyType.CPF, "529.982.247-25")
        assertTrue(valid is PixKeyValidation.Valid)
        assertEquals("52998224725", (valid as PixKeyValidation.Valid).normalized)
    }

    @Test
    fun formatters_computesCardFeesAccurately() {
        // 3.19% on R$ 100,00 = R$ 3,19 fee, R$ 96,81 net
        assertEquals(319L, Formatters.computeFeeCents(10_000L, 319))
        assertEquals(9_681L, Formatters.computeNetCents(10_000L, 319))
    }
}
