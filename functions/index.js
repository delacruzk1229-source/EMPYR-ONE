const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { defineSecret } = require("firebase-functions/params");

initializeApp();

const DATABASE_ID = "ai-studio-android-empyrone-08c01561-9dae-4159-aa14-039c64ac41da";
const db = getFirestore(DATABASE_ID);
const messaging = getMessaging();

async function sendToUserTokens(userId, payload) {
  const snap = await db.collection("users").doc(userId).collection("fcmTokens").get();
  if (snap.empty) return;

  const docs = snap.docs;
  const tokens = docs.map((d) => d.data().token).filter(Boolean);
  if (tokens.length === 0) return;

  const response = await messaging.sendEachForMulticast({
    tokens,
    notification: {
      title: payload.title,
      body: payload.body,
    },
    data: {
      title: payload.title,
      body: payload.body,
      type: payload.type || "general",
    },
    android: {
      priority: "high",
      notification: {
        channelId: payload.type === "message" ? "empyr_messages" : "empyr_general",
      },
    },
  });

  // Clean up expired/invalid tokens automatically
  const removals = [];
  response.responses.forEach((res, idx) => {
    if (!res.success && res.error && (
      res.error.code === "messaging/registration-token-not-registered" ||
      res.error.code === "messaging/invalid-registration-token"
    )) {
      removals.push(docs[idx].ref.delete());
    }
  });
  await Promise.all(removals);
}

// Assign only the standard Supabase role to the authenticated caller.
// This never grants EMPYR administrator privileges and preserves other custom claims.
exports.ensureSupabaseAuthenticatedRole = onCall(
  { region: "us-central1" },
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in first.");
    const auth = getAuth();
    const uid = request.auth.uid;
    const user = await auth.getUser(uid);
    const claims = user.customClaims || {};
    if (claims.role && claims.role !== "authenticated") {
      throw new HttpsError("failed-precondition", "Existing role claim requires administrator review.");
    }
    if (claims.role === "authenticated") return { updated: false, tokenRefreshRequired: false };
    await auth.setCustomUserClaims(uid, { ...claims, role: "authenticated" });
    return { updated: true, tokenRefreshRequired: true };
  }
);

// 1. Direct Messages & Group Chats
exports.onNewChatMessage = onDocumentCreated(
  {
    document: "conversations/{convId}/messages/{msgId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const msg = event.data?.data();
    if (!msg) return;
    const convSnap = await db.collection("conversations").doc(event.params.convId).get();
    const conv = convSnap.data() || {};
    const recipients = (msg.participantUids || []).filter((uid) => uid !== msg.senderUid);
    const title = conv.isGroup
      ? `${conv.groupName || "Group Chat"}`
      : (msg.senderScreenName || "New Message");
    const body = conv.isGroup
      ? `${msg.senderScreenName || "Member"}: ${msg.body || ""}`.slice(0, 180)
      : (msg.body || "").slice(0, 180);

    await Promise.all(
      recipients.map((uid) => sendToUserTokens(uid, { title, body, type: "message" }))
    );
  }
);

// 2. Targeted In-App Notifications
exports.onNewUserNotification = onDocumentCreated(
  {
    document: "notifications/{notifId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const notif = event.data?.data();
    if (!notif || !notif.userId) return;
    await sendToUserTokens(notif.userId, {
      title: notif.title || "EMPYR CONNECT",
      body: notif.body || "You have a new update.",
      type: "general",
    });
  }
);

// 3. Official Announcements
exports.onNewAnnouncement = onDocumentCreated(
  {
    document: "announcements/{annId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const ann = event.data?.data();
    if (!ann || ann.status !== "PUBLISHED") return;
    const usersSnap = await db.collection("users")
      .where("membershipStatus", "in", ["ACTIVE", "HONORARY"])
      .get();
    await Promise.all(
      usersSnap.docs.map((doc) =>
        sendToUserTokens(doc.id, {
          title: `EMPYR Announcement: ${ann.title || "Update"}`,
          body: (ann.body || "").slice(0, 180),
          type: "general",
        })
      )
    );
  }
);


