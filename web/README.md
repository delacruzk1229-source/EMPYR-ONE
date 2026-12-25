# EMPYR CONNECT — Web/PWA client

This is the first cross-platform client foundation. It is intentionally isolated under `web/`; the existing Android application, signing configuration, Firebase Android setup, and authentication code are not changed.

## Shared backend

- Firebase Authentication: Google provider (same Firebase project as Android).
- Cloud Firestore: named database `ai-studio-android-empyrone-08c01561-9dae-4159-aa14-039c64ac41da`.
- No new database is created. Do not point this client at the default database by accident.

## Required setup before sign-in can work

1. In the existing Firebase project, add a **Web app** (do not create a new Firebase project).
2. Copy its Web App config into a local `web/.env` based on `.env.example`.
3. In Firebase Authentication settings, add the eventual deployed web hostname to Authorized domains.
4. Confirm Google is enabled as a sign-in provider.
5. Keep Firestore rules as the security boundary. Never add broad public read/write rules to make the web app work.

The browser client currently uses Google popup authentication and the shared named Firestore database. Workspace cards are a navigation shell only; they are not presented as completed feature ports yet.

## Local development

```sh
cd web
cp .env.example .env
npm install
npm run dev
```

## Build

```sh
npm run build
```

The app is a PWA shell with a web manifest and service worker. On iOS, installation is through Safari's Share → Add to Home Screen. On desktop browsers, use the browser's Install app option when available.
