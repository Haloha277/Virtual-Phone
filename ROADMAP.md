# DuoSpace 1.0.0 release roadmap

## Implemented in this repository
- [x] Native Kotlin + Jetpack Compose application.
- [x] Biometric/device-credential gate and lifecycle auto-lock.
- [x] AES-256-GCM encrypted vault with Android Keystore.
- [x] Encrypted file metadata, streaming file operations, legacy vault compatibility.
- [x] Secure notes, search, import/export, and share-sheet bridge.
- [x] Dedicated DuoSpace App Settings screen.
- [x] Portable encrypted vault backup/restore using PBKDF2-HMAC-SHA256 and AES-256-GCM.
- [x] Backup restore re-encrypts data under the destination device's Keystore key.
- [x] Initial Managed Profile DPC components and Android provisioning entry point.
- [x] Work Profile owner-state detection.
- [x] WireGuard client and Android VPN consent flow.
- [x] Generic private notifications, screenshot/recents protection, and backup exclusions.
- [x] GitHub Actions build and test workflow.

## Remaining validation / follow-up work
- [x] Show and launch apps already installed in the current Work Profile using Android LauncherApps.
- [x] Add a package-name install-existing action gated by Android's affiliated-profile-owner check.
- [ ] Build a parent-profile app catalog and cross-profile install UX only for devices where Android exposes the required profile visibility and policy privileges.
- [ ] Add profile pause/resume through a supported system-mediated flow; ordinary apps cannot directly toggle quiet mode unless they are the foreground default launcher or hold privileged permissions.
- [ ] Validate provisioning on Android 12–current and iQOO/Funtouch OS; verify cancellation and recovery.
- [ ] Verify encrypted backup round-trip, wrong passphrase, damaged archive, large files, and low-storage behavior on physical devices.
- [x] Add configurable lock timeout (immediate, 30 seconds, 1 minute, or 5 minutes); app PIN remains deferred pending threat-model review.
- [ ] Add release signing configuration and produce a signed release APK/AAB.
- [ ] Complete accessibility, font-scaling, localization, and low-memory testing.
- [ ] Test WireGuard with a trusted endpoint on physical devices.

## Release status
Version 1.0.0 is the first feature-complete development milestone, not a verified production release. The debug build must pass CI and the Work Profile flow must be tested on the target OEM device before calling it production-ready.