// 4. Secure administrator-only member profile removal.
// Admin SDK access lets this trusted function clean related records and update
// conversation membership without granting admins broad access to private chats.
// Firebase Authentication identities and existing message history are retained.
exports.adminDeleteMember = onCall(
  { region: "us-central1" },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Sign in as an administrator.");
    }

    const callerUid = request.auth.uid;
    const callerEmail = (request.auth.token.email || "").toLowerCase();
    const callerIsBootstrapAdmin =
      request.auth.token.email_verified === true &&
      callerEmail === "darylaxl28@gmail.com";
    const callerAdminDoc = await db.collection("admins").doc(callerUid).get();

    if (!callerIsBootstrapAdmin && !callerAdminDoc.exists) {
      throw new HttpsError("permission-denied", "Administrator access is required.");
    }

    const targetUid = String(request.data?.targetUid || "").trim();
    if (!targetUid || targetUid.length > 128 || !/^[a-zA-Z0-9_-]+$/.test(targetUid)) {
      throw new HttpsError("invalid-argument", "A valid member account is required.");
    }
    if (targetUid === callerUid) {
      throw new HttpsError("failed-precondition", "You cannot delete your own administrator account.");
    }

    const targetAdminDoc = await db.collection("admins").doc(targetUid).get();
    if (targetAdminDoc.exists) {
      throw new HttpsError("failed-precondition", "Administrator accounts cannot be removed through member management.");
    }

    const userRef = db.collection("users").doc(targetUid);
    const userSnap = await userRef.get();
    const targetData = userSnap.exists ? (userSnap.data() || {}) : {};
    const targetEmail = String(targetData.email || "").toLowerCase();
    if (targetEmail === "darylaxl28@gmail.com") {
      throw new HttpsError("failed-precondition", "The primary administrator account is protected.");
    }

    const deleteQuery = async (query) => {
      const snap = await query.get();
      for (let i = 0; i < snap.docs.length; i += 450) {
        const batch = db.batch();
        snap.docs.slice(i, i + 450).forEach((doc) => batch.delete(doc.ref));
        await batch.commit();
      }
    };

    try {
      // Admin SDK queries bypass client security rules without changing them.
      await Promise.all([
        deleteQuery(db.collection("directory").where("ownerUid", "==", targetUid)),
        deleteQuery(db.collection("verificationTokens").where("userId", "==", targetUid)),
        deleteQuery(db.collection("eventRegistrations").where("userId", "==", targetUid)),
        deleteQuery(db.collection("notifications").where("userId", "==", targetUid)),
        deleteQuery(db.collection("birthdayGreetings").where("senderUid", "==", targetUid)),
        deleteQuery(db.collection("birthdayGreetings").where("recipientUid", "==", targetUid)),
      ]);

      // Remove the member from conversations while retaining conversation documents
      // and message subcollections for the remaining participants.
      const conversations = await db.collection("conversations")
        .where("participantUids", "array-contains", targetUid)
        .get();

      for (const conversationDoc of conversations.docs) {
        const data = conversationDoc.data() || {};
        const participantUids = Array.isArray(data.participantUids) ? data.participantUids : [];
        const participantNames = data.participantNames && typeof data.participantNames === "object" ? data.participantNames : {};
        const participantInitials = data.participantInitials && typeof data.participantInitials === "object" ? data.participantInitials : {};
        const participantPhotos = data.participantPhotos && typeof data.participantPhotos === "object" ? data.participantPhotos : {};
        const unreadCounts = data.unreadCounts && typeof data.unreadCounts === "object" ? data.unreadCounts : {};
        const deletedFor = Array.isArray(data.deletedFor) ? data.deletedFor : [];
        const { [targetUid]: removedName, ...remainingNames } = participantNames;
        const { [targetUid]: removedInitials, ...remainingInitials } = participantInitials;
        const { [targetUid]: removedPhoto, ...remainingPhotos } = participantPhotos;
        const { [targetUid]: removedUnread, ...remainingUnread } = unreadCounts;

        await conversationDoc.ref.update({
          participantUids: participantUids.filter((uid) => uid !== targetUid),
          participantNames: remainingNames,
          participantInitials: remainingInitials,
          participantPhotos: remainingPhotos,
          unreadCounts: remainingUnread,
          deletedFor: deletedFor.filter((uid) => uid !== targetUid),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }

      await db.collection("birthdays").doc(targetUid).delete();
      await deleteQuery(db.collection("usernames").where("userId", "==", targetUid));
      if (userSnap.exists) {
        await db.recursiveDelete(userRef);
      }
    } catch (error) {
      console.error("Member profile cleanup failed:", error);
      throw new HttpsError(
        "internal",
        "Some member records could not be removed. Please retry or contact an administrator."
      );
    }

    return { success: true, deletedUid: targetUid, authIdentityRetained: true, conversationsPreserved: true };
  }
);


