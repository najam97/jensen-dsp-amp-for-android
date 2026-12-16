package com.bigrzz.xdadsp.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class SerializedBleWriterTest {
    @Test
    fun concurrentFramesNeverOverlapAtTheGattWriter() = runBlocking {
        val active = AtomicInteger()
        val maximumActive = AtomicInteger()
        val received = mutableListOf<Int>()
        val writer = SerializedBleWriter { frame ->
            val now = active.incrementAndGet()
            maximumActive.updateAndGet { maxOf(it, now) }
            delay(10)
            synchronized(received) { received += frame.single().toInt() }
            active.decrementAndGet()
        }

        coroutineScope {
            (1..8).map { value ->
                async { writer.write(byteArrayOf(value.toByte())) }
            }.awaitAll()
        }

        assertEquals(1, maximumActive.get())
        assertEquals(8, received.size)
        assertEquals((1..8).toSet(), received.toSet())
    }

    @Test
    fun writerFailureIsPropagatedToTheCaller() = runBlocking {
        val writer = SerializedBleWriter { throw IllegalStateException("GATT rejected write") }
        val error = assertThrows(IllegalStateException::class.java) {
            runBlocking { writer.write(byteArrayOf(1)) }
        }
        assertEquals("GATT rejected write", error.message)
    }
}
