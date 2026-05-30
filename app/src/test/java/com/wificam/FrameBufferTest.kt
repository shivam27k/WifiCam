package com.wificam

import org.junit.Assert.*
import org.junit.Test

class FrameBufferTest {

    @Test
    fun `getLatestFrame returns null when no frame set`() {
        val buffer = FrameBuffer()
        assertNull(buffer.getLatestFrame())
    }

    @Test
    fun `setFrame stores frame retrievable by getLatestFrame`() {
        val buffer = FrameBuffer()
        val frame = byteArrayOf(1, 2, 3)
        buffer.setFrame(frame)
        assertArrayEquals(frame, buffer.getLatestFrame())
    }

    @Test
    fun `clear removes stored frame`() {
        val buffer = FrameBuffer()
        buffer.setFrame(byteArrayOf(1, 2, 3))
        buffer.clear()
        assertNull(buffer.getLatestFrame())
    }

    @Test
    fun `setFrame replaces previous frame`() {
        val buffer = FrameBuffer()
        buffer.setFrame(byteArrayOf(1, 2, 3))
        val newFrame = byteArrayOf(4, 5, 6)
        buffer.setFrame(newFrame)
        assertArrayEquals(newFrame, buffer.getLatestFrame())
    }

    @Test
    fun `waitForFrame returns frame within timeout when frame is already set`() {
        val buffer = FrameBuffer()
        val frame = byteArrayOf(7, 8, 9)
        buffer.setFrame(frame)
        val result = buffer.waitForFrame(500)
        assertNotNull(result)
        assertArrayEquals(frame, result)
    }

    @Test
    fun `waitForFrame returns null when no frame arrives within timeout`() {
        val buffer = FrameBuffer()
        val start = System.currentTimeMillis()
        val result = buffer.waitForFrame(100)
        val elapsed = System.currentTimeMillis() - start
        assertNull(result)
        assertTrue("Should have waited ~100ms but waited ${elapsed}ms", elapsed >= 90)
    }

    @Test
    fun `waitForFrame returns frame set by another thread`() {
        val buffer = FrameBuffer()
        val frame = byteArrayOf(10, 11, 12)
        Thread {
            Thread.sleep(50)
            buffer.setFrame(frame)
        }.start()
        val result = buffer.waitForFrame(500)
        assertNotNull(result)
        assertArrayEquals(frame, result)
    }
}
