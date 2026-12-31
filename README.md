# ResCheck

A fast, open-source, zero-permission Android developer & hardware utility to inspect display, screen, adaptive window, video playback, Camera2, graphics, sensors, and platform-specific capabilities — plus built-in interactive display tests — on any Android device.

Available on Google Play: [https://play.google.com/store/apps/details?id=com.harrikirik.rescheck](https://play.google.com/store/apps/details?id=com.harrikirik.rescheck)

Project website: [https://harrikirik.net/rescheck](https://harrikirik.net/rescheck)

![](rescheck_qr.png?raw=true)

## What ResCheck Inspects

- **Device**: Model, manufacturer, codename, Android version & API level (including minor/preview `SDK_INT_FULL`), security patch, bootloader, kernel version, uptime, runtime VM, and **Android System WebView** package & version.
- **Display** *(per connected display)*: Physical resolution (`px`), refresh rate (`Hz`) & deduplicated supported modes, HDR formats (Dolby Vision, HDR10, HDR10+, HLG), wide color gamut, physical diagonal (`inches`), and physical DPI (`xdpi`/`ydpi`).
- **Screen, Adaptive Layout & Developer Tools**: Logical size (`dp`), smallest width (`sw<N>dp`), canonical AOSP density bucket & scale factor, font scale, live window size & Material 3 Window Size Class, foldable posture (`Flat` / `Book` / `Tabletop`), **Physical vs. Usable vs. TV UI Resolution Explainer** (with Display Settings shortcut), **Live DP ↔ PX & SP Converter** with 1-tap Android resource qualifier copy (`sw411dp-xxhdpi`), and Wear OS round/square shape, `225 dp` layout tier, and rotary input.
- **Interactive Display Tests**: Full-screen **Cutout & Grid Inspector** (`dp`/`px` overlay, system bars, camera cutouts, TV 5% safe area), **Dead Pixel / OLED Uniformity Test** (solid colors, 5%/50% grays, color banding gradient), and **Live Refresh-Rate (VRR) Tester** (real-time `Hz` readout, frame-time sparkline, motion & touch/idle modes) — adapted across Phone, Tablet, Foldable, Desktop, Android TV, Android XR, and Wear OS.
- **Video Playback & Widevine DRM**: Hardware vs. software video decoders (`H.264/AVC`, `H.265/HEVC`, `VP9`, `AV1`, `Dolby Vision`, optional HW `MPEG-2`), max resolution & FPS tiers, 8-bit vs. 10-bit profiles, Secure/Tunneled/Low-latency flags, end-to-end **10-bit HDR video readiness**, actionable **recommended encode target**, and **Widevine DRM** security level (`L1`/`L3`), CDM version, and HDCP level.
- **Camera2 Capabilities (Zero Permission)**: Per-camera breakdown without requesting `CAMERA` permission — facing (Back/Front/External), megapixels (including unbinned Quad-Bayer max-res sensors), physical sensor size, apertures (`f/`), 35 mm equivalent focal lengths, max photo/video & slow-mo tiers, zoom range, **Camera2 Hardware Level** (`LEGACY`–`LEVEL_3`), RAW/OIS/EIS/10-bit HDR/manual/burst/flash capabilities, logical multi-camera physical lenses, concurrent capture, and Camera2 Extensions (Night, HDR, Bokeh, Face Retouch, Auto).
- **Hardware & Platform Capabilities**: System RAM (`total` / `available`), app heap limits (`memoryClass` / `maxMemory` / `isLowRamDevice`), **`4 KB` / `16 KB` memory page size**, SoC & CPU cores, internal storage, supported ABIs, **GPU renderer & vendor** (+ `GL_MAX_TEXTURE_SIZE`), OpenGL ES & Vulkan versions, deduplicated **Hardware Sensors** inventory (with wake-up indicators), **Android XR** spatial capabilities, and **Wear OS** zero-permission hardware features & sensor summaries.
- **Sharing, Export & Diagnostics**: Copy individual specs or full reports, export enriched Plain Text (`.txt`), Markdown (`.md`), or JSON (`.json`), export a zero-permission privacy-safe **Diagnostic Report (`.md`)** with raw Android HAL/platform data for QA & bug reports, print / save as PDF, and send **Wear OS** reports directly to a paired Android phone for 1-tap sharing or export.

## Supported Form Factors

- **Phones, Tablets & Foldables**: Adaptive Jetpack Compose Material 3 list-detail UI with live window & foldable posture monitoring, interactive display tools, and DP ↔ PX converter.
- **Desktop / ChromeOS**: Keyboard shortcuts, multi-window support, resizable split panes, and fullscreen toggle.
- **Android TV / Google TV**: Dedicated `TvActivity` built with `androidx.tv:tv-material`, D-pad focus navigation, read-only density reference, and TV-adapted display tests.
- **Android XR**: Spatial Home Space & Full Space panels/orbiters plus live `XrSpecCollector` runtime capability inspection.
- **Wear OS**: Standalone watch app built with Wear Compose Material 3 & Navigation 3, adapting across the official `225 dp` small/large round watch breakpoint, with OLED Uniformity & Live Refresh-Rate testers and paired-phone report handoff (`DataClient` + `RemoteActivityHelper`).

## Gradle Modules & Play Store Packaging

All form factors ship under the **same Play Store listing (`com.harrikirik.rescheck`)** and signing key from a single repository:

| Module | Type | Purpose | Packaging |
| --- | --- | --- | --- |
| `:core-specs` | Android Library (`com.harrikirik.rescheck.core`) | Shared `SpecModels`, `InfoUtil`, `XrSpecCollector`, `WearSpecCollector`, `DeviceHighlightsAnalyzer`, `DeviceFunFactCatalog`, `SpecExportFormatter`, `WatchReportContract`, icons, and 10-language shared string resources | Compiled into `:ResCheck` and `:wear` |
| `:ResCheck` | Android App (`com.harrikirik.rescheck`, `minSdk 24`) | Phone, Tablet, Foldable, Desktop, Android TV, and Android XR UI + paired-phone Watch Report receiver (`rescheck://watch-report`) | Universal mobile/TV/XR AAB (`versionCode = xxyyzzw`) |
| `:wear` | Wear OS App (`com.harrikirik.rescheck`, `minSdk 30`) | Standalone Wear OS app (`android.hardware.type.watch`, `standalone = true`) built with Wear Compose Material 3 & Navigation 3 | Dedicated Wear OS AAB (`versionCode = 10000000 + xxyyzzw`) |

Shared semantic version numbers (`versionMajor`, `versionMinor`, `versionPatch`, `versionBuild`) are managed centrally in [gradle/versioning.gradle](gradle/versioning.gradle). For step-by-step release instructions and Google Play Console form-factor track publishing (Standard vs. Wear OS), see [RELEASE_GUIDE.md](RELEASE_GUIDE.md).

## Build Flavors (Side-by-Side QA)

Both `:ResCheck` and `:wear` define two product flavors under the `default` dimension so local debug and minified release builds can be installed **side-by-side with the Google Play Store app**:

| Flavor | Application ID | Launcher Label & Icon | Signing | Watch → Phone Deep Link |
| --- | --- | --- | --- | --- |
| `development` *(default)* | `com.harrikirik.rescheck.develop` | `ResCheck Dev` (amber-tinted adaptive icon) | Always `debug.keystore` (both debug & release) | `rescheck-dev://watch-report` |
| `playStore` | `com.harrikirik.rescheck` | `ResCheck` (white adaptive icon) | `debug.keystore` on debug; Play upload key on CI release | `rescheck://watch-report` |

> **Wear OS → Phone handoff note:** Google Play Services Wearable Data Layer (`DataClient` / `CapabilityClient`) isolates communication by `(applicationId, signing certificate)`, and each flavor registers its own deep-link scheme (`rescheck-dev://` vs. `rescheck://`). To test Watch → Phone handoff, install the **matching flavor** (`development` on both watch and phone, or `playStore` on both).

## Build & Verification Commands

```powershell
# Run Detekt, ktlint, and Checkstyle across all modules
.\gradlew checkCode

# Run local unit tests across all modules (development & playStore)
.\gradlew :core-specs:testDebugUnitTest :ResCheck:testDevelopmentDebugUnitTest :ResCheck:testPlayStoreDebugUnitTest :wear:testDevelopmentDebugUnitTest :wear:testPlayStoreDebugUnitTest

# Build local debug-signed QA APKs (developmentDebug, developmentRelease, playStoreDebug) + checks
.\gradlew buildQA

# Build all 4 variants (development + playStore, debug + release) with tests & lint
.\gradlew buildAllDebug

# Build Play Store release AABs/APKs + playStoreDebug (with strict MissingTranslation lint)
.\gradlew buildAllRelease
```
