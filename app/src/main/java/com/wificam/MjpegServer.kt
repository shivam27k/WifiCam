package com.wificam

import fi.iki.elonen.NanoHTTPD
import java.io.IOException
import java.io.InputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream

class MjpegServer(port: Int, private val frameBuffer: FrameBuffer) : NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response {
        if (session.uri != "/video") {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        }
        val stream = MjpegStream(frameBuffer)
        return newChunkedResponse(
            Response.Status.OK,
            "multipart/x-mixed-replace; boundary=boundary",
            stream
        )
    }
}

class MjpegStream(private val frameBuffer: FrameBuffer) : InputStream() {
    private val pipe = PipedInputStream(262144)
    private val out = PipedOutputStream(pipe)

    private val thread = Thread {
        try {
            var lastFrame: ByteArray? = null
            while (!Thread.currentThread().isInterrupted) {
                val frame = frameBuffer.waitForFrame(500) ?: continue
                if (frame === lastFrame) continue  // reference equality — skip if no new frame
                lastFrame = frame
                val header = "--boundary\r\nContent-Type: image/jpeg\r\nContent-Length: ${frame.size}\r\n\r\n"
                out.write(header.toByteArray(Charsets.US_ASCII))
                out.write(frame)
                out.write("\r\n".toByteArray(Charsets.US_ASCII))
                out.flush()
            }
        } catch (e: IOException) {
            // client disconnected — normal exit
        }
    }.also { it.isDaemon = true; it.start() }

    override fun read(): Int = pipe.read()
    override fun read(b: ByteArray, off: Int, len: Int): Int = pipe.read(b, off, len)

    override fun close() {
        thread.interrupt()
        try { out.close() } catch (e: IOException) {}
        try { pipe.close() } catch (e: IOException) {}
        super.close()
    }
}
