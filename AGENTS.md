**## General**

1. When proposing or making changes to existing code files, always base these on the current state of the files, do not assume any content based on previous discussion. Do not add back any elements that have been removed since you last updated the files.
2. Refer to Android documentation for guidance.
3. All the strings should be in string files and localizable. Always add translations for all supported languages.
   1. Extract user-facing format templates (even when they contain mostly proper nouns, acronyms, or punctuation like `"Android %1$s, API %2$d"`) into `strings.xml` at implementation time rather than hardcoding them in Kotlin—otherwise they are easy to miss when adding new languages later.
4. When adding dependencies, use the libs.versions.toml
5. When finishing changes, check if the code has any Detekt or ktlint issues. Use `./gradlew checkCode` on macOS/Linux or `.\gradlew checkCode` on Windows. If you can't fix the issues with 2 iterations, then don't try anymore, continue with next tasks and just let the user know at the end that some linter issues were unfixed.
   1. Do not run ktlint format without confirming this first. It will create a lot of changes. Fix issues one by one or ask permission to run ktlint format!
6. When writing new screens and UI components, prefer to use Compose instead of XML. We are slowly transitioning away from XML. 
   1. For Compose app themes, see `ResCheckTheme` (`ResCheck/src/main/java/com/harrikirik/rescheck/ui/theme/Theme.kt`) for phone/tablet/desktop/XR and `ResCheckWearTheme` (`wear/src/main/java/com/harrikirik/rescheck/wear/ui/theme/WearTheme.kt`) for Wear OS.
   2. Follow Material 3 Adaptive guidelines wherever possible (e.g., `NavigationSuiteScaffold`, `ListDetailPaneScaffold`, focused `ModalBottomSheet`s for secondary tools/options instead of overgrown overflow menus, and surfacing key actions cleanly on large screens and Device Overview).
7. When updating code files in Java, consider converting them to Kotlin if it looks safe. 
   1. Try to limit the amount of conversions during one task so we can slowly migrate Java code files to Kotlin, but we do not risk too many regressions. Prefer to use Android Studio's tools to convert the existing code from Java to Kotlin.
8. When adding new device specs, hardware info, highlights, fun facts, or user-facing features, always evaluate every supported platform (**Phone/Tablet/Foldable, Desktop/ChromeOS, Android TV, Android XR, and Wear OS**) and add or adapt the information on each platform where it makes sense:
   1. Keep shared spec models, collectors, highlights, fun facts, export formatters, and shared translations in `:core-specs`.
   2. Guard platform-specific collectors behind system feature checks (like `XrSpecCollector` and `WearSpecCollector`) so unrelated form factors stay uncluttered.
   3. Explicitly filter out form-factor-irrelevant specs on constrained devices (e.g., excluding foldable posture and phone/tablet window size classes via `WearSpecCollector.filterForWear` on Wear OS).
   4. On **Android TV**, detect TV mode via `UiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION` as a fallback alongside `TvActivity` (so TV UX still activates when launched via `MainActivity`), and design D-pad-first interactions: never rely on touch sliders, D-pad long-press (which fires repeating key events), or detached corner close chips; use `pointerInput` instead of no-op `.clickable {}` to block tap pass-through without creating focus traps; ignore `nativeKeyEvent.repeatCount > 0` in key handlers; and manage `FocusRequester` cleanly across overlay show/hide transitions.
   5. On **Wear OS**, keep vertical scroll lists tight and avoid duplicate consecutive items opening the same destination (e.g., fold Highlights cues into the top hero card rather than repeating a separate button underneath it).
9. After finishing every new feature, provide a copy-paste GitHub PR description in Markdown for code review.
   1. When addressing code review feedback, only provide an updated PR description if the changes have significantly altered the scope or implementation.
