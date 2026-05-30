package com.wificam

import org.junit.Assert.*
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class MjpegServerTest {

    @Test
    fun `GET video returns 200 with multipart content type`() {
        val buffer = FrameBuffer()
        buffer.setFrame(ByteArray(100) { it.toByte() })
        val server = MjpegServer(19080, buffer)
        server.start()

        val conn = URL("http://localhost:19080/video").openConnection() as HttpURLConnection
        conn.connectTimeout = 2000
        conn.readTimeout = 2000
        try {
            assertEquals(200, conn.responseCode)
            assertTrue(
                "Expected multipart content type, got: ${conn.contentType}",
                conn.contentType.startsWith("multipart/x-mixed-replace")
            )
        } finally {
            conn.disconnect()
            server.stop()
        }
    }

    @Test
    fun `GET video stream contains MJPEG boundary`() {
        val buffer = FrameBuffer()
        buffer.setFrame(ByteArray(50) { 0xFF.toByte() })
        val server = MjpegServer(19081, buffer)
        server.start()

        val conn = URL("http://localhost:19081/video").openConnection() as HttpURLConnection
        conn.connectTimeout = 2000
        conn.readTimeout = 2000
        try {
            val bytes = ByteArray(512)
            val read = conn.inputStream.read(bytes)
            val content = String(bytes, 0, read, Charsets.US_ASCII)
            assertTrue("Stream should contain --boundary, got: $content", content.contains("--boundary"))
            assertTrue("Stream should contain Content-Type: image/jpeg", content.contains("Content-Type: image/jpeg"))
        } finally {
            conn.disconnect()
            server.stop()
        }
    }

    @Test
    fun `GET unknown path returns 404`() {
        val buffer = FrameBuffer()
        val server = MjpegServer(19082, buffer)
        server.start()

        val conn = URL("http://localhost:19082/unknown").openConnection() as HttpURLConnection
        conn.connectTimeout = 2000
        try {
            assertEquals(404, conn.responseCode)
        } finally {
            conn.disconnect()
            server.stop()
        }
    }
}
