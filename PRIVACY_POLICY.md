# Privacy Policy — RoadGuard KL

**Last updated:** December 20, 2026
**Package name:** `com.kerala.roadguard`
**Developer:** Surya Dutt S (G-Sury-A)

RoadGuard KL is designed to work **completely offline** on your Android device and Android Auto.

## 1. Data We Process (On-Device Only)
- **Location data (Precise & Background Location):** When radar mode is armed (manually or when Android Auto connects), RoadGuard KL reads your device's GPS location, speed, and heading strictly **on your device** to compare against the bundled offline Kerala MVD camera database (`cameras.json`) and play local voice alerts.
- **Pass history & preferences:** Cleared camera pass logs, alert distance settings, and mute/auto-arm preferences are stored locally on your device using Android Room and DataStore.

## 2. Data We Do NOT Collect or Share
- We do **not** upload, transmit, sell, or share your GPS location or driving history with any server, cloud service, or third party.
- RoadGuard KL contains **no ads**, **no analytics SDKs**, **no crash telemetry trackers**, and **no user accounts**.
- In the **Google Play** distribution, the app contains zero self-update downloading code and requests no network access for app tracking. (Updates are delivered solely through Google Play.)

## 3. Permissions Used
- **Precise Location (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`):** Required to measure distance and forward heading cone relative to nearby cameras while armed.
- **Background Location (`ACCESS_BACKGROUND_LOCATION`):** Optional; enables alerts when Google Maps is in the foreground, the screen is off, or Android Auto connects automatically. You can revoke this at any time in Android Settings.
- **Foreground Service (`FOREGROUND_SERVICE_LOCATION`):** Keeps the armed radar status notification visible while driving.
- **Notifications (`POST_NOTIFICATIONS`):** Displays the ongoing armed radar status notification with Mute and Disarm actions.

## 4. Data Deletion
All stored pass logs and preferences remain exclusively on your phone. Clearing the app's storage or uninstalling RoadGuard KL permanently removes all local data.

## 5. Contact
For privacy questions or camera-location corrections, open an issue at:
https://github.com/G-Sury-A/RoadGuardKL/issues