// 5. Keep every live name snapshot in sync when a member edits their screen name.
// The users/{uid} profile remains the source of truth. Admin SDK writes are used
// because several historical/public snapshots are intentionally not client-editable.
async function updateQueryDocuments(query, makeUpdates) {
  let page = query.limit(450);
  while (true) {
    const snapshot = await page.get();
    if (snapshot.empty) break;

    const batch = db.batch();
    let writes = 0;
    snapshot.docs.forEach((doc) => {
      const updates = makeUpdates(doc);
      if (updates && Object.keys(updates).length > 0) {
        batch.update(doc.ref, updates);
        writes += 1;
      }
    });
    if (writes > 0) await batch.commit();

    if (snapshot.size < 450) break;
    page = query.startAfter(snapshot.docs[snapshot.docs.length - 1]).limit(450);
  }
}

exports.syncMemberNameAcrossApp = onDocumentUpdated(
  {
    document: "users/{userId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const before = event.data?.before?.data() || {};
    const after = event.data?.after?.data() || {};
    const userId = event.params.userId;

    const oldName = String(
      before.empyrScreenName || before.displayName || before.fullName || ""
    ).trim().slice(0, 100);
    const newName = String(
      after.empyrScreenName || after.displayName || after.fullName || ""
    ).trim().slice(0, 100);

    if (!newName || newName === oldName) return;

    const initialsParts = newName.split(/\s+/).filter(Boolean);
    const newInitials = initialsParts.length === 0
      ? "EM"
      : initialsParts.length === 1
        ? initialsParts[0].slice(0, 2).toUpperCase()
        : (initialsParts[0][0] + initialsParts[initialsParts.length - 1][0]).toUpperCase();
    const updatedAt = FieldValue.serverTimestamp();

    try {
      // Public directory, birthday list, event roster, and QR verification.
      await Promise.all([
        updateQueryDocuments(
          db.collection("directory").where("ownerUid", "==", userId),
          () => ({ fullName: newName, empyrScreenName: newName, avatarInitials: newInitials, updatedAt })
        ),
        updateQueryDocuments(
          db.collection("eventRegistrations").where("userId", "==", userId),
          () => ({ memberName: newName, updatedAt })
        ),
        updateQueryDocuments(
          db.collection("verificationTokens").where("userId", "==", userId),
          () => ({ empyrScreenName: newName, avatarInitials: newInitials, updatedAt })
        ),
        updateQueryDocuments(
          db.collection("birthdayGreetings").where("senderUid", "==", userId),
          () => ({ senderScreenName: newName })
        ),
        updateQueryDocuments(
          db.collection("announcements").where("authorUid", "==", userId),
          () => ({ authorName: newName, updatedAt })
        ),
        updateQueryDocuments(
          db.collection("communityPosts").where("authorUid", "==", userId),
          () => ({ authorScreenName: newName, authorInitials: newInitials, updatedAt })
        ),
        updateQueryDocuments(
          db.collectionGroup("comments").where("authorUid", "==", userId),
          () => ({ authorScreenName: newName, authorInitials: newInitials })
        ),
        updateQueryDocuments(
          db.collectionGroup("messages").where("senderUid", "==", userId),
          () => ({ senderScreenName: newName })
        ),
      ]);

      // Support older deterministic directory records that predate ownerUid.
      const legacyDirectoryId = `dir_${userId.slice(0, 24).replace(/[^a-zA-Z0-9_-]/g, "")}`;
      const legacyDirectoryRef = db.collection("directory").doc(legacyDirectoryId);
      const legacyDirectorySnap = await legacyDirectoryRef.get();
      if (
        legacyDirectorySnap.exists &&
        (!legacyDirectorySnap.get("ownerUid") || legacyDirectorySnap.get("ownerUid") === userId)
      ) {
        await legacyDirectoryRef.update({
          fullName: newName,
          empyrScreenName: newName,
          avatarInitials: newInitials,
          updatedAt,
        });
      }

      // The birthday document is keyed by the Firebase Auth UID.
      const birthdayRef = db.collection("birthdays").doc(userId);
      const birthdaySnap = await birthdayRef.get();
      if (birthdaySnap.exists) {
        await birthdayRef.update({ empyrScreenName: newName, avatarInitials: newInitials, updatedAt });
      }

      // Update the trusted admin roster label only when this account has one.
      const adminRef = db.collection("admins").doc(userId);
      const adminSnap = await adminRef.get();
      if (adminSnap.exists) {
        await adminRef.update({ label: newName, updatedAt });
      }

      // Conversation participant labels are keyed by UID. Update only this
      // member's entry and preserve every other participant's metadata.
      await updateQueryDocuments(
        db.collection("conversations").where("participantUids", "array-contains", userId),
        (doc) => {
          const data = doc.data() || {};
          const names = data.participantNames && typeof data.participantNames === "object"
            ? { ...data.participantNames }
            : {};
          names[userId] = newName;

          const initials = data.participantInitials && typeof data.participantInitials === "object" ? { ...data.participantInitials } : {};
          initials[userId] = newInitials;
          const updates = { participantNames: names, participantInitials: initials, updatedAt };
          // Group-chat previews include the sender's name. Keep the message text
          // intact and replace only the old name prefix when it is still present.
          const oldPrefix = oldName ? `${oldName.slice(0, 24)}: ` : "";
          if (
            data.isGroup === true &&
            data.lastSenderUid === userId &&
            oldPrefix &&
            typeof data.lastMessage === "string" &&
            data.lastMessage.startsWith(oldPrefix)
          ) {
            updates.lastMessage = `${newName}: ${data.lastMessage.slice(oldPrefix.length)}`;
          }
          return updates;
        }
      );

      console.log("Synchronized member name snapshots", { userId });
    } catch (error) {
      console.error("Member name synchronization failed", { userId, error });
      throw error;
    }
  }
);

