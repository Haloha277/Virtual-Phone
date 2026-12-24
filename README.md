# DuoSpace 1.0.0

A native Android private-space companion built with Kotlin and Jetpack Compose.

## Current release scope
- Device credential / biometric unlock with configurable background lock timeout (immediate, 30 seconds, 1 minute, or 5 minutes).
- AES-256-GCM encrypted vault backed by Android Keystore, including encrypted names and MIME metadata.
- Secure notes, file search, import, export, delete, and Android share-sheet import for one or multiple files.
- Portable encrypted vault backup and restore. Backup encryption uses PBKDF2-HMAC-SHA256 (310,000 iterations) to derive an AES-256-GCM key from a user passphrase. The archive can be restored on another installation; the local Keystore key is not exported.
- Dedicated DuoSpace App Settings for security, Work Profile setup, backup/restore, notifications, and diagnostics.
- Initial Android Managed Profile / Work Profile DPC provisioning components and profile-owner detection.
- WireGuard VPN client with Android consent flow, split/full tunnel configuration support.
- Generic opt-in notifications, screenshot/recents protection, and Android backup exclusions.
- Jetpack Compose dark UI with responsive layouts and animated navigation.

## Work Profile boundary
DuoSpace delegates profile creation to Android's managed-profile provisioning flow. The user must approve system setup and the device/OEM must support managed users. DuoSpace does not create a virtual phone. A managed profile is a separate Android profile with separate app data; installing an app there does not copy the primary profile's login or app data. The current 1.0.0 implementation includes provisioning, profile-owner detection, and an in-profile app list/launcher for apps already installed in the Work Profile. The in-profile launcher can list and open installed apps. A manual package-name install-existing action is exposed only when Android reports an affiliated profile owner; ordinary consumer Work Profiles may not qualify. A parent-profile app catalog and direct pause/resume controls remain unavailable without Android's required cross-profile visibility or privileged launcher permissions. Physical-device/OEM validation remains a release follow-up. Do not treat profile setup as successful until Android reports DuoSpace as profile owner.

## Encrypted backup format
The backup contains vault entries only. File names, MIME types, and content are inside the authenticated AES-GCM payload. The header stores a format identifier, KDF iteration count, random salt, and random IV. The portable key is derived from the passphrase using PBKDF2-HMAC-SHA256. The backup passphrase is never uploaded or stored by DuoSpace. If it is lost, the backup cannot be decrypted. Restoring adds entries to the current vault; it does not overwrite or delete existing entries. Work Profile apps, app sessions, VPN configuration, and Android system profile state are not included.

## VPN requirements
DuoSpace includes a WireGuard VPN client, not a VPN service or VPN server. Import a valid WireGuard configuration from a provider you trust or a server you are authorized to use. Android displays its standard VPN consent prompt. The endpoint operator may be able to observe traffic leaving its server.

## Known limitations
- Work Profile provisioning and app installation behavior vary by Android version and OEM. The app list shows and launches apps already installed in the current Work Profile. A manual install-existing action is policy-gated and may be unavailable on ordinary consumer devices; DuoSpace does not enumerate or clone parent-profile apps.
- A normal third-party app cannot silently clone installed apps, copy their login sessions, mirror all cross-profile notifications, or bypass Android profile policies.
- Backup currently covers the encrypted DuoSpace vault only, not Work Profile app data or VPN credentials.
- A successful CI build is not equivalent to physical-device release validation. The target iQOO device still requires manual provisioning, backup/restore, biometric, VPN, and lifecycle tests.

## Build
Open the project in Android Studio with JDK 17 and Gradle 8.11, then run:

    gradle assembleDebug
    gradle testDebugUnitTest
    gradle connectedDebugAndroidTest

GitHub Actions builds a debug APK and runs JVM plus emulator instrumentation tests. Download the artifact from the workflow run after it completes successfully.

## Security
- Local vault encryption: AES-256-GCM with an Android Keystore key.
- Portable backup encryption: AES-256-GCM with a passphrase-derived key.
- No cloud backup server or account sync is configured.
- App data is excluded from Android automatic backup.
- Keep a separate copy of important original files. Never share your backup passphrase.