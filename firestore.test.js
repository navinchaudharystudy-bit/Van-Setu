const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_guard_1";
const BOB_UID = "bob_guard_2";
const SUPER_ADMIN_UID = "nk_chaudhari_super";
const SUPER_ADMIN_EMAIL = "navinbhaichaudhary4185@gmail.com";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write field_registers or users", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("field_registers").where("userId", "==", ALICE_UID).get());
  await assertFails(
    db.collection("field_registers").doc("reg_1").set({
      userId: ALICE_UID,
      registerType: "RESCUE",
      title: "Unauthorized",
      status: "OPEN",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("BEAT_USER can self-approve only as BEAT_USER and cannot escalate to SUPER_ADMIN", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@forest.test",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@forest.test",
      displayName: "Alice Guard",
      mobile: "9876543210",
      designation: "બીટ ગાર્ડ (Forest Guard)",
      role: "BEAT_USER",
      adminStatus: "approved",
      verified: true,
      countryId: "IN",
      stateId: "GJ",
      circleId: "JND_CIRCLE",
      divisionId: "JND_DIV",
      rangeId: "DUNGAR_SOUTH",
      roundId: "KHODIYAR_ROUND",
      beatId: "KHODIYAR_BEAT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot self-promote to SUPER_ADMIN
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "SUPER_ADMIN",
      adminStatus: "approved",
      verified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Super Admin verified email can approve pending admins and inspect audit_logs", async () => {
  const superDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: SUPER_ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    superDb.collection("users").doc(SUPER_ADMIN_UID).set({
      userId: SUPER_ADMIN_UID,
      email: SUPER_ADMIN_EMAIL,
      displayName: "N.K. Chaudhari",
      role: "SUPER_ADMIN",
      adminStatus: "approved",
      verified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(spoofDb.collection("audit_logs").get());
  await assertSucceeds(superDb.collection("audit_logs").get());
});

test("Owner creates, updates, and queries field_registers; other user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("field_registers").doc("entry_1").set({
      userId: ALICE_UID,
      officerName: "Alice Guard",
      registerType: "WILDLIFE_OBSERVATION",
      title: "Lion Sighting Near Nala",
      notes: "2 adults observed moving east",
      latitude: 21.1243,
      longitude: 70.8242,
      accuracyMeters: 4.5,
      beat: "KHODIYAR_BEAT",
      status: "LOGGED",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("field_registers").doc("entry_1").update({
      notes: "Updated count: 2 adults, 1 cub",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("field_registers").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered query denied for non-admin
  await assertFails(aliceDb.collection("field_registers").get());
  // Cross-user read & write denied
  await assertFails(bobDb.collection("field_registers").doc("entry_1").get());
  await assertFails(bobDb.collection("field_registers").doc("entry_1").update({
    notes: "Hijacked",
    updatedAt: new Date(Date.now() - 500),
  }));
  // Shadow field rejected
  await assertFails(
    aliceDb.collection("field_registers").doc("entry_shadow").set({
      userId: ALICE_UID,
      registerType: "RESCUE",
      title: "Shadow Test",
      status: "OPEN",
      isVerified: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("field_registers").doc("entry_future").set({
      userId: ALICE_UID,
      registerType: "RESCUE",
      title: "Future TS",
      status: "OPEN",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Operational records in khodiyarroundfieldapp enforce ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("khodiyarroundfieldapp").doc("op_1").set({
      userId: ALICE_UID,
      module: "WATER_POINT",
      title: "Khodiyar Trough #1",
      subtitle: "Concrete Saucer",
      status: "FULL",
      beat: "KHODIYAR_BEAT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("khodiyarroundfieldapp").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("khodiyarroundfieldapp").doc("op_1").get());
});
