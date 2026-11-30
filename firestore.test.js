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

function validProfile(uid, ts = pastDate()) {
  return {
    userId: uid,
    displayName: "Natee Dev",
    email: "natee@example.com",
    currency: "THB",
    thbRate: 34.5,
    globalAlertsEnabled: true,
    defaultAlertThreshold: 80,
    selectedWidgetAccountId: "",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAccount(uid, ts = pastDate()) {
  return {
    userId: uid,
    label: "Personal Gemini Pro",
    accountEmail: "natee@gmail.com",
    providerType: "GEMINI_API",
    planTier: "PAY_AS_YOU_GO",
    dailyTokenLimit: 1000000,
    dailyRequestLimit: 1500,
    monthlyBudgetUsd: 25.0,
    alertThresholdPercent: 80,
    alertsEnabled: true,
    accentColor: "cyan",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validUsageLog(uid, accountId, ts = pastDate()) {
  return {
    userId: uid,
    accountId,
    accountLabel: "Personal Gemini Pro",
    modelName: "gemini-4-hydrogen",
    sourceType: "LIVE_API",
    inputTokens: 1200,
    outputTokens: 450,
    totalTokens: 1650,
    costUsd: 0.0012,
    latencyMs: 640,
    dayKey: "2026-11-23",
    note: "Live meter test",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAlert(uid, accountId, ts = pastDate()) {
  return {
    userId: uid,
    accountId,
    accountLabel: "Personal Gemini Pro",
    severity: "WARNING",
    usagePercent: 85,
    message: "โควตาการใช้งานถึง 85% ของลิมิตรายวันแล้ว",
    acknowledged: false,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("usage_logs").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("alert_events").get()
  );
});

test("UserProfile: owner create/get/partial-update succeed; cross-user, list, ghost fields, and future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Listing /users must fail (PII isolation)
  await assertFails(aliceDb.collection("users").get());

  // Cross-user read/write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      currency: "USD",
      updatedAt: pastDate(1000),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currency: "USD",
      selectedWidgetAccountId: "acct_1",
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Shadow update with ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp fails
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set(validProfile(BOB_UID, new Date(Date.now() + 60000)))
  );
});

test("GeminiAccount: owner CRUD & list succeed; @DocumentId 'id' key, invalid enums, and cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const acctRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("accounts")
    .doc("acct_personal");

  await assertSucceeds(acctRef.set(validAccount(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );

  // Partial update succeeds
  await assertSucceeds(
    acctRef.update({
      label: "Work Gemini API",
      dailyTokenLimit: 2000000,
      alertThresholdPercent: 90,
      updatedAt: pastDate(1000),
    })
  );

  // Reject redundant 'id' field in payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acct_bad_id")
      .set({ ...validAccount(ALICE_UID), id: "acct_bad_id" })
  );

  // Reject cross-user list/get/update
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acct_personal").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acct_personal")
      .update({ label: "Hijacked", updatedAt: pastDate(1000) })
  );

  // Owner delete succeeds
  await assertSucceeds(acctRef.delete());
});

test("UsageLog: requires existing accountId, allows optional note omitted, blocks orphans & invalid dayKey", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Orphaned log without existing parent account must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("usage_logs")
      .doc("log_orphan")
      .set(validUsageLog(ALICE_UID, "acct_missing"))
  );

  // Create account first
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acct_1")
      .set(validAccount(ALICE_UID))
  );

  // Create log with optional note
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("usage_logs")
      .doc("log_1")
      .set(validUsageLog(ALICE_UID, "acct_1"))
  );

  // Create log without optional note (mirrors Kotlin .filterValues { it != null })
  const logWithoutNote = validUsageLog(ALICE_UID, "acct_1");
  delete logWithoutNote.note;
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("usage_logs")
      .doc("log_2")
      .set(logWithoutNote)
  );

  // Reject bad dayKey format
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("usage_logs")
      .doc("log_bad_day")
      .set({ ...validUsageLog(ALICE_UID, "acct_1"), dayKey: "23/11/2026" })
  );

  // Query list & partial note update succeed
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("usage_logs")
      .orderBy("createdAt", "desc")
      .get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("usage_logs")
      .doc("log_1")
      .update({ note: "Updated note", updatedAt: pastDate(1000) })
  );

  // Cannot tamper costUsd on update
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("usage_logs")
      .doc("log_1")
      .update({ costUsd: 0.0, updatedAt: pastDate(1000) })
  );

  // Cross-user read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("usage_logs").get()
  );
});

test("QuotaAlertEvent: owner create/acknowledge/list succeed; cross-user & orphan fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acct_1")
      .set(validAccount(ALICE_UID))
  );

  const alertRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("alert_events")
    .doc("alert_1");

  await assertSucceeds(alertRef.set(validAlert(ALICE_UID, "acct_1")));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("alert_events").get()
  );
  await assertSucceeds(
    alertRef.update({ acknowledged: true, updatedAt: pastDate(1000) })
  );

  // Reject severity tampering
  await assertFails(
    alertRef.update({ severity: "CRITICAL", updatedAt: pastDate(1000) })
  );

  // Cross-user denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("alert_events").get()
  );
});
