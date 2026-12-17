[한국어](README.md) | [English](README.en.md)

# y700-gamehz

**GameHz** is a **rootless (Shizuku-powered)** Android app for the Lenovo Legion Tab Y700 Gen 5 (`TB323FU`, ZUX OS) that automatically manages display refresh rates (`60/90/120/144/165Hz`) and **Ultra HD Vision** (frame interpolation & upscaling).

## Key Features

- **Automatic Refresh Rate Switching & Restore:** Monitors `is_game_mode` and `game_helper_game_mode` to switch between your idle rate (`60/90Hz`) and in-game rate (`120/144/165Hz`), with selectable Game Power-Saving behavior (`Keep 30Hz` / `Low Clock + 60Hz` / `Low Clock + 120Hz`) and a configurable restore rate (`60/90/120/144/165Hz`) when auto mode is turned off.
- **ZuiPP 120Hz↔60Hz Oscillation Fix:** Selectively syncs `key_all_rates` and `peak_refresh_rate`, updates global interpolation/upscaling flags (`key_game_assistant_switch_interpf`, `key_game_assistant_switch_upscalef`), ignores peak-only re-triggers during normal gameplay, and detects system-side refresh rate clamping.
- **Ultra HD Vision Auto-Apply & Restore:** Invokes `lenovosr` (`zui.lsr.ILsrService.switchOnOffGameSR`) when launching supported games in `/system/etc/gpp_app_list` (70 packages) to enable frame generation and/or upscaling, and restores it to OFF on Home exit or power-saving mode.
- **Per-Game Profiles:** Configure per-app overrides in the `Ultra HD` tab for in-game refresh rate (`Default`/`120`/`144`/`165Hz`) and Ultra HD Vision (`Default`/`Force ON`/`Force OFF`, plus individual interpolation/upscaling toggles).
- **Status Bar Real-Time Power Meter (W):** Enable in the `Info` tab to display live charge/discharge wattage (`-0.0`/`+0.0` W, or a plug icon during bypass charging) directly via the status bar notification icon without screen overlays, with a selectable refresh interval (`2–10s`) and automatic pause when the screen is off.

## Requirements

- **Device:** Lenovo Legion Tab Y700 Gen 5 (`TB323FU`, ZUX OS — verified on `ZUI_18.5.10.053`)
- **Permission:** **Shizuku** (UID 2000 via Wireless Debugging or USB Debugging) — no root required
- **Build Toolchain:** JDK 17+ (local test: JDK 25 / CI: JDK 21 / Gradle 9.1.0 / AGP 9.0.1 / Compile SDK 35)

## Installation & Quick Start (End Users)

1. Download and install the latest `GameHz-v*.apk` from [GitHub Releases](https://github.com/minjae25/y700-gamehz/releases) (verify with `SHA256SUMS.txt` if desired).
2. Open **Shizuku** on your tablet and start the Shizuku service via Wireless Debugging or USB Debugging.
3. Launch **GameHz**, grant **Shizuku** and notification permissions, turn on **Auto Refresh Rate** in the `Frame` tab, and optionally enable **Ultra HD Vision** auto-apply in the `Ultra HD` tab.

## Building, Testing & Release Signing

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease -q
```

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK (R8 minified & resource-shrunk): `app/build/outputs/apk/release/`

To sign Release builds locally, create `keystore.properties` at the repository root (ignored by Git):

```properties
storeFile=path/to/gamehz-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=gamehz
keyPassword=YOUR_KEY_PASSWORD
```

## Repository Structure

```text
y700-gamehz/
├── .github/workflows/        # CI unit test/lint and tag-triggered GitHub Release workflows
├── app/                      # GameHz Android app module (Kotlin + Jetpack Compose + Shizuku AIDL)
├── gradle/                   # Gradle Wrapper
├── build.gradle.kts          # Root Gradle configuration
├── settings.gradle.kts       # Project module configuration
├── LICENSE                   # MIT License
├── README.md                 # Korean README
├── README.en.md              # English README
└── .gitignore
```

## Notes (Non-Root Ultra HD Vision Limit & Disclaimer)

- Because the native `/system/bin/gppservice` daemon enforces the read-only `/system/etc/gpp_app_list` allowlist (70 packages), games outside that list are bypassed at the system daemon level even when `lenovosr` is invoked without root.
- This is an unofficial utility for ZUX OS; future firmware OTA updates may alter system setting keys or internal service interfaces.

## Frequently Asked Questions (FAQ)

**Q. Can GameHz lock and auto-switch refresh rates on the Y700 Gen 5 without root?**
- Yes. GameHz uses Shizuku (via Wireless or USB Debugging) to switch between idle (`60/90Hz`) and in-game (`120/144/165Hz`) refresh rates without root.

**Q. Why does Ultra HD Vision (frame interpolation / upscaling) not activate for some games?**
- ZUX OS's `/system/bin/gppservice` daemon enforces the read-only `/system/etc/gpp_app_list` allowlist (70 packages), so games outside that list are bypassed at the system level.

**Q. Which device and OS version are supported?**
- Currently verified on the Lenovo Legion Tab Y700 Gen 5 (`TB323FU`, ZUX OS `ZUI_18.5.10.053`).

## License

[MIT License](LICENSE)

---

*Built with AI assistance (Google Antigravity / Gemini / Qwen-4).*
