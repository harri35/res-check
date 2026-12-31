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
├── release-notes/
│   └── 5.2.0.md        # Copy-paste Play Console 'What's new' XML blocks (Standard & Wear OS, ≤ 500 chars)
├── screenshots/
│   ├── phone/          # 4 × 1080×1920 px (9:16), 24-bit RGB PNG
│   ├── foldable/       # 4 × 1:1 (1800×1800), 4:3 (1920×1440), 10:16 (1200×1920), 24-bit RGB PNG
│   ├── tablet-7/       # 4 × 1920×1080 px (16:9), 24-bit RGB PNG
│   ├── tablet-10/      # 4 × 2560×1440 px (16:9), 24-bit RGB PNG
│   ├── desktop/        # 4 × 1920×1080 px (16:9), 24-bit RGB PNG
│   ├── tv/             # 4 × 1920×1080 px (16:9), 24-bit RGB PNG
│   ├── xr/             # 4 × Android XR screenshots (future captures default to 1920×1080, 16:9)
│   └── wear/           # 4 × 454×454 px (1:1), 24-bit RGB PNG (Wear OS, WO-G5 compliant)
└── scripts/
    ├── format_play_screenshot.ps1   # Strips alpha → 24-bit RGB PNG & verifies Play Console specs
    └── capture_xr_screenshot.ps1    # 1-command adb capture → 1920×1080 (16:9) 24-bit RGB PNG
```

## Google Play Console Limits & Specs

### Text Limits
- **App name / Title:** max **30 characters**
- **Short description:** max **80 characters**
- **Full description:** max **4,000 characters**
- **Release notes ("What's new"):** max **500 characters** per locale

### Store Settings → Category & Tags
- **App or game:** App
- **Category:** Tools
- **Tags (up to 5 allowed):** Currently only `Tools` is selected. In Play Console (**Grow users → Store settings → Manage tags**), consider adding relevant curated tags available under Tools, such as `Utilities` and `Productivity` / `Developer tools` (only tags from Google's curated picker can be selected).

### Screenshot Requirements Matrix
All files must be **JPEG or 24-bit PNG (no alpha channel)** and **≤ 8 MB** (**≤ 15 MB** for Android XR).

| Play Console Bucket | Aspect Ratio | Target Resolution | Min Count / Limits | Source |
| --- | --- | --- | --- | --- |
| **Phone** | 9:16 (max 2:1) | `1080 × 1920 px` | 4 (2 required), ≤ 8 MB | `StoreListingPreviews.kt` |
| **Foldable** | `1:1` + `4:3` unfolded, `10:16` folded portrait | `1800 × 1800`, `1920 × 1440`, `1200 × 1920 px` | 3–8 shots, `960–3,840 px` per side, ≤ 8 MB | `StoreListingPreviews.kt` |
| **7-inch tablet** | 16:9 | `1920 × 1080 px` | 4 (≥ 1080 px min side), ≤ 8 MB | `StoreListingPreviews.kt` |
| **10-inch tablet** | 16:9 | `2560 × 1440 px` | 4 (≥ 1080 px min side), ≤ 8 MB | `StoreListingPreviews.kt` |
| **Chromebook / Desktop** | 16:9 | `1920 × 1080 px` | 4 (≥ 1080 px min side), ≤ 8 MB | `StoreListingPreviews.kt` |
| **Android TV** | 16:9 | `1920 × 1080 px` | 1–8 (+ `1280×720` TV banner), ≤ 8 MB | `StoreListingPreviews.kt` |
| **Android XR** | 16:9 or 9:16 | `1920 × 1080 px` (or `3840 × 2160`) | 4–8 shots, `720–7,680 px` per side, ≤ 15 MB | Android XR Headset Emulator |
| **Wear OS** | 1:1 (square, no mask/frame) | `454 × 454 px` | 4 (1 required, ≥ 384 px per side), ≤ 8 MB | `WearStoreListingPreviews.kt` |

## Regenerating Screenshots Later

### 1. Phone, Foldable, Tablets, Desktop, Android TV & Wear OS (Compose Previews)
All non-XR screenshots are defined in debug-only Compose Preview files so zero preview code ships in release builds:
- Phone, Foldable, Tablets, Desktop & Android TV: `ResCheck/src/debug/java/com/harrikirik/rescheck/ui/StoreListingPreviews.kt`
- Wear OS (1:1 `454 × 454 px`, pure black background, no alpha/masking per `WO-G5`): `wear/src/debug/java/com/harrikirik/rescheck/wear/ui/WearStoreListingPreviews.kt`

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
   On Android XR emulators, the script uses `adb emu screenrecord screenshot` to capture the full 3D XR compositor scene (spatial panels, orbiters, passthrough/skybox), strips alpha, and crops/scales cleanly to **exact `1920 × 1080 px` (16:9)** 24-bit RGB PNG (up to `15 MB`, `720–7,680 px` per side) with zero borders. Pass `-Width 3840 -Height 2160` for 4K-class XR captures, `-VerticalAlignment 0.34` to preserve top-orbiter headroom in Full Space, or `-Serial <adb-serial>` if multiple devices are attached. *(Existing committed PNGs under `screenshots/xr/` were left untouched after being manually cropped on Play Console; future captures will match 16:9 directly.)*
