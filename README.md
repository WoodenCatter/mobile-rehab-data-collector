# Mobile Rehab Data Collector

An Android platform for synchronized rehabilitation data collection, combining mobile sensor streams, local video recording with audio, frame-marker metadata, and Lab Streaming Layer (LSL) broadcasting.

This project was developed as a modernized Android data collection tool for rehabilitation and human movement research scenarios. It is designed to collect multimodal data from a smartphone while keeping video files local and sending time-aligned sensor/marker streams through LSL for downstream analysis.

## Highlights

- **Synchronized session control**: one Start Session button starts video recording, metadata logging, sensor collection, and LSL streaming together.
- **Real Android sensor streaming**: accelerometer, gravity, linear acceleration, rotation vector, light, proximity, and step count are collected through `SensorManager`.
- **Real LSL integration**: Java calls prebuilt `liblsl.so` through JNA, without adding CMake or external native build steps.
- **Local video recording**: CameraX records MP4 video with audio to the phone gallery.
- **Frame marker stream**: video frames are represented by lightweight marker metadata instead of transmitting image frames through LSL.
- **CSV verification logs**: sensor samples, recording events, and video frame markers are saved locally for offline inspection and synchronization checks.
- **Session history page**: previous sessions are discovered from metadata files and displayed in the app, including missing-file handling.

## Why This Project Matters

Rehabilitation data collection often requires multiple synchronized data sources: motion sensors, camera recordings, event markers, and external analysis software. This project explores a practical mobile-first workflow:

```text
Android phone
  -> local MP4 video with audio
  -> local CSV metadata for validation
  -> LSL streams for real-time sensor and marker data
  -> desktop tools such as pylsl or LabRecorder
```

The design keeps high-bandwidth video local while using LSL for lightweight, time-aligned data streams. This makes the system more realistic for mobile data collection, where network stability and bandwidth can be limited.

## Features

### Data Collection

- Camera preview using CameraX
- MP4 video recording with microphone audio
- Session-level metadata CSV
- Estimated video frame marker CSV
- Per-sensor CSV recording
- Foreground service for continuous sensor streaming

### LSL Streams

Each selected sensor is published as an independent LSL stream:

| Stream name | Type | Channels |
| --- | --- | --- |
| `SENDA_Accelerometer` | Sensor | 3 |
| `SENDA_Gravity` | Sensor | 3 |
| `SENDA_Linear_Acceleration` | Sensor | 3 |
| `SENDA_Rotation_Vector` | Sensor | 4 |
| `SENDA_Light` | Sensor | 1 |
| `SENDA_Proximity` | Sensor | 1 |
| `SENDA_Step_Count` | Sensor | 1 |
| `SENDA_VideoFrameMarker` | Markers | 1 string channel |

The video marker stream uses a JSON string sample containing metadata such as:

- `session_id`
- `video_filename`
- `frame_index`
- `video_time_ms`
- `elapsed_realtime_nanos`
- `system_time_ms`
- `marker_type`

### Local Files

For each session, the app creates files such as:

```text
SENDA_yyyyMMdd_HHmmss.mp4
SENDA_yyyyMMdd_HHmmss_meta.csv
SENDA_yyyyMMdd_HHmmss_frame_markers.csv
SENDA_yyyyMMdd_HHmmss_accelerometer.csv
SENDA_yyyyMMdd_HHmmss_gravity.csv
...
```

Video files are saved to the phone gallery under:

```text
Movies/NewSENDA
```

CSV files are saved in the app-specific external Movies directory.

## Architecture

```text
UI
  MainActivity
  SettingsActivity
  SessionLogsActivity

Camera
  CameraPreviewController
  RecordingMetadataWriter
  VideoFrameMarkerManager

Sensors
  SensorCollector
  SensorSample
  SensorCsvRecorder
  SensorTypeConfig

LSL
  LSL.java
  LslClient
  LslStreamManager
  LslOutletWrapper
  LslStreamDefinitions

Service
  StreamingForegroundService
  StreamingController

Data
  SettingsRepository
  SessionLogScanner
  SessionCacheCleaner
  SessionStorage
```

## Technology Stack

- Java
- Android XML/View system
- CameraX Preview and VideoCapture
- Android SensorManager
- Foreground Service
- JNA
- Lab Streaming Layer through prebuilt `liblsl.so`
- Local CSV logging

## LSL Integration Notes

This project uses:

```text
Java
  -> JNA
  -> liblsl C API
  -> prebuilt Android arm64 liblsl.so
```

The prebuilt native library is placed at:

```text
app/src/main/jniLibs/arm64-v8a/liblsl.so
```

The current project targets real Android devices using the `arm64-v8a` ABI. If other device ABIs are needed, matching `liblsl.so` files should be added under the corresponding `jniLibs` folders.

## How to Run

1. Open the project in Android Studio.
2. Use a modern Android Studio JBR environment.
3. Connect an Android phone.
4. Build and install the app from Android Studio.
5. Grant camera, microphone, notification, and sensor-related permissions when requested.
6. Open Settings and enable the desired sensor streams.
7. Tap Start Session on the main screen.
8. Use LabRecorder or a Python `pylsl` script on the same network to discover and receive LSL streams.

Example Python discovery snippet:

```python
from pylsl import resolve_streams

for stream in resolve_streams(wait_time=5):
    print(stream.name(), stream.type(), stream.channel_count(), stream.nominal_srate())
```

Example expected streams:

```text
SENDA_Accelerometer Sensor 3 50.0
SENDA_Gravity Sensor 3 50.0
SENDA_VideoFrameMarker Markers 1 0.0
```

## Current Status

Implemented:

- Camera preview
- Local MP4 recording with audio
- Session metadata CSV
- Estimated video frame markers
- Local sensor CSV files
- Real LSL sensor streams through JNA
- Real LSL video marker stream
- Settings page for sensor selection and sampling rates
- Session logs page
- Cache cleanup controls

Planned improvements:

- Reduce high-frequency debug logging during LSL sample push
- Optimize CSV flushing for long sessions
- Move large log scanning and cleanup operations to background threads
- Add more precise video frame timestamps if direct frame callbacks are introduced
- Add release APK and screenshots for easier demonstration

## Demo APK

The APK is not committed to the source repository. For portfolio sharing, the recommended approach is to upload a signed or debug demo APK to the repository's **GitHub Releases** page.

Suggested release title:

```text
v0.1.0 Demo APK
```

Suggested release asset:

```text
mobile-rehab-data-collector-demo.apk
```

## Portfolio Summary

This project demonstrates Android application development, sensor programming, CameraX video recording, foreground services, native library integration through JNA, real-time LSL data streaming, and practical multimodal data synchronization for rehabilitation-oriented data collection.

