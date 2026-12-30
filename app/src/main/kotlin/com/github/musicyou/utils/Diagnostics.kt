package com.github.musicyou.utils

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.content.edit
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.PlaybackException

private const val diagnosticsPrefsName = "diagnostics"
private const val lastErrorKey = "lastError"
private const val maxStackLines = 40
private const val maxStoredChars = 8000

private val Context.diagnosticsPreferences: SharedPreferences
    get() = getSharedPreferences(diagnosticsPrefsName, Context.MODE_PRIVATE)

/**
 * Persists the most recent playback error together with enough device context to make a bug report
 * actionable. Recording never throws: diagnostics must not be able to break playback.
 */
object Diagnostics {
    @OptIn(UnstableApi::class)
    fun recordError(context: Context, error: PlaybackException?, mediaId: String? = null) {
        if (error == null) return
        runCatching {
            val recorded = DiagnosticError(
                timestamp = System.currentTimeMillis(),
                errorCode = error.errorCode,
                errorCodeName = errorCodeName(error.errorCode),
                type = error.javaClass.name,
                message = (error.message ?: error.cause?.message ?: "unknown").take(300),
                mediaId = mediaId?.take(200),
                stackTrace = trimStackTrace(error)
            )
            context.diagnosticsPreferences.edit {
                putString(lastErrorKey, encodeDiagnostic(recorded))
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun recordThrowable(context: Context, error: Throwable) {
        runCatching {
            recordError(
                context,
                PlaybackException(
                    error.message ?: error.javaClass.simpleName,
                    error,
                    PlaybackException.ERROR_CODE_UNSPECIFIED
                )
            )
        }
    }

    fun lastError(context: Context): DiagnosticError? = runCatching {
        decodeDiagnostic(context.diagnosticsPreferences.getString(lastErrorKey, null))
    }.getOrNull()

    fun clear(context: Context) {
        runCatching { context.diagnosticsPreferences.edit { remove(lastErrorKey) } }
    }

    /** Builds the shareable report: device facts first, then the last playback error if any. */
    fun buildReport(context: Context): String = buildString {
        appendLine("Music You diagnostics")
        appendLine("====================")
        appendLine("Time: ${formatTimestamp(System.currentTimeMillis())}")
        appendLine("App: ${appVersion(context)}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
        appendLine("Network: ${networkSummary(context)}")
        appendLine("Audio output: ${audioOutputSummary(context)}")
        appendLine()
        appendLine("Last playback error")
        appendLine("-------------------")
        val last = lastError(context)
        if (last != null) append(last.asText()) else appendLine("None recorded")
    }

    private fun appVersion(context: Context): String = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        "${info.versionName} ($code)"
    }.getOrDefault("unknown")

    private fun networkSummary(context: Context): String = runCatching {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching "unavailable"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = manager.activeNetwork ?: return@runCatching "offline"
            val capabilities = manager.getNetworkCapabilities(network) ?: return@runCatching "unknown"
            when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
                else -> "other"
            }
        } else {
            @Suppress("DEPRECATION")
            val info = manager.activeNetworkInfo ?: return@runCatching "offline"
            @Suppress("DEPRECATION")
            info.typeName ?: "unknown"
        }
    }.getOrDefault("unknown")

    private fun audioOutputSummary(context: Context): String = runCatching {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return@runCatching "unavailable"
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return@runCatching "unavailable"
        val outputs = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        if (outputs.isEmpty()) return@runCatching "none"
        outputs.map { deviceTypeName(it.type) }.distinct().joinToString(", ")
    }.getOrDefault("unknown")

    private fun deviceTypeName(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "earpiece"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "wired headphones"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> "bluetooth"
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE -> "usb"
        else -> "other"
    }

    private fun trimStackTrace(error: Throwable): String =
        android.util.Log.getStackTraceString(error)
            .lineSequence()
            .take(maxStackLines)
            .joinToString("\n")
            .take(maxStoredChars)

    /**
     * Human readable name for a Media3 error code, so the report does not depend on the reader
     * knowing the numeric constants.
     */
    fun errorCodeName(code: Int): String = when (code) {
        PlaybackException.ERROR_CODE_UNSPECIFIED -> "UNSPECIFIED"
        PlaybackException.ERROR_CODE_REMOTE_ERROR -> "REMOTE_ERROR"
        PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> "BEHIND_LIVE_WINDOW"
        PlaybackException.ERROR_CODE_TIMEOUT -> "TIMEOUT"
        PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK -> "FAILED_RUNTIME_CHECK"
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> "IO_UNSPECIFIED"
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "IO_NETWORK_CONNECTION_FAILED"
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "IO_NETWORK_CONNECTION_TIMEOUT"
        PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE -> "IO_INVALID_HTTP_CONTENT_TYPE"
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "IO_BAD_HTTP_STATUS"
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "IO_FILE_NOT_FOUND"
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> "IO_NO_PERMISSION"
        PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED -> "IO_CLEARTEXT_NOT_PERMITTED"
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE -> "IO_READ_POSITION_OUT_OF_RANGE"
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED -> "PARSING_CONTAINER_MALFORMED"
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> "PARSING_MANIFEST_MALFORMED"
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> "PARSING_CONTAINER_UNSUPPORTED"
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> "PARSING_MANIFEST_UNSUPPORTED"
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> "DECODER_INIT_FAILED"
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED -> "DECODER_QUERY_FAILED"
        PlaybackException.ERROR_CODE_DECODING_FAILED -> "DECODING_FAILED"
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES -> "DECODING_FORMAT_EXCEEDS_CAPABILITIES"
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> "DECODING_FORMAT_UNSUPPORTED"
        PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED -> "AUDIO_TRACK_INIT_FAILED"
        PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED -> "AUDIO_TRACK_WRITE_FAILED"
        PlaybackException.ERROR_CODE_DRM_UNSPECIFIED -> "DRM_UNSPECIFIED"
        PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED -> "DRM_SCHEME_UNSUPPORTED"
        PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED -> "DRM_PROVISIONING_FAILED"
        PlaybackException.ERROR_CODE_DRM_CONTENT_ERROR -> "DRM_CONTENT_ERROR"
        PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED -> "DRM_LICENSE_ACQUISITION_FAILED"
        PlaybackException.ERROR_CODE_DRM_LICENSE_EXPIRED -> "DRM_LICENSE_EXPIRED"
        else -> "UNKNOWN($code)"
    }
}
