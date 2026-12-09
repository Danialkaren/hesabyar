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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validSettings(uid = ALICE_UID, ts = pastDate()) {
  return {
    userId: uid,
    schemaVersion: 1,
    displayName: "دانیال",
    shopName: "مغازه مرکزی",
    currencyUnit: "TOMAN",
    monthlySavingsGoal: 15000000,
    warningThresholdPercent: 80,
    deductShopFromIncome: true,
    carryOverEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCommitment(uid = ALICE_UID, ts = pastDate()) {
  return {
    userId: uid,
    schemaVersion: 1,
    title: "اجاره مغازه",
    kind: "SHOP_RENT",
    monthlyAmount: 25000000,
    dueDay: 1,
    active: true,
    note: "اول هر ماه",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTransaction(uid = ALICE_UID, ts = pastDate()) {
  return {
    userId: uid,
    schemaVersion: 1,
    type: "EXPENSE",
    bucket: "HOME",
    category: "خواربار",
    title: "خرید نان و لبنیات",
    amount: 350000,
    paymentMethod: "CARD",
    dateKey: "2026-12-05",
    jalaliDate: "1405/09/14",
    jalaliMonthKey: "1405-09",
    timeText: "11:20",
    epochMillis: Date.now() - 5000,
    quantityNote: "۳ عدد",
    note: "سوپرمارکت محله",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set(validSettings(ALICE_UID))
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauth
      .collection("users")
      .doc(ALICE_UID)
      .collection("commitments")
      .doc("c1")
      .set(validCommitment(ALICE_UID))
  );
});

test("Owner can create, read, and partially update settings; ghost fields and immutable mutations fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = alice.collection("users").doc(ALICE_UID);

  await assertSucceeds(ref.set(validSettings(ALICE_UID)));
  await assertSucceeds(ref.get());
  // Listing /users root is forbidden
  await assertFails(alice.collection("users").get());

  // Valid partial update
  await assertSucceeds(
    ref.update({
      monthlySavingsGoal: 20000000,
      warningThresholdPercent: 85,
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    ref.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Ghost field shadow update fails
  await assertFails(
    ref.update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Out-of-bounds warning threshold fails
  await assertFails(
    ref.update({
      warningThresholdPercent: 10,
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    ref.update({
      monthlySavingsGoal: 1000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can CRUD commitments including toggle active; invalid payloads rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = alice.collection("users").doc(ALICE_UID).collection("commitments");

  // Empty subcollection list succeeds
  await assertSucceeds(col.get());

  // Create with optional note omitted
  const minimal = validCommitment(ALICE_UID);
  delete minimal.note;
  await assertSucceeds(col.doc("rent_home_1").set(minimal));

  // Toggle active action succeeds
  await assertSucceeds(
    col.doc("rent_home_1").update({
      active: false,
      updatedAt: pastDate(1000),
    })
  );

  // Reject @DocumentId 'id' field in payload
  await assertFails(
    col.doc("rent_bad").set({
      id: "rent_bad",
      ...validCommitment(ALICE_UID),
    })
  );

  // Reject zero/negative amount
  await assertFails(
    col.doc("rent_zero").set({
      ...validCommitment(ALICE_UID),
      monthlyAmount: 0,
    })
  );

  // Reject invalid dueDay
  await assertFails(
    col.doc("rent_day").set({
      ...validCommitment(ALICE_UID),
      dueDay: 35,
    })
  );

  await assertSucceeds(col.doc("rent_home_1").delete());
});

test("Owner can CRUD and query transactions including large amounts and optional fields omitted", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = alice.collection("users").doc(ALICE_UID).collection("transactions");

  // Empty list query matches Kotlin repository
  await assertSucceeds(col.orderBy("epochMillis", "desc").get());

  // Create full transaction
  await assertSucceeds(col.doc("tx_1").set(validTransaction(ALICE_UID)));

  // Create income transaction with optional fields omitted (as Kotlin .filterValues { it != null } produces)
  const income = {
    userId: ALICE_UID,
    schemaVersion: 1,
    type: "INCOME",
    bucket: "SHOP",
    category: "فروش روزانه",
    title: "جمع فروش امشب مغازه",
    amount: 42500000,
    paymentMethod: "CARD",
    dateKey: "2026-12-05",
    jalaliDate: "1405/09/14",
    jalaliMonthKey: "1405-09",
    timeText: "22:15",
    epochMillis: Date.now() - 2000,
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  };
  await assertSucceeds(col.doc("tx_2").set(income));

  // Partial update
  await assertSucceeds(
    col.doc("tx_1").update({
      amount: 420000,
      title: "خرید نان، شیر و پنیر",
      updatedAt: pastDate(500),
    })
  );

  // Range query on dateKey matching PDF report filter
  await assertSucceeds(
    col.where("dateKey", ">=", "2026-12-01").where("dateKey", "<=", "2026-12-31").get()
  );

  // Invalid dateKey format rejected
  await assertFails(
    col.doc("tx_bad_date").set({
      ...validTransaction(ALICE_UID),
      dateKey: "2026/12/05",
    })
  );

  // Invalid enum rejected
  await assertFails(
    col.doc("tx_bad_type").set({
      ...validTransaction(ALICE_UID),
      type: "LOAN",
    })
  );

  // Ghost field rejected on create
  await assertFails(
    col.doc("tx_ghost").set({
      ...validTransaction(ALICE_UID),
      verified: true,
    })
  );

  // Owner cannot spoof another userId
  await assertFails(
    col.doc("tx_spoof").set(validTransaction(BOB_UID))
  );

  await assertSucceeds(col.doc("tx_1").delete());
});

test("Cross-user isolation blocks Bob from accessing or mutating Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validSettings(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("commitments")
      .doc("c1")
      .set(validCommitment(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("t1")
      .set(validTransaction(ALICE_UID));
  });

  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      monthlySavingsGoal: 0,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("commitments").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("commitments").doc("c1").delete()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    bob
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("t1")
      .update({ amount: 1, updatedAt: pastDate(500) })
  );
  await assertFails(
    bob
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("t2")
      .set(validTransaction(BOB_UID))
  );
});
