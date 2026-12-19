**## General**

1. When proposing or making changes to existing code files, always base these on the current state of the files, do not assume any content based on previous discussion. Do not add back any elements that have been removed since you last updated the files.
2. Refer to Android documentation for guidance.
3. All the strings should be in string files and localizable. Always add translations for all supported languages.
4. When adding dependencies, use the libs.versions.toml
5. When finishing changes, check if the code has any Detekt or ktlint issues. Use `./gradlew checkCode` on macOS/Linux or `.\gradlew checkCode` on Windows. If you can't fix the issues with 2 iterations, then don't try anymore, continue with next tasks and just let the user know at the end that some linter issues were unfixed.
   1. Do not run ktlint format without confirming this first. It will create a lot of changes. Fix issues one by one or ask permission to run ktlint format!
6. When writing new screens and UI components, prefer to use Compose instead of XML. We are slowly transitioning away from XML. 
   1. For Compose app theme, see eu.airpatrol.android.compose.AppTheme.kt
7. When updating code files in Java, consider converting them to Kotlin if it looks safe. 
   1. Try to limit the amount of conversions during one task so we can slowly migrate Java code files to Kotlin, but we do not risk too many regressions. Prefer to use Android Studio's tools to convert the existing code from Java to Kotlin.
8. After finishing every new feature, provide a copy-paste GitHub PR description in Markdown for code review.
   1. When addressing code review feedback, only provide an updated PR description if the changes have significantly altered the scope or implementation.

