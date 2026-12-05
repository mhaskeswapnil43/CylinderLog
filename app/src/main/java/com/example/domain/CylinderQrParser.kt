package com.example.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

sealed interface QrParseResult {
    data class Success(val serialNumber: String) : QrParseResult
    data class Invalid(val reason: String) : QrParseResult
}

/**
 * Extracts ONLY the cylinder serial number from industrial QR payloads that may also contain
 * manufacturing numbers, HST due dates, tare weight, test pressure, or other metadata.
 */
object CylinderQrParser {

    private val serialKeyAliases = setOf(
        "serialnumber",
        "serialno",
        "serial",
        "sn",
        "cylinderserial",
        "cylinderno",
        "cylno",
        "cylid",
        "cylinderid",
        "serialid"
    )

    private val nonSerialPrefixes = listOf(
        "mfg", "manufacturing", "hst", "due", "date", "exp", "tare",
        "pressure", "wp", "tp", "vol", "capacity", "weight", "batch", "lot"
    )

    private val urlQueryParamRegex = Regex(
        """(?:[?&])(serial(?:_?number|_?no)?|sn|cyl(?:_?no|_?id)?)=([^&#]+)""",
        RegexOption.IGNORE_CASE
    )

    private val keyValueRegex = Regex(
        """^\s*([A-Za-z0-9_./\-\s]{1,32}?)\s*[:=]\s*(.+?)\s*$"""
    )

    private val dateLikeRegex = Regex(
        """^\d{2,4}[-/]\d{1,2}(?:[-/]\d{1,4})?$"""
    )

    private val validSerialCharRegex = Regex("""^[A-Za-z0-9][A-Za-z0-9\-_/.]{1,62}[A-Za-z0-9]?$""")

    fun extractSerialNumber(rawContent: String?): QrParseResult {
        if (rawContent.isNullOrBlank()) {
            return QrParseResult.Invalid("QR code is empty")
        }

        val trimmed = rawContent.trim()

        // 1. JSON payload e.g. {"serial_number":"CYL-102","mfg_no":"M99","hst_due":"2027-08"}
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            extractFromJson(trimmed)?.let { candidate ->
                return validateCandidate(candidate)
            }
            return QrParseResult.Invalid("JSON QR code does not contain a serial number field")
        }

        // 2. URL payload e.g. https://facility.local/cylinder?sn=CYL-102&hst=2027-08
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            val match = urlQueryParamRegex.find(trimmed)
            val paramValue = match?.groupValues?.getOrNull(2)?.trim()
            return if (!paramValue.isNullOrBlank()) {
                validateCandidate(paramValue)
            } else {
                QrParseResult.Invalid("Web URL QR does not contain a cylinder serial parameter")
            }
        }

        // 3. Key-value pairs separated by newlines, semicolons, pipes, or commas
        val segments = splitSegments(trimmed)
        if (segments.size > 1 || keyValueRegex.matches(trimmed)) {
            for (segment in segments) {
                val match = keyValueRegex.matchEntire(segment) ?: continue
                val normalizedKey = normalizeKey(match.groupValues[1])
                val value = match.groupValues[2].trim()
                if (normalizedKey in serialKeyAliases && value.isNotBlank()) {
                    return validateCandidate(value)
                }
            }

            val hasAnyKeyValues = segments.any { keyValueRegex.matches(it) }
            if (hasAnyKeyValues) {
                return QrParseResult.Invalid("Could not find a serial number field in QR code")
            }

            // 4. Positional delimited format e.g. "CYL-88291|MFG-441|2027-06"
            val firstMeaningful = segments.firstOrNull { token ->
                val clean = token.trim()
                clean.isNotBlank() &&
                    !dateLikeRegex.matches(clean) &&
                    nonSerialPrefixes.none { prefix ->
                        clean.lowercase().startsWith("$prefix:") ||
                            clean.lowercase().startsWith("$prefix=")
                    }
            }
            return if (firstMeaningful != null) {
                validateCandidate(firstMeaningful.trim())
            } else {
                QrParseResult.Invalid("No valid serial number detected in delimited QR data")
            }
        }

        // 5. Plain single-value serial number
        return validateCandidate(trimmed)
    }

    private fun extractFromJson(jsonText: String): String? {
        return try {
            val element = Json.parseToJsonElement(jsonText)
            if (element !is JsonObject) return null
            for ((key, value) in element) {
                if (normalizeKey(key) in serialKeyAliases && value is JsonPrimitive) {
                    val str = value.contentOrNull?.trim()
                    if (!str.isNullOrEmpty() && !str.equals("null", ignoreCase = true)) {
                        return str
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun splitSegments(input: String): List<String> {
        val rawParts = when {
            input.contains('\n') || input.contains('\r') -> input.split('\n', '\r')
            input.contains(';') -> input.split(';')
            input.contains('|') -> input.split('|')
            input.contains(',') -> input.split(',')
            else -> listOf(input)
        }
        return rawParts.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun normalizeKey(key: String): String {
        return key.lowercase().replace(Regex("[^a-z0-9]"), "")
    }

    fun validateCandidate(rawSerial: String): QrParseResult {
        val cleaned = rawSerial.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .trim()

        if (cleaned.length < 2) {
            return QrParseResult.Invalid("Serial number is too short (minimum 2 characters)")
        }
        if (cleaned.length > 64) {
            return QrParseResult.Invalid("Serial number exceeds 64 characters")
        }
        if (cleaned.any { it.isISOControl() }) {
            return QrParseResult.Invalid("Serial number contains invalid control characters")
        }
        if (dateLikeRegex.matches(cleaned)) {
            return QrParseResult.Invalid("Detected a date instead of a cylinder serial number")
        }
        if (!validSerialCharRegex.matches(cleaned)) {
            return QrParseResult.Invalid("Serial number contains unsupported characters")
        }
        return QrParseResult.Success(cleaned.uppercase())
    }
}
