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
const ALICE_EMAIL = "alice@example.com";
const BOB_UID = "bob_456";
const BOB_EMAIL = "bob@example.com";
const CAROL_UID = "carol_789";
const CAROL_EMAIL = "carol@example.com";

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

test("Unauthenticated user: cannot read or write users, profiles, cycles, or shares", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("profiles").get());
  await assertFails(unauthDb.collection("shares").where("targetEmail", "==", BOB_EMAIL).get());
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
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: ALICE_EMAIL,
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

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profiles").get()
  );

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
        symptoms: ["cramps", "fatigue"],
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
        symptoms: ["energy"],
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

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profiles")
      .doc("prof_1")
      .collection("tpm")
      .doc("tpm_1")
      .set({
        userId: ALICE_UID,
        profileId: "prof_1",
        startDateEpochDay: 20775,
        symptoms: ["mood", "bloating"],
        notes: "Início da TPM",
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
      .collection("tpm")
      .doc("tpm_1")
      .update({
        endDateEpochDay: 20779,
        symptoms: ["fatigue"],
        notes: "",
        updatedAt: new Date(Date.now() - 200),
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profiles")
      .doc("prof_1")
      .collection("tpm")
      .get()
  );
});

test("Multi-user sharing: invite, verified acceptance, VIEWER read-only vs EDITOR cycle writes, role update, and revoke", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: BOB_EMAIL, email_verified: true }).firestore();
  const bobUnverifiedDb = testEnv.authenticatedContext(BOB_UID, { email: BOB_EMAIL, email_verified: false }).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID, { email: CAROL_EMAIL, email_verified: true }).firestore();
  const ts = new Date(Date.now() - 3000);

  const profileRef = aliceDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_shared");
  const cycleRef = profileRef.collection("cycles").doc("cyc_shared_1");
  const shareId = "sh_alice_prof_shared_bob";
  const shareRefAlice = aliceDb.collection("shares").doc(shareId);
  const shareRefBob = bobDb.collection("shares").doc(shareId);
  const memberRefBob = profileRef.collection("members").doc(BOB_UID);

  // Alice creates profile and cycle
  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      name: "Sofia",
      avatarColorHex: "#D97B93",
      averageCycleLength: 28,
      averagePeriodLength: 5,
      lutealPhaseLength: 14,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    cycleRef.set({
      userId: ALICE_UID,
      profileId: "prof_shared",
      startDateEpochDay: 20780,
      flowIntensity: "MEDIUM",
      symptoms: ["cramps"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot invite self
  await assertFails(
    aliceDb.collection("shares").doc("sh_self").set({
      ownerUid: ALICE_UID,
      ownerDisplayName: "Alice",
      profileId: "prof_shared",
      profileName: "Sofia",
      targetEmail: ALICE_EMAIL,
      role: "VIEWER",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice invites Bob as VIEWER and syncs sharedEmails on profile & cycle
  const inviteBatch = aliceDb.batch();
  inviteBatch.set(shareRefAlice, {
    ownerUid: ALICE_UID,
    ownerDisplayName: "Alice",
    ownerEmail: ALICE_EMAIL,
    profileId: "prof_shared",
    profileName: "Sofia",
    targetEmail: BOB_EMAIL,
    role: "VIEWER",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });
  inviteBatch.update(profileRef, { sharedEmails: [BOB_EMAIL], updatedAt: ts });
  inviteBatch.update(cycleRef, { sharedEmails: [BOB_EMAIL], updatedAt: ts });
  await assertSucceeds(inviteBatch.commit());

  // Unverified email cannot list or accept Bob's share
  await assertFails(bobUnverifiedDb.collection("shares").where("targetEmail", "==", BOB_EMAIL).get());
  await assertFails(carolDb.collection("shares").where("targetEmail", "==", BOB_EMAIL).get());

  // Bob with verified email can list his incoming shares
  await assertSucceeds(bobDb.collection("shares").where("targetEmail", "==", BOB_EMAIL).get());

  // Bob CANNOT create member with escalated EDITOR role on a VIEWER share
  const badAcceptBatch = bobDb.batch();
  badAcceptBatch.set(bobDb.doc(`users/${ALICE_UID}/profiles/prof_shared/members/${BOB_UID}`), {
    ownerUid: ALICE_UID,
    profileId: "prof_shared",
    memberUid: BOB_UID,
    memberEmail: BOB_EMAIL,
    memberDisplayName: "Bob",
    shareId,
    role: "EDITOR",
    createdAt: ts,
    updatedAt: ts,
  });
  badAcceptBatch.update(shareRefBob, {
    status: "ACTIVE",
    memberUid: BOB_UID,
    memberDisplayName: "Bob",
    updatedAt: ts,
  });
  await assertFails(badAcceptBatch.commit());

  // Bob accepts properly as VIEWER (atomic batch updating share + creating member)
  const acceptBatch = bobDb.batch();
  acceptBatch.set(bobDb.doc(`users/${ALICE_UID}/profiles/prof_shared/members/${BOB_UID}`), {
    ownerUid: ALICE_UID,
    profileId: "prof_shared",
    memberUid: BOB_UID,
    memberEmail: BOB_EMAIL,
    memberDisplayName: "Bob",
    shareId,
    role: "VIEWER",
    createdAt: ts,
    updatedAt: ts,
  });
  acceptBatch.update(shareRefBob, {
    status: "ACTIVE",
    memberUid: BOB_UID,
    memberDisplayName: "Bob",
    updatedAt: ts,
  });
  await assertSucceeds(acceptBatch.commit());

  // Bob can get the shared profile and list filtered cycles
  await assertSucceeds(bobDb.doc(`users/${ALICE_UID}/profiles/prof_shared`).get());
  await assertSucceeds(
    bobDb
      .collection(`users/${ALICE_UID}/profiles/prof_shared/cycles`)
      .where("sharedEmails", "array-contains", BOB_EMAIL)
      .get()
  );

  // Bob CANNOT list unfiltered cycles, CANNOT list Alice's profiles, and Carol CANNOT read
  await assertFails(bobDb.collection(`users/${ALICE_UID}/profiles/prof_shared/cycles`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/profiles`).get());
  await assertFails(carolDb.doc(`users/${ALICE_UID}/profiles/prof_shared`).get());

  // VIEWER Bob CANNOT create, update, or delete cycles, nor modify the profile
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/profiles/prof_shared/cycles`)
      .doc("cyc_bob_denied")
      .set({
        userId: ALICE_UID,
        profileId: "prof_shared",
        startDateEpochDay: 20810,
        flowIntensity: "LIGHT",
        symptoms: [],
        sharedEmails: [BOB_EMAIL],
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/profiles/prof_shared/cycles/cyc_shared_1`).update({
      flowIntensity: "HEAVY",
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/profiles/prof_shared`).update({
      name: "Hijacked",
      updatedAt: ts,
    })
  );

  // Alice promotes Bob to EDITOR
  const promoteBatch = aliceDb.batch();
  promoteBatch.update(shareRefAlice, { role: "EDITOR", updatedAt: new Date(Date.now() - 1000) });
  promoteBatch.update(memberRefBob, { role: "EDITOR", updatedAt: new Date(Date.now() - 1000) });
  await assertSucceeds(promoteBatch.commit());

  // EDITOR Bob CAN create and update cycles when keeping sharedEmails consistent, but still CANNOT edit/delete profile
  await assertSucceeds(
    bobDb
      .collection(`users/${ALICE_UID}/profiles/prof_shared/cycles`)
      .doc("cyc_bob_ok")
      .set({
        userId: ALICE_UID,
        profileId: "prof_shared",
        startDateEpochDay: 20810,
        flowIntensity: "LIGHT",
        symptoms: ["sleep"],
        sharedEmails: [BOB_EMAIL],
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertSucceeds(
    bobDb.doc(`users/${ALICE_UID}/profiles/prof_shared/cycles/cyc_bob_ok`).update({
      flowIntensity: "MEDIUM",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/profiles/prof_shared`).update({
      name: "Still Forbidden",
      updatedAt: ts,
    })
  );

  // Alice revokes Bob's access
  const revokeBatch = aliceDb.batch();
  revokeBatch.delete(shareRefAlice);
  revokeBatch.delete(memberRefBob);
  revokeBatch.update(profileRef, { sharedEmails: [], updatedAt: new Date(Date.now() - 200) });
  revokeBatch.update(cycleRef, { sharedEmails: [], updatedAt: new Date(Date.now() - 200) });
  await assertSucceeds(revokeBatch.commit());

  // Bob can no longer read the profile or write cycles
  await assertFails(bobDb.doc(`users/${ALICE_UID}/profiles/prof_shared`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/profiles/prof_shared/cycles/cyc_bob_ok`).delete()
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

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("profiles").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("profiles").doc("bob_prof").update({
      name: "Hijacked",
      updatedAt: ts,
    })
  );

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
