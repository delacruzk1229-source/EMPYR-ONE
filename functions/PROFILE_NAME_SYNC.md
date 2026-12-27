# Profile Name Synchronization

## Source of truth

Supabase `empyr_app.member_profiles` is the canonical application profile store. Firebase Authentication remains the identity provider; the Firebase UID is the stable `user_id` key used across Supabase tables.

The Android app sends profile edits to the deployed `sync-profile-name` Supabase Edge Function with the signed-in Firebase ID token. The function verifies the token issuer, audience, and UID, then calls the privileged `public.sync_empyr_profile` RPC.

## Automatic propagation

The database synchronization RPC updates the canonical profile and applicable name snapshots in:

- Published member directory entries
- Birthday records and visibility metadata
- Conversation participant display names and initials
- Event registration member labels
- QR verification token labels
- Community posts and comments authored by the member
- Chat messages authored by the member
- Birthday greetings authored by the member
- Announcement author labels
- Administrator labels

The synchronization is performed inside Supabase. The Android client does not receive service-role credentials and does not write protected snapshots directly.

## Name-change approvals

Ordinary member name changes use `empyr_app.name_change_requests`. The deployed `review-name-change-request` Edge Function verifies the Firebase ID token and checks administrator membership before invoking the review RPC. Direct administrator edits use the corresponding Supabase admin Edge Function.

## Legacy compatibility

The old `syncMemberNameAcrossApp` Firestore trigger remains in `functions/index.js` for older app builds that may still write to Firestore. It is not the current Android app's synchronization path.

Do not remove or disable the legacy trigger until old Firestore-writing app versions are retired and the Supabase path has been verified with real Firebase-authenticated requests. Do not deploy changes to the legacy Firebase project as part of the Supabase migration without an explicit cutover plan.

## Validation

- Confirm the Android app calls the Supabase Edge Function with the current Firebase ID token.
- Verify the canonical profile and each applicable snapshot after a test name change.
- Confirm unrelated members' labels remain unchanged.
- Confirm admin-only fields and permissions cannot be changed by ordinary members.
- Test with a real Firebase-authenticated account before marking the end-to-end path complete.
