# Marktive: GPS Timestamp Camera

**Capture. Mark. Remember.**

Marktive (`com.aqzey.marktive`) is an open-source native Android GPS timestamp camera and field documentation app built by **Aqzey Labs** with Kotlin, Jetpack Compose, Material Design 3, and CameraX.

## Features

- **CameraX Capture**: Front/rear camera switching, tap-to-focus, pinch-to-zoom, flash (Auto/On/Off), rule-of-thirds grid, 3/5/10s shutter timer, and 4:3, 16:9, or 1:1 aspect ratios.
- **Live Watermark Preview & Rendering**: Consistent normalized watermark positioning across preview and final high-resolution output, with EXIF orientation and front-camera mirroring correction.
- **Timestamp & Network Time Check**: Captures UTC time and local timezone at shutter, with optional HTTPS Date header sync (`NETWORK_TIME_SYNCHRONIZED` vs `DEVICE_TIME_ONLY`).
- **GPS, Compass & OpenStreetMap**: Uses Google Play Services Location with Android `LocationManager` fallback, compass sensor azimuth, reverse geocoding, and an OSMDroid mini map with OpenStreetMap attribution.
- **10 Built-in Watermark Templates + Interactive Editor**: Includes Professional Timestamp, Minimalist, GPS Map Camera, Government Documentation, Field Inspection, Attendance, Construction Project, Agriculture Survey, Travel Documentation, and Custom Watermark, plus drag-and-drop positioning, HEX color fields, opacity, spacing, font family, and PNG logo upload.
- **Photo Import**: Import existing photos via Android Photo Picker without modifying the original file; outputs are labeled `Imported Photo / Foto Impor` and distinguish EXIF original time from watermark processing time.
- **Internal Gallery & Batch Export**: Grid/list toggle, search, project/source filtering, Android Sharesheet sharing, and SAF exports to PDF documentation reports, CSV metadata, and ZIP archives.
- **Projects & Activities**: Manage project profiles (organization, activity, officer, context location, logo, default template) applied automatically to captures.
- **Local Integrity Check**: Computes SHA-256 of the final saved file and encodes a Photo ID QR code for local tamper detection.
- **Offline First & Bilingual**: Full Indonesian (`id`) and English (`en`) localization, Light/Dark/System theme, and local-only storage by default.

## Tech Stack

- Kotlin 2.1.0, Jetpack Compose (BOM `2025.02.00`), Material Design 3
- CameraX `1.4.2`, Room `2.7.0`, DataStore Preferences `1.1.3`
- Google Play Services Location `21.3.0`, OSMDroid `6.1.20`
- ZXing Core `3.5.3`, Coil `2.7.0`, AndroidX ExifInterface `1.4.0`
- Minimum SDK: Android 8.0 (API 26), Compile/Target SDK: 35

## Project Structure

```text
marktive-android/
├── app/
├── gradle/
├── .github/workflows/build-apk.yml
├── docs/SIGNING.md
├── screenshots/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── README.md
├── LICENSE
├── CHANGELOG.md
├── CONTRIBUTING.md
└── PRIVACY_POLICY.md
```

## Build & Installation

### Android Studio / CLI

1. Open the `marktive-android` directory in Android Studio (Ladybug or newer) with JDK 17 and Android SDK 35.
2. Run unit tests, lint, and build debug APK:
   - Linux/macOS: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
   - Windows: `gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
3. Note: If `gradle/wrapper/gradle-wrapper.jar` is not yet generated in this repository, run `gradle wrapper --gradle-version 8.11.1` once or open in Android Studio to sync the wrapper.

## Verification & Integrity Limitations

- Local SHA-256 hashing checks whether the saved image file was modified on the device after capture. It does not independently prove capture time, GPS coordinates, or provide third-party certification.
- Network time check estimates offset from an HTTPS `Date` header when online and falls back to the device clock offline.
- Imported photos are explicitly marked `IMPORTED_PHOTO` and never presented as live camera captures.

## Third-Party Licenses

Source code in this repository is licensed under the [MIT License](LICENSE). Third-party dependencies (AndroidX, CameraX, Room, Play Services Location, OSMDroid, ZXing, Coil) remain subject to their respective open-source licenses (Apache-2.0 / Google APIs Terms).
