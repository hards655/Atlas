# Fold Atlas: The Aether Archive — Android
Android application project in Kotlin, with the original Fold Atlas v11 HTML5 game embedded unchanged. This is an offline WebView-based Android port, NOT a native Kotlin rewrite of the physics and rendering engine.

## Build
Use JDK 17, Android SDK 36, Gradle 8.11.1. Open the root in Android Studio, or run:
```sh
gradle :app:assembleDebug :app:bundleRelease
```
The `game/v11` parts are joined byte-for-byte into a single local index.html during the build and checked against the original SHA-256. Do not edit or add line endings to the parts. No network permission is required at runtime.

GitHub Actions builds a debug APK and unsigned release AAB. The debug APK is installable for testing; a production AAB needs an upload signing key and Play Console setup. Desktop browser saves are not automatically imported into Android; subsequent Android progress is stored locally. No physical-device performance or compatibility guarantee is made.
