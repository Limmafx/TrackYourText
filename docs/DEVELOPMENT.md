# Development

## Requirements

- Android Studio with Android SDK Platform 36, extension level 1, and Android build tools.
- JDK 17 or newer.
- Gradle 9.3.1.
- An Android 8.0 (API 26) or newer device or emulator for running the app.

If the local checkout does not include `gradle/wrapper/gradle-wrapper.jar`, install Gradle 9.3.1 locally and invoke `gradle` directly from the repository root.

## Build and run

From the repository root:

```bash
gradle :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The application ID is `com.aistudio.studioprompt.vkrtxm`. Use an emulator or device with API 26 or newer. Grant camera and microphone permissions only if you want to exercise recording, voice tracking, or eye-gaze features.

## Tests

Run the local JVM unit tests with:

```bash
gradle :app:testDebugUnitTest --tests com.example.StudioPromptEngineTest
```

Or run the full unit test suite:

```bash
gradle :app:testDebugUnitTest
```

Run instrumentation tests on a connected device or emulator with:

```bash
gradle :app:connectedDebugAndroidTest
```

The current unit tests cover formatting, script parsing and search, circular loop wrap math, speech-exercise timing, localization integrity across all 4 languages, adaptive layout rules, and eye-gaze calculations. Hardware-dependent capture, system speech recognition, and Gemini Nano availability require device-level checks; JVM tests do not establish that those services work on a particular device.

## Release signing

The release build type expects a signing keystore and reads `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` from the process environment. The key alias is set to `upload` in `app/build.gradle.kts`. Supply these values through a secure local environment or CI secret store; never commit a keystore or passwords.

The repository `.gitignore` excludes `.env`, `local.properties`, `debug.keystore`, `*.jks`, and `*.keystore`. Verify `git status` before publishing a release. The debug signing configuration in the build file is for development only.

## Repository layout

```text
├── README.md                  # Project overview, demo walkthrough, and build guide
├── assets/                    # Demo GIF, MP4 walkthrough, feature banner, and screenshots
├── docs/
│   ├── ARCHITECTURE.md        # Package layout, data flow, and platform integrations
│   └── DEVELOPMENT.md         # Build, testing, and release signing instructions
├── app/                       # Android application module (Kotlin + Jetpack Compose)
└── gradle/libs.versions.toml  # Dependency version catalog
```
