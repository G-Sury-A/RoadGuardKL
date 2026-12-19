---
trigger: always_on
description: "Core Android/Kotlin toolchain, Gradle memory caps, Room schema, real dataset ingestion, radar math, and ElevenLabs audio ducking invariants."
---

# Kerala Camera Radar — Core Engineering Rules

## 1. Toolchain & Version Catalog (Strict)
- **SDK Levels:** `compileSdk = 37`, `targetSdk = 36` (Android 16 Play requirement), `minSdk = 26`.
- **Gradle & AGP:** Gradle `9.4.0`, Android Gradle Plugin `9.1.1+`.
- **AGP 9 Built-in Kotlin Rules (CRITICAL):**
  - DO NOT apply `org.jetbrains.kotlin.android` or `kotlin-android` anywhere—AGP 9 enables Kotlin built-in and throws a fatal error if the old plugin is applied.
  - DO NOT use `kapt`. Use KSP (`com.google.devtools.ksp` `2.3.4+`) for Room annotation processing.
  - DO NOT use `android { kotlinOptions { ... } }`. Use top-level `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }`.
  - Apply `org.jetbrains.kotlin.plugin.compose` matching Kotlin `2.4.10`.
- **Pinned Dependencies (`gradle/libs.versions.toml`):**
  - Jetpack Compose BOM: `androidx.compose:compose-bom:2026.12.00` (Material 3)
  - Room: `androidx.room:room-runtime:2.8.0`, `room-ktx:2.8.0`, `room-compiler:2.8.0` (via `ksp`)
  - Location: `com.google.android.gms:play-services-location:21.4.0`
  - Serialization: `org.jetbrains.kotlinx:kotlinx-serialization-json`
  - Coroutines: `kotlinx-coroutines-android` and `kotlinx-coroutines-play-services`

## 2. Build & Verification Environment
- Keep `gradle.properties` lean for 8 GB RAM machines:
  `org.gradle.jvmargs=-Xmx2g -XX:MaxMetaspaceSize=512m`
  `org.gradle.parallel=true`
  `org.gradle.caching=true`
- NEVER launch an Android Virtual Device (AVD) emulator. Verify builds strictly with `./gradlew testDebugUnitTest` and `./gradlew :app:assembleDebug`, then deploy to a connected physical Android phone via `adb install -r` or test Android Auto via the Desktop Head Unit (DHU).

## 3. Architecture & Domain Invariants
- **Single Source of Truth:** Phone UI, Background Radar Service, and Android Auto `CarAppService` MUST observe the exact same Room database (`RadarDatabase`) and `RadarRepository` via Kotlin `StateFlow`. Never duplicate camera or savings state.
- **Real Assets Only:** Always compile `app/src/main/assets/cameras.json` directly from the user-supplied files in `raw_assets/cameras/`, and wire the user-supplied ElevenLabs `.mp3` clips in `app/src/main/res/raw/`. NEVER fabricate sample coordinates or overwrite/generate placeholder audio files.
- **No Trip Detection:** Never implement Activity Recognition or trip start/stop heuristics. The radar is purely **Armed / Standby** (manual toggle or auto-armed via `CarConnection`).
- **Speed-Gated Polling:**
  - Speed < 10 km/h: low-power location updates (5–10s interval), freeze heading evaluation.
  - Speed >= 10 km/h: 1 Hz `PRIORITY_HIGH_ACCURACY` GPS with forward heading cone checks.
- **Directional Cone Filter:** Fire alerts only when a camera is within the configured alert distance (default 450 m, or dynamic speed-scaled 18s lookahead clamped to 300 m–700 m) AND the angular delta between vehicle bearing and bearing-to-camera is within `±25°`.
- **Two-Stage "Camera Skipped" State Machine (₹1,000 per save):**
  1. `ALERTED`: Camera enters forward cone -> play saved ElevenLabs `.mp3` clip -> mark `camera_id` pending.
  2. `CLEARED`: Within 90s, GPS closes within <= 65 m of the camera and then moves away for 2 consecutive GPS ticks -> insert `PassLogEntity(savedInr = 1000)` into Room (and play optional cleared clip if present).
  3. `COOLDOWN`: Lock that `camera_id` for 5 minutes so traffic jams never double-alert or double-count.
- **Audio Ducking (No TTS):** Play the pre-loaded ElevenLabs `.mp3` clips already present in `app/src/main/res/raw/` via `MediaPlayer` using `AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE` + `CONTENT_TYPE_SPEECH` and `AudioFocusRequest` with `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`. Always abandon audio focus in `OnCompletionListener` and `OnErrorListener`.

## 4. UI Direction (Phone Dashboard)
- Matte dark minimalist aesthetic: deep charcoal/basalt background (`#121110`), elevated smoked cards (`#1C1B1A`), crisp warm alabaster text (`#F2EFEA`), muted stone secondary text (`#9E9890`), restrained amber/terracotta accent (`#D46A4C`) for active radar/alerts.
- Use tabular numerals (`fontFeatureSettings = "tnum"`) for the ₹ Total Saved hero figure and live speed/distance readouts. No flashy gradients or clutter.
