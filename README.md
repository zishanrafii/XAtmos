# AtmosX — Rootless Android Audio Enhancer

AtmosX is a native Kotlin Android app prototype targeting Android 14 (API 34), with a minimum API level of 26.

## What it does
- Plays user-selected local audio files inside AtmosX.
- Attaches Android audio effects to the app's own playback audio session:
  - Equalizer (device-supported band count; UI exposes up to 10 controls)
  - BassBoost
  - Virtualizer
  - LoudnessEnhancer
- Offers Balanced, Bass and Vocal starting presets.
- Detects whether an external headset/Bluetooth output is connected.

## Important limitation
This is **not Dolby Atmos** and does not claim system-wide processing. An ordinary, non-root Android app cannot reliably intercept and process all audio from YouTube, browser, games, calls, DRM-protected media, and other apps. Effects in this prototype are attached only to AtmosX's own MediaPlayer session. Actual effect availability and behavior depend on the device's Android audio HAL/vendor implementation.

The output route is selected by Android. AtmosX detects speaker vs external output for display; it does not force routing.

## Build
1. Install Android Studio with Android SDK Platform 35 and JDK 17.
2. Open this folder as an existing project.
3. Allow Gradle sync to download the Android Gradle Plugin and Kotlin plugin.
4. Build > Build Bundle(s) / APK(s) > Build APK(s).

Or, after generating the Gradle wrapper in Android Studio:
```bash
./gradlew assembleDebug
```
APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Device test
Install the debug APK on Redmi 12C Android 14. Choose a local audio file, press Play, then test effects at low levels first. Some effects may be unavailable or ignored by the vendor audio implementation.

## Project status
Source project v1.0.0. This archive is a buildable Android Studio project source package; it is not a precompiled APK.

## Build APK with GitHub Actions (phone-friendly)
1. Create a GitHub repository and upload the contents of this project.
2. Push to the `main` branch, or open Actions and run **Build AtmosX APK** manually.
3. Open the successful workflow run and download the `AtmosX-debug-apk` artifact.
4. Extract the artifact and install `app-debug.apk` on the phone.

The workflow builds a debug APK; it is for testing, not a signed Play Store release.
