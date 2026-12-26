const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const { getMessaging } = require("firebase-admin/messaging");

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
          updatedAt: require("firebase-admin/firestore").FieldValue.serverTimestamp(),
        });
      }

      if (userSnap.exists) {
        await db.recursiveDelete(userRef);
      }
      await db.collection("birthdays").doc(targetUid).delete();

      const username = String(targetData.username || "").trim().toLowerCase();
      if (username) {
        const usernameRef = db.collection("usernames").doc(username);
        const usernameSnap = await usernameRef.get();
        if (usernameSnap.exists && usernameSnap.data().userId === targetUid) {
          await usernameRef.delete();
        }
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
