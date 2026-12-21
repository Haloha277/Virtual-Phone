# DuoSpace

A native Android private-space companion built with Kotlin and Jetpack Compose.

## Current features
- Private vault with AES-256-GCM file encryption backed by Android Keystore.
- Device credential / biometric authentication.
- Dedicated WireGuard VPN client screen, powered by the official embeddable WireGuard tunnel library.
- Dark, responsive Compose interface with Home, Vault, VPN, and Settings sections.

## VPN requirements
DuoSpace includes a **WireGuard private-network client**, not a public VPN service or VPN server. Import a valid `.conf` profile for a private network you control or are authorized to access. Android displays its standard VPN consent prompt before the tunnel starts. For safety, DuoSpace rejects public routes and internet-wide default routes; it is designed for private-network access, not unrestricted internet tunneling. The imported profile is held in memory for the current app session; import it again after restarting the app.

## Important Android limitation
A normal third-party app cannot create a second Android user/profile, install arbitrary APKs into an isolated OS, or transparently clone other apps. Those capabilities require OS/OEM privileges or a supported virtualization environment. DuoSpace does not pretend to provide that functionality; its private vault is an in-app protected space.

## Build
Open the project in Android Studio (Hedgehog or newer) and let Gradle sync. With Gradle 8.9 and JDK 17 installed, run:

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
