# StopWake

![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-FFB703?style=flat-square)
![Platform: Android](https://img.shields.io/badge/Platform-Android-2EC4B6?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![MapLibre](https://img.shields.io/badge/Maps-MapLibre_%2B_OpenStreetMap-7EBC6F?style=flat-square&logo=openstreetmap&logoColor=white)
![API 24+](https://img.shields.io/badge/API-24%2B-0B1020?style=flat-square)
![CI Build](https://img.shields.io/badge/CI-GitHub_Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white)

> **Rest easy. Never miss your stop.**  
> StopWake is an open-source Android location-based wake-up alarm built for trains, buses, and road trips—powered by OpenStreetMap (MapLibre), Android geofencing, and fully customizable arrival alerts.

---

## ✨ Features

- **Open-Source Vector Maps (Zero API Keys Required):** Interactive **MapLibre Native (OpenGL)** map picker using **OpenFreeMap** vector tiles (`fiord` dark style and `liberty` light style).
- **Live Geofence Visualization:** Adjust your wake-up radius (`300 m` – `10 km`) with real-time geodesic circles and an optional `2×` pre-arrival heads-up ring directly on the map.
- **Place Search with Fallback:** Searches stations, cities, and addresses via Android's built-in `Geocoder`, automatically falling back to rate-limited **OpenStreetMap Nominatim** search.
- **Dual-Layer Arrival Tracking:** Combines Play Services `GeofencingClient` with a foreground `location` tracking service that displays live distance remaining, ETA, and progress inside an ongoing notification.
- **Custom Wake-Up Notifications:**
  - Select per-stop alert tones (*Wake Siren*, *Station Bell*, *Soft Chime*, or *Vibrate Only*).
  - Custom haptic waveform patterns (*Heartbeat*, *Urgent Pulse*, *Long Wave*, *Gentle Tap*).
  - Gradual volume rise, configurable snooze duration (`2`, `5`, or `10 min`), and custom wake-up notes.
  - Lock-screen wake-up activity with **Dismiss** and **Snooze** controls plus notification quick actions.
- **Local-First & Offline-Ready:** Saved stops live on-device in **Room**, preferences in **DataStore**, and active geofences automatically restore after device reboot.
- **Adaptive Night-Watch UI:** Material 3 dark/light/system themes built with Jetpack Compose, supporting phones and tablets (navigation bar on compact widths, navigation rail on expanded screens).

---

## 🗺️ Open-Source Map Provider

StopWake uses **MapLibre Native** (`org.maplibre.gl:android-sdk-opengl`) paired with **OpenFreeMap** vector tiles and **© OpenStreetMap contributors** data. The map picker is isolated in `ui/components/OpenMapPicker.kt` so an alternate map provider (such as Google Maps for a separate flavor) can be swapped in cleanly later.

---

## 🔐 Permissions

| Permission | Why It's Used |
| :--- | :--- |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Accurate GPS geofencing and live distance/ETA calculation |
| `ACCESS_BACKGROUND_LOCATION` | Keeps geofence alarms active while the screen is locked |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_LOCATION` | Displays live trip monitoring notification while armed |
| `POST_NOTIFICATIONS` | Shows pre-arrival heads-up alerts and urgent wake-up notifications |
| `VIBRATE`, `WAKE_LOCK`, `USE_FULL_SCREEN_INTENT` | Reliable wake-up alerts when asleep or locked |
| `RECEIVE_BOOT_COMPLETED` | Re-registers active geofences after restarting your phone |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Loads OpenFreeMap vector tiles and Nominatim place search |

---

## 🛠️ Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material 3, Navigation Compose, Space Grotesk & Plus Jakarta Sans
- **Maps & Search:** MapLibre Native OpenGL, OpenFreeMap, Android Geocoder, OpenStreetMap Nominatim
- **Geofencing & Location:** Google Play Services Location (`GeofencingClient` + `FusedLocationProviderClient`), Foreground Service (`location`)
- **Storage:** Room Database (KSP), Jetpack DataStore Preferences
- **Build & CI:** Gradle (Kotlin DSL, Version Catalog), GitHub Actions

---

## 🚀 Building Locally

1. Clone the repository:
   ```bash
   git clone https://github.com/YOUR_USERNAME/StopWake.git
   cd StopWake
   ```
2. Open the project in Android Studio (or run via command line with JDK 21):
   ```bash
   ./gradlew :app:testDebugUnitTest
   ./gradlew :app:assembleDebug
   ```
3. No API keys or `.env` configuration are required.

---

## 📦 Automated Builds & Releases

StopWake includes a GitHub Actions workflow at `.github/workflows/android-release.yml`:

- **Pull Requests & Pushes to `main`:** Runs unit tests and uploads a debug APK artifact.
- **Version Tags (`v*`) & Manual Releases:** Builds and publishes a GitHub Release with the APK and a SHA-256 checksum.

To publish **release-signed APKs**, configure these repository secrets in GitHub (matching the `upload` key alias in `app/build.gradle.kts`):

- `KEYSTORE_BASE64` — Base64-encoded `.jks` upload keystore
- `STORE_PASSWORD` — Keystore password
- `KEY_PASSWORD` — Key password

If those secrets aren't configured yet, the pipeline gracefully publishes a debug-signed APK so releases still succeed.

> **Tip:** Replace `YOUR_USERNAME/StopWake` in this README once your repository URL is finalized, and optionally swap the CI badge to point at `https://github.com/YOUR_USERNAME/StopWake/actions/workflows/android-release.yml/badge.svg`.

---

## 🗺️ Attribution & License

- Map data © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors
- Vector tiles provided by [OpenFreeMap](https://openfreemap.org/)
- Map rendering powered by [MapLibre](https://maplibre.org/)

Licensed under the [Apache License, Version 2.0](LICENSE).
