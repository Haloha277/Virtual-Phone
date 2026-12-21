# DuoSpace

A native Android private-space companion built with Kotlin and Jetpack Compose.

## Current scope
DuoSpace provides a separate, encrypted in-app space for private files and notes, protected by device authentication. It is designed with a second-phone style launcher UI.

**Important Android limitation:** a normal third-party app cannot create a second Android user/profile, install arbitrary APKs into an isolated OS, or transparently clone other apps. Those capabilities require OS/OEM privileges or a supported virtualization environment. DuoSpace does not pretend to provide that functionality.

## Build
Open this project in Android Studio (Hedgehog or newer) and let Gradle sync, or run:

```bash
./gradlew assembleDebug
```

The GitHub Actions workflow builds a debug APK on pushes and pull requests.

## Security
- Vault files are encrypted with AES-256-GCM using a key held by Android Keystore.
- Vault contents are stored only in the app's private internal storage.
- Authentication uses Android's device credential / biometric prompt.
- Losing app data or uninstalling the app removes the local vault; keep secure backups of originals.

## Requirements
- Android 8.0+ (API 26)
- JDK 17
