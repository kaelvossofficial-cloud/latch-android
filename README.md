# LATCH.

Industrial monochrome OLED Android utility designed to claim your earbuds in under a second on a crowded bus and block unapproved Bluetooth devices from connecting to your phone.

## Download APK

Grab the latest installable APK directly from **[GitHub Releases](https://github.com/kaelvossofficial-cloud/latch-android/releases/latest)**.

## Features

- **Quick Settings Tile (`BusModeTileService`)**: Add **LATCH Bus Mode** to your Android / Realme UI notification shade. Tap once right before opening your earbud case; subtitle updates live (`Armed · 38s` → `Claimed`).
- **Fast-Claim Loop (`BusModeService`)**: Short-lived `connectedDevice` foreground service polling your starred primary earbuds every `800ms` until audio latches or the bus window (`30s` / `45s` / `60s`) expires, then auto-stops with a crisp haptic tick.
- **Whitelist Firewall (`BtGuardReceiver` + `GuardStandbyService`)**: Monitors `ACTION_ACL_CONNECTED`, `A2DP`/`HFP` connection changes, and `ACTION_PAIRING_REQUEST` against your Jetpack DataStore MAC whitelist.
- **Shizuku Auto-Kick + Alert-Only Fallback (`BtController`)**:
  - **Auto-Kick (Shizuku enabled, zero root)**: Runs a shell-UID AIDL `UserService` (`LatchShizukuUserService`) to call privileged A2DP/HFP `connect` and `disconnect` (`<200ms`).
  - **Alert-Only (No Shizuku)**: Runs as an instant vibrating heads-up watchdog with **Approve Once**, **Trust Forever**, and **BT Settings** one-tap actions.
- **Monochrome Hardware-Utility UI**: `#000000` Dark OLED & `#F4F4F2` Light Alabaster toggle, `1dp` hairlines, bundled `Doto` + `Space Grotesk` + `JetBrains Mono` typography, and `#D71921` Signal Red reserved exclusively for armed Bus Mode and unknown-device alerts.
- **Realme UI / ColorOS Shortcuts**: Built-in 1-tap Battery Optimization Exemption and Auto-Launch shortcuts in **Setup**.

## Build Locally

```bash
./gradlew testDebugUnitTest assembleRelease
```

The signed release APK is output to `app/build/outputs/apk/release/app-release.apk`.
