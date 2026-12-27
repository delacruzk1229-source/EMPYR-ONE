# Supabase push delivery setup

The Android app writes FCM tokens to Supabase. Database triggers now enqueue push events in the private Supabase outbox, and the scheduled Firebase Function `dispatchSupabasePushNotifications` drains that queue and sends through Firebase Cloud Messaging.

## One-time secret setup

From the Firebase project directory, run:

```bash
firebase functions:secrets:set SUPABASE_SERVICE_ROLE_KEY
```

Paste the Supabase project's **service-role key** only into the secure CLI prompt. Do not put it in this repository, an Android build, or a chat message.

## Deploy the worker

After the secret is set:

```bash
firebase deploy --only functions:dispatchSupabasePushNotifications
```

The worker runs once per minute, claims up to 100 pending rows, sends to the user's current FCM tokens, removes invalid tokens, and retries transient failures up to five attempts.

The older Firestore-triggered functions remain in place for backward compatibility with older app builds. They should only be removed after the old Firestore write paths are retired and the new Supabase push worker has been deployed and verified.
