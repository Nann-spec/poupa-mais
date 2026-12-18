const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_finance_01";
const BOB_UID = "bob_finance_02";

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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .set({
        userId: ALICE_UID,
        title: "Café",
        amount: 15.5,
        type: "EXPENSE",
        category: "DELIVERY",
        necessity: "FRIVOLOUS",
        yearMonth: "2026-12",
        dayOfMonth: 3,
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("User profile: owner create, partial update, shadow field & future timestamp rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Silva",
      monthlyIncomeGoal: 6500,
      frivolousMonthlyLimit: 500,
      monthlySavingsTarget: 1300,
      workHoursPerMonth: 160,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      frivolousMonthlyLimit: 400,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      frivolousMonthlyLimit: 9999,
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Ghost field rejected on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      monthlyIncomeGoal: 5000,
      frivolousMonthlyLimit: 300,
      monthlySavingsTarget: 1000,
      workHoursPerMonth: 160,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      monthlyIncomeGoal: 5000,
      frivolousMonthlyLimit: 300,
      monthlySavingsTarget: 1000,
      workHoursPerMonth: 160,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Transactions: owner CRUD, necessity-type invariant, no @DocumentId id key, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Valid expense with optional note omitted (matches Kotlin .filterValues { it != null })
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .set({
        userId: ALICE_UID,
        title: "Delivery noturno",
        amount: 68.9,
        type: "EXPENSE",
        category: "DELIVERY",
        necessity: "FRIVOLOUS",
        yearMonth: "2026-12",
        dayOfMonth: 3,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Valid income with optional note
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_2")
      .set({
        userId: ALICE_UID,
        title: "Salário mensal",
        amount: 6500,
        type: "INCOME",
        category: "SALARY",
        necessity: "INCOME",
        yearMonth: "2026-12",
        dayOfMonth: 1,
        note: "Pagamento principal",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Owner list query succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .update({
        amount: 72.5,
        note: "Incluiu taxa de entrega",
        updatedAt: pastDate(1000),
      })
  );

  // Invalid type/necessity mismatch rejected (EXPENSE cannot have necessity=INCOME)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_bad_type")
      .set({
        userId: ALICE_UID,
        title: "Inválido",
        amount: 50,
        type: "EXPENSE",
        category: "OTHER",
        necessity: "INCOME",
        yearMonth: "2026-12",
        dayOfMonth: 2,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Extra @DocumentId "id" key rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_with_id")
      .set({
        id: "tx_with_id",
        userId: ALICE_UID,
        title: "Com ID indevido",
        amount: 20,
        type: "EXPENSE",
        category: "OTHER",
        necessity: "FRIVOLOUS",
        yearMonth: "2026-12",
        dayOfMonth: 2,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Bob cannot list, read, update, or delete Alice's transactions
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .delete()
  );

  // Alice can delete her own transaction
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .delete()
  );
});

test("Wishlist: cooling-off create, resolve to RESISTED, and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wishlist")
      .doc("wish_1")
      .set({
        userId: ALICE_UID,
        title: "Tênis edição limitada",
        price: 599.9,
        category: "SHOPPING",
        status: "WAITING",
        yearMonth: "2026-12",
        reason: "Vi em promoção relâmpago",
        decisionScore: 1,
        unlockAtMillis: Date.now() + 48 * 3600 * 1000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Resolve WAITING -> RESISTED succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wishlist")
      .doc("wish_1")
      .update({
        status: "RESISTED",
        updatedAt: pastDate(1000),
      })
  );

  // Terminal state lock: RESISTED cannot be changed back to WAITING or BOUGHT
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wishlist")
      .doc("wish_1")
      .update({
        status: "BOUGHT",
        updatedAt: pastDate(500),
      })
  );
});

test("Savings goals: owner CRUD, contribution update, and negative amount rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_1")
      .set({
        userId: ALICE_UID,
        title: "Reserva de Emergência",
        targetAmount: 15000,
        currentAmount: 2500,
        iconKey: "EMERGENCY",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Contribute funds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_1")
      .update({
        currentAmount: 3100,
        updatedAt: pastDate(1000),
      })
  );

  // Negative amount rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_1")
      .update({
        currentAmount: -100,
        updatedAt: pastDate(500),
      })
  );

  // Cross-user list rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("goals").get()
  );
});
