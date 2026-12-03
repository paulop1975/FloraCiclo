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

test("Unauthenticated user: cannot read or write users, profiles, or cycles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("profiles").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_1").set({
      userId: ALICE_UID,
      name: "Sofia",
      avatarColorHex: "#D97B93",
      averageCycleLength: 28,
      averagePeriodLength: 5,
      lutealPhaseLength: 14,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid Kotlin UserAccount, WomanProfile, and CycleEntry payloads succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // 1. UserAccount create & partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Maria",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 2. WomanProfile create & partial update (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_1").set({
      userId: ALICE_UID,
      name: "Sofia",
      relationshipLabel: "Filha",
      avatarColorHex: "#D97B93",
      averageCycleLength: 28,
      averagePeriodLength: 5,
      lutealPhaseLength: 14,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_1").update({
      name: "Sofia L.",
      relationshipLabel: "",
      notes: "Ciclo regular",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List profiles
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profiles").get()
  );

  // 3. CycleEntry create, list, & update
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profiles")
      .doc("prof_1")
      .collection("cycles")
      .doc("cyc_1")
      .set({
        userId: ALICE_UID,
        profileId: "prof_1",
        startDateEpochDay: 20780,
        endDateEpochDay: 20784,
        flowIntensity: "MEDIUM",
        symptoms: ["Cólicas", "Cansaço"],
        notes: "Dia 1 tranquilo",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profiles")
      .doc("prof_1")
      .collection("cycles")
      .doc("cyc_1")
      .update({
        flowIntensity: "LIGHT",
        symptoms: ["Energia alta"],
        notes: "",
        updatedAt: new Date(Date.now() - 300),
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profiles")
      .doc("prof_1")
      .collection("cycles")
      .get()
  );
});

test("Security bounds: reject cross-user access, ghost fields, future timestamps, and orphaned cycles", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const ts = new Date(Date.now() - 5000);
    await db.collection("users").doc(BOB_UID).collection("profiles").doc("bob_prof").set({
      userId: BOB_UID,
      name: "Bob Profile",
      avatarColorHex: "#D97B93",
      averageCycleLength: 28,
      averagePeriodLength: 5,
      lutealPhaseLength: 14,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  // Cross-user read/write blocked
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("profiles").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("profiles").doc("bob_prof").update({
      name: "Hijacked",
      updatedAt: ts,
    })
  );

  // Ghost `id` or unknown field blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_bad").set({
      id: "prof_bad",
      userId: ALICE_UID,
      name: "Ghost",
      avatarColorHex: "#D97B93",
      averageCycleLength: 28,
      averagePeriodLength: 5,
      lutealPhaseLength: 14,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_future").set({
      userId: ALICE_UID,
      name: "Future",
      avatarColorHex: "#D97B93",
      averageCycleLength: 28,
      averagePeriodLength: 5,
      lutealPhaseLength: 14,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );

  // Orphaned cycle for non-existent profile blocked
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profiles")
      .doc("missing_profile")
      .collection("cycles")
      .doc("cyc_orphan")
      .set({
        userId: ALICE_UID,
        profileId: "missing_profile",
        startDateEpochDay: 20780,
        flowIntensity: "MEDIUM",
        symptoms: [],
        createdAt: ts,
        updatedAt: ts,
      })
  );
});
