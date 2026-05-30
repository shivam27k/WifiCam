# WifiCam

WifiCam is a simple Android app that turns an Android device into a Wi-Fi MJPEG camera. It previews the selected camera on the device, captures JPEG frames with Camera2, and serves the latest frames over HTTP so another device on the same Wi-Fi network can view the stream.

## Features

- Live camera preview using `TextureView`
- Front/back camera switching
- 720p and 1080p capture options
- MJPEG stream served from the phone on port `8080`
- Local network IP display in the app
- Unit tests for the frame buffer and MJPEG server behavior

## How It Works

The app has three main runtime pieces:

- `Camera2Manager` opens the selected Android camera, captures JPEG frames, and writes them into a shared `FrameBuffer`.
- `FrameBuffer` stores the most recent JPEG frame in an atomic reference.
- `MjpegServer` uses NanoHTTPD to expose the stream at `http://<phone-ip>:8080/video` as `multipart/x-mixed-replace`.

The main screen lets the user flip cameras, choose a resolution, start or stop the HTTP stream, and see the phone's Wi-Fi IP address.

## Requirements

- Android Studio with Android SDK installed
- Android device or emulator with Camera2 support
- Android 11 or newer device target (`minSdk 30`)
- Both the Android device and viewer device should be on the same Wi-Fi network

This project uses:

- Kotlin `2.2.10`
- Android Gradle Plugin `9.2.1`
- Compile SDK `34`
- Gradle distribution `9.4.1`
- NanoHTTPD `2.3.1`

## Project Structure

```text
.
+-- app/
|   +-- build.gradle
|   +-- src/
|       +-- main/
|       |   +-- AndroidManifest.xml
|       |   +-- java/com/wificam/
|       |   |   +-- Camera2Manager.kt
|       |   |   +-- FrameBuffer.kt
|       |   |   +-- MainActivity.kt
|       |   |   +-- MjpegServer.kt
|       |   +-- res/
|       |       +-- layout/activity_main.xml
|       |       +-- values/strings.xml
|       +-- test/java/com/wificam/
|           +-- FrameBufferTest.kt
|           +-- MjpegServerTest.kt
+-- build.gradle
+-- gradle.properties
+-- settings.gradle
```

## Setup

1. Open the project in Android Studio.
2. Let Android Studio sync the Gradle project.
3. Connect an Android device with USB debugging enabled, or start a compatible emulator.
4. Run the `app` configuration.
5. Grant the camera permission when prompted.

The repository currently includes Gradle wrapper metadata under `gradle/wrapper`, but it does not include the `gradlew` or `gradlew.bat` launcher scripts. Use Android Studio, install Gradle globally, or regenerate the wrapper scripts before using `./gradlew` commands.

## Usage

1. Launch WifiCam on the Android device.
2. Make sure the device is connected to Wi-Fi.
3. Select `720p` or `1080p`.
4. Tap `START STREAM`.
5. Open this URL from another device on the same network:

```text
http://<phone-ip>:8080/video
```

The app shows the phone IP in the format:

```text
IP: <phone-ip>:8080
```

Only the `/video` route is served. Other paths return `404`.

## Build And Test

With Android Studio:

- Build: `Build > Make Project`
- Run tests: right-click `app/src/test/java` and choose `Run Tests`

With a system Gradle install:

```powershell
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

If wrapper launchers are regenerated:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

## Permissions

The app declares these permissions:

- `CAMERA` for camera preview and capture
- `INTERNET` for serving the MJPEG stream
- `ACCESS_WIFI_STATE` and `ACCESS_NETWORK_STATE` for finding the Wi-Fi IP address

## Notes And Limitations

- The stream is intended for local network use only.
- There is no authentication or encryption on the MJPEG endpoint.
- Port `8080` must be available on the device.
- The viewer must be able to reach the Android device over the local Wi-Fi network.
- The app captures JPEG frames through Camera2, so performance depends on device camera hardware and selected resolution.
