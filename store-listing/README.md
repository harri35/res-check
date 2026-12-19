# ResCheck Google Play Store Listings & Screenshots

This directory holds all localized Google Play Store listings, custom store listings, screenshot export scripts, and Play-Console-ready 24-bit PNG screenshots.

## Folder Structure

```text
store-listing/
├── README.md
├── default/
│   ├── en-US.md        # English (Base)
│   ├── de-DE.md        # German (Germany)
│   ├── es-MX.md        # Spanish (Mexico / Latin America)
│   ├── et.md           # Estonian (Estonia)
│   ├── fil.md          # Filipino (Philippines)
│   ├── fr-FR.md        # French (France)
│   ├── hi-IN.md        # Hindi (India)
│   ├── id.md           # Indonesian (Indonesia)
│   ├── it-IT.md        # Italian (Italy)
│   └── pt-BR.md        # Portuguese (Brazil) — optimized for 'resolução'
├── custom/
│   └── resolucao-pt-BR.md  # Custom store listing for Play Console 'resolução' keyword searches
├── screenshots/
│   ├── phone/          # 4 × 1080×1920 px (9:16), 24-bit RGB PNG
│   ├── tablet-7/       # 4 × 1920×1080 px (16:9), 24-bit RGB PNG
│   ├── tablet-10/      # 4 × 2560×1440 px (16:9), 24-bit RGB PNG
│   ├── desktop/        # 4 × 1920×1080 px (16:9), 24-bit RGB PNG
│   ├── tv/             # 4 × 1920×1080 px (16:9), 24-bit RGB PNG
│   └── xr/             # 4 × 1920×1200 px (8:5), 24-bit RGB PNG (captured from XR Emulator)
└── scripts/
    ├── format_play_screenshot.ps1   # Strips alpha → 24-bit RGB PNG & verifies Play Console specs
    └── capture_xr_screenshot.ps1    # 1-command adb capture → 1920×1200 (8:5) 24-bit RGB PNG
```

## Google Play Console Limits & Specs

### Text Limits
- **App name / Title:** max **30 characters**
- **Short description:** max **80 characters**
- **Full description:** max **4,000 characters**

### Store Settings → Category & Tags
- **App or game:** App
- **Category:** Tools
- **Tags (up to 5 allowed):** Currently only `Tools` is selected. In Play Console (**Grow users → Store settings → Manage tags**), consider adding relevant curated tags available under Tools, such as `Utilities` and `Productivity` / `Developer tools` (only tags from Google's curated picker can be selected).

### Screenshot Requirements Matrix
All files must be **JPEG or 24-bit PNG (no alpha channel)** and **≤ 8 MB**.

| Play Console Bucket | Aspect Ratio | Target Resolution | Min Count for Featured | Source |
| --- | --- | --- | --- | --- |
| **Phone** | 9:16 (max 2:1) | `1080 × 1920 px` | 4 (2 required) | `StoreListingPreviews.kt` |
| **7-inch tablet** | 16:9 | `1920 × 1080 px` | 4 (≥ 1080 px min side) | `StoreListingPreviews.kt` |
| **10-inch tablet** | 16:9 | `2560 × 1440 px` | 4 (≥ 1080 px min side) | `StoreListingPreviews.kt` |
| **Chromebook / Desktop** | 16:9 | `1920 × 1080 px` | 4 (≥ 1080 px min side) | `StoreListingPreviews.kt` |
| **Android TV** | 16:9 | `1920 × 1080 px` | 1–8 (+ `1280×720` TV banner) | `StoreListingPreviews.kt` |
| **Android XR** | 8:5 | `1920 × 1200 px` (or `3840 × 2400`) | 4–8 | Android XR Headset Emulator |

## Regenerating Screenshots Later

### 1. Phone, Tablets, Desktop & Android TV (Compose Previews)
All 20 non-XR screenshots are defined in `ResCheck/src/debug/java/com/harrikirik/rescheck/ui/StoreListingPreviews.kt` (debug-only so zero preview code ships in release builds).

1. Open `StoreListingPreviews.kt` in Android Studio and open the **Split / Design** preview pane (or render via Android Studio's preview renderer).
2. Right-click any preview → **Copy Image** / save PNG, then run `format_play_screenshot.ps1` to strip the alpha channel to **24-bit RGB** and verify exact dimensions:
   ```powershell
   .\store-listing\scripts\format_play_screenshot.ps1 `
     -InputPath .\raw.png `
     -OutputPath .\store-listing\screenshots\phone\01_phone_list_dark.png `
     -Width 1080 -Height 1920
   ```

### 2. Android XR Screenshots (XR Headset Emulator)
Jetpack Compose Previews cannot render 3D `Subspace` / `SpatialPanel` / `Orbiter` scenes with passthrough environments, so capture XR shots directly from the **Android XR Headset (API 34, Play Store)** emulator:

1. Start the **XR Headset** emulator and run ResCheck (`:ResCheck`).
2. Navigate to each of the 4 recommended views and run:
   ```powershell
   # 1. Home Space (Device Overview + Enter Full Space top-bar button)
   .\store-listing\scripts\capture_xr_screenshot.ps1 -Name 01_xr_home_space_overview

   # 2. Full Space (Curved dual SpatialPanels + Top Control Orbiter)
   .\store-listing\scripts\capture_xr_screenshot.ps1 -Name 02_xr_full_space_overview -VerticalAlignment 0.34

   # 3. Full Space (Hardware tab → XR & Spatial capabilities detail)
   .\store-listing\scripts\capture_xr_screenshot.ps1 -Name 03_xr_full_space_xr_specs -VerticalAlignment 0.34

   # 4. Full Space (Screen tab → Screen Density visualizer on right SpatialPanel)
   .\store-listing\scripts\capture_xr_screenshot.ps1 -Name 04_xr_full_space_density_visualizer -VerticalAlignment 0.34
   ```
   On Android XR emulators, the script uses `adb emu screenrecord screenshot` to capture the full 3D XR compositor scene (spatial panels, orbiters, passthrough/skybox), strips alpha, and crops/scales cleanly to **exact `1920 × 1200 px` (8:5)** 24-bit RGB PNG with zero borders. Pass `-Width 3840 -Height 2400` for 4K-class XR captures, `-VerticalAlignment 0.34` to preserve top-orbiter headroom in Full Space, or `-Serial <adb-serial>` if multiple devices are attached.
