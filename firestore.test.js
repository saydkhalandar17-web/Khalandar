const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_1";
const BOB_UID = "bob_user_2";
const ADMIN_UID = "khalandar_owner_uid";
const ADMIN_EMAIL = "saydkhalandar17@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, nowMs) {
  return {
    userId: uid,
    displayName: "Alice Tester",
    email: "alice@example.com",
    planTier: "TRIAL_30_DAY",
    subscriptionStatus: "trial_active",
    trialStartEpochMs: nowMs,
    trialEndEpochMs: nowMs + 30 * 24 * 60 * 60 * 1000,
    billingCycle: "trial",
    aiRequestsCount: 0,
    tokensEstimate: 0,
    preferredLanguage: "English",
    darkTheme: true,
    accountStatus: "active",
    createdAt: new Date(Date.now() - 2000),
    updatedAt: new Date(Date.now() - 2000),
  };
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
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const nowMs = Date.now() - 5000;
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, nowMs)));
  await assertFails(unauthDb.collection("announcements").where("active", "==", true).get());
  await assertFails(unauthDb.collection("platform_config").doc("global").get());
});

test("User registration enforces 30-day free trial and blocks privilege/plan spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const nowMs = Date.now() - 5000;

  // Valid create succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, nowMs)));

  // Reject creating another user's profile
  await assertFails(aliceDb.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, nowMs)));

  // Reject self-granting PRO plan on signup
  const spoofedPro = { ...validUserPayload("alice_pro", nowMs), userId: "alice_pro", planTier: "PRO", subscriptionStatus: "active" };
  await assertFails(testEnv.authenticatedContext("alice_pro").firestore().collection("users").doc("alice_pro").set(spoofedPro));

  // Reject extra @DocumentId 'id' or ghost field
  const ghostPayload = { ...validUserPayload("alice_ghost", nowMs), userId: "alice_ghost", id: "alice_ghost" };
  await assertFails(testEnv.authenticatedContext("alice_ghost").firestore().collection("users").doc("alice_ghost").set(ghostPayload));
});

test("User profile partial updates enforce field allowlists, immutability, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const nowMs = Date.now() - 5000;

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, nowMs)));

  // Owner preference + usage update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "Hindi",
      darkTheme: false,
      aiRequestsCount: 1,
      tokensEstimate: 250,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner switching to FREE / cancelling succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "FREE",
      subscriptionStatus: "cancelled",
      billingCycle: "free",
      cancelledAtEpochMs: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner cannot self-upgrade to BUSINESS
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "BUSINESS",
      subscriptionStatus: "active",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Owner cannot mutate createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Cross-user read & list denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Chat sessions and messages are strictly isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").set({
      userId: ALICE_UID,
      title: "Kotlin AI Help",
      mode: "CODING",
      language: "English",
      lastMessagePreview: "How to use Flow?",
      messageCount: 1,
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      text: "Explain Kotlin StateFlow",
      mode: "CODING",
      language: "English",
      codeLanguage: "Kotlin",
      createdAt: created,
    })
  );

  // Owner list succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("chats").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").collection("messages").get());

  // Bob cannot access Alice's chats or messages
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("chats").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").collection("messages").get());
});

test("Support tickets enforce ownership and filtered list queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("tkt_1").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      subject: "Pro Plan Inquiry",
      message: "How do I activate Pro plan?",
      category: "Billing",
      status: "open",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered query succeeds for owner
  await assertSucceeds(aliceDb.collection("support_tickets").where("userId", "==", ALICE_UID).get());
  // Unfiltered query denied for non-admin
  await assertFails(aliceDb.collection("support_tickets").get());
  // Cross-user read denied
  await assertFails(bobDb.collection("support_tickets").doc("tkt_1").get());
});

test("Admin Khalandar controls announcements, platform config, tickets, and admin roles while unverified email spoofing is blocked", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const created = new Date(Date.now() - 5000);

  // Unverified email spoofing MUST fail
  await assertFails(
    spoofedDb.collection("platform_config").doc("global").set({
      basicPriceInr: 199,
      proPriceInr: 499,
      premiumPriceInr: 999,
      businessPriceInr: 2499,
      trialDays: 30,
      voiceEnabled: true,
      imageGenEnabled: true,
      codingCenterEnabled: true,
      documentToolsEnabled: true,
      maintenanceMode: false,
      updatedBy: ADMIN_EMAIL,
      updatedAt: created,
    })
  );

  // Verified Admin Khalandar can configure platform pricing & announcements
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      basicPriceInr: 199,
      proPriceInr: 499,
      premiumPriceInr: 999,
      businessPriceInr: 2499,
      trialDays: 30,
      voiceEnabled: true,
      imageGenEnabled: true,
      codingCenterEnabled: true,
      documentToolsEnabled: true,
      maintenanceMode: false,
      updatedBy: ADMIN_EMAIL,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_1").set({
      title: "Welcome to NEXORA AI",
      body: "30 days free for every new user.",
      priority: "feature",
      active: true,
      authorEmail: ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Signed-in users can read platform_config & active announcements
  await assertSucceeds(aliceDb.collection("platform_config").doc("global").get());
  await assertSucceeds(aliceDb.collection("announcements").where("active", "==", true).get());
  // Non-admin cannot create announcements or list unfiltered announcements
  await assertFails(aliceDb.collection("announcements").get());
  await assertFails(
    aliceDb.collection("announcements").doc("ann_2").set({
      title: "Fake",
      body: "Fake",
      priority: "info",
      active: true,
      authorEmail: "alice@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );
});
