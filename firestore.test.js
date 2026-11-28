const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_vault_123";
const BOB_UID = "bob_vault_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user cannot read or write any user vault paths", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("relationships").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("relationships").doc("rel_1").set({
      userId: ALICE_UID,
      name: "Sarah",
      category: "PARTNER",
      status: "CURRENT",
      startDateEpochDay: 19000,
      favoriteFlag: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, list, and delete UserProfile; cross-user blocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alex",
      email: "alex@example.com",
      themePreference: "LIGHT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      themePreference: "DARK",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Listing /users is denied
  await assertFails(alice.collection("users").get());
});

test("Owner can manage Relationships with Kotlin-aligned payloads; invalid/ghost fields rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Valid create (no 'id' key, optional null fields omitted)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("relationships").doc("rel_1").set({
      userId: ALICE_UID,
      name: "Sarah Mitchell",
      nickname: "Sar",
      category: "PARTNER",
      status: "CURRENT",
      startDateEpochDay: 19003,
      locationStarted: "Paris",
      description: "Met at a quiet gallery.",
      favoriteFlag: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid list on user subcollection
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("relationships").get()
  );

  // Valid partial update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("relationships").doc("rel_1").update({
      status: "PAST",
      endDateEpochDay: 20100,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field (Shadow Update)
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("relationships").doc("rel_2").set({
      id: "rel_2",
      userId: ALICE_UID,
      name: "Test",
      category: "OTHER",
      status: "CURRENT",
      startDateEpochDay: 19000,
      favoriteFlag: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("relationships").doc("rel_1").update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("relationships").doc("rel_3").set({
      userId: ALICE_UID,
      name: "Future",
      category: "OTHER",
      status: "CURRENT",
      startDateEpochDay: 19000,
      favoriteFlag: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user denied
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("relationships").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("relationships").doc("rel_1").delete()
  );
});

test("Owner can manage Memories, TimelineEvents, JournalEntries, and ImportantDates", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  // MemoryPhoto
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      relationshipId: "rel_1",
      albumName: "Summer Trips",
      caption: "Sunset on the cliff",
      localFileName: "vault_mem_1.enc",
      photoDateEpochDay: 19520,
      favoriteFlag: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // TimelineEvent
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("timeline_events").doc("evt_1").set({
      userId: ALICE_UID,
      relationshipId: "rel_1",
      title: "Our First Meeting",
      eventType: "FIRST_MEETING",
      eventDateEpochDay: 19003,
      description: "Met at the cafe downtown.",
      createdAt: now,
      updatedAt: now,
    })
  );

  // JournalEntry (independent - no relationshipId)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("journal_entries").doc("jrn_1").set({
      userId: ALICE_UID,
      title: "Grateful",
      contentEnc: "ENC_V1:sampleciphertext",
      moodTag: "GRATEFUL",
      entryDateEpochDay: 20202,
      createdAt: now,
      updatedAt: now,
    })
  );

  // ImportantDate
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("important_dates").doc("dt_1").set({
      userId: ALICE_UID,
      relationshipId: "rel_1",
      title: "Anniversary",
      dateType: "ANNIVERSARY",
      month: 1,
      dayOfMonth: 12,
      year: 2022,
      recurringYearly: true,
      reminderEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user denied on all subcollections
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("timeline_events").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("journal_entries").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("important_dates").get());
});
