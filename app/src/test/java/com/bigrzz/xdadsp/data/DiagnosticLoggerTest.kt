package com.bigrzz.xdadsp.data

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticLoggerTest {
    @Test
    fun captureIsOffByDefaultAndAddressesAreExcludedUntilOptedIn() {
        val logger = DiagnosticLogger(enabled = true)
        logger.recordBluetoothDevice("CONNECT", "XDA94RB", "32:3E:AC:24:02:54")
        assertTrue(logger.exportText().contains("CONNECT").not())

        logger.startCapture()
        logger.recordBluetoothDevice("CONNECT", "XDA94RB", "32:3E:AC:24:02:54")
        logger.record("device-name=amp-32:3E:AC:24:02:54")
        assertTrue(logger.exportText().contains("address=omitted"))
        assertFalse(logger.exportText().contains("32:3E:AC:24:02:54"))

        logger.setIncludeBluetoothAddress(true)
        logger.recordBluetoothDevice("RECONNECT", "XDA94RB", "32:3E:AC:24:02:54")
        assertTrue(logger.exportText().contains("32:3E:AC:24:02:54"))
        logger.setIncludeBluetoothAddress(false)
        assertFalse(logger.exportText().contains("32:3E:AC:24:02:54"))
    }

    @Test
    fun stopPreventsFurtherCaptureAndBufferStaysWithinLimit() {
        val logger = DiagnosticLogger(enabled = true, maxBytes = 256)
        logger.startCapture()
        repeat(30) { logger.record("EVENT ${"x".repeat(80)}") }
        val bounded = logger.state.value
        assertTrue(bounded.bytesUsed <= 256)
        assertTrue(bounded.droppedEntries > 0)

        logger.stopCapture()
        val before = logger.exportText()
        logger.record("AFTER STOP")
        assertEquals(before, logger.exportText())
    }

    @Test
    fun disabledBuildCannotCaptureDiagnostics() {
        val logger = DiagnosticLogger(enabled = false)

        logger.startCapture()
        logger.record("AE01 write hex=secret")

        assertFalse(logger.state.value.available)
        assertFalse(logger.state.value.capturing)
        assertTrue(logger.state.value.entries.isEmpty())
    }

    @Test
    fun exportsUtf8TextAndCreatesParentDirectory() {
        val logger = DiagnosticLogger(enabled = true)
        logger.startCapture()
        logger.record("WRITE café")
        logger.stopCapture()
        val directory = Files.createTempDirectory("jensen-diagnostics-").toFile()
        val destination = File(directory, "nested/diagnostics.txt")

        logger.exportTo(destination)

        assertTrue(destination.readText(Charsets.UTF_8).contains("WRITE café"))
        destination.parentFile?.parentFile?.deleteRecursively()
    }
}
