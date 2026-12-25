# EMPYR CONNECT — iOS host

This folder contains the native SwiftUI entry point for the shared Compose Multiplatform UI.

## Current status

This is a host-source scaffold, not an installable iOS release. The Xcode project, Apple signing/provisioning, Firebase iOS app registration, and native Google Sign-In configuration still need to be completed and verified.

## Required owner-controlled setup

1. Register the iOS bundle identifier in the existing Firebase project (do not create a new Firebase project).
2. Add the matching `GoogleService-Info.plist` to the Xcode target. Do not commit private credentials to the repository.
3. Configure the iOS OAuth client and URL scheme in the existing Google identity setup.
4. Configure Apple Team, bundle identifier, signing certificate, and provisioning profile in Xcode.
5. Build the `EmpyrShared` framework for the selected iOS SDK and link it to this target.

The Android application ID and signing key are unrelated to iOS signing and must remain unchanged.
