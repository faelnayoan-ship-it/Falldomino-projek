const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_EMAIL = "neonj3193@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function validUserPayload(uid, email = "alice@example.com") {
  const now = pastDate();
  return {
    uid,
    email,
    displayName: "Alice Dev",
    username: "alice_dev",
    role: "user",
    plan: "free",
    preferredModel: "gemini-3.8-flash",
    theme: "dark",
    ttsEnabled: true,
    webSearchEnabled: false,
    dailyUsedCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("repositories").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("billingRequests").where("uid", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("appConfig").doc("global").get());
});

test("UserProfile: owner create/update works, role/plan self-escalation rejected, cross-user rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Reject self-escalation on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      plan: "ultra",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastDate(500),
    })
  );

  // Valid settings update including TTS voice & speed succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      theme: "light",
      preferredModel: "gemini-4-argon",
      ttsVoice: "Aoede",
      ttsSpeed: 1.15,
      updatedAt: pastDate(500),
    })
  );

  // Invalid TTS voice or out-of-range speed rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ttsVoice: "InvalidVoice",
      updatedAt: pastDate(450),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ttsSpeed: 3.5,
      updatedAt: pastDate(450),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ theme: "light", updatedAt: pastDate(500) }));

  // Future timestamp rejected
  const badPayload = validUserPayload(BOB_UID, "bob@example.com");
  badPayload.createdAt = new Date(Date.now() + 60000);
  await assertFails(bobDb.collection("users").doc(BOB_UID).set(badPayload));
});

test("User chats, messages, studioSnapshots, and RAG projects enforce owner isolation & parent exists", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").set({
      uid: ALICE_UID,
      title: "Combat System",
      presetRole: "architect",
      model: "gemini-3.8-flash",
      messageCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").collection("messages").doc("msg_1").set({
      uid: ALICE_UID,
      chatId: "chat_1",
      role: "user",
      content: "Buatkan server combat module dengan cooldown check",
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").update({
      topicSummary: "Topik 1: Sistem combat Roblox. Topik aktif: Game VD (Violence District).",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").update({
      topicSummary: "x".repeat(4001),
      updatedAt: pastDate(350),
    })
  );

  // Unfiltered user-scoped list succeeds cleanly even on empty/populated subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studioSnapshots").orderBy("createdAt", "desc").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studioSnapshots").doc("snap_1").set({
      uid: ALICE_UID,
      type: "3d_preset",
      title: "Mecha Cobalt",
      summary: "model=mecha;finish=cobalt;lighting=cyber",
      tags: ["mecha", "3d"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      uid: ALICE_UID,
      name: "Blade Quest",
      fileCount: 0,
      symbolCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").collection("files").doc("file_1").set({
      uid: ALICE_UID,
      projectId: "proj_1",
      path: "ServerScriptService/Combat.server.luau",
      content: "local Players = game:GetService('Players')",
      symbolsCount: 1,
      symbols: ["svc Players"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("chats").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
});

test("Script Vault repositories: public vs private isolation, star increment, unfiltered list denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = pastDate();

  // Private repo created by Alice
  await assertSucceeds(
    aliceDb.collection("repositories").doc("repo_priv").set({
      ownerUid: ALICE_UID,
      ownerUsername: "alice_dev",
      name: "Secret Economy",
      slug: "secret-economy",
      category: "Economy",
      visibility: "private",
      starsCount: 0,
      forksCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Public repo created by Alice
  await assertSucceeds(
    aliceDb.collection("repositories").doc("repo_pub").set({
      ownerUid: ALICE_UID,
      ownerUsername: "alice_dev",
      name: "Open DataStore Kit",
      slug: "open-datastore-kit",
      category: "DataStore",
      visibility: "public",
      starsCount: 0,
      forksCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice queries her own repositories
  await assertSucceeds(
    aliceDb.collection("repositories").where("ownerUid", "==", ALICE_UID).orderBy("updatedAt", "desc").get()
  );

  // Bob queries public repositories
  await assertSucceeds(
    bobDb.collection("repositories").where("visibility", "==", "public").orderBy("starsCount", "desc").get()
  );

  // Bob CANNOT list all repositories unfiltered or read Alice's private repo
  await assertFails(bobDb.collection("repositories").get());
  await assertFails(bobDb.collection("repositories").doc("repo_priv").get());

  // Bob CAN star public repo by +1, CANNOT hijack visibility
  await assertSucceeds(
    bobDb.collection("repositories").doc("repo_pub").update({
      starsCount: 1,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("repositories").doc("repo_pub").update({
      visibility: "private",
      updatedAt: pastDate(400),
    })
  );
});

test("Billing requests & Admin controls: email_verified required for bootstrapped admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const realAdminDb = testEnv.authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("billingRequests").doc("bill_1").set({
      uid: ALICE_UID,
      email: "alice@example.com",
      targetPlan: "pro",
      paymentMethod: "DANA",
      amountIdr: 49000,
      referenceNote: "DANA-REF-001",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoofed unverified admin email rejected
  await assertFails(
    spoofAdminDb.collection("billingRequests").doc("bill_1").update({
      status: "approved",
      updatedAt: pastDate(400),
    })
  );

  // Verified bootstrapped owner approves billing & updates appConfig
  await assertSucceeds(
    realAdminDb.collection("billingRequests").doc("bill_1").update({
      status: "approved",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    realAdminDb.collection("appConfig").doc("global").set({
      announcementBanner: "Welcome to NexCode Studio Android!",
      maintenanceMode: false,
      danaNumber: "0812-3456-7890",
      gopayNumber: "0812-3456-7890",
      proPriceIdr: 49000,
      ultraPriceIdr: 149000,
      updatedAt: pastDate(300),
    })
  );
});
