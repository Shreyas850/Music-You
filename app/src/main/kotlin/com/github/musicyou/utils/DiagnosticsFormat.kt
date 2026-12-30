package com.github.musicyou.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A recorded playback failure. Kept compact so it can be stored as a single preference string and
 * pasted into a bug report. This type is deliberately free of Android dependencies so the storage
 * format is unit-testable.
 */
data class DiagnosticError(
    val timestamp: Long,
    val errorCode: Int,
    val errorCodeName: String,
    val type: String,
    val message: String,
    val mediaId: String?,
    val stackTrace: String
) {
    fun asText(): String = buildString {
        appendLine("Time: ${formatTimestamp(timestamp)}")
        appendLine("Error: $errorCodeName ($errorCode)")
        appendLine("Type: $type")
        appendLine("Message: $message")
        if (mediaId != null) appendLine("Media: $mediaId")
        if (stackTrace.isNotBlank()) {
            appendLine("Stack trace:")
            append(stackTrace)
        }
    }
}

fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return "unknown"
    return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(millis))
}

// Stored format: one record, fields separated by a unit separator so the message and stack trace
// can contain anything (newlines, colons, ...) without breaking the round trip.
private const val FIELD_SEPARATOR = "\u001F"
private const val FIELD_COUNT = 7

private fun encodeField(value: String): String =
    value.replace(FIELD_SEPARATOR, " ").replace("\n", "\\n")

private fun decodeField(value: String): String =
    value.replace("\\n", "\n")

fun encodeDiagnostic(error: DiagnosticError): String = listOf(
    error.timestamp.toString(),
    error.errorCode.toString(),
    error.errorCodeName,
    encodeField(error.type),
    encodeField(error.message),
    encodeField(error.mediaId ?: ""),
    encodeField(error.stackTrace)
).joinToString(FIELD_SEPARATOR)

fun decodeDiagnostic(value: String?): DiagnosticError? {
    if (value.isNullOrEmpty()) return null
    val parts = value.split(FIELD_SEPARATOR)
    if (parts.size < FIELD_COUNT) return null
    return DiagnosticError(
        timestamp = parts[0].toLongOrNull() ?: 0L,
        errorCode = parts[1].toIntOrNull() ?: 0,
        errorCodeName = decodeField(parts[2]),
        type = decodeField(parts[3]),
        message = decodeField(parts[4]),
        mediaId = decodeField(parts[5]).ifBlank { null },
        stackTrace = parts.drop(6).joinToString(FIELD_SEPARATOR).let(::decodeField)
    )
}
