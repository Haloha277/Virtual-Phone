# DuoSpace

A native Android private-space companion built with Kotlin and Jetpack Compose.

## Current features
- Private Space-style entry flow with device credential / biometric unlock and automatic lock when the app leaves the foreground.
- Encrypted file vault using streaming AES-256-GCM encryption backed by Android Keystore; file names and MIME metadata are encrypted separately.
- Secure notes stored in the same encrypted vault, with protected in-app reading.
- Search, import, export, and delete for private files.
- Android share-sheet bridge: share one or multiple files, or text, from another app to DuoSpace; confirm the import and store encrypted copies or a private note. Export uses Android's document picker.
- Opt-in generic notifications that never reveal private file names or contents.
- Screenshot / recent-app preview protection and explicit backup / device-transfer exclusions.
- WireGuard VPN client with Android's VPN consent flow, standard split-tunnel and full-tunnel routing.
- Responsive Jetpack Compose UI with animated navigation and micro-interaction feedback.

## Private Space model
DuoSpace is designed as a single protected area inside the current Android installation. There is no virtual-device creation, no "Add a device" flow, and no pretend second-phone dashboard. The system file picker and Android share sheet are the controlled bridges between the host apps and the private vault.

## VPN requirements
DuoSpace includes a **WireGuard VPN client**, not a VPN service or VPN server. Import a valid `.conf` profile from a VPN provider you trust or a server you are authorized to use. Standard split-tunnel and full-tunnel routes are supported. Android displays its standard VPN consent prompt before the tunnel starts. The imported profile is held in memory for the current app session; import it again after restarting the app. A VPN does not make you anonymous: the endpoint operator may be able to observe traffic leaving its server.

## Important Android limitation
A normal third-party app cannot create a second Android user/profile, install arbitrary APKs into an isolated OS, hide or clone other apps, or intercept all host notifications without privileged/system APIs. Those capabilities require OS/OEM integration. DuoSpace instead provides a genuine app-private encrypted data area and explicit, user-approved bridges.

## Build
Open the project in Android Studio (Hedgehog or newer) and let Gradle sync. With Gradle 8.11 and JDK 17 installed, run:

```bash
gradle assembleDebug
```

GitHub Actions builds a debug APK on pushes and pull requests. Download the APK from the successful workflow run's Artifacts section.

## Privacy
See [PRIVACY.md](PRIVACY.md) for the current development-build privacy notice.

## Security notes
- Vault files are encrypted with AES-256-GCM using a key held by Android Keystore.
- Vault contents are stored in app-private internal storage.
- Authentication uses Android's device credential / biometric prompt.
- VPN connections use the WireGuard userspace engine and Android's VpnService consent flow.
- Losing app data or uninstalling the app removes the local vault; keep secure backups of originals.
- Never import a VPN profile from an untrusted source; it contains sensitive connection credentials.

## Requirements
- Android 8.0+ (API 26)
- JDK 17
