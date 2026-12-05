# Keyguard Passkey Probe

A diagnostic Android app for investigating Credential Provider discovery and the AndroidX Credential Manager request path on Android 12.

## What it checks

- Android build and API level.
- Installed Keyguard and Google Play services package versions.
- Services advertising `android.service.credentials.CredentialProviderService`, including their permission/exported state.
- Whether an AndroidX Credential Manager passkey retrieval request can be dispatched through the installed platform / Google Play services integration.

## Important limitations

- A service appearing in PackageManager results proves only that it is declared and visible. It does **not** prove that Android 12 can select it as a passkey provider.
- Keyguard's documented system passkey-provider flow requires Android 14+ on a device with Credential Provider support: https://keyguard.dev/docs/passkey-provider/
- A native app requesting an RP ID such as `webauthn.io` must satisfy the Digital Asset Links relationship for that RP. This probe is not associated with that website, so the request may be rejected before a provider picker is shown. The error is useful diagnostic output, not proof that Keyguard is broken.
- This app does not create, delete, or modify any passkeys.
- It does not attempt browser-only / privileged FIDO APIs. An ordinary third-party app cannot impersonate Chrome's privileged caller identity.

## Build

The GitHub Actions workflow builds a debug APK and uploads it as an artifact.

## Test

1. Install the APK on the J606F.
2. Open **Refresh inventory** and save/copy the output.
3. Tap **Request passkey (AndroidX)** and note whether a system / Google UI appears and which providers are offered.
4. Share the complete diagnostic output and the visible UI result.

No vault data or passkey private keys are accessed by this app.
