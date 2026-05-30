# WifiCam — Design Spec
_Date: 2026-05-30_

## Overview

A native Android app (Kotlin, API 30+) that streams the phone camera as an MJPEG HTTP stream over WiFi. OBS consumes the stream via a Media Source URL, then exposes it to Google Meet via OBS Virtual Camera.

```
Phone Camera → Android App → WiFi (MJPEG/HTTP) → OBS Media Source → OBS Virtual Cam → Google Meet
```

## Architecture

Three focused units with clear boundaries:

### Camera2Manager
- Opens front or back camera using the Camera2 API
- Configures an `ImageReader` at the selected resolution to capture JPEG frames at ~30fps
- Delivers frames via `onImageAvailable` callback → writes to `FrameBuffer`
- Exposes `setResolution(Size)` and `flipCamera()` — both close the current session and reopen with new params
- Runs callbacks on a dedicated `HandlerThread`

### FrameBuffer
- `AtomicReference<byte[]>` holding the latest JPEG frame
- Camera2Manager writes; MjpegServer reads
- Cleared on resolution switch to avoid serving stale frames at wrong dimensions
- No locking needed — AtomicReference is sufficient for single-writer, single-reader

### MjpegServer
- NanoHTTPD subclass listening on port 8080
- Serves `GET /video` as `multipart/x-mixed-replace; boundary=boundary`
- Per-client connection: loops reading from FrameBuffer, writes multipart chunks:
  ```
  --boundary\r\n
  Content-Type: image/jpeg\r\n
  Content-Length: <n>\r\n
  \r\n
  <jpeg bytes>
  ```
- NanoHTTPD manages its own thread pool per client

## UI

Single activity, one screen. No navigation, no settings screen.

```
┌─────────────────────────┐
│   [camera preview]      │
│      (TextureView)      │
│       ~75% height       │
│                         │
│  [Flip]      [720p ▼]   │
│                         │
│  [ START STREAM ]       │
│  Stream: OFF            │
│  IP: 192.168.1.5:8080   │
└─────────────────────────┘
```

- **TextureView** — live camera preview, fills top ~75% of screen
- **Flip button** — toggles front/back camera, restarts Camera2Manager
- **Resolution dropdown** — 720p (1280×720) / 1080p (1920×1080); restarts camera capture on change
- **Start/Stop button** — starts or stops MjpegServer
- **Status bar** — stream state (ON/OFF) and phone's local WiFi IP for copying into OBS

## Data Flow

1. Camera2 captures JPEG via `ImageReader` at ~30fps
2. `onImageAvailable` writes bytes to `FrameBuffer`
3. MjpegServer loops reading `FrameBuffer` per connected client and writes multipart HTTP chunks
4. OBS connects once to `http://<phone-ip>:8080/video` and reads the continuous stream

## Error Handling

| Condition | Behavior |
|---|---|
| Camera permission missing | Prompt on first launch; Start button disabled until granted |
| WiFi disconnected | IP label shows "No WiFi"; server starts but OBS can't reach it |
| Port 8080 in use | Toast error; stream does not start |

## Threading

| Thread | Responsibility |
|---|---|
| Camera HandlerThread | Camera2 callbacks, frame delivery |
| NanoHTTPD thread pool | Per-client HTTP connection and frame streaming |
| Main thread | All UI updates via `runOnUiThread` |

## Dependencies

| Library | Purpose |
|---|---|
| NanoHTTPD | Embedded HTTP server (~50KB) |
| AndroidX Camera2 (via system API) | Camera capture |

## OBS Setup (user-facing)

1. Add **Media Source** in OBS
2. Uncheck "Local File"
3. Enter URL: `http://<phone-ip>:8080/video`
4. Start **Virtual Camera** in OBS
5. Select OBS Virtual Camera in Google Meet
