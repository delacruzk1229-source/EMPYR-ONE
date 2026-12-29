"use strict";

const { initializeApp, cert } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-empyrone-08c01561-9dae-4159-aa14-039c64ac41da";
const PROJECT_ID =
  process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0921431379";
const APPLY = process.argv.includes("--apply");
const REMOTE_ATTACHMENT_FIELDS = [
  "imageUrl", "photoUrl", "attachmentUrl", "fileUrl", "audioUrl", "videoUrl",
];

function isMessageNotification(data) {
  const payload = data.payload && typeof data.payload === "object"
    ? data.payload
    : {};
  const category = String(
    data.category || data.type || data.notificationType || ""
  ).trim().toUpperCase();
  const route = String(data.targetRoute || payload.targetRoute || "")
    .trim()
    .toLowerCase();
  return category.includes("MESSAGE") || route.startsWith("chat");
}

function canonicalize(value) {
  if (Array.isArray(value)) return value.map(canonicalize);
  if (value && typeof value === "object") {
    return Object.fromEntries(
      Object.keys(value).sort().map((key) => [key, canonicalize(value[key])])
    );
  }
  return value;
}

function sameJson(left, right) {
  return JSON.stringify(canonicalize(left ?? null)) ===
    JSON.stringify(canonicalize(right ?? null));
}

