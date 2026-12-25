const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "darylaxl28@gmail.com";
const ADMIN_UID = "admin_uid_001";
const ALICE_UID = "alice_member_001";
const BOB_UID = "bob_member_002";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid_999", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function memberContext(uid = ALICE_UID) {
  return testEnv.authenticatedContext(uid, {
    email: `${uid}@example.com`,
    email_verified: true,
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("starships").where("status", "in", ["ACTIVE", "CHARTERING"]).get());
  await assertFails(db.collection("announcements").where("status", "==", "PUBLISHED").get());
  await assertFails(db.collection("directory").where("directoryStatus", "==", "PUBLISHED").get());
  await assertFails(db.collection("events").where("status", "in", ["UPCOMING", "COMPLETED"]).get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("auditLogs").get());
});

test("Spoofed unverified admin email is strictly rejected", async () => {
  const db = spoofedAdminContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(
    db.collection("starships").doc("ship_spoof").set({
      name: "Spoof Ship",
      code: "SPF-1",
      region: "Global",
      motto: "Fake",
      description: "Attempted spoof",
      commanderName: "Attacker",
      memberCount: 1,
      foundedYear: 2026,
      specialty: "None",
      headquarters: "None",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(db.collection("auditLogs").get());
  await assertFails(db.collection("users").get());
});

test("User profile PII isolation and RBAC escalation prevention", async () => {
  const aliceDb = memberContext(ALICE_UID).firestore();
  const bobDb = memberContext(BOB_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = new Date(Date.now() - 5000);

  // Valid member creation (PENDING, MEMBER, APPLICANT)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Mercer",
      memberId: "EMP-2026-1001",
      role: "MEMBER",
      membershipStatus: "PENDING",
      tier: "APPLICANT",
      starshipId: "starship_aurelia",
      starshipName: "Aurelia",
      position: "Member Candidate",
      bio: "Joining EMPYR International.",
      joinedYear: 2026,
      avatarInitials: "AM",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject self-assigned ADMIN role
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob Rogue",
      memberId: "EMP-2026-1002",
      role: "ADMIN",
      membershipStatus: "ACTIVE",
      tier: "FOUNDER",
      starshipId: "",
      starshipName: "",
      position: "Fake Founder",
      bio: "",
      joinedYear: 2026,
      avatarInitials: "BR",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's private PII profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // Alice can update her own allowed profile fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Executive strategist and innovator.",
      phone: "+1 555 0100",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot elevate her own role or membershipStatus
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      membershipStatus: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Future write",
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Reject ghost field ("Shadow Update")
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can read, list, and approve Alice's membership
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      membershipStatus: "ACTIVE",
      tier: "MEMBER",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Admin publishes org data and members execute aligned filtered queries", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = memberContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("starships").doc("starship_aurelia").set({
      name: "Aurelia Vanguard",
      code: "EMP-01",
      region: "Europe & EMEA",
      motto: "Ascend Through Precision",
      description: "Flagship executive governance and strategy starship.",
      commanderName: "Elena Vance",
      memberCount: 48,
      foundedYear: 2021,
      specialty: "Executive Strategy",
      headquarters: "Geneva",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_1").set({
      title: "2027 Sovereign Summit",
      body: "Official schedule released for all registered members.",
      category: "EXECUTIVE",
      priority: "URGENT",
      authorName: "Daryl Vance",
      authorRole: "Director General",
      authorUid: ADMIN_UID,
      status: "PUBLISHED",
      pinned: true,
      publishedLabel: "Dec 24, 2026",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_draft").set({
      title: "Confidential Draft",
      body: "Not yet published to members.",
      category: "POLICY",
      priority: "STANDARD",
      authorName: "Daryl Vance",
      authorRole: "Director General",
      authorUid: ADMIN_UID,
      status: "DRAFT",
      pinned: false,
      publishedLabel: "Draft",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("directory").doc("dir_1").set({
      ownerUid: "",
      fullName: "Elena Vance",
      memberId: "EMP-2021-0002",
      position: "Starship Commander",
      starshipId: "starship_aurelia",
      starshipName: "Aurelia Vanguard",
      division: "Executive Council",
      tier: "FOUNDER",
      status: "ACTIVE",
      directoryStatus: "PUBLISHED",
      joinedYear: 2021,
      awardsCount: 6,
      bio: "Commander of Aurelia Vanguard.",
      avatarInitials: "EV",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("recognitions").doc("rec_1").set({
      recipientName: "Elena Vance",
      recipientMemberId: "EMP-2021-0002",
      starshipName: "Aurelia Vanguard",
      awardTitle: "Order of the Golden Meridian",
      category: "LEGACY",
      citation: "Exemplary global stewardship.",
      seasonLabel: "2026 Honors",
      status: "PUBLISHED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("resources").doc("res_1").set({
      title: "EMPYR International Charter",
      description: "Foundational governance document.",
      category: "CHARTER",
      fileType: "PDF",
      fileSizeLabel: "2.4 MB",
      version: "v4.2",
      referenceCode: "DOC-EMP-001",
      downloadUrl: "https://empyr-international.example/charter",
      status: "PUBLISHED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member aligned filtered queries succeed
  await assertSucceeds(aliceDb.collection("starships").where("status", "in", ["ACTIVE", "CHARTERING"]).get());
  await assertSucceeds(aliceDb.collection("announcements").where("status", "==", "PUBLISHED").get());
  await assertSucceeds(aliceDb.collection("directory").where("directoryStatus", "==", "PUBLISHED").get());
  await assertSucceeds(aliceDb.collection("recognitions").where("status", "==", "PUBLISHED").get());
  await assertSucceeds(aliceDb.collection("resources").where("status", "==", "PUBLISHED").get());

  // Member cannot read draft announcements or run unfiltered list queries
  await assertFails(aliceDb.collection("announcements").doc("ann_draft").get());
  await assertFails(aliceDb.collection("announcements").get());
  await assertFails(aliceDb.collection("directory").get());

  // Member cannot write or delete org starships/announcements
  await assertFails(
    aliceDb.collection("starships").doc("starship_aurelia").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("announcements").doc("ann_1").delete());
});

test("Event RSVP, attendance check-in, and registeredCount delta rules", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = memberContext(ALICE_UID).firestore();
  const bobDb = memberContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("events").doc("evt_summit").set({
      title: "Annual Founders Gala",
      description: "Global gathering of EMPYR fellows.",
      dateLabel: "Mar 18, 2027",
      timeLabel: "19:00 CET",
      location: "Palais Obsidian, Geneva",
      category: "GALA",
      starshipId: "starship_aurelia",
      capacity: 250,
      registeredCount: 120,
      dressCode: "Black Tie & Gold",
      status: "UPCOMING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member RSVP + count increment by 1
  const regId = `evt_summit_${ALICE_UID}`;
  await assertSucceeds(
    aliceDb.collection("eventRegistrations").doc(regId).set({
      userId: ALICE_UID,
      eventId: "evt_summit",
      eventTitle: "Annual Founders Gala",
      memberName: "Alice Mercer",
      memberId: "EMP-2026-1001",
      attendanceStatus: "REGISTERED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("events").doc("evt_summit").update({
      registeredCount: 121,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Member cannot jump count by 10 or mutate event title
  await assertFails(
    aliceDb.collection("events").doc("evt_summit").update({
      registeredCount: 131,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("events").doc("evt_summit").update({
      title: "Changed Title",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Member checks in to own registration
  await assertSucceeds(
    aliceDb.collection("eventRegistrations").doc(regId).update({
      attendanceStatus: "CHECKED_IN",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Member queries own registrations; Bob cannot read Alice's registration
  await assertSucceeds(
    aliceDb.collection("eventRegistrations").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("eventRegistrations").doc(regId).get());
  await assertFails(aliceDb.collection("eventRegistrations").get());

  // Audit log append works for allowed actions; updates/deletes denied
  await assertSucceeds(
    aliceDb.collection("auditLogs").doc("log_1").set({
      actorUid: ALICE_UID,
      actorName: "Alice Mercer",
      action: "EVENT_RSVP",
      summary: "Registered for Annual Founders Gala",
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("auditLogs").get());
  await assertSucceeds(adminDb.collection("auditLogs").get());
  await assertFails(adminDb.collection("auditLogs").doc("log_1").delete());
});

test("Rejects @DocumentId 'id' field in raw writes", async () => {
  const adminDb = adminContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(
    adminDb.collection("starships").doc("ship_bad").set({
      id: "ship_bad",
      name: "Bad Ship",
      code: "BAD-1",
      region: "Global",
      motto: "",
      description: "",
      commanderName: "Cmdr",
      memberCount: 1,
      foundedYear: 2026,
      specialty: "",
      headquarters: "",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );
});
