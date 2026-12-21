# DuoSpace architecture

## Product boundary

DuoSpace is one private area inside the installed Android app. It does not create another Android device, another Android OS user, or a parallel app installation. Host-to-private transfers are explicit and user initiated.

## Layers

- **Presentation:** Jetpack Compose screens, navigation, dialogs, and state.
- **Domain contract:** `PrivateSpaceRepository` exposes list, import, read, stream, and delete operations without exposing filesystem details to UI.
- **Data implementation:** `EncryptedPrivateSpaceRepository` adapts the domain contract to `VaultStore`.
- **Platform security:** Android Keystore, AES-GCM, biometric/device credential prompt, FLAG_SECURE, app-private internal storage, Android backup exclusions.
- **Platform bridges:** Android Storage Access Framework for import/export; ACTION_SEND for inbound share; NotificationManager for opt-in generic alerts; Android VpnService + WireGuard userspace engine for standard split-tunnel and full-tunnel routes.

## Storage format

Each private item receives a random UUID. File bytes are encrypted as a stream using AES-256-GCM. The file header contains a format marker and random 96-bit IV; the UUID is authenticated as additional authenticated data. Display name, MIME type, and plaintext byte count are stored in a separate AES-GCM authenticated metadata record. Temporary files are finalized only after encryption completes. Earlier `.vault` entries remain readable using the original Keystore alias.

## Trust boundaries

- External apps never receive a filesystem path into DuoSpace's private directory.
- Inbound shared URIs are read only after the user unlocks DuoSpace and confirms the import.
- Export is an explicit user action through the Android document picker.
- Notifications contain generic status only; no file names or note text.
- Private data is excluded from cloud backup and device transfer.
- The app does not claim that biometric UI gating is equivalent to OS-level user separation or hardware-backed per-item authorization.

## Scalability direction

Keep UI dependent on `PrivateSpaceRepository`, not `VaultStore`. Future data backends can add folders, tags, encrypted indexes, thumbnails, and database metadata behind this boundary. Large binary content must continue to stream rather than load fully into memory. Future app isolation, app hiding, notification mirroring, and OS-level profile behavior require a privileged OEM/system integration and must not be simulated as if they were real.
