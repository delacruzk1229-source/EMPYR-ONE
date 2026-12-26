# Profile Name Synchronization

## Source of truth
The signed-in member's `users/{uid}` document remains the canonical profile. Editing the EMPYR Screen Name in Profile updates `displayName` and `empyrScreenName`; the existing Firebase Auth UID and sign-in flow are unchanged.

## Automatic propagation
The `syncMemberNameAcrossApp` Firestore update trigger mirrors the new screen name into name snapshots used by:
- Public member directory entries, including legacy deterministic entries without `ownerUid`
- Birthday directory records
- Event registration roster entries
- QR verification token records
- Announcement author labels and admin roster labels (when the member is an administrator)
- Birthday greetings authored by the member
- Community posts and comments authored by the member
- Conversation participant-name maps and group-chat last-message sender prefixes
- Chat messages authored by the member

The trigger uses the Firebase Admin SDK, so client Firestore rules do not need to be loosened. It paginates query results and batches writes below Firestore's 500-write limit.

## Intentionally preserved history
Audit logs, announcement authorship, notification text, and message/comment body text are not rewritten. These are historical content, not live profile labels. Firebase Auth identities, UIDs, roles, membership status, and permissions are not changed.

## Deployment
This change is source-only until reviewed and deployed. After the pull request is approved, deploy only the new function from the repository's configured Firebase project/database:

```bash
firebase deploy --only functions:syncMemberNameAcrossApp
```

Do not deploy as part of the PR build. Confirm the Firebase project and database before any deployment.

## Validation
CI runs `node --check functions/index.js` and the existing Android debug APK build. A live test should use a test account: change its EMPYR Screen Name, then verify the updated labels in directory, birthday list, event roster, QR verification, community feed/comments, and existing chats. Confirm other members' labels and all account permissions remain unchanged.
