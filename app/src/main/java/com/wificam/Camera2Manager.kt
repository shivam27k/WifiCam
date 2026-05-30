package com.wificam

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.*
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface

class Camera2Manager(
    private val context: Context,
    private val frameBuffer: FrameBuffer
) {
    private enum class Facing { BACK, FRONT }

    private var facing = Facing.BACK
    private var resolution = Size(1280, 720)
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var previewSurface: Surface? = null

    private val cameraThread = HandlerThread("CameraThread").also { it.start() }
    private val cameraHandler = Handler(cameraThread.looper)
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun start(preview: Surface, res: Size = resolution) {
        previewSurface = preview
        resolution = res
        openCamera()
    }

    fun stop() {
        val latch = java.util.concurrent.CountDownLatch(1)
        cameraHandler.post {
            stopOnCameraThread()
            latch.countDown()
        }
        latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
    }

    private fun stopOnCameraThread() {
        captureSession?.close()
        captureSession = null
        cameraDevice?.close()
        cameraDevice = null
        imageReader?.close()
        imageReader = null
        frameBuffer.clear()
    }

    fun release() {
        stop()
        cameraThread.quitSafely()
    }

    fun flipCamera() {
        cameraHandler.post {
            facing = if (facing == Facing.BACK) Facing.FRONT else Facing.BACK
            stopOnCameraThread()
            if (previewSurface != null) openCamera()
        }
    }

    fun setResolution(size: Size) {
        cameraHandler.post {
            resolution = size
            stopOnCameraThread()
            if (previewSurface != null) openCamera()
        }
    }

    private fun getCameraId(): String? {
        val targetFacing = if (facing == Facing.BACK)
            CameraCharacteristics.LENS_FACING_BACK
        else
            CameraCharacteristics.LENS_FACING_FRONT

        for (id in cameraManager.cameraIdList) {
            val chars = cameraManager.getCameraCharacteristics(id)
            if (chars.get(CameraCharacteristics.LENS_FACING) == targetFacing) return id
        }
        return cameraManager.cameraIdList.firstOrNull()
    }

    @SuppressLint("MissingPermission")
    private fun openCamera() {
        val reader = ImageReader.newInstance(resolution.width, resolution.height, ImageFormat.JPEG, 2)
        imageReader = reader
        reader.setOnImageAvailableListener({ imgReader ->
            val image = imgReader.acquireLatestImage() ?: return@setOnImageAvailableListener
            val buffer = image.planes[0].buffer
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)
            frameBuffer.setFrame(bytes)
            image.close()
        }, cameraHandler)

        val cameraId = getCameraId() ?: return
        cameraManager.openCamera(cameraId, object : CameraDevice.StateCallback() {
            override fun onOpened(camera: CameraDevice) {
                cameraDevice = camera
                createSession()
            }
            override fun onDisconnected(camera: CameraDevice) {
                camera.close()
                cameraDevice = null
                captureSession = null
            }
            override fun onError(camera: CameraDevice, error: Int) {
                camera.close()
                cameraDevice = null
                captureSession = null
            }
        }, cameraHandler)
    }

    private fun createSession() {
        val device = cameraDevice ?: return
        val reader = imageReader ?: return
        val preview = previewSurface ?: return

        device.createCaptureSession(listOf(preview, reader.surface), object : CameraCaptureSession.StateCallback() {
            override fun onConfigured(session: CameraCaptureSession) {
                val currentDevice = cameraDevice ?: return
                captureSession = session
                val request = currentDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                    addTarget(preview)
                    addTarget(reader.surface)
                    set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                }
                session.setRepeatingRequest(request.build(), null, cameraHandler)
            }
            override fun onConfigureFailed(session: CameraCaptureSession) {}
        }, cameraHandler)
    }
}
