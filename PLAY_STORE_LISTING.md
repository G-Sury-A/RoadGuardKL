# Google Play Store Submission Pack — RoadGuard KL

## 1. Store Listing Copy (Policy-Safe Road Safety Framing)
- **App Name (max 30 chars):** `RoadGuard KL`
- **Short Description (max 80 chars):** `Offline Kerala MVD camera awareness companion with voice alerts & Android Auto.`
- **Category:** Maps & Navigation (or Auto & Vehicles)
- **Full Description:**
  > RoadGuard KL is a minimalist, offline-first road safety and camera awareness companion built for Kerala drivers and riders. It runs quietly alongside Google Maps and Android Auto, delivering calm voice alerts ahead of 695 mapped Kerala MVD camera locations — with zero ads, zero accounts, and zero cloud tracking.
  >
  > **Key Features**
  > - **100% Offline Camera Database:** 695 Kerala MVD AI, speed, and legacy camera locations bundled directly on your device across all 14 districts.
  > - **Smart Directional Cone Alerts:** Speed-gated heading filtering (±25° forward cone) prevents noisy alerts from opposite lanes or parallel service roads.
  > - **Audio Ducking Voice Alerts:** Pre-loaded navigation-guidance voice clips smoothly duck Google Maps and music, then restore volume cleanly.
  > - **Native Android Auto Support:** Glanceable `PaneTemplate` dashboard (`POI` category) that sits neatly alongside Google Maps with Arm/Standby and Mute controls.
  > - **Awareness Log & Savings Tracker:** Tracks cleared camera passes locally with daily and monthly summaries.
  > - **Flag Inactive Cameras:** Tap any logged camera to mute alerts locally if it has been removed or relocated.
  > - **Privacy First:** GPS location is processed exclusively on your device and never leaves your phone.

## 2. Store Assets Generated
- **App icon (512×512 PNG):** `store_assets/play_icon_512.png`
- **Feature graphic (1024×500 PNG):** `store_assets/feature_graphic_1024x500.png`
- **Screenshots still to capture from your phone & DHU:**
  - 2–4 phone screenshots (Dashboard Armed, Dashboard Standby/Hero, Settings Sheet, Location Disclosure Sheet)
  - 1–2 Android Auto DHU screenshots (required for Android Auto opt-in)

## 3. Data Safety Form Answers
- **Does your app collect or share any required user data types?** **No** *(all location data is processed ephemerally on-device and never transmitted off the device).*
- **Privacy Policy URL:** Enable GitHub Pages on `G-Sury-A/RoadGuardKL` (`main` root or `/docs`) and link `https://g-sury-a.github.io/RoadGuardKL/PRIVACY_POLICY` (or the raw GitHub URL wrapped in Pages).

## 4. App Content Declarations (Copy-Paste Ready)

### A. `FOREGROUND_SERVICE_LOCATION`
- **Use case:** Navigation / Real-time road-safety camera proximity alerts while driving.
- **Justification:** When the user taps "Arm" (or connects Android Auto), RoadGuard KL starts a foreground location service with an ongoing low-priority notification displaying live status, speed, and Mute/Disarm buttons so voice alerts work reliably alongside Google Maps.

### B. `ACCESS_BACKGROUND_LOCATION`
- **Justification:** RoadGuard KL's core purpose is hands-free voice awareness alerts ahead of mapped Kerala MVD cameras while the driver uses Google Maps, locks the phone screen, or connects to Android Auto. The app displays a prominent in-app disclosure before requesting location permission, explaining that location is processed strictly on-device even when the app is closed or not in use. No location data is transmitted or shared.
- **Demo Video Checklist (Unlisted YouTube link required by Play Console):**
  1. Launch RoadGuard KL fresh → show the prominent **Location Disclosure Sheet** clearly readable on screen before tapping *Allow Location Access*.
  2. Grant *Allow all the time*.
  3. Tap **Standby — Tap to Arm**, show the ongoing notification with **Mute** & **Disarm** actions.
  4. Switch to **Google Maps** (or lock screen) and play **Preview Voice Alert** / show radar staying active.

## 5. Build & Upload Commands
- **Play Store signed AAB** (`play` flavor — zero `REQUEST_INSTALL_PACKAGES`):
  ```bash
  set -a && source "$HOME/.roadguard-keys/signing.env" && set +a
  JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:bundlePlayRelease --no-daemon
  ```
  Output: `app/build/outputs/bundle/playRelease/app-play-release.aab`
- **Direct OTA signed APK** (`direct` flavor — GitHub Releases + mobile data update notifications):
  ```bash
  set -a && source "$HOME/.roadguard-keys/signing.env" && set +a
  JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:assembleDirectRelease --no-daemon
  ```
  Output: `app/build/outputs/apk/direct/release/app-direct-release.apk`

## 6. Play Console Launch Checklist
1. Register developer account (\$25 one-time) + complete identity verification.
2. Create app (`com.kerala.roadguard`) → enable **Play App Signing** → upload `app-play-release.aab`.
3. Under **Form factors**, opt into **Android Auto**.
4. Upload store assets, Privacy Policy URL, Content Rating, Data Safety, and Location / FGS declarations.
5. Run **Internal Testing**, then **Closed Testing (12+ testers opted in for 14 continuous days for new personal accounts)**, then submit to **Production**.
6. Verify commercial distribution rights for your bundled ElevenLabs `.mp3` clips and Kerala MVD public dataset attribution.
