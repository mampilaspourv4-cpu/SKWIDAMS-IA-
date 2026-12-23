const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_1";
const ADMIN_EMAIL = "Mampilaspourv4@gmail.com";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const VALID_CODE_ABYSS = "SKWID-7K4M92QP-ABYSS";
const VALID_CODE_MUSE = "SKWID-8H3N52WR-MUSE";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function adminDb(verified = true) {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: verified,
  }).firestore();
}

function userDb(uid, email = "user@example.com") {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  }).firestore();
}

test("Unauthenticated user: denied everywhere", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("accessCodes").get());
  await assertFails(db.collection("accessCodes").doc(VALID_CODE_ABYSS).get());
  await assertFails(db.collection("models").get());
});

test("User isolation: Alice cannot read or write Bob's profile, conversations, messages, or quotas", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      responseStyle: "normal",
      defaultEffort: "medium",
      defaultModelId: "flash",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(BOB_UID).collection("conversations").doc("conv_b").set({
      userId: BOB_UID,
      title: "Secret",
      modelId: "flash",
      effort: "medium",
      lastMessagePreview: "Bonjour",
      messageCount: 1,
      createdAt: now,
      updatedAt: now,
    });
  });

  const alice = userDb(ALICE_UID, "alice@example.com");
  await assertFails(alice.collection("users").doc(BOB_UID).get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("conversations").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("conversations").doc("conv_b").delete());
});

test("Access codes: admin with verified email creates and lists; spoofed unverified admin denied", async () => {
  const now = new Date(Date.now() - 2000);
  const payload = {
    modelId: "abyss",
    modelTag: "ABYSS",
    used: false,
    createdBy: ADMIN_UID,
    createdAt: now,
  };
  await assertFails(adminDb(false).collection("accessCodes").doc(VALID_CODE_ABYSS).set(payload));
  await assertFails(adminDb(false).collection("accessCodes").get());
  await assertSucceeds(adminDb(true).collection("accessCodes").doc(VALID_CODE_ABYSS).set(payload));
  await assertSucceeds(adminDb(true).collection("accessCodes").get());
});

test("Access codes: non-admin cannot list or create codes, cannot unlock without redeeming", async () => {
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(adminDb(true).collection("accessCodes").doc(VALID_CODE_ABYSS).set({
    modelId: "abyss",
    modelTag: "ABYSS",
    used: false,
    createdBy: ADMIN_UID,
    createdAt: now,
  }));

  const alice = userDb(ALICE_UID, "alice@example.com");
  await assertFails(alice.collection("accessCodes").get());
  await assertFails(alice.collection("accessCodes").doc(VALID_CODE_MUSE).set({
    modelId: "muse",
    modelTag: "MUSE",
    used: false,
    createdBy: ALICE_UID,
    createdAt: now,
  }));
  // Reading exact code ID succeeds
  await assertSucceeds(alice.collection("accessCodes").doc(VALID_CODE_ABYSS).get());
  // Unlocking without atomic code update fails
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("unlockedModels").doc("abyss").set({
    userId: ALICE_UID,
    modelId: "abyss",
    codeId: VALID_CODE_ABYSS,
    unlockedAt: now,
  }));
});

test("Access codes: atomic batch redemption succeeds once and blocks reuse by another user", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("accessCodes").doc(VALID_CODE_ABYSS).set({
      modelId: "abyss",
      modelTag: "ABYSS",
      used: false,
      createdBy: ADMIN_UID,
      createdAt: now,
    });
  });

  const alice = userDb(ALICE_UID, "alice@example.com");
  const batchAlice = alice.batch();
  batchAlice.update(alice.collection("accessCodes").doc(VALID_CODE_ABYSS), {
    used: true,
    usedBy: ALICE_UID,
    usedByEmail: "alice@example.com",
    usedAt: now,
  });
  batchAlice.set(alice.collection("users").doc(ALICE_UID).collection("unlockedModels").doc("abyss"), {
    userId: ALICE_UID,
    modelId: "abyss",
    codeId: VALID_CODE_ABYSS,
    unlockedAt: now,
  });
  await assertSucceeds(batchAlice.commit());

  // Bob cannot reuse the already used code
  const bob = userDb(BOB_UID, "bob@example.com");
  const batchBob = bob.batch();
  batchBob.update(bob.collection("accessCodes").doc(VALID_CODE_ABYSS), {
    used: true,
    usedBy: BOB_UID,
    usedByEmail: "bob@example.com",
    usedAt: now,
  });
  batchBob.set(bob.collection("users").doc(BOB_UID).collection("unlockedModels").doc("abyss"), {
    userId: BOB_UID,
    modelId: "abyss",
    codeId: VALID_CODE_ABYSS,
    unlockedAt: now,
  });
  await assertFails(batchBob.commit());
});

test("Daily usage quotas: monotonic increase allowed, reset/decrement denied", async () => {
  const now = new Date(Date.now() - 2000);
  const alice = userDb(ALICE_UID, "alice@example.com");
  const usageRef = alice.collection("users").doc(ALICE_UID).collection("usage").doc("2026-12-22");
  await assertSucceeds(usageRef.set({
    userId: ALICE_UID,
    dayKey: "2026-12-22",
    totalMessages: 1,
    flashMessages: 1,
    museMessages: 0,
    codeMessages: 0,
    scoutMessages: 0,
    abyssMessages: 0,
    imagesGenerated: 0,
    lastMessageAt: now,
    updatedAt: now,
  }));
  await assertSucceeds(usageRef.update({
    totalMessages: 2,
    flashMessages: 2,
    lastMessageAt: now,
    updatedAt: now,
  }));
  // Decrement blocked
  await assertFails(usageRef.update({
    flashMessages: 0,
    updatedAt: now,
  }));
  // Exceeding 20 flash messages blocked
  await assertFails(usageRef.update({
    flashMessages: 21,
    updatedAt: now,
  }));
});

test("Conversation and message lifecycle + shadow field rejection", async () => {
  const now = new Date(Date.now() - 2000);
  const alice = userDb(ALICE_UID, "alice@example.com");
  const convRef = alice.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1");
  await assertSucceeds(convRef.set({
    userId: ALICE_UID,
    title: "Nouvelle conversation",
    modelId: "flash",
    effort: "medium",
    lastMessagePreview: "",
    messageCount: 0,
    createdAt: now,
    updatedAt: now,
  }));
  await assertSucceeds(convRef.update({
    title: "Idées de recettes",
    updatedAt: now,
  }));
  // Shadow field rejected
  await assertFails(convRef.update({
    isAdmin: true,
    updatedAt: now,
  }));
  await assertSucceeds(convRef.collection("messages").doc("msg_1").set({
    userId: ALICE_UID,
    role: "user",
    text: "Bonjour Skwidams !",
    modelId: "flash",
    effort: "medium",
    webSearchUsed: false,
    sources: [],
    hasImage: false,
    createdAt: now,
  }));
  await assertSucceeds(convRef.collection("messages").get());
  await assertSucceeds(convRef.delete());
});
