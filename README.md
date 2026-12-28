<p align="center">
  <img src="assets/latch-logo.png" width="128" height="128" alt="LATCH. Logo" />
</p>

<h1 align="center">LATCH.</h1>

<p align="center">
  Industrial monochrome OLED + Liquid Glass Android utility designed to claim your earbuds in under a second on a crowded bus and block unapproved Bluetooth devices from connecting to your phone.
</p>

## Download APK

Grab the latest installable signed APK directly from **[GitHub Releases](https://github.com/kaelvossofficial-cloud/latch-android/releases/latest)**.

## How to Use

1. **Complete the In-App Visual Walkthrough**: On first launch (or anytime via the `?` icon in the top bar / **Setup → Open Guide**), swipe through the 4-step interactive guide and tap through the live checklist (**Bluetooth & Alerts**, **Battery Exemption**, and optional **Shizuku**).
2. **Star Your Primary Earbuds**: Open the **Devices** tab and tap the **★ Star** button next to your earbuds — LATCH automatically adds them to your Trusted Whitelist and sets them as the Bus Mode target.
3. **Add the Quick Settings Tile**: Swipe down twice from your notification shade → tap **Edit** → drag **LATCH Bus Mode** to your top tiles.
4. **Beat the Bus Race**: Tap **LATCH Bus Mode** (from Quick Settings or the **Guard** tab) **right before opening your earbud case**. LATCH polls your starred earbuds every `800ms`, locks A2DP/HFP audio in `<1s`, fires a crisp haptic tick, and auto-stops to save battery.
5. **Whitelist Firewall & Auto-Kick**:
   - **With Shizuku (Auto-Kick, zero root)**: Install [Shizuku](https://shizuku.rikka.app/), start it once via **Wireless Debugging**, then tap **Grant** in LATCH Setup. Unknown devices are disconnected silently in `<200ms` with one-tap **Approve Once (30m)** or **Trust Forever**.
   - **Without Shizuku (Alert-Only Fallback)**: Works out-of-the-box — fires a vibrating heads-up notification with **BT Settings**, **Approve Once**, and **Trust Forever**.
6. **Realme UI / ColorOS Tip**: In **Setup**, tap **Fix** on **Realme Battery Exemption** and **Open** on **ColorOS / Realme Auto-Launch** so the OS never stops the whitelist receiver in the background.

## Highlights

- **Nothing-Style Dot-Matrix Home Screen Widgets**: Two monochrome OLED widgets (`LATCH · Bus Pill` 3×1 and `LATCH · Control Deck` 4×2) rendered with genuine `Doto` dot-matrix typography, crimson armed rim, live counters, and 1-tap **Pin to Home Screen** from Setup.
- **Phone Top Nav Bar Controls**: Toggleable persistent status bar & top shade control bar with 1-tap **Arm Bus** and **Pause/Resume Guard** actions, plus two 1-tap Quick Settings tiles (**`LATCH Bus Mode`** and **`LATCH Guard`**) installable right from Setup.
- **Monochrome OLED + iOS-style Liquid Glass UI**: Frosted translucent surfaces, specular refraction rims, ambient breathing light, gliding spring-physics bottom dock & segmented pills, rolling dot-matrix countdown digits, and Dark OLED (`#000000`) / Light Alabaster (`#F4F4F2`) themes.
- **4-Page Interactive Visual Onboarding**: Built-in animated tutorial + live permission & battery readiness checklist.
- **800ms Fast-Claim Service (`BusModeService`)**: Short-lived `connectedDevice` foreground service (`30s` / `45s` / `60s` window).
- **Whitelist Receiver (`BtGuardReceiver` + `GuardStandbyService`)**: Enforces trusted MACs on `ACL_CONNECTED`, `A2DP`/`HFP`, and `PAIRING_REQUEST`.

## Build Locally

```bash
./gradlew testDebugUnitTest assembleRelease
```

The signed release APK is output to `app/build/outputs/apk/release/app-release.apk`.
