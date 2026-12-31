# Filipino (Philippines) — `fil`

## Title
Resolution Check (ResCheck)

## Short description
Resolution, DPI, Hz, HDR, Camera2 at screen tests sa Phone, TV, XR at Wear OS.

## Full description
ResCheck – Kumpletong Screen Resolution, Display, Media at Hardware Diagnostics

Kailangan mo bang tingnan ang eksaktong screen resolution, DPI bucket, refresh rate, video codecs, Camera2 specs, o hardware ng iyong device? Developer ka man na nagte-test ng adaptive layouts, designer na sumusuri ng pixel density, o tech enthusiast na gumagamit ng phone, tablet, foldable, Chromebook, Android TV, Android XR headset, o Wear OS watch, pinagsasama ng ResCheck ang bawat diagnostic at display test sa isang mabilis at malinis na dashboard.

I-tap ang alinmang spec upang magbasa ng malinaw na paliwanag, tingnan ang eksaktong Android API o resource folder reference (tulad ng res/drawable-xxhdpi/ o values-sw600dp/), at gamitin ang live visualizers at developer tools.

Display, Screen at Built-In Screen Tests
• Physical, Usable at Logical Resolution: Eksaktong sukat sa pixels (px), sukat sa dp, smallest width (swdp), laki ng screen sa pulgada, at malinaw na paliwanag sa Physical vs. Usable vs. TV UI resolution na may shortcut sa Display Settings.
• Density, DP ↔ PX Converter at Qualifiers: Logical at physical DPI, density bucket (mdpi hanggang xxxhdpi), live font scale preview, interactive DP ↔ PX / SP converter, at 1-tap copy ng Android resource qualifiers (hal. sw411dp-xxhdpi).
• Refresh Rate, HDR at Screen Tests: Aktibong Hz, suportadong display modes, HDR (Dolby Vision, HDR10, HDR10+, HLG), Wide Color Gamut, at multi-display — kasama ang Cutout & Grid Inspector, Dead Pixel / OLED Uniformity Test, at Live Refresh-Rate (VRR) Tester.
• Live Window at Foldable Monitor: Panoorin ang Window Size Class (Compact hanggang Extra-Large) at foldable posture (Flat, Book, Tabletop) na nag-a-update nang live.

Video Codecs, Camera2 at Hardware Diagnostics
• Video Playback at Widevine DRM: Hardware vs. software decoders (H.264, H.265/HEVC, VP9, AV1, Dolby Vision), max resolution at FPS, 10-bit HDR playback readiness, inirerekomendang encode target, Widevine L1/L3, at HDCP level.
• Camera2 Capabilities (Walang Permission): Direksyon ng lens, megapixels, laki ng sensor, aperture (f/), 35 mm eq. focal length, max photo/video at slow-mo, zoom range, Hardware Level (LEGACY hanggang LEVEL_3), RAW/OIS/EIS/10-bit HDR, logical multi-camera lenses, at Camera2 Extensions — nang hindi humihingi ng Camera permission.
• Highlights, Memory, GPU, WebView at Sensors: Device Highlights at spotlights, System RAM, app heap limits, 4 KB / 16 KB memory page size, SoC at CPU cores, internal storage, GPU renderer at max texture size, Vulkan at OpenGL ES, Android System WebView version, CPU ABIs, at hardware sensors.

Ginawa para sa Bawat Android Screen
• Phones, Foldables at Tablets: Material 3 Light, Dark, at Dynamic Color themes na may resizable side-by-side panes at tabletop mode.
• Desktop at Chromebooks: Multi-window at multi-instance, grid/list view, multi-select, drag-and-drop, at keyboard shortcuts (Ctrl+F, Ctrl+C, Ctrl+P, Ctrl+N).
• Android TV: Two-pane D-pad interface na may live explanations at TV-ready display tests.
• Android XR: Home Space na may one-tap Full Space mode, curved at movable spatial panels, floating orbiters, at live XR diagnostics.
• Wear OS: Standalone Material 3 watch app para sa bilog/parisukat at 225 dp watch screens, rotary input, watch sensors, OLED & VRR tests, at 1-tap send-to-phone report sharing.

Export, Print at Privacy-First
• Kopyahin at Diagnostic Export: Kopyahin ang mga spec o buong report, i-export bilang .txt, .md, .json, o privacy-safe Diagnostic Report (.md), o i-print / i-save bilang PDF.
• Walang Permissions at 100% Open Source: Ganap na offline, walang ads, walang trackers, at walang hinihinging permissions.

Tingnan ang source code sa https://github.com/harri35/res-check
