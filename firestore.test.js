const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

test("Unauthenticated users cannot read or write any user collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/conversations`).get());
  await assertFails(
    db.collection(`users/${ALICE_UID}/memories`).doc("mem_1").set({
      userId: ALICE_UID,
      title: "Language",
      content: "Prefers Urdu",
      category: "Preference",
      enabled: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, partially update, and delete memories", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  await assertSucceeds(
    db.collection(`users/${ALICE_UID}/memories`).doc("mem_1").set({
      userId: ALICE_UID,
      title: "Language",
      content: "Reply in Roman Urdu",
      category: "Preference",
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/memories`).get());
  await assertSucceeds(
    db.collection(`users/${ALICE_UID}/memories`).doc("mem_1").update({
      content: "Reply in Urdu & English",
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject future timestamp & shadow field & immutable createdAt overwrite
  await assertFails(
    db.collection(`users/${ALICE_UID}/memories`).doc("mem_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    db.collection(`users/${ALICE_UID}/memories`).doc("mem_2").set({
      userId: ALICE_UID,
      title: "Bad",
      content: "Future",
      category: "General",
      enabled: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    db.collection(`users/${ALICE_UID}/memories`).doc("mem_3").set({
      id: "mem_3",
      userId: ALICE_UID,
      title: "Shadow id",
      content: "Must fail",
      category: "General",
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/memories`).doc("mem_1").delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection(`users/${ALICE_UID}/memories`).doc("mem_1").set({
      userId: ALICE_UID,
      title: "Secret",
      content: "Private note",
      category: "Personal",
      enabled: true,
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).doc("mem_1").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).doc("mem_1").delete());
});

test("Owner can manage conversations and messages with valid roles", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  await assertSucceeds(
    db.collection(`users/${ALICE_UID}/conversations`).doc("conv_1").set({
      userId: ALICE_UID,
      title: "Kotlin Help",
      languageCode: "en",
      pinned: false,
      favorite: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    db.collection(`users/${ALICE_UID}/conversations/conv_1/messages`).doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      content: "Hello Smart AI!",
      languageCode: "en",
      createdAt: created,
      updatedAt: created,
    })
  );
  // Reject invalid role
  await assertFails(
    db.collection(`users/${ALICE_UID}/conversations/conv_1/messages`).doc("msg_2").set({
      userId: ALICE_UID,
      role: "system",
      content: "Spoofed role",
      languageCode: "en",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Owner can save and remove favorite news articles", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  await assertSucceeds(
    db.collection(`users/${ALICE_UID}/favorite_news`).doc("art_1").set({
      userId: ALICE_UID,
      title: "Headline",
      description: "Summary excerpt",
      source: "Dawn News",
      url: "https://www.dawn.com/news/123",
      category: "Pakistan",
      pubDate: "27 Dec",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/favorite_news`).get());
  await assertSucceeds(db.collection(`users/${ALICE_UID}/favorite_news`).doc("art_1").delete());
});
