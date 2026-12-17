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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("companies").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("companies")
      .doc("c_1")
      .set({
        userId: ALICE_UID,
        localId: 1,
        name: "شركة النور",
        currency: "ج.م",
        activeCompany: true,
        localCreatedAt: 1700000000000,
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Authenticated owner can create and update UserProfile and reject ghost or immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Ismail",
      email: "ismail@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lastSyncedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field (shadow update test)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user access
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner can create, update, query, and delete company with settings, leaveTypes, periods, and attendanceDays", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const companyRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("companies")
    .doc("c_1");

  // Create company (matches Kotlin map without @DocumentId id field)
  await assertSucceeds(
    companyRef.set({
      userId: ALICE_UID,
      localId: 1,
      name: "مخازن النيل",
      employeeCode: "102",
      currency: "ج.م",
      activeCompany: true,
      localCreatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update company
  await assertSucceeds(
    companyRef.update({
      department: "المخزن الرئيسي",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create settings under existing company
  await assertSucceeds(
    companyRef.collection("settings").doc("default").set({
      userId: ALICE_UID,
      companyLocalId: 1,
      periodStartDay: 19,
      periodEndDay: 20,
      endMonthMode: "NEXT_MONTH",
      basicSalary: "6000.00",
      foodAllowance: "250.00",
      transportAllowance: "0.00",
      incentive: "1750.00",
      absenceDeductionPerDay: "200.00",
      permissionDeductionPerHour: "25.00",
      standardHoursPerDay: 8,
      overtimeHourlyRate: "25.00",
      overtimeMultiplier: "1.00",
      restDayOfWeek: 5,
      autoFillRestDays: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create leaveType
  await assertSucceeds(
    companyRef.collection("leaveTypes").doc("lt_1").set({
      userId: ALICE_UID,
      localId: 1,
      companyLocalId: 1,
      name: "اعتيادي بإذن",
      paidLeave: false,
      deductionPerDay: "200.00",
      sortOrder: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create payPeriod
  await assertSucceeds(
    companyRef.collection("periods").doc("p_1").set({
      userId: ALICE_UID,
      localId: 1,
      companyLocalId: 1,
      startDate: "2026-11-19",
      endDate: "2026-12-20",
      status: "OPEN",
      localCreatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create attendanceDay
  await assertSucceeds(
    companyRef.collection("attendanceDays").doc("d_2026-12-16").set({
      userId: ALICE_UID,
      localId: 1,
      companyLocalId: 1,
      date: "2026-12-16",
      status: "PRESENT",
      checkInMinutes: 540,
      checkOutMinutes: 1020,
      permissionHours: "0.00",
      localUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List queries scoped to userId subcollections succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("companies").get()
  );
  await assertSucceeds(companyRef.collection("attendanceDays").get());

  // Negative checks: reject extra id field, invalid status enum, future timestamp, orphan settings
  await assertFails(
    companyRef.collection("periods").doc("p_2").set({
      id: "p_2",
      userId: ALICE_UID,
      localId: 2,
      companyLocalId: 1,
      startDate: "2026-12-21",
      endDate: "2027-01-20",
      status: "OPEN",
      localCreatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    companyRef.collection("attendanceDays").doc("d_2026-12-17").set({
      userId: ALICE_UID,
      localId: 2,
      companyLocalId: 1,
      date: "2026-12-17",
      status: "INVALID_STATUS",
      permissionHours: "0.00",
      localUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    companyRef.collection("attendanceDays").doc("d_2026-12-18").set({
      userId: ALICE_UID,
      localId: 3,
      companyLocalId: 1,
      date: "2026-12-18",
      status: "REST",
      permissionHours: "0.00",
      localUpdatedAt: 1700000000000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("companies")
      .doc("missing_company")
      .collection("settings")
      .doc("default")
      .set({
        userId: ALICE_UID,
        companyLocalId: 99,
        periodStartDay: 1,
        periodEndDay: 30,
        endMonthMode: "SAME_MONTH",
        basicSalary: "5000.00",
        foodAllowance: "0.00",
        transportAllowance: "0.00",
        incentive: "0.00",
        absenceDeductionPerDay: "100.00",
        permissionDeductionPerHour: "20.00",
        standardHoursPerDay: 8,
        overtimeHourlyRate: "20.00",
        overtimeMultiplier: "1.00",
        restDayOfWeek: 5,
        autoFillRestDays: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Cross-user isolation on subcollections
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("companies")
      .doc("c_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("companies")
      .doc("c_1")
      .collection("attendanceDays")
      .get()
  );
});
