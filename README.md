# StudioPrompt

**A native Android teleprompter and speech-practice toolkit for speakers, educators, content creators, and professionals.**

StudioPrompt combines script preparation and configurable scrolling with camera-assisted recording, speech tracking, guided voice exercises, and local session review.

The GitHub repository is named **TrackYourText**; the Android application is named **StudioPrompt**.

## Demo

<p align="center">
  <img src="assets/studioprompt-demo.gif" width="324" alt="StudioPrompt script library, teleprompter scrolling, and in-script search">
</p>

<p align="center">
  <a href="assets/studioprompt-demo.mp4">Watch the extended product walkthrough (MP4)</a>
</p>

### Interface overview

![Six views of the StudioPrompt interface](assets/feature-overview.png)

<details>
<summary>Individual screen captures (6 views)</summary>

| Script Library | Teleprompter | In-Script Search |
| :---: | :---: | :---: |
| ![Script Library](assets/screenshots/01-script-library.png) | ![Teleprompter](assets/screenshots/02-teleprompter.png) | ![In-Script Search](assets/screenshots/03-script-search.png) |

| Speech Trainer | Calibration & Glossary | Settings |
| :---: | :---: | :---: |
| ![Speech Trainer](assets/screenshots/04-speech-trainer.png) | ![Calibration & Glossary](assets/screenshots/05-calibration.png) | ![Settings](assets/screenshots/06-settings.png) |

</details>

## What is implemented

| Area | Capabilities |
| --- | --- |
| Script library & import | Organize, edit, search, filter by language, and import scripts from common text/document formats plus image/OCR workflows. |
| Teleprompter | Adjustable scrolling speed (slider, step buttons, numeric entry, progressive ramp-up), start/pause/stop, circular endless loop (`∞`), jump to start, reading guide customization, mirror mode, display themes, and manual/auto/voice controls. |
| In-script navigation | Search words or phrases within a script with live match counter, highlighting, and up/down stepping. |
| Speech trainer | Guided breathing, resonance, diction, and articulation exercises with visual step instructions. |
| Calibration & glossary | Microphone level check, baseline reading pace (WPM), and personal glossary terms. |
| Recording & session review | Front-camera video and/or microphone audio capture (subject to permissions and device support) with local heuristic review of pauses, loudness dynamics, and estimated pitch. |
| Optional on-device AI & gaze | Optional on-device Gemini Nano features through Android's ML Kit GenAI Prompt API (when supported by device/AI Core), Android `SpeechRecognizer` (offline requested where supported), and experimental ML Kit eye-gaze scroll control. |
| Localization | Interface available in English, French, Polish, and Russian. |

> **Scope note:** These are code-level capabilities, not a claim that every optional feature has been independently validated on every device. Camera, microphone, speech recognition, eye-gaze tracking, and on-device Gemini Nano require a compatible Android device and runtime permissions or system services. Session acoustic metrics are heuristic practice aids, not clinical or professional voice assessments.

## Platform and stack

- Android, `minSdk 26`
- Kotlin and Jetpack Compose, with Navigation Compose
- Room for scripts and session data; Preferences DataStore for user settings
- CameraX, Android speech APIs, and Google ML Kit APIs for supported capture, recognition, and on-device AI flows
- Gradle Kotlin DSL and a version catalog in `gradle/libs.versions.toml`

## Build and run

Use JDK 17 or newer, Android SDK Platform 36 with extension level 1, Android build tools, and Gradle 9.3.1.

Build and install a debug APK on a connected Android device or emulator from the repository root:

```bash
gradle :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Grant camera and microphone access when prompted to try capture features. The app can still be explored without enabling those optional permissions.

- Setup details, test commands, and release signing: [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)
- Module and package architecture: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)

## Privacy and AI notes

Scripts, settings, and session data are backed by local Room and DataStore storage. The app requests camera and microphone permissions only for capture/gaze flows. Android speech recognition is provided by the system recognition service and may behave differently across devices. The Gemini Nano integration uses the on-device ML Kit GenAI Prompt API when available; model availability and downloads are controlled by Android AI Core, and no cloud API key is required by the inspected local Gemini Nano implementation.

Android backup is enabled in the manifest without explicit exclusion rules; review backup settings before storing sensitive scripts or recordings. Note also that `metadata.json` is an AI Studio platform metadata file and should not be treated as runtime API configuration.

## License

No license file is present in the repository. All rights remain with the copyright holder unless a license is added.