// Supabase-backed push delivery. Set this Firebase Secret once with:
// firebase functions:secrets:set SUPABASE_SERVICE_ROLE_KEY
const SUPABASE_SERVICE_ROLE_KEY = defineSecret("SUPABASE_SERVICE_ROLE_KEY");
const SUPABASE_URL = "https://zdcwyzkkhkhzsykrkwwy.supabase.co";

async function supabaseRpc(functionName, args, serviceKey) {
  const response = await fetch(`${SUPABASE_URL}/rest/v1/rpc/${functionName}`, {
    method: "POST",
    headers: {
      apikey: serviceKey,
      Authorization: `Bearer ${serviceKey}`,
      "Content-Type": "application/json",
      "Content-Profile": "public",
      "Accept-Profile": "public",
    },
    body: JSON.stringify(args),
  });
  const body = await response.text();
  if (!response.ok) {
    throw new Error(`Supabase RPC ${functionName} failed with HTTP ${response.status}`);
  }
  return body ? JSON.parse(body) : null;
}

async function fetchSupabaseFcmTokens(userId, serviceKey) {
  const query = new URLSearchParams({
    user_id: `eq.${userId}`,
    select: "id,token",
  });
  const response = await fetch(`${SUPABASE_URL}/rest/v1/user_fcm_tokens?${query.toString()}`, {
    headers: {
      apikey: serviceKey,
      Authorization: `Bearer ${serviceKey}`,
      "Accept-Profile": "empyr_app",
    },
  });
  if (!response.ok) {
    throw new Error(`Supabase FCM token lookup failed with HTTP ${response.status}`);
  }
  return (await response.json()).filter((row) => row && row.id && row.token);
}

