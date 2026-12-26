# EMPYR CONNECT in-app updates

## Release flow
- The Android build workflow assigns a monotonically increasing version code from the workflow run number.
- Main-branch releases publish both `EMPYR-CONNECT.apk` and `update.json` to the public GitHub release tagged `latest`.
- The installed app checks the latest manifest when it starts.
- A newer version is downloaded into the app's private cache and its SHA-256 checksum is verified before installation.
- Android's package installer completes the update after the user confirms it.

## Compatibility and safety
- Keep application ID `com.aistudio.empyrone.qxrvkm` unchanged.
- Keep the existing permanent CI signing keystore and alias unchanged.
- Keep the APK package name and signing certificate identical across releases.
- Do not change Firebase configuration, authentication, or user data as part of the update flow.
- Do not publish a release or deploy production changes without review and explicit approval.