async function main() {
  const rawCredentials =
    process.env.FIREBASE_SERVICE_ACCOUNT_JSON ||
    process.env.FIREBASE_SERVICE_ACCOUNT;
  if (!rawCredentials) {
    throw new Error("A Firebase service-account JSON secret is required.");
  }

  const serviceAccount = JSON.parse(rawCredentials);
  const app = initializeApp({
    credential: cert(serviceAccount),
    projectId: serviceAccount.project_id || PROJECT_ID,
  });
  const db = getFirestore(app, DATABASE_ID);

  const [conversationSnapshot, notificationSnapshot, userCountSnapshot, tokenCountSnapshot] =
    await Promise.all([
      db.collection("conversations").get(),
      db.collection("notifications")
        .select("category", "type", "notificationType", "targetRoute", "payload")
        .get(),
      db.collection("users").count().get(),
      db.collectionGroup("fcmTokens").count().get(),
    ]);

  const conversations = conversationSnapshot.docs;
  const messageDocsByConversation = new Map();
  let totalMessages = 0;
  let base64PhotoMessages = 0;
  let remoteAttachmentMessages = 0;
  let attachmentArrayMessages = 0;

  for (const conversation of conversations) {
    const snapshot = await conversation.ref.collection("messages").get();
    messageDocsByConversation.set(conversation.id, snapshot.docs);
    totalMessages += snapshot.size;

    for (const message of snapshot.docs) {
      const data = message.data();
      if (typeof data.imageBase64 === "string" && data.imageBase64.length > 0) {
        base64PhotoMessages += 1;
      }
      if (REMOTE_ATTACHMENT_FIELDS.some(
        (field) => typeof data[field] === "string" && data[field].length > 0
      )) {
        remoteAttachmentMessages += 1;
      }
      if (Array.isArray(data.attachments) && data.attachments.length > 0) {
        attachmentArrayMessages += 1;
      }
    }
  }

  const messageNotifications = notificationSnapshot.docs.filter((doc) =>
    isMessageNotification(doc.data())
  );
  const nonMessageNotifications =
    notificationSnapshot.size - messageNotifications.length;

  const plan = {
    readOnly: !APPLY,
    mode: APPLY ? "APPLY" : "DRY_RUN",
    projectId: PROJECT_ID,
    databaseId: DATABASE_ID,
    conversationsToPreserve: conversations.length,
    groupConversationsToPreserve: conversations.filter((doc) => {
      const data = doc.data();
      return data.isGroup === true || doc.id.startsWith("grp_");
    }).length,
    messagesToDelete: totalMessages,
    messagesWithInlinePhotoData: base64PhotoMessages,
    messagesWithRemoteAttachments: remoteAttachmentMessages,
    messagesWithAttachmentArrays: attachmentArrayMessages,
    messageNotificationsToDelete: messageNotifications.length,
    nonMessageNotificationsToPreserve: nonMessageNotifications,
    usersToPreserve: userCountSnapshot.data().count,
    fcmTokensToPreserve: tokenCountSnapshot.data().count,
    conversationMembershipsAndSettingsToPreserve: [
      "participantUids", "participantNames", "participantInitials",
      "participantPhotos", "groupName", "groupPhotoData", "isGroup",
      "createdByUid", "pinnedFor", "archivedFor", "deletedFor",
      "historyVisibleFrom",
    ],
  };

  if (remoteAttachmentMessages > 0 || attachmentArrayMessages > 0) {
    throw new Error(
      "Remote attachment references were found. Stop before deletion and audit their storage locations first."
    );
  }

  if (!APPLY) {
    console.log(JSON.stringify({
      ...plan,
      action: "No changes made. Re-run with --apply only after reviewing this plan.",
    }, null, 2));
    await app.delete();
    return;
  }

  const writer = db.bulkWriter();
  writer.onWriteError((error) => error.failedAttempts < 3);

  let deletedMessages = 0;
  let deletedMessageNotifications = 0;
  for (const conversation of conversations) {
    const data = conversation.data();
    const participantUids = Array.isArray(data.participantUids)
      ? data.participantUids.filter((uid) => typeof uid === "string" && uid.length > 0)
      : [];
    const unreadCounts = Object.fromEntries(participantUids.map((uid) => [uid, 0]));

    for (const message of messageDocsByConversation.get(conversation.id) || []) {
      writer.delete(message.ref);
      deletedMessages += 1;
    }

    writer.update(conversation.ref, {
      lastMessage: "",
      lastMessageAt: null,
      lastSenderUid: "",
      unreadCounts,
      readAtByUid: {},
      lastMessageByUid: {},
      lastSystemEventId: FieldValue.delete(),
    });
  }

  for (const notification of messageNotifications) {
    writer.delete(notification.ref);
    deletedMessageNotifications += 1;
  }

  await writer.close();

  const [afterConversations, afterUsers, afterTokens, afterNotifications] =
    await Promise.all([
      db.collection("conversations").get(),
      db.collection("users").count().get(),
      db.collectionGroup("fcmTokens").count().get(),
      db.collection("notifications").get(),
    ]);

  let remainingMessages = 0;
  let membershipPreserved = true;
  let settingsPreserved = true;
  let previewMetadataCleared = true;
  for (const before of conversations) {
    const after = await before.ref.get();
    const beforeData = before.data();
    const afterData = after.data() || {};
    const remaining = await before.ref.collection("messages").count().get();
    remainingMessages += remaining.data().count;

    membershipPreserved = membershipPreserved &&
      sameJson(beforeData.participantUids, afterData.participantUids) &&
      sameJson(beforeData.participantNames, afterData.participantNames) &&
      sameJson(beforeData.participantInitials, afterData.participantInitials) &&
      sameJson(beforeData.participantPhotos, afterData.participantPhotos) &&
      sameJson(beforeData.groupName, afterData.groupName) &&
      sameJson(beforeData.groupPhotoData, afterData.groupPhotoData) &&
      sameJson(beforeData.isGroup, afterData.isGroup) &&
      sameJson(beforeData.createdByUid, afterData.createdByUid);

    settingsPreserved = settingsPreserved &&
      sameJson(beforeData.pinnedFor, afterData.pinnedFor) &&
      sameJson(beforeData.archivedFor, afterData.archivedFor) &&
      sameJson(beforeData.deletedFor, afterData.deletedFor) &&
      sameJson(beforeData.historyVisibleFrom, afterData.historyVisibleFrom);

    const unreadCounts = afterData.unreadCounts && typeof afterData.unreadCounts === "object"
      ? Object.values(afterData.unreadCounts)
      : [];
    previewMetadataCleared = previewMetadataCleared &&
      afterData.lastMessage === "" &&
      afterData.lastMessageAt === null &&
      afterData.lastSenderUid === "" &&
      Object.keys(afterData.readAtByUid || {}).length === 0 &&
      Object.keys(afterData.lastMessageByUid || {}).length === 0 &&
      unreadCounts.every((count) => Number(count) === 0) &&
      !Object.prototype.hasOwnProperty.call(afterData, "lastSystemEventId");
  }

  const verification = {
    applied: true,
    deletedMessages,
    deletedMessageNotifications,
    remainingMessages,
    conversationsPreserved: afterConversations.size === conversations.length,
    membershipPreserved,
    personalConversationSettingsPreserved: settingsPreserved,
    previewMetadataCleared,
    usersPreserved: afterUsers.data().count === userCountSnapshot.data().count,
    fcmTokensPreserved: afterTokens.data().count === tokenCountSnapshot.data().count,
    nonMessageNotificationsPreserved: afterNotifications.size === nonMessageNotifications,
    remainingNotifications: afterNotifications.size,
  };

  console.log(JSON.stringify({ plan, verification }, null, 2));
  await app.delete();

  if (
    remainingMessages !== 0 ||
    !verification.conversationsPreserved ||
    !membershipPreserved ||
    !settingsPreserved ||
    !previewMetadataCleared ||
    !verification.usersPreserved ||
    !verification.fcmTokensPreserved ||
    !verification.nonMessageNotificationsPreserved
  ) {
    throw new Error("Post-reset verification failed. Review the report before proceeding.");
  }
}

main().catch((error) => {
  console.error("Legacy Firestore messaging reset failed:", error.message || error);
  process.exitCode = 1;
});