async function deleteInvalidSupabaseFcmTokens(ids, serviceKey) {
  if (!ids.length) return;
  const query = new URLSearchParams({
    id: `in.(${ids.join(",")})`,
  });
  const response = await fetch(`${SUPABASE_URL}/rest/v1/user_fcm_tokens?${query.toString()}`, {
    method: "DELETE",
    headers: {
      apikey: serviceKey,
      Authorization: `Bearer ${serviceKey}`,
      "Accept-Profile": "empyr_app",
      "Content-Profile": "empyr_app",
      Prefer: "return=minimal",
    },
  });
  if (!response.ok) {
    throw new Error(`Supabase invalid-token cleanup failed with HTTP ${response.status}`);
  }
}

async function deliverSupabasePushItem(item, serviceKey) {
  const rows = await fetchSupabaseFcmTokens(item.user_id, serviceKey);
  if (rows.length === 0) return;

  let deliveryError = null;
  const invalidTokenIds = [];
  for (let offset = 0; offset < rows.length; offset += 500) {
    const batch = rows.slice(offset, offset + 500);
    const tokens = batch.map((row) => row.token);
    const type = item.notification_type || "general";
    const response = await messaging.sendEachForMulticast({
      tokens,
      notification: {
        title: item.title || "EMPYR CONNECT",
        body: item.body || "",
      },
      data: {
        title: item.title || "EMPYR CONNECT",
        body: item.body || "",
        type,
      },
      android: {
        priority: "high",
        notification: {
          channelId: type === "message" ? "empyr_messages" : "empyr_general",
        },
      },
    });

    response.responses.forEach((result, index) => {
      if (result.success) return;
      const code = result.error?.code || "";
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        invalidTokenIds.push(batch[index].id);
      } else {
        deliveryError = code || "FCM delivery failed";
      }
    });
  }

  await deleteInvalidSupabaseFcmTokens(invalidTokenIds, serviceKey);
  if (deliveryError) throw new Error(deliveryError);
}

exports.dispatchSupabasePushNotifications = onSchedule(
  {
    schedule: "every 1 minutes",
    timeZone: "UTC",
    region: "us-central1",
    maxInstances: 1,
    secrets: [SUPABASE_SERVICE_ROLE_KEY],
  },
  async () => {
    const serviceKey = SUPABASE_SERVICE_ROLE_KEY.value();
    const batch = await supabaseRpc("claim_empyr_push_notifications", { p_limit: 100 }, serviceKey);
    if (!Array.isArray(batch) || batch.length === 0) return;

    for (const item of batch) {
      try {
        await deliverSupabasePushItem(item, serviceKey);
        await supabaseRpc(
          "complete_empyr_push_notification",
          { p_id: item.id, p_success: true, p_error: null },
          serviceKey
        );
      } catch (error) {
        const message = error instanceof Error ? error.message : "Push delivery failed";
        console.error("Supabase push delivery attempt failed", { outboxId: item.id, message });
        await supabaseRpc(
          "complete_empyr_push_notification",
          { p_id: item.id, p_success: false, p_error: message.slice(0, 500) },
          serviceKey
        );
      }
    }
  }
);

