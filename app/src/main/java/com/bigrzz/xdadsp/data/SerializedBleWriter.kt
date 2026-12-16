package com.bigrzz.xdadsp.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SerializedBleWriter(private val writeOne: suspend (ByteArray) -> Unit) {
    private val mutex = Mutex()

    suspend fun write(frame: ByteArray) {
        mutex.withLock { writeOne(frame) }
    }

    suspend fun writeAll(frames: List<ByteArray>) {
        for (frame in frames) write(frame)
    }
}
