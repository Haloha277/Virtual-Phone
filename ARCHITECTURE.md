# DuoSpace architecture

## Product boundary
DuoSpace is a protected Android companion app with an encrypted local vault and an Android Managed Profile integration. It is not a virtual device. Android owns profile creation, user consent, app separation, and profile lifecycle.

## Layers
- Presentation: Jetpack Compose screens, dedicated App Settings, dialogs, and state.
- Domain/storage: PrivateSpaceRepository and VaultStore.
- Local encryption: Android Keystore AES-256-GCM for individual vault items and metadata.
- Portable backup: streaming archive encrypted with AES-256-GCM; key derived using PBKDF2-HMAC-SHA256 with a per-backup random salt. Restore decrypts then re-encrypts each item with the destination installation's Keystore key.
- Profile integration: WorkProfileController, DeviceAdminReceiver, provisioning-mode activity, admin-compliance activity, and a LauncherApps-based inventory/launcher for apps already installed in the current Work Profile. Parent-profile enumeration and cross-profile installation remain subject to Android user/affiliation policy; no device-wide restrictions are silently applied.
- Network: WireGuard userspace engine through Android VpnService.
- Platform bridges: Storage Access Framework, Android share sheet, NotificationManager, BiometricPrompt.
- Session security: configurable background lock timeout evaluated with Android's monotonic elapsed-realtime clock; immediate lock is the default and missing timestamps fail closed.

## Backup safety
The portable backup includes only vault files and metadata. It excludes Work Profile app data, authentication sessions, VPN credentials, and Android system profile state. Restore adds entries and rolls back entries created by the restore operation if decryption or validation fails. The user controls the passphrase; DuoSpace cannot recover it. The passphrase is not stored by the app.

## Work Profile safety
Provisioning is delegated to Android and requires system consent and device support. Profile-owner state must be checked from DevicePolicyManager; UI must not infer success from the activity result alone. App installation into the profile requires profile-owner privileges and package visibility. A full app catalog and cross-profile management flow are not claimed as complete in this release.

## Trust boundaries
- External apps never receive a filesystem path into DuoSpace's private directory.
- Incoming shared content is copied only after unlock and explicit confirmation.
- Export is an explicit user action through Android's document picker.
- Notifications contain generic status only.
- Local vault data is excluded from cloud backup and device transfer.
- Backup files are portable encrypted artifacts and must be treated as sensitive; strong passphrases are required.