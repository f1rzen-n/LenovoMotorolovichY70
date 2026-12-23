<p align="center">
  <img src="logo.png" width="128" height="128" alt="LenovoMotorolovichY70 Logo">
</p>

<h1 align="center">LenovoMotorolovichY70 v3.8</h1>

<p align="center"><b><a href="README.md">Русский</a> | English</b></p>

<p align="center">
  <a href="https://github.com/f1rzen-n"><img src="https://img.shields.io/badge/Author-nik.reneyj%20(@f1rzen--n)-blueviolet.svg" alt="Author"></a>
  <a href="#"><img src="https://img.shields.io/badge/Version-v3.8-purple.svg" alt="Version"></a>
  <a href="#"><img src="https://img.shields.io/badge/Platform-Android%2012%2B-green.svg" alt="Platform"></a>
  <a href="#"><img src="https://img.shields.io/badge/Device-Lenovo%20Legion%20Y70%20%7C%20Moto%20Edge%2070%20Max-blue.svg" alt="Device"></a>
  <a href="#"><img src="https://img.shields.io/badge/SoC-Snapdragon%208%20Gen%205-orange.svg" alt="SoC"></a>
  <a href="#"><img src="https://img.shields.io/badge/Access-Shizuku%20(No%20Root)%20%7C%20Root-red.svg" alt="Access"></a>
  <a href="#"><img src="https://img.shields.io/badge/APK%20Size-~1485%20KB-brightgreen.svg" alt="APK Size"></a>
  <a href="#"><img src="https://img.shields.io/badge/Telemetry-None%20%2F%20No%20Ads-success.svg" alt="Telemetry"></a>
  <a href="https://4pda.to/forum/index.php?showtopic=1121132"><img src="https://img.shields.io/badge/Forum-4PDA-blue.svg" alt="4PDA"></a>
</p>

<p align="center">
  A collection of system tweaks and utilities for <b>Lenovo Legion Y70</b> and <b>Motorola Edge 70 Max</b> (Android 12+).<br>
  Works through <b>Shizuku</b> (without Root) or with <b>Root</b> access (Magisk / KernelSU / APatch). No ads or analytics.
</p>

---

## Features

### 0. Live System Summary
* Shows the active settings of every module on the main screen: resolution, `DPI`, `font_scale`, refresh rate, Shizuku/Root and Quick Settings status, OLED protection modes (`DC`, `Night`, `ExtraDim`, `Black Floor`, `RGB`), battery level/temperature and Bypass, AOD, NFC, volume and silent-mode schedules, network overlay, touch response, per-app Gaming Downscale, IMS/VoWiFi SIMs and SystemUI tweaks.

### 1. Display, font and DPI
* **Resolution:** switch between QHD+ (1440p), FHD+ (1080p) and HD+ (720p).
* **Fine font and UI scaling:** adjust `font_scale` (`0.70×–1.50×`, `0.01×` steps) and the current `DPI` (`1 DPI` steps) without Root.
* **Density:** use a slider or resolution-specific presets.
* **Refresh rate:** lock 144 / 120 / 90 / 60 Hz or select automatic mode.
* **Failure protection:** automatically restore the previous resolution after 15 seconds without confirmation.
* **Quick Settings tiles:** dynamic resolution and refresh-rate tiles.

### 2. Smart Always On Display fade
* Master AOD switch (`doze_always_on`) and adaptive system AOD controls without Root, including capability detection through `framework-res`, `SystemUI` and firmware sensors, plus shortcuts to Motorola AOD and lock-screen settings.
* Configurable timeout (5 / 10 / 15 / 30 / 60 seconds), an 800 ms SurfaceControl fade through Root/Shizuku and optional AOD retention while charging. Turning the screen on cancels the animation; AOD is restored for the next lock after unlocking or opening the app. Access and write errors are shown on the screen. An enabled service automatically restarts when the app is opened. The fade starts 2 seconds after locking so it finishes before Motorola enters `DOZE_SUSPEND`; the selected timeout controls when AOD is disabled. The black layer stays until the device is fully awake to prevent Motorola from showing the clock in `DOZE_SUSPEND`, and is removed automatically when the screen turns on.

