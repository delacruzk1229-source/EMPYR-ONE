# EMPYR CONNECT — Native Cross-Platform Migration

## Non-negotiable product requirement

Ship the same EMPYR CONNECT application—not a website, PWA, browser wrapper, or reduced companion—with the same product UI, account system, and shared live data on Android, iOS/iPadOS, Windows, and macOS.

## Protected Android baseline

This branch starts from the existing Android application. The following must remain unchanged unless a separately reviewed migration proves a change is essential:

- Application ID: `com.aistudio.empyrone.qxrvkm`
- Existing Android app source and current production behavior
- Existing release/debug signing configuration and permanent keystore
- Existing Google Sign-In / OAuth configuration and GitHub secrets
- Existing Firebase project and named Firestore database:
  `ai-studio-android-empyrone-08c01561-9dae-4159-aa14-039c64ac41da`

Never generate replacement credentials or a replacement signing key as part of this migration.

## Repository audit (2026-12-26)

- The current app is a native Android Kotlin + Jetpack Compose application in `:app`.
- `:app` contains Android-specific Activity, Credential Manager / Google ID sign-in, Firebase Android SDK integration, Android lifecycle, and Android UI/navigation.
- The root project currently includes only `:app`.
- The existing APK workflow builds only `:app:assembleDebug`.
- The existing app has substantial implemented functionality (messaging, groups, directory, community, events, announcements, profiles, notifications, and admin tools). Replacing it with a navigation mock or web shell would be a regression.

## Migration architecture

Use Kotlin Multiplatform + Compose Multiplatform for shared application UI and domain logic, with native platform entry points:

| Target | Deliverable | Build environment |
|---|---|---|
| Android | Existing signed APK/AAB and existing application ID | Linux or macOS |
| iOS/iPadOS | Native iOS app/archive | macOS with Xcode |
| Windows | Native desktop installer/package | Windows runner |
| macOS | Native macOS app/package | macOS runner |

The shared module must own the cross-platform UI, domain models, validation, state, and repository contracts. Platform source sets must own platform lifecycle, secure credential storage, Google sign-in, notifications, file/media pickers, and other native APIs.

## Backend and identity requirements

All platforms must connect to the existing Firebase project and the same Firestore database. Do not create a second project or database. Implement platform-specific adapters behind shared interfaces where a supported multiplatform Firebase client cannot cover a feature. Preserve Firestore collection/document paths and existing security rules. Authentication must use the existing identity configuration; each platform needs its correct native OAuth client configuration, not a new unrelated identity system.

## Required parity checklist

- [ ] Sign-in, sign-out, and account switching
- [ ] Same member directory, profiles, roles, and status
- [ ] Direct messages and group conversations
- [ ] Add/remove group members; clean up deleted accounts
- [ ] Community feed and interactions
- [ ] Events, announcements, notifications
- [ ] Admin console and all current admin actions
- [ ] Shared live Firestore data across devices
- [ ] Existing Android behavior and permanent signing preserved
- [ ] Native builds and installable artifacts for each supported OS

A platform is not considered complete merely because it launches or displays placeholder navigation. Every checklist item must be implemented and tested against the same backend.

## Safe implementation sequence

1. Keep this migration isolated on `kmp-native-cross-platform`; do not develop directly on `main`.
2. Add a KMP shared module and platform targets without moving or rewriting the current Android app.
3. Extract domain models and repository interfaces from the Android implementation; add parity tests for existing Firestore paths and behavior.
4. Implement shared Compose screens incrementally, keeping Android's current app as the reference until parity is demonstrated.
5. Add native auth, notifications, media, and lifecycle adapters per platform.
6. Add separate CI jobs: Android/Linux, Windows, and macOS/iOS. iOS signing/distribution requires the owner's Apple Developer credentials and provisioning; do not fabricate them.
7. Only after all platform builds and parity tests pass, propose merging the migration into `main`.

## Current honest status

This branch is an isolated starting point. The cross-platform implementation and installable iOS/Windows/macOS packages do not yet exist. No build or parity test should be described as passing until CI actually reports success.
