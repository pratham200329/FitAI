# FitAI

FitAI is an Android fitness assistant app built with Kotlin and Jetpack Compose.
It combines activity tracking with AI-assisted meal planning.

## Features

- User authentication (register, login, logout)
- Daily dashboard for:
  - Steps
  - Calories burned
  - Distance covered
- Health Connect integration for fitness data access
- Step sensor fallback for live step tracking
- AI nutrition assistant using Groq Chat Completions API
- Personalized 7-day diet plan generation
- Save generated diet plans locally (Room)
- Export saved diet plans as PDF
- Profile management

## Tech Stack

- Language: Kotlin
- UI: Jetpack Compose + Material 3
- Architecture: MVVM + Repository
- Dependency Injection: Hilt
- Local Database: Room
- Local Preferences: DataStore
- Networking: Retrofit + OkHttp
- Health Data: Health Connect
- Charts: Vico
- Image Loading: Coil
- Navigation: Navigation Compose
- Build System: Gradle (Kotlin DSL)

## Project Structure

```text
FitAi/
  app/
    src/main/java/com/fitai/
      data/          # Local DB, remote API, repositories, sensors
      di/            # Hilt modules
      domain/        # Domain models
      ui/            # Compose screens, components, navigation, theme
      util/          # Helpers (password hash, plan formatting, PDF exporter)
  gradle/
  build.gradle.kts
  settings.gradle.kts
```

## Requirements

- Android Studio (latest stable recommended)
- Android SDK (compileSdk 34)
- JDK 17
- Android device/emulator (API 26+)
- Health Connect app installed on device (for health permissions)
- Groq API key

## Setup

1. Clone the repository.
2. Open the project in Android Studio.
3. Add your Groq API key as a Gradle property:

```properties
# Put this in your USER gradle properties file, not in the repo:
# Windows: C:/Users/<YourUser>/.gradle/gradle.properties
# macOS/Linux: ~/.gradle/gradle.properties
GROQ_API_KEY=your_groq_api_key_here
```

4. Sync Gradle.
5. Run the app on an emulator/device.

## Build and Run

From project root:

```bash
# Windows
./gradlew.bat assembleDebug

# macOS/Linux
./gradlew assembleDebug
```

Install debug build:

```bash
# Windows
./gradlew.bat installDebug

# macOS/Linux
./gradlew installDebug
```

## Test Commands

```bash
# Unit tests
./gradlew test

# Instrumentation tests (connected device required)
./gradlew connectedAndroidTest
```

## Health Connect Notes

- App requests permissions for:
  - Steps
  - Total calories burned
  - Distance
- If Health Connect permissions are denied, FitAI still tracks live steps using sensor fallback where available.

## API and Security Notes

- The app reads `GROQ_API_KEY` from Gradle properties and injects it into `BuildConfig`.
- Never commit real API keys to GitHub.
- If a key was committed by mistake, revoke/rotate it immediately in your Groq dashboard.

## What To Upload To GitHub

Upload these:

- `app/src/`
- `app/build.gradle.kts`
- `app/proguard-rules.pro`
- `build.gradle.kts`
- `settings.gradle.kts`
- `gradle.properties` (only if it contains no secrets)
- `gradle/wrapper/` (including `gradle-wrapper.properties`)
- `gradlew`
- `gradlew.bat`
- `.gitignore`
- `README.md`

Do not upload these:

- `local.properties`
- `.gradle/`
- `build/`
- `app/build/`
- `.idea/workspace.xml`, caches, shelf
- crash/replay logs such as `hs_err_pid*.log` and `replay_pid*.log`
- any file containing API keys or private credentials

## Recommended Pre-Push Checklist

1. Remove API keys from tracked files.
2. Confirm `.gitignore` excludes build artifacts and local IDE/system files.
3. Build once with `assembleDebug`.
4. Run tests (`test` and optionally `connectedAndroidTest`).
5. Push to GitHub.

## License

Add your license here (for example MIT) before publishing publicly.
