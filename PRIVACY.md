# DuoSpace Privacy Notice

Last updated: 21 December 2026

## Data stored on the device
DuoSpace stores imported vault files in the app's private internal storage. Vault file contents are encrypted with AES-256-GCM using a key managed by Android Keystore. The app does not need an account to use the local vault.

WireGuard configuration files are parsed in memory for the active app session. The current implementation does not persist the imported VPN profile; import it again after restarting DuoSpace.

## Network connections
DuoSpace does not operate its own VPN server. DuoSpace supports split-tunnel and full-tunnel routes from the imported WireGuard profile. Depending on the profile, some or all device traffic may pass through the VPN endpoint. The operator of that endpoint may be able to observe traffic leaving the server. Use an endpoint you trust and are authorized to access.

## Data collection
The current app code does not include analytics, advertising SDKs, or an account system. Android and Google Play services may still collect device or diagnostic data under their own settings and policies.

## Data deletion
Delete vault items inside DuoSpace to remove their encrypted files. Uninstalling the app or clearing its app data removes local vault data and the locally stored encryption key. Keep separate backups of original files.

## Security limitations
Biometric/device-credential unlock protects access to the app interface. It does not make the device itself immune to malware, compromise, screenshots, or access by someone who already controls the unlocked device.

This notice describes the current development build and must be reviewed again before a public 1.0.0 release.
