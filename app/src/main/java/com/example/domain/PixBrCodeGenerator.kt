package com.example.domain

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.PixKeyType
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.text.Normalizer
import java.util.Locale

/**
 * Gerador oficial de Payload EMVCo BR Code (Pix Copia e Cola) segundo especificação
 * do Banco Central do Brasil, com cálculo CRC16-CCITT (polinômio 0x1021) e QR Code real via ZXing.
 */
object PixBrCodeGenerator {

    fun generatePayload(
        pixKey: String,
        merchantName: String,
        merchantCity: String,
        amount: Double,
        txId: String,
        description: String = ""
    ): String {
        val cleanKey = pixKey.trim()
        val cleanName = sanitizeAscii(merchantName).ifBlank { "CREDPIX" }.take(25)
        val cleanCity = sanitizeAscii(merchantCity).ifBlank { "SAO PAULO" }.take(15)
        val cleanTxId = sanitizeTxId(txId).ifBlank { "***" }.take(25)
        val cleanDesc = sanitizeAscii(description).take(40)

        val merchantAccountInfo = buildString {
            append(tlv("00", "br.gov.bcb.pix"))
            append(tlv("01", cleanKey))
            if (cleanDesc.isNotEmpty()) {
                append(tlv("02", cleanDesc))
            }
        }

        val additionalDataField = tlv("05", cleanTxId)

        val payloadWithoutCrc = buildString {
            append(tlv("00", "01")) // Payload Format Indicator
            append(tlv("26", merchantAccountInfo)) // Merchant Account Info (Pix)
            append(tlv("52", "0000")) // Merchant Category Code
            append(tlv("53", "986")) // Currency BRL (ISO 4217)
            if (amount > 0.0) {
                val formattedAmount = String.format(Locale.US, "%.2f", amount)
                append(tlv("54", formattedAmount))
            }
            append(tlv("58", "BR")) // Country Code
            append(tlv("59", cleanName)) // Merchant Name
            append(tlv("60", cleanCity)) // Merchant City
            append(tlv("62", additionalDataField)) // Additional Data (TXID)
            append("6304") // CRC16 header
        }

        val crc = computeCrc16(payloadWithoutCrc)
        return payloadWithoutCrc + crc
    }

    fun generateQrBitmap(payload: String, sizePx: Int = 512): Bitmap? {
        if (payload.isBlank()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 1,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
            )
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(sizePx * sizePx)
            val fgColor = Color.parseColor("#0A2E26")
            var offset = 0
            for (y in 0 until sizePx) {
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix[x, y]) fgColor else Color.WHITE
                }
                offset += sizePx
            }
            bitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    fun buildTxId(loanId: String, installmentNumber: Int): String {
        val shortLoan = loanId.filter { it.isLetterOrDigit() }.uppercase(Locale.US).take(12)
        val num = installmentNumber.toString().padStart(2, '0')
        return "CP${shortLoan}P$num".take(25)
    }

    fun buildDisbursementTxId(loanId: String): String {
        val shortLoan = loanId.filter { it.isLetterOrDigit() }.uppercase(Locale.US).take(14)
        return "CPD$shortLoan".take(25)
    }

    private fun tlv(id: String, value: String): String {
        val byteLen = value.toByteArray(Charsets.UTF_8).size
        val len = byteLen.toString().padStart(2, '0')
        return "$id$len$value"
    }

    private fun sanitizeAscii(input: String): String {
        val normalized = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
        return normalized
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^A-Za-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .uppercase(Locale.US)
    }

    private fun sanitizeTxId(input: String): String =
        input.filter { it.isLetterOrDigit() }.uppercase(Locale.US)

    /**
     * CRC-16/CCITT-FALSE (polinômio 0x1021, valor inicial 0xFFFF).
     */
    fun computeCrc16(input: String): String {
        var crc = 0xFFFF
        val bytes = input.toByteArray(Charsets.UTF_8)
        for (b in bytes) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
        }
        return crc.toString(16).uppercase(Locale.US).padStart(4, '0')
    }
}

object PixKeyValidator {

    fun validate(type: PixKeyType, rawKey: String): String? {
        val key = rawKey.trim()
        if (key.isEmpty()) return "Informe a chave Pix."
        return when (type) {
            PixKeyType.CPF -> {
                val digits = key.filter { it.isDigit() }
                if (digits.length != 11 || digits.all { it == digits[0] } || !isValidCpf(digits)) {
                    "CPF inválido. Digite os 11 dígitos válidos."
                } else null
            }
            PixKeyType.CNPJ -> {
                val digits = key.filter { it.isDigit() }
                if (digits.length != 14 || digits.all { it == digits[0] }) {
                    "CNPJ inválido. Digite 14 dígitos."
                } else null
            }
            PixKeyType.EMAIL -> {
                if (!Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(key)) {
                    "E-mail inválido."
                } else null
            }
            PixKeyType.PHONE -> {
                val digits = key.filter { it.isDigit() }
                if (digits.length < 10 || digits.length > 13) {
                    "Telefone inválido. Ex.: +5511999999999"
                } else null
            }
            PixKeyType.RANDOM -> {
                if (key.length < 20 || key.length > 77) {
                    "Chave aleatória EVP inválida."
                } else null
            }
        }
    }

    fun normalizeForPayload(type: PixKeyType, rawKey: String): String {
        val key = rawKey.trim()
        return when (type) {
            PixKeyType.CPF, PixKeyType.CNPJ -> key.filter { it.isDigit() }
            PixKeyType.PHONE -> {
                val digits = key.filter { it.isDigit() }
                if (digits.startsWith("55")) "+$digits" else "+55$digits"
            }
            PixKeyType.EMAIL -> key.lowercase(Locale.US)
            PixKeyType.RANDOM -> key
        }
    }

    private fun isValidCpf(digits: String): Boolean {
        val nums = digits.map { it - '0' }
        val sum1 = (0..8).sumOf { nums[it] * (10 - it) }
        val d1 = ((sum1 * 10) % 11).let { if (it == 10) 0 else it }
        if (nums[9] != d1) return false
        val sum2 = (0..9).sumOf { nums[it] * (11 - it) }
        val d2 = ((sum2 * 10) % 11).let { if (it == 10) 0 else it }
        return nums[10] == d2
    }
}
