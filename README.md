# Fold Atlas — v12 Fair Play Fix
Offline HTML5 game in a Kotlin Android WebView host. Original visuals, music, 1000 levels, 20 chapters, five modes and four languages remain. Safe mandatory routes, guard patrols and hints have been repaired. Directly aimed portal moves end at the paired exit; free-flight crossings retain the original portal effects. Hinted timed crossings wait for a safe window after the player taps the highlighted landing cell.

## Standalone
`node game/build-v12.cjs` assembles the checked original assets plus the patch into dist/Fold_Atlas_Aether_1000_v12_Fix.html.

## Validation
`node game/test-v12.cjs` replays all maps in Campaign using original physics and new hints. The automated report is not a manual test of every mode or device.

## Android
JDK 17, Android SDK 36, Gradle 8.11.1. Run `gradle :app:assembleDebug :app:bundleRelease`. GitHub Actions publishes the HTML, test report, debug APK and unsigned release AAB. Existing Android local progress remains. Production distribution requires signing.
