package com.bigrzz.xdadsp.data

import com.bigrzz.xdadsp.BuildConfig
import com.bigrzz.xdadsp.dsp.JlbtFrameParser
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiagnosticSnapshot(
    val available: Boolean,
    val capturing: Boolean = false,
    val includeBluetoothAddress: Boolean = false,
    val entries: List<String> = emptyList(),
    val bytesUsed: Int = 0,
    val droppedEntries: Int = 0,
)

class DiagnosticLogger(
    private val enabled: Boolean = BuildConfig.DEBUG,
    private val maxBytes: Int = MAX_LOG_BYTES,
) {
    companion object {
        const val MAX_LOG_BYTES = 512 * 1024
        private const val MAX_ENTRY_BYTES = 16 * 1024
        private val bluetoothAddressPattern =
            Regex("(?i)(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}")
    }

    private val lock = Any()
    private val entries = ArrayDeque<String>()
    private var capturing = false
    private var includeAddress = false
    private var bytesUsed = 0
    private var droppedEntries = 0
    private val mutableState = MutableStateFlow(DiagnosticSnapshot(available = enabled))
    val state: StateFlow<DiagnosticSnapshot> = mutableState.asStateFlow()
    val isCapturing: Boolean
        get() = enabled && mutableState.value.capturing

    init {
        require(maxBytes > 0) { "Diagnostic log limit must be positive." }
    }

    fun startCapture() {
        if (!enabled) return
        synchronized(lock) {
            if (capturing) return
            capturing = true
            appendLocked("CAPTURE started; Bluetooth address inclusion=${if (includeAddress) "enabled" else "omitted"}")
            publishLocked()
        }
    }

    fun stopCapture() {
        if (!enabled) return
        synchronized(lock) {
            if (!capturing) return
            appendLocked("CAPTURE stopped")
            capturing = false
            publishLocked()
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
            bytesUsed = 0
            droppedEntries = 0
            if (capturing) appendLocked("LOG cleared by user")
            publishLocked()
        }
    }

    fun setIncludeBluetoothAddress(include: Boolean) {
        if (!enabled) return
        synchronized(lock) {
            if (includeAddress == include) return
            includeAddress = include
            if (!include) redactExistingAddressesLocked()
            if (capturing) {
                appendLocked(
                    "PRIVACY Bluetooth address inclusion ${if (include) "enabled for subsequent events" else "disabled for subsequent events"}",
                )
            }
            publishLocked()
        }
    }

    fun record(message: String) {
        if (!enabled) return
        synchronized(lock) {
            if (!capturing) return
            appendLocked(message)
            publishLocked()
        }
    }

    fun recordBluetoothDevice(event: String, name: String, address: String?) {
        if (!isCapturing) return
        val loggedAddress = if (address.isNullOrBlank()) {
            "unavailable"
        } else {
            synchronized(lock) {
                if (includeAddress) address else "omitted"
            }
        }
        record("$event name=${name.ifBlank { "unnamed" }} address=$loggedAddress")
    }

    fun recordPacket(direction: String, characteristic: String, bytes: ByteArray) {
        if (!isCapturing) return
        val frames = JlbtFrameParser.parseFrames(bytes)
        val parsed = frames?.joinToString(separator = "; ") { it.describe() }
            ?: "not-a-complete-JLBT-frame"
        record(
            "$direction characteristic=$characteristic length=${bytes.size} hex=${bytes.toHex()} parsed=$parsed",
        )
    }

    fun exportText(): String = synchronized(lock) {
        buildString {
            appendLine("# Jensen DSP Android diagnostics")
            appendLine("# Raw GATT payloads may contain amplifier settings.")
            appendLine("# Bluetooth addresses: ${if (includeAddress) "included by user opt-in" else "omitted"}")
            appendLine("# This file remains local unless you explicitly share or save it.")
            entries.forEach(::appendLine)
            if (droppedEntries > 0) {
                appendLine("# Older entries omitted to enforce the ${maxBytes}-byte buffer limit: $droppedEntries")
            }
        }
    }

    @Throws(IOException::class)
    fun exportTo(destination: File) {
        val parent = destination.parentFile
            ?: throw IOException("Diagnostic export has no parent directory.")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IOException("Could not create diagnostic export directory.")
        }
        val temporary = File(parent, "${destination.name}.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(exportText().toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            if (destination.exists() && !destination.delete()) {
                throw IOException("Could not replace the previous diagnostic export.")
            }
            if (!temporary.renameTo(destination)) {
                throw IOException("Could not finalize the diagnostic export.")
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun appendLocked(message: String) {
        val safeMessage = if (includeAddress) {
            message
        } else {
            message.replace(bluetoothAddressPattern, "[MAC omitted]")
        }.replace('\r', ' ').replace('\n', ' ')
        val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
        val maxCharacters = MAX_ENTRY_BYTES / 4
        val clippedMessage = if (safeMessage.length > maxCharacters) {
            safeMessage.take(maxCharacters) + " [entry truncated]"
        } else {
            safeMessage
        }
        val entry = "$timestamp $clippedMessage"
        val entryBytes = entry.toByteArray(Charsets.UTF_8).size + 1
        while (entries.isNotEmpty() && bytesUsed + entryBytes > maxBytes) {
            val removed = entries.removeFirst()
            bytesUsed -= removed.toByteArray(Charsets.UTF_8).size + 1
            droppedEntries++
        }
        if (entryBytes > maxBytes) {
            droppedEntries++
            return
        }
        entries.addLast(entry)
        bytesUsed += entryBytes
    }

    private fun publishLocked() {
        mutableState.value = DiagnosticSnapshot(
            available = enabled,
            capturing = capturing,
            includeBluetoothAddress = includeAddress,
            entries = entries.toList(),
            bytesUsed = bytesUsed,
            droppedEntries = droppedEntries,
        )
    }

    private fun redactExistingAddressesLocked() {
        val redacted = entries.map { it.replace(bluetoothAddressPattern, "[MAC omitted]") }
        entries.clear()
        bytesUsed = 0
        redacted.forEach { entry ->
            entries.addLast(entry)
            bytesUsed += entry.toByteArray(Charsets.UTF_8).size + 1
        }
    }
}

private fun ByteArray.toHex(): String = joinToString("") { "%02X".format(it.toInt() and 0xFF) }
