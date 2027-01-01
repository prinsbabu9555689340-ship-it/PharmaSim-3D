const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, overrides = {}) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    studentName: "Aarav Sharma",
    email: "aarav@pharmacy.edu",
    collegeName: "National Institute of Pharmacy",
    rollNumber: "BP-2027-042",
    course: "B.Pharma",
    year: "3rd Year",
    completedPracticals: [],
    sandboxUnlocked: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validFormulation(uid, overrides = {}) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    medicineId: "paracetamol",
    saltName: "Paracetamol (Acetaminophen)",
    brandExample: "Dolo 650",
    strengthMg: 650,
    manufacturingMethod: "Wet Granulation",
    mode: "GUIDED",
    status: "SAFE",
    totalWeightMg: 780,
    apiMg: 650,
    binderMg: 26,
    diluentMg: 65,
    disintegrantMg: 31,
    lubricantMg: 8,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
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

test("Unauthenticated users cannot read or write profiles or formulations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("formulations").get()
  );
});

test("Student can create, read, and update own profile with Kotlin-aligned fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfile(ALICE_UID)));
  await assertSucceeds(profileRef.get());

  // Partial update: mark practical completed and unlock sandbox
  await assertSucceeds(
    profileRef.update({
      completedPracticals: ["paracetamol"],
      sandboxUnlocked: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid D.Pharma 4th Year combination
  await assertFails(
    profileRef.update({
      course: "D.Pharma",
      year: "4th Year",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Student cannot access or modify another student's profile or formulations", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("formulations")
      .doc("form_1")
      .set(validFormulation(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      collegeName: "Hacked College",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("formulations").get()
  );
});

test("Student can create, list, update, and delete own formulations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const formsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("formulations");

  // Empty list query succeeds without referencing existing()
  await assertSucceeds(formsCol.get());

  await assertSucceeds(formsCol.doc("form_1").set(validFormulation(ALICE_UID)));
  await assertSucceeds(formsCol.get());

  // Reject extra @DocumentId 'id' field in payload
  await assertFails(
    formsCol.doc("form_2").set(validFormulation(ALICE_UID, { id: "form_2" }))
  );

  // Reject future timestamp
  await assertFails(
    formsCol
      .doc("form_3")
      .set(
        validFormulation(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
      )
  );

  // Reject invalid manufacturing method
  await assertFails(
    formsCol
      .doc("form_4")
      .set(
        validFormulation(ALICE_UID, { manufacturingMethod: "Laser Printing" })
      )
  );

  // Reject overdose strength above schema cap
  await assertFails(
    formsCol.doc("form_5").set(validFormulation(ALICE_UID, { strengthMg: 9999 }))
  );

  await assertSucceeds(formsCol.doc("form_1").delete());
});