### 3. Display, eye care and OLED RGB calibration
* **DC Dimming:** hardware flicker-free mode through `/sys/class/drm/card0-DSI-1/panelDC` (Root).
* **OLED Black Floor Lift:** software black-level adjustment (`#000000 → #030303–#060606`) using ColorMatrix / HWC overlay, with a notification pause action and a `FLAG_WINDOW_IS_OBSCURED` warning on Android 12+.
* **RGB calibration (`global_color_rgb`):** R/G/B sliders and presets without Root through Shizuku.

### 4. Audio and scheduled silent mode
* Disable Bluetooth absolute volume and bypass the safe-volume limit without Root; includes the `ksu_bt_audio` module (20 volume steps with Root, developed with [serega0001](https://4pda.to/forum/index.php?showuser=3535306)).
* **Scheduled silent mode without Root:** custom profiles (`Silent`, `Vibrate`, `Do Not Disturb`), intervals crossing midnight, weekday selection and multimedia mute.
* Quick access to Motorola Multi-Volume and Dolby Atmos.

### 5. Power, battery telemetry and Bypass Charging
* Switch the power controller to battery-bypass mode through `IMotoExtendService` and real PMIC Glink nodes (`direct_power_supply`, `force_charging_disable`, `force_charger_suspend`) with Root (`KernelSU / KSU Next`).
* Detailed battery telemetry without Root: current (mA), power (W), `SoH`, charge cycles, capacity, `SoT` and power consumers.

### 6. Status-bar network speed
* Transparent upload/download overlay with camera-cutout compensation and automatic hiding at zero traffic or when the screen is off.

### 7. SystemUI tweaks, hidden RETEU settings and App Cloner
* Control status-bar icons (`icon_blacklist`), clock seconds (`clock_seconds`), gesture-bar hiding (Root) and hidden RETEU activities.
* **App Cloner without Root:** clone apps into the Android `CLONE` profile, create `×2` desktop shortcuts, automatically clean up and manually remove an empty clone profile.

### 8. Gaming Downscale, 300/360 Hz touch response and VoLTE / VoWiFi (IMS)
* **Gaming Downscale without Root:** per-app render scale from `0.30–0.90` through `am compat` and `moto_perf`.
* **300/360 Hz touch response:** `swipe_responsiveness` fix (`3→4`) by [killoe](https://4pda.to/forum/index.php?showuser=130853) with Root, plus a built-in touch-rate tester without Root.
* **VoLTE / VoWiFi / 5G SA (IMS), no Root required:** unlock `CarrierConfigManager` / `ImsMmTelManager` flags through `Instrumentation` and Shizuku/Root, create an `ims` APN when missing and reapply after reboot (`ImsBootJobService`). Idea by DmitryF.

### 9. App Debloater
* Disable preinstalled packages using Minimal, Balanced, Clean or Author presets.
* Isolate apps through AppOps without Root and restore changes in one tap.

### 10. NFC Fix
* Route NFC to the host controller (DH 0x00) for compatibility with Russian payment terminals, using the method published by [stepchansky on 4PDA](https://4pda.to/forum/index.php?showtopic=1121132&view=findpost&p=146040708).

### 11. Temp Root through external Shark
* The screen detects the firmware and exact `uname -r`, checks provider `com.shark.kty` and its SHA-256 signing certificate with explicit user trust, keeps a log and verifies Root through actual `su` output containing `uid=0` after returning from Shark.
* Power and touch Root features unlock only after confirmation. The main APK contains no exploit and performs no automatic execution.
* Only two published Motorola kernel profiles are allowed: `ab14987696` and `ab15950084`. Other versions, including the current `ab16880834`, are blocked until a matching profile is available.
* Provider: [CYB3R0ID694/Shark-Moto](https://github.com/CYB3R0ID694/Shark-Moto) (GPL-3.0). Kernel panics and reboots are possible; Play Integrity and banking-app compatibility are not guaranteed.

### 12. Russian and English interface
* The `RU/EN` button in the main-screen header switches and saves the language. The initial language follows the system locale.
* All activities, dynamic statuses, dialogs, toasts, Quick Settings and notifications are localized. Installed app names remain unchanged.
* The offline dictionary contains 1,665 strings. After changing UI text, regenerate translations with `python generate_english_strings.py`.

### 13. Tools, backup and game profiles
* JSON settings backup through SAF with typed values, format validation, preview and import confirmation; Shark trust and secrets are excluded.
* Diagnostic ZIP with device information, history, bounded logs and a shell self-test; sensitive-data cleanup and safe sharing through a read-only ContentProvider.
* History of up to 50 operations with real rollback for display/DPI/refresh rate, touch, NFC, Bypass Charging and Game Downscale.
* Manual game profiles: app, render scale, refresh rate, touch response and Bypass with save, apply and reset actions.

### 14. Material 3 Expressive and system theme
* Rounded and asymmetric accent cards, pill buttons, ripples, spring-like press feedback and shared-axis transitions.
* Dynamic Color on Android 12+, automatic light/dark theme matching the system and adaptive padding for tablets and large screens.
* Larger touch targets, updated typography and accessible disabled/loading/error states.
* Compact system summary and live-status cards, grouped sections, shared `MenuCard`/`HudStatus` styles and tighter spacing.
* A single 60/90/120/144/Auto refresh-rate selector with highlighting and an accessibility `selected` state; advanced Root and Shizuku controls follow below.

### 15. Operation verification and diagnostics in v3.8
* Refresh rate: `system/global/secure` and `user_preferred_refresh_rate` synchronization, settings readback and a requested-versus-actual display. Individual games may still cap FPS through their own code or SurfaceFlinger.
* **Root SurfaceFlinger enforcement:** a dedicated daemon based on `get/setDesiredDisplayModeSpecs` restores `primaryRanges/appRequestRanges` after per-app policy changes. Supports 60/90/120/144 Hz, PID/range readback, rate changes without restart and original-specs restoration on stop. Manual start only, with no boot autostart.
* Debloater: a moderate default preset, explicit warnings for Google Photos, Moto Gametime, Moto App and carrier components, plus partial-failure reporting.
* Diagnostic ZIP now includes bounded `display`, `batterystats` and `nfc` snapshots. NFC apply and rollback require routing readback before reporting success.
* Temp Root explicitly blocks unverified `A171WWH.15-55`; Bluetooth diagnostics show AVRCP and distinguish full from partial application.

---

## 4PDA links
* **Device topic:** [Lenovo Legion Y70 — firmware on 4PDA](https://4pda.to/forum/index.php?showtopic=1121132)
* **Application author:** [nik.reneyj (post #145909028)](https://4pda.to/forum/index.php?showtopic=1121132&view=findpost&p=145909028)
* **NFC fix method author:** [stepchansky (post #146040708)](https://4pda.to/forum/index.php?showtopic=1121132&view=findpost&p=146040708)

---

## Building

The project is compiled by a standalone Python script and requires JDK 17+.

Pipeline: `aapt2 → javac → D8 → zipalign (-p 4) → ApkSigner (v1/v2/v3) → signature and final-alignment verification`.

```bash
python build_apk.py
```

Output: `LenovoMotorolovichY70_v3.8.apk`.

---

## Requirements
* Device: Lenovo Legion Y70 or Motorola Edge 70 Max.
* Access: Shizuku (through wireless debugging) or Root.

---

## Author
* **Developer:** **nik.reneyj** ([GitHub: @f1rzen-n](https://github.com/f1rzen-n) | [4PDA: nik.reneyj](https://4pda.to/forum/index.php?showtopic=1121132&view=findpost&p=145909028))

---

## License and disclaimer

### Terms of use (MIT License)
**Copyright (c) 2026 nik.reneyj ([@f1rzen-n](https://github.com/f1rzen-n))**

The application source code is distributed under the **MIT License**. Use, study, modification, redistribution and forks are permitted for personal and open-source projects, provided that the original author (**nik.reneyj**) and a link to the repository are retained.
