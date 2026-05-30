package com.wificam

import java.util.concurrent.atomic.AtomicReference

class FrameBuffer {
    private val ref = AtomicReference<ByteArray?>(null)

    fun setFrame(data: ByteArray) { ref.set(data) }
    fun getLatestFrame(): ByteArray? = ref.get()
    fun clear() { ref.set(null) }

    fun waitForFrame(timeoutMs: Long): ByteArray? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val frame = ref.get()
            if (frame != null) return frame
            Thread.sleep(10)
        }
        return null
    }
}
