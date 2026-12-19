---
trigger: glob
globs: "**/car/**, **/AndroidManifest.xml, **/res/xml/automotive_app_desc.xml"
description: "Android Auto Car App Library 1.7.0 rules, manifest configuration, host validation, and template constraints."
---

# Android Auto Rules (Car App Library 1.7.0)

## 1. Dependencies (Projected Only)
- Use ONLY:
  - `androidx.car.app:app:1.7.0`
  - `androidx.car.app:app-projected:1.7.0`
- NEVER add `androidx.car.app:app-automotive` in the `:app` module (causes manifest merger conflicts with `app-projected`).

## 2. Category & Template Strategy
- Declare the `CarAppService` under category `androidx.car.app.category.POI` (NOT `NAVIGATION`), so Google Maps remains the primary navigation app on Android Auto while our dashboard opens cleanly on demand without requiring a custom map `SurfaceCallback`.
- Use `PaneTemplate` or `ListTemplate` (compatible with Car App API level 1+). Never use deprecated `MapTemplate`, `PlaceListNavigationTemplate`, or `RoutePreviewNavigationTemplate`.
- Keep the car screen strictly glanceable: max 4 rows (Radar Status, Total Saved in ₹, Cameras Skipped Today, Nearest Ahead) plus 1–2 `Action` buttons (`Arm/Standby`, `Mute Voice`).
- Observe `RadarRepository` `StateFlow` inside the `Screen`'s `lifecycleScope` and call `invalidate()` only when displayed values actually change (respect host template refresh limits).

## 3. Manifest & Host Validation
- Include `res/xml/automotive_app_desc.xml` containing `<automotiveApp><uses name="template" /></automotiveApp>` and register it via `<meta-data android:name="com.google.android.gms.car.application" android:resource="@xml/automotive_app_desc" />`.
- Register `<meta-data android:name="androidx.car.app.minCarApiLevel" android:value="1" />` (and verify against Car App 1.7.0 manifest lint during build).
- In `CarAppService.createHostValidator()`:
  - If `BuildConfig.DEBUG`: return `HostValidator.ALLOW_ALL_HOSTS_VALIDATOR`.
  - Release builds: use `HostValidator.Builder(applicationContext).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()`.
- Ensure `CarAppService` can initialize `RadarRepository` directly from `Application` without the phone `MainActivity` ever having been launched.
