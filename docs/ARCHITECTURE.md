# Architecture

## Overview

The project is a single Android application module (`:app`) organized by Kotlin package rather than separate Gradle modules. The app entry point is `MainActivity`; the UI is built with Jetpack Compose and a Navigation Compose graph.

```text
MainActivity
└── StudioPromptApp / Navigation Compose
    ├── Screens and ViewModels
    ├── Domain engines and Android platform adapters
    └── AppContainer
        ├── StudioRepository ── Room database
        └── UserPreferencesRepository ── Preferences DataStore
```

## Main areas

| Area | Responsibility |
| --- | --- |
| `ui/` | Compose navigation, screens, reusable controls, themes, and ViewModels. |
| `data/local/` | Room entities, DAOs, and database setup for scripts and session records. |
| `data/repository/` | Script and session persistence exposed to the UI layer. |
| `data/preferences/` | Persisted interface and teleprompter settings using Preferences DataStore. |
| `domain/` | Script parsing/search/import, speech exercises, audio analysis, voice tracking, gaze calculations, and optional Gemini Nano workflows. |
| `core/i18n/` | Interface-based English, French, Polish, and Russian UI strings. |
| `core/adaptive/` | Window-size classification and adaptive layout inputs. |

## Data flow

1. `StudioPromptApp` connects routes to screens and ViewModels.
2. ViewModels coordinate UI state, repository operations, preferences, and platform features.
3. `StudioRepository` persists scripts and session data through Room. `UserPreferencesRepository` stores settings separately in DataStore.
4. Domain engines handle transformations and analysis; Android platform APIs provide camera, microphone, and speech recognition capabilities.

## Optional device services

- **Gemini Nano:** `LocalGeminiNanoEngine` calls ML Kit GenAI Prompt API and checks model availability before generation. Results can therefore be unavailable even when the app is installed. It does not use a server API key in the inspected implementation.
- **Speech recognition:** `VoiceTrackerController` and `DictationController` use Android `SpeechRecognizer` and request offline recognition when possible. The system service controls language-pack and network behavior.
- **Camera and gaze:** CameraX provides capture/preview surfaces; ML Kit face detection and app-side gaze calculations are used in the teleprompter flow. Results depend on camera conditions and calibration and should be treated as experimental interaction input.
- **Audio metrics:** `AudioRecorderAndAnalyzer` captures 16 kHz mono PCM when enabled and computes local acoustic metrics such as level, pauses, and pitch estimates.

## Persistence and permissions

The manifest declares camera and microphone permissions as optional device features. The UI requests runtime permissions when the user enters related flows. Script and session persistence uses Room, while preferences use DataStore. Session audio is written under the app's internal `files/sessions` directory. Imported documents are accessed through Android's document picker and Photo Picker APIs rather than broad storage permissions.

The app requests Android backup support in its manifest and supplies sample backup/data-extraction rule files without explicit exclusions. App-private persisted content may therefore be eligible for Android backup. Review backup behavior, especially for recordings, before describing user content as excluded from device backup.

## Platform metadata note

`metadata.json` is maintained exclusively for Google AI Studio platform identification and capabilities; the Android application itself uses the on-device ML Kit GenAI Prompt API for optional Gemini Nano features rather than a server-side Gemini API key.
