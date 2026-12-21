# DuoSpace — v1.0.0 roadmap

This roadmap defines what must be verified before a stable 1.0.0 release. A successful compile alone is not a release sign-off.

## Implemented
- [x] Native Kotlin + Jetpack Compose Android app.
- [x] Encrypted private file vault using AES-256-GCM and Android Keystore.
- [x] Device credential / biometric unlock.
- [x] WireGuard client engine, configuration import, Android VPN consent, connect/disconnect controls.
- [x] Streaming AES-GCM vault with encrypted metadata and legacy vault compatibility.
- [x] Secure notes, file search, and protected note reading.
- [x] Android share-sheet import bridge and SAF export bridge.
- [x] Screenshot / recents protection and backup exclusions.
- [x] Opt-in generic private notifications.
- [x] Repository boundary separating UI from encrypted storage implementation.
- [x] Custom launcher icon.
- [x] GitHub Actions debug APK build and artifact upload.
- [x] Document the boundary between an in-app private space and a true second Android OS profile.

## Required before 1.0.0
- [ ] Complete emulator tests for streaming vault, metadata tamper detection, and file lifecycle.
- [ ] Add automated tests for share bridge permission edge cases and notification privacy.
- [x] Add app lifecycle locking and recoverable UI error states.
- [ ] Add configurable lock timeout and optional app-level PIN.
- [ ] Verify import/export with large files and unusual file names on physical devices.
- [ ] Verify VPN connect/disconnect against a trusted, authorized WireGuard endpoint on a physical Android device.
- [ ] Test on Android 8 through current supported Android versions; verify behavior on the target iQOO device.
- [ ] Add release signing configuration without committing signing keys or secrets.
- [ ] Produce a release APK/AAB, release notes, and privacy policy.
- [ ] Complete UI/accessibility review, including smaller screens, font scaling, and dark theme.

## Product boundary
DuoSpace is an in-app private space with encrypted storage and a WireGuard VPN client. It is not a second Android OS, Android user profile, or app-cloning environment. Those require OS/OEM privileges or a dedicated virtualization runtime. The VPN client requires a valid WireGuard profile for a server the user is authorized to access; DuoSpace does not provide a free VPN server.
