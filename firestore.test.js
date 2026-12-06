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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validGoalPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "House Down Payment",
    category: "HOUSE_DOWN_PAYMENT",
    targetAmount: 120000,
    currentAmount: 45000,
    targetDateEpochDay: 21500,
    monthlyContribution: 1850,
    notes: "Liquid high-yield reserve",
    reminderEnabled: true,
    reminderDaysBefore: 30,
    priority: "HIGH",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read, list, create, or delete goals", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceGoals = unauthDb.collection("users").doc(ALICE_UID).collection("goals");

  await assertFails(aliceGoals.get());
  await assertFails(aliceGoals.doc("goal_1").get());
  await assertFails(aliceGoals.doc("goal_1").set(validGoalPayload(ALICE_UID)));
  await assertFails(aliceGoals.doc("goal_1").delete());
});

test("Owner can create, list, partially update progress, fully edit, and delete goal", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const goalRef = aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("goal_retire");

  // Create without `@DocumentId` id field in payload
  await assertSucceeds(goalRef.set(validGoalPayload(ALICE_UID, { name: "Retirement", category: "RETIREMENT" })));

  // List subcollection (scoped to userId path)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("goals").get());

  // Partial manual progress update
  await assertSucceeds(
    goalRef.update({
      currentAmount: 55000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Full goal edit preserving createdAt & userId
  await assertSucceeds(
    goalRef.update({
      name: "Early Retirement",
      category: "RETIREMENT",
      targetAmount: 1400000,
      currentAmount: 55000,
      targetDateEpochDay: 24000,
      monthlyContribution: 2600,
      notes: "401k + Roth IRA",
      reminderEnabled: true,
      reminderDaysBefore: 14,
      priority: "MEDIUM",
      updatedAt: new Date(Date.now() - 250),
    })
  );

  await assertSucceeds(goalRef.delete());
});

test("Cross-user access (Bob reading/writing/deleting Alice's goals) is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("alice_goal")
      .set(validGoalPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceGoals = bobDb.collection("users").doc(ALICE_UID).collection("goals");

  await assertFails(aliceGoals.get());
  await assertFails(aliceGoals.doc("alice_goal").get());
  await assertFails(aliceGoals.doc("bob_inject").set(validGoalPayload(BOB_UID)));
  await assertFails(
    aliceGoals.doc("alice_goal").update({
      currentAmount: 999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceGoals.doc("alice_goal").delete());
});

test("Schema validation rejects ghost fields, id field, immutable tampering, future timestamps, and invalid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceGoals = aliceDb.collection("users").doc(ALICE_UID).collection("goals");

  // Reject ghost field / @DocumentId 'id' inside body
  await assertFails(
    aliceGoals.doc("goal_bad_id").set(validGoalPayload(ALICE_UID, { id: "goal_bad_id" }))
  );
  await assertFails(
    aliceGoals.doc("goal_ghost").set(validGoalPayload(ALICE_UID, { isAdmin: true }))
  );

  // Reject non-positive targetAmount or invalid category
  await assertFails(
    aliceGoals.doc("goal_zero").set(validGoalPayload(ALICE_UID, { targetAmount: 0 }))
  );
  await assertFails(
    aliceGoals.doc("goal_bad_cat").set(validGoalPayload(ALICE_UID, { category: "CRYPTO" }))
  );
  await assertFails(
    aliceGoals.doc("goal_bad_prio").set(validGoalPayload(ALICE_UID, { priority: "URGENT" }))
  );

  // Reject future timestamp
  await assertFails(
    aliceGoals
      .doc("goal_future")
      .set(validGoalPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Valid create, then reject immutable createdAt / userId tampering
  await assertSucceeds(aliceGoals.doc("goal_ok").set(validGoalPayload(ALICE_UID)));
  await assertFails(
    aliceGoals.doc("goal_ok").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceGoals.doc("goal_ok").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
