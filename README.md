# ResCheck

A fast, open-source, zero-permission Android developer & hardware utility to inspect display, screen, adaptive window, memory, processor, graphics, and platform-specific capabilities on any Android device.

Available on Google Play: [https://play.google.com/store/apps/details?id=com.harrikirik.rescheck](https://play.google.com/store/apps/details?id=com.harrikirik.rescheck)

Project website: [https://harrikirik.net/rescheck](https://harrikirik.net/rescheck)

![](rescheck_qr.png?raw=true)

## What ResCheck Inspects

- **Device**: Model, manufacturer, codename, Android version & API level, security patch, bootloader, kernel version, uptime, and runtime VM.
- **Display** *(per connected display)*: Physical resolution (`px`), refresh rate (`Hz`) & supported modes, HDR formats, wide color gamut, physical diagonal (`inches`), and physical DPI (`xdpi/ydpi`).
- **Screen & Adaptive Layout**: Logical size (`dp`), smallest width (`sw<N>dp`), density bucket & scale factor, font scale, live window size & Material 3 Window Size Class, foldable posture (`Flat` / `Book` / `Tabletop`), and Wear OS round/square shape, `225 dp` layout tier, and rotary input.
- **Hardware & Platform Capabilities**: System RAM (`total` / `available`), app heap limits (`memoryClass` / `maxMemory` / `isLowRamDevice`), SoC & CPU cores, internal storage, supported ABIs, OpenGL ES & Vulkan versions, **Android XR** spatial capabilities, and **Wear OS** zero-permission hardware features & sensor summaries (speaker, mic, NFC, LTE/eSIM, Wi-Fi, GPS, heart rate, off-body, barometer, compass, gyroscope, ambient light).
- **Sharing & Export**: Copy individual specs or full reports, export as Plain Text (`.txt`), Markdown (`.md`), or JSON (`.json`), print / save as PDF, and send **Wear OS** reports directly to a paired Android phone for 1-tap sharing or export.

## Supported Form Factors

- **Phones, Tablets & Foldables**: Adaptive Jetpack Compose Material 3 list-detail UI with live window & foldable posture monitoring.
- **Desktop / ChromeOS**: Keyboard shortcuts, multi-window support, resizable split panes, and fullscreen toggle.
- **Android TV / Google TV**: Dedicated `TvActivity` built with `androidx.tv:tv-material` and D-pad focus navigation.
- **Android XR**: Spatial Home Space & Full Space panels/orbiters plus live `XrSpecCollector` runtime capability inspection.
- **Wear OS**: Standalone watch app built with Wear Compose Material 3 & Navigation 3, adapting across the official `225 dp` small/large round watch breakpoint, with paired-phone report handoff (`DataClient` + `RemoteActivityHelper`).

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
