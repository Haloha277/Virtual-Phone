# DuoSpace — v1.0.0 roadmap

This roadmap defines what must be verified before a stable 1.0.0 release. A successful compile alone is not a release sign-off.

## Implemented
- [x] Native Kotlin + Jetpack Compose Android app.
- [x] Encrypted private file vault using AES-256-GCM and Android Keystore.
- [x] Device credential / biometric unlock.
- [x] WireGuard client engine, configuration import, Android VPN consent, connect/disconnect controls.
- [x] Custom launcher icon.
- [x] GitHub Actions debug APK build and artifact upload.
- [x] Document the boundary between an in-app private space and a true second Android OS profile.

## Required before 1.0.0
- [ ] Add automated tests for vault encryption, file lifecycle, and WireGuard configuration validation.
- [ ] Add safe app lifecycle locking and recoverable error states.
- [ ] Verify import/export with large files and unusual file names.
- [ ] Verify VPN connect/disconnect against a trusted, authorized WireGuard endpoint on a physical Android device.
- [ ] Test on Android 8 through current supported Android versions; verify behavior on the target iQOO device.
- [ ] Add release signing configuration without committing signing keys or secrets.
- [ ] Produce a release APK/AAB, release notes, and privacy policy.
- [ ] Complete UI/accessibility review, including smaller screens, font scaling, and dark theme.

## Product boundary
DuoSpace is an in-app private space with encrypted storage and a WireGuard VPN client. It is not a second Android OS, Android user profile, or app-cloning environment. Those require OS/OEM privileges or a dedicated virtualization runtime. The VPN client requires a valid WireGuard profile for a server the user is authorized to access; DuoSpace does not provide a free VPN server.
