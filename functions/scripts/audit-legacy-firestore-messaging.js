"use strict";

const { initializeApp, cert } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-empyrone-08c01561-9dae-4159-aa14-039c64ac41da";
const PROJECT_ID =
  process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0921431379";

async function main() {
  const rawCredentials =
    process.env.FIREBASE_SERVICE_ACCOUNT_JSON ||
    process.env.FIREBASE_SERVICE_ACCOUNT;
  if (!rawCredentials) {
    throw new Error("A Firebase service-account JSON secret is required for the read-only Firestore inventory.");
  }

  const serviceAccount = JSON.parse(rawCredentials);
  const app = initializeApp({
    credential: cert(serviceAccount),
    projectId: serviceAccount.project_id || PROJECT_ID,
  });
  const db = getFirestore(app, DATABASE_ID);

  const [
    conversationSnapshot,
    messageSnapshot,
    notificationSnapshot,
    userCountSnapshot,
    tokenCountSnapshot,
  ] = await Promise.all([
    db.collection("conversations").select("isGroup", "participantUids").get(),
    db.collectionGroup("messages")
      .select("participantUids", "reactions", "imageBase64", "messageType", "type", "systemEventType")
      .get(),
    db.collection("notifications")
      .select("category", "type", "notificationType", "targetRoute", "payload")
      .get(),
    db.collection("users").count().get(),
    db.collectionGroup("fcmTokens").count().get(),
  ]);

  const conversationDocs = conversationSnapshot.docs;
  const messageDocs = messageSnapshot.docs.filter((doc) => {
    const parts = doc.ref.path.split("/");
    return parts.length === 4 &&
      parts[0] === "conversations" &&
      parts[2] === "messages";
  });

  const messageFeatures = {
    total: messageDocs.length,
    withParticipantSnapshots: 0,
    withReactions: 0,
    withPhotoData: 0,
    systemEvents: 0,
  };
  for (const doc of messageDocs) {
    const data = doc.data();
    if (Array.isArray(data.participantUids) && data.participantUids.length > 0) {
      messageFeatures.withParticipantSnapshots += 1;
    }
    if (data.reactions && typeof data.reactions === "object" &&
        Object.keys(data.reactions).length > 0) {
      messageFeatures.withReactions += 1;
    }
    if (typeof data.imageBase64 === "string" && data.imageBase64.length > 0) {
      messageFeatures.withPhotoData += 1;
    }
    const type = String(data.messageType || data.type || "").toUpperCase();
    if (type === "SYSTEM" || data.systemEventType) {
      messageFeatures.systemEvents += 1;
    }
  }

  const notificationKinds = {};
  let messageNotificationCandidates = 0;
  for (const doc of notificationSnapshot.docs) {
    const data = doc.data();
    const payload = data.payload && typeof data.payload === "object"
      ? data.payload
      : {};
    const category = String(
      data.category || data.type || data.notificationType || "UNCLASSIFIED"
    ).trim().toUpperCase();
    const route = String(data.targetRoute || payload.targetRoute || "")
      .trim()
      .toLowerCase();
    const routeClass = route.startsWith("chat")
      ? "CHAT"
      : route.startsWith("dashboard")
        ? "DASHBOARD"
        : route
          ? "OTHER"
          : "NONE";
    const key = category + ":" + routeClass;
    notificationKinds[key] = (notificationKinds[key] || 0) + 1;
    if (category.includes("MESSAGE") || routeClass === "CHAT") {
      messageNotificationCandidates += 1;
    }
  }

  const report = {
    readOnly: true,
    projectId: PROJECT_ID,
    databaseId: DATABASE_ID,
    firestore: {
      conversations: conversationDocs.length,
      groupConversations: conversationDocs.filter((doc) => {
        const data = doc.data();
        return data.isGroup === true || doc.id.startsWith("grp_");
      }).length,
      messages: messageFeatures,
      notifications: {
        total: notificationSnapshot.size,
        messageNotificationCandidates,
        otherNotifications: notificationSnapshot.size - messageNotificationCandidates,
        kinds: notificationKinds,
      },
      users: userCountSnapshot.data().count,
      fcmTokens: tokenCountSnapshot.data().count,
    },
    note: "No documents, users, tokens, conversations, or notifications were changed. No IDs, message bodies, names, or token values are printed.",
  };

  console.log(JSON.stringify(report, null, 2));
  await app.delete();
}

main().catch((error) => {
  console.error("Read-only Firestore messaging inventory failed:", error.message || error);
  process.exitCode = 1;
});
