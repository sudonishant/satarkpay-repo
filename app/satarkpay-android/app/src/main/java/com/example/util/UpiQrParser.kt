package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class ParsedUpiData(
    val upiId: String,
    val payeeName: String,
    val amount: Long?,
    val transactionNote: String,
    val rawContent: String,
    val isStandardUpiUri: Boolean,
    val isValidUpi: Boolean,
    val errorMessage: String? = null
)

object UpiQrParser {
    private val vpaRegex = Regex("""^[A-Za-z0-9][A-Za-z0-9._-]{0,255}@[A-Za-z][A-Za-z0-9]{1,63}$""")
    private val amountRegex = Regex("""^[0-9]+(?:\.[0-9]{1,2})?$""")

    fun isValidVpa(value: String): Boolean = vpaRegex.matches(value.trim())

    /** Accept only a valid VPA or UPI payment URI; arbitrary QR text is never treated as a payee. */
    fun parse(raw: String): ParsedUpiData {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return invalid(trimmed, "QR code is empty.")

        if (isValidVpa(trimmed)) {
            return ParsedUpiData(trimmed.lowercase(), "", null, "", trimmed, false, true)
        }

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return invalid(trimmed, "QR content is not a valid UPI payment address.")
        }
        if (!uri.scheme.equals("upi", ignoreCase = true) || !uri.host.equals("pay", ignoreCase = true)) {
            return invalid(trimmed, "Only UPI payment QR codes are accepted; no details were imported.")
        }

        val params = linkedMapOf<String, String>()
        try {
            (uri.rawQuery ?: "").split('&').filter { it.isNotEmpty() }.forEach { part ->
                val key = part.substringBefore('=').decodeQueryComponent().lowercase()
                val value = part.substringAfter('=', "").decodeQueryComponent()
                if (key in setOf("pa", "am", "cu") && params.containsKey(key)) {
                    return invalid(trimmed, "UPI QR contains duplicate payment fields; no details were imported.", standard = true)
                }
                params[key] = value
            }
        } catch (_: Exception) {
            return invalid(trimmed, "UPI QR parameters could not be decoded.", standard = true)
        }

        val pa = params["pa"]?.trim().orEmpty()
        if (!isValidVpa(pa)) {
            return invalid(trimmed, "UPI QR does not contain a valid recipient VPA.", standard = true)
        }
        val currency = params["cu"]?.trim().orEmpty()
        if (currency.isNotEmpty() && !currency.equals("INR", ignoreCase = true)) {
            return invalid(trimmed, "This screen supports INR only; no QR details were imported.", standard = true)
        }

        val amount = params["am"]?.let { rawAmount ->
            if (!amountRegex.matches(rawAmount)) {
                return invalid(trimmed, "UPI QR amount is invalid; no details were imported.", standard = true)
            }
            val parsed = try {
                BigDecimal(rawAmount)
            } catch (_: NumberFormatException) {
                return invalid(trimmed, "UPI QR amount is invalid; no details were imported.", standard = true)
            }
            if (parsed <= BigDecimal.ZERO) {
                return invalid(trimmed, "UPI QR amount must be positive; no details were imported.", standard = true)
            }
            try {
                parsed.setScale(0, RoundingMode.UNNECESSARY).longValueExact()
            } catch (_: ArithmeticException) {
                return invalid(trimmed, "This screen supports whole-rupee amounts only; enter the amount manually.", standard = true)
            }
        }

        return ParsedUpiData(
            upiId = pa.lowercase(),
            payeeName = params["pn"].orEmpty().trim(),
            amount = amount,
            transactionNote = params["tn"].orEmpty().trim(),
            rawContent = trimmed,
            isStandardUpiUri = true,
            isValidUpi = true
        )
    }

    private fun String.decodeQueryComponent(): String = URLDecoder.decode(this, StandardCharsets.UTF_8.name())

    private fun invalid(raw: String, message: String, standard: Boolean = false) =
        ParsedUpiData("", "", null, "", raw, standard, false, message)
}
