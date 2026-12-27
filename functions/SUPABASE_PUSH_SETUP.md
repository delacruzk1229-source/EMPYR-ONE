# Supabase push delivery setup

The Android app stores FCM tokens in Supabase. Database triggers enqueue push events in the private Supabase outbox. Supabase Cron calls the deployed `dispatch-push-notifications` Edge Function, which sends through Firebase Cloud Messaging HTTP v1.

This design does **not** add a Firebase scheduled function or require Firebase Cloud Scheduler.

## One-time Firebase credential setup

Create or use a Firebase service-account JSON key for the Firebase project `gen-lang-client-0921431379`. It must be allowed to send Firebase Cloud Messaging messages (FCM HTTP v1).

In the Supabase Dashboard, open **Project Settings → Edge Functions → Secrets** and add:

- Name: `FCM_SERVICE_ACCOUNT_JSON`
- Value: the complete service-account JSON document

Do not commit this JSON, put it in the Android app, or send it in a chat message. The dispatcher checks that the service-account `project_id` matches the EMPYR CONNECT Firebase project before processing any queued messages.

## Enable the one-minute dispatcher

After the secret is saved, run this SQL once in the Supabase SQL Editor:

```sql
select cron.schedule(
  'empyr-push-dispatcher',
  '* * * * *',
  $$ select empyr_private.invoke_empyr_push_dispatcher(); $$
);
```

The internal request token is already stored in Supabase Vault. The Edge Function verifies it server-side before claiming outbox rows.

The worker claims up to 100 rows per run, sends to the user's active FCM tokens, removes unregistered tokens, and retries transient failures up to five attempts. Monitor runs in the Supabase Dashboard under **Integrations → Cron**.

The older Firestore-triggered functions remain for backward compatibility with older app builds. Do not remove them until the old Firestore write paths are retired and the Supabase dispatcher has been configured and verified.
