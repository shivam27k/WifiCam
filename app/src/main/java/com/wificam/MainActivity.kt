package com.wificam

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.IOException
import java.net.Inet4Address

class MainActivity : AppCompatActivity() {

    private lateinit var textureView: TextureView
    private lateinit var btnFlip: Button
    private lateinit var btnStream: Button
    private lateinit var spinnerResolution: Spinner
    private lateinit var tvStatus: TextView
    private lateinit var tvIp: TextView

    private lateinit var frameBuffer: FrameBuffer
    private lateinit var camera2Manager: Camera2Manager
    private var mjpegServer: MjpegServer? = null
    private var streaming = false
    private var currentResolution = Size(1280, 720)
    private var cameraPermissionGranted = false
    private var spinnerReady = false

    companion object {
        private const val CAMERA_PERMISSION_REQUEST = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        textureView = findViewById(R.id.textureView)
        btnFlip = findViewById(R.id.btnFlip)
        btnStream = findViewById(R.id.btnStream)
        spinnerResolution = findViewById(R.id.spinnerResolution)
        tvStatus = findViewById(R.id.tvStatus)
        tvIp = findViewById(R.id.tvIp)

        frameBuffer = FrameBuffer()
        camera2Manager = Camera2Manager(this, frameBuffer)

        setupResolutionSpinner()
        setupButtons()
        checkCameraPermission()
        updateIpDisplay()
    }

    private fun setupResolutionSpinner() {
        val options = listOf("720p", "1080p")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, options)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerResolution.adapter = adapter
        spinnerResolution.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: android.view.View?, pos: Int, id: Long) {
                if (!spinnerReady) return
                currentResolution = if (pos == 0) Size(1280, 720) else Size(1920, 1080)
                camera2Manager.setResolution(currentResolution)
            }
            override fun onNothingSelected(parent: AdapterView<*>) {}
        }
    }

    private fun setupButtons() {
        btnFlip.setOnClickListener { camera2Manager.flipCamera() }
        btnStream.setOnClickListener { toggleStream() }
    }

    private fun toggleStream() {
        if (!streaming) {
            mjpegServer = MjpegServer(8080, frameBuffer)
            try {
                mjpegServer!!.start()
                streaming = true
                btnStream.text = "STOP STREAM"
                tvStatus.text = "Stream: ON"
                updateIpDisplay()
            } catch (e: IOException) {
                Toast.makeText(this, "Port 8080 already in use", Toast.LENGTH_SHORT).show()
                mjpegServer = null
            }
        } else {
            mjpegServer?.stop()
            mjpegServer = null
            streaming = false
            btnStream.text = "START STREAM"
            tvStatus.text = "Stream: OFF"
        }
    }

    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            onCameraPermissionGranted()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_REQUEST && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            onCameraPermissionGranted()
        }
    }

    private fun onCameraPermissionGranted() {
        cameraPermissionGranted = true
        btnStream.isEnabled = true
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, w: Int, h: Int) {
                surface.setDefaultBufferSize(w, h)
                camera2Manager.start(Surface(surface), currentResolution)
            }
            override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, w: Int, h: Int) {
                s.setDefaultBufferSize(w, h)
            }
            override fun onSurfaceTextureDestroyed(s: SurfaceTexture): Boolean {
                camera2Manager.stop()
                return true
            }
            override fun onSurfaceTextureUpdated(s: SurfaceTexture) {}
        }
        spinnerReady = true
        if (textureView.isAvailable) {
            camera2Manager.start(Surface(textureView.surfaceTexture!!), currentResolution)
        }
    }

    private fun updateIpDisplay() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val ip = if (isWifi) {
            cm.getLinkProperties(network!!)
                ?.linkAddresses
                ?.firstOrNull { it.address is Inet4Address }
                ?.address?.hostAddress
        } else null
        tvIp.text = if (ip != null) "IP: $ip:8080" else "IP: No WiFi"
    }

    override fun onPause() {
        super.onPause()
        camera2Manager.stop()
    }

    override fun onResume() {
        super.onResume()
        if (cameraPermissionGranted && textureView.isAvailable) {
            camera2Manager.start(Surface(textureView.surfaceTexture!!), currentResolution)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mjpegServer?.stop()
        camera2Manager.release()
    }
}
