# EMPYR CONNECT in-app updates

## Release flow
- The Android build workflow assigns a monotonically increasing version code from the workflow run number.
- The approved `release-candidate` branch publishes both `EMPYR-CONNECT.apk` and `update.json` to the public GitHub release tagged `latest` after the full validation workflow passes. The app's manifest URL points to this same public release. The existing `main` branch remains unchanged until separately reviewed.
- The installed app checks the latest manifest at startup and when it returns to the foreground, with a cooldown to avoid repeated checks.
- A newer version is downloaded into the app's private cache.
- Before installation, the app verifies the APK's SHA-256 checksum, package ID, version code, and signing certificate against the installed app.
- If Android requires the per-app install permission, the app opens the relevant settings page and lets the user resume installation after returning.
- Android's package installer completes the update only after the user confirms it. If the user cancels the installer, the update prompt remains available for another attempt.

## In-app updater validation
- Use the release-candidate's versioned manifest and APK to validate detection and installation from inside the updater-enabled app.
- A successful GitHub build and release are not considered proof of an end-to-end device update; the installed app must detect the newer manifest, download and verify the APK, and hand it to Android's package installer.
- If the device is running a version without the updater, install the current updater-enabled APK once manually before testing later in-app updates.

## First-time rollout
- One initial manual APK update is required on devices that do not yet have the updater-enabled version.
- After that bootstrap update, later releases can be detected and installed from inside EMPYR CONNECT.
- Android still requires the user to confirm each package installation; the app cannot silently install APK updates.

## Compatibility and safety
- Keep application ID `com.aistudio.empyrone.qxrvkm` unchanged.
- Keep the existing permanent CI signing keystore and alias unchanged.
- Keep the APK package name and signing certificate identical across releases.
- Do not change Firebase configuration, authentication, or user data as part of the update flow.
- Ordinary feature-branch builds may create test artifacts but must never publish a production release. Only the explicitly approved `release-candidate` workflow may update the public `latest` release.
- Do not publish a release or deploy production changes without review and explicit approval.
