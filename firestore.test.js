const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const crypto = require("node:crypto");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_waji_123";
const MANAGER_UID = "manager_bilal_789";
const OTHER_UID = "other_user_456";

const VALID_TOKEN = crypto
  .createHash("sha256")
  .update("mt_mgr_v1|03001234567|secret123")
  .digest("hex");

const FORGED_TOKEN = crypto
  .createHash("sha256")
  .update("mt_mgr_v1|03009999999|wrongpass")
  .digest("hex");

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

test("Unauthenticated user cannot read or write employees, attendance, or managers", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ADMIN_UID}/employees`).get());
  await assertFails(unauthDb.collection(`users/${ADMIN_UID}/managers`).get());
  await assertFails(unauthDb.doc(`manager_logins/${VALID_TOKEN}`).get());
  await assertFails(unauthDb.doc(`users/${ADMIN_UID}/team_roster/current`).get());
  await assertFails(
    unauthDb.collection(`users/${ADMIN_UID}/employees`).doc("emp_1").set({
      userId: ADMIN_UID,
      employeeCode: "MT-001",
      name: "Bilal Ahmed",
      mobile: "03001234567",
      basicSalaryPkr: 30000,
      joiningDate: "01-01-2026",
      active: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Admin can create, list, and partially update employees; invalid payloads rejected", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.collection(`users/${ADMIN_UID}/employees`).doc("emp_1").set({
      userId: ADMIN_UID,
      employeeCode: "MT-001",
      name: "Usman Tariq",
      mobile: "03011234567",
      basicSalaryPkr: 30000,
      joiningDate: "01-02-2026",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(adminDb.collection(`users/${ADMIN_UID}/employees`).get());

  await assertSucceeds(
    adminDb.collection(`users/${ADMIN_UID}/employees`).doc("emp_1").update({
      basicSalaryPkr: 35000,
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    adminDb.collection(`users/${ADMIN_UID}/employees`).doc("emp_2").set({
      id: "emp_2",
      userId: ADMIN_UID,
      employeeCode: "MT-002",
      name: "Ghost Id",
      mobile: "",
      basicSalaryPkr: 25000,
      joiningDate: "01-02-2026",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    adminDb.collection(`users/${ADMIN_UID}/employees`).doc("emp_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks another signed-in user from reading or writing", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.collection(`users/${ADMIN_UID}/employees`).doc("emp_1").set({
      userId: ADMIN_UID,
      employeeCode: "MT-001",
      name: "Zain Ali",
      mobile: "",
      basicSalaryPkr: 28000,
      joiningDate: "10-03-2026",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(otherDb.collection(`users/${ADMIN_UID}/employees`).get());
  await assertFails(otherDb.collection(`users/${ADMIN_UID}/employees`).doc("emp_1").get());
  await assertFails(otherDb.doc(`users/${ADMIN_UID}/team_roster/current`).get());
  await assertFails(otherDb.doc(`users/${ADMIN_UID}/daily_attendance/2026-12-03`).get());
  await assertFails(
    otherDb.collection(`users/${ADMIN_UID}/employees`).doc("emp_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Attendance records enforce valid status, monthKey query, and updates", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.collection(`users/${ADMIN_UID}/attendance`).doc("2026-12-01_emp_1").set({
      userId: ADMIN_UID,
      employeeId: "emp_1",
      employeeCode: "MT-001",
      employeeName: "Zain Ali",
      dateIso: "2026-12-01",
      monthKey: "2026-12",
      status: "PRESENT",
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection(`users/${ADMIN_UID}/attendance`).where("monthKey", "==", "2026-12").get()
  );

  await assertSucceeds(
    adminDb.collection(`users/${ADMIN_UID}/attendance`).doc("2026-12-01_emp_1").update({
      status: "PAID_LEAVE",
      note: "Medical leave",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    adminDb.collection(`users/${ADMIN_UID}/attendance`).doc("2026-12-02_emp_1").set({
      userId: ADMIN_UID,
      employeeId: "emp_1",
      employeeCode: "MT-001",
      employeeName: "Zain Ali",
      dateIso: "2026-12-02",
      monthKey: "2026-12",
      status: "FRIDAY_HOLIDAY",
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Payroll meta, payroll entries, payment transactions, and settings work with valid schema", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.collection(`users/${ADMIN_UID}/monthly_payrolls`).doc("2026-11").set({
      userId: ADMIN_UID,
      monthKey: "2026-11",
      locked: true,
      notes: "November 2026 finalized",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection(`users/${ADMIN_UID}/payroll_entries`).doc("2026-11_emp_1").set({
      userId: ADMIN_UID,
      monthKey: "2026-11",
      employeeId: "emp_1",
      employeeCode: "MT-001",
      employeeName: "Zain Ali",
      finalized: true,
      frozenBasicSalaryPkr: 30000,
      frozenCalendarDays: 30,
      frozenFridays: 4,
      frozenWorkingDays: 26,
      frozenPresentDays: 25,
      frozenAbsentDays: 1,
      frozenPaidLeaves: 0,
      frozenUnpaidLeaves: 0,
      frozenDailySalary: 1153.85,
      frozenAttendanceDeductions: 1153.85,
      frozenNetSalary: 28846.15,
      otherAdjustmentsPkr: 0,
      advancePaymentsPkr: 0,
      salaryPaidPkr: 28846.15,
      paymentStatus: "PAID",
      lastPaymentDate: "30-11-2026",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection(`users/${ADMIN_UID}/payment_transactions`).doc("tx_1").set({
      userId: ADMIN_UID,
      monthKey: "2026-11",
      employeeId: "emp_1",
      employeeCode: "MT-001",
      employeeName: "Zain Ali",
      type: "SALARY_PAYMENT",
      amountPkr: 28846.15,
      dateDisplay: "30-11-2026",
      dateIso: "2026-11-30",
      note: "Final November salary",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection(`users/${ADMIN_UID}/settings`).doc("company").set({
      userId: ADMIN_UID,
      companyName: "MashaAllah Traders",
      nextEmployeeSeq: 2,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Manager role lifecycle: Admin creates, Manager claims with valid token, marks attendance, blocked from salaries & when disabled", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Admin creates Manager record, login token lookup, and team_roster
  await assertSucceeds(
    adminDb.doc(`users/${ADMIN_UID}/managers/mgr_1`).set({
      userId: ADMIN_UID,
      name: "Bilal Manager",
      mobile: "03001234567",
      loginToken: VALID_TOKEN,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.doc(`manager_logins/${VALID_TOKEN}`).set({
      adminUid: ADMIN_UID,
      managerId: "mgr_1",
      managerName: "Bilal Manager",
      mobile: "03001234567",
      companyName: "MashaAllah Traders",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.doc(`users/${ADMIN_UID}/team_roster/current`).set({
      userId: ADMIN_UID,
      companyName: "MashaAllah Traders",
      staff: [
        {
          id: "emp_1",
          employeeCode: "MT-001",
          name: "Zain Ali",
          joiningDate: "01-01-2026",
          active: true,
        },
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Non-admin cannot list manager_logins or create forged loginToken
  await assertFails(otherDb.collection("manager_logins").get());
  await assertFails(
    otherDb.doc(`users/${ADMIN_UID}/manager_memberships/${OTHER_UID}`).set({
      adminUid: ADMIN_UID,
      memberUid: OTHER_UID,
      managerId: "mgr_1",
      managerName: "Attacker",
      loginToken: FORGED_TOKEN,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Manager looks up valid loginToken via get() and claims membership
  await assertSucceeds(managerDb.doc(`manager_logins/${VALID_TOKEN}`).get());
  await assertSucceeds(
    managerDb.doc(`users/${ADMIN_UID}/manager_memberships/${MANAGER_UID}`).set({
      adminUid: ADMIN_UID,
      memberUid: MANAGER_UID,
      managerId: "mgr_1",
      managerName: "Bilal Manager",
      loginToken: VALID_TOKEN,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Manager can get team_roster & monthly_payrolls lock status, and write/read attendance & daily_attendance
  await assertSucceeds(managerDb.doc(`users/${ADMIN_UID}/team_roster/current`).get());
  await assertSucceeds(managerDb.doc(`users/${ADMIN_UID}/monthly_payrolls/2026-12`).get());

  await assertSucceeds(
    managerDb.doc(`users/${ADMIN_UID}/attendance/2026-12-03_emp_1`).set({
      userId: ADMIN_UID,
      employeeId: "emp_1",
      employeeCode: "MT-001",
      employeeName: "Zain Ali",
      dateIso: "2026-12-03",
      monthKey: "2026-12",
      status: "PRESENT",
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    managerDb.doc(`users/${ADMIN_UID}/daily_attendance/2026-12-03`).set({
      userId: ADMIN_UID,
      dateIso: "2026-12-03",
      monthKey: "2026-12",
      markedByRole: "MANAGER",
      markedByName: "Bilal Manager",
      marks: [
        {
          employeeId: "emp_1",
          employeeCode: "MT-001",
          employeeName: "Zain Ali",
          status: "PRESENT",
          note: "",
        },
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(managerDb.doc(`users/${ADMIN_UID}/daily_attendance/2026-12-03`).get());

  // Manager is strictly BLOCKED from employees (salaries), payroll_entries, payment_transactions, settings, and managers
  await assertFails(managerDb.collection(`users/${ADMIN_UID}/employees`).get());
  await assertFails(managerDb.collection(`users/${ADMIN_UID}/payroll_entries`).get());
  await assertFails(managerDb.collection(`users/${ADMIN_UID}/payment_transactions`).get());
  await assertFails(managerDb.doc(`users/${ADMIN_UID}/settings/company`).get());
  await assertFails(managerDb.collection(`users/${ADMIN_UID}/managers`).get());
  await assertFails(managerDb.doc(`users/${ADMIN_UID}/attendance/2026-12-03_emp_1`).delete());

  // When Admin disables Manager in manager_logins, Manager loses access immediately
  await assertSucceeds(
    adminDb.doc(`manager_logins/${VALID_TOKEN}`).update({
      active: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(managerDb.doc(`users/${ADMIN_UID}/team_roster/current`).get());
  await assertFails(managerDb.doc(`users/${ADMIN_UID}/daily_attendance/2026-12-03`).get());
  await assertFails(
    managerDb.doc(`users/${ADMIN_UID}/staff_submissions/sub_after_disable`).set({
      userId: ADMIN_UID,
      submittedByAuthUid: MANAGER_UID,
      submittedByManagerId: "mgr_1",
      submittedByName: "Bilal Manager",
      name: "Blocked Staff",
      mobile: "",
      proposedSalaryPkr: 0,
      joiningDate: "03-12-2026",
      status: "PENDING",
      assignedEmployeeId: "",
      assignedEmployeeCode: "",
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Manager can submit new staff over internet and Admin can sync & assign employee code", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Admin creates manager_logins and Manager claims membership
  await assertSucceeds(
    adminDb.doc(`manager_logins/${VALID_TOKEN}`).set({
      adminUid: ADMIN_UID,
      managerId: "mgr_1",
      managerName: "Bilal Manager",
      mobile: "03001234567",
      companyName: "MashaAllah Traders",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    managerDb.doc(`users/${ADMIN_UID}/manager_memberships/${MANAGER_UID}`).set({
      adminUid: ADMIN_UID,
      memberUid: MANAGER_UID,
      managerId: "mgr_1",
      managerName: "Bilal Manager",
      loginToken: VALID_TOKEN,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Active Manager submits a new staff member
  await assertSucceeds(
    managerDb.doc(`users/${ADMIN_UID}/staff_submissions/sub_1`).set({
      userId: ADMIN_UID,
      submittedByAuthUid: MANAGER_UID,
      submittedByManagerId: "mgr_1",
      submittedByName: "Bilal Manager",
      name: "Hamza Khan",
      mobile: "03019876543",
      proposedSalaryPkr: 25000,
      joiningDate: "03-12-2026",
      status: "PENDING",
      assignedEmployeeId: "",
      assignedEmployeeCode: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Manager can list only their own submissions (scoped query)
  await assertSucceeds(
    managerDb
      .collection(`users/${ADMIN_UID}/staff_submissions`)
      .where("submittedByAuthUid", "==", MANAGER_UID)
      .get()
  );

  // Manager cannot list unscoped all submissions or forge SYNCED status
  await assertFails(managerDb.collection(`users/${ADMIN_UID}/staff_submissions`).get());
  await assertFails(
    managerDb.doc(`users/${ADMIN_UID}/staff_submissions/sub_forged`).set({
      userId: ADMIN_UID,
      submittedByAuthUid: MANAGER_UID,
      submittedByManagerId: "mgr_1",
      submittedByName: "Bilal Manager",
      name: "Fake Synced",
      mobile: "",
      proposedSalaryPkr: 0,
      joiningDate: "03-12-2026",
      status: "SYNCED",
      assignedEmployeeId: "emp_99",
      assignedEmployeeCode: "MT-099",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Random user cannot create or list
  await assertFails(
    otherDb
      .collection(`users/${ADMIN_UID}/staff_submissions`)
      .where("submittedByAuthUid", "==", MANAGER_UID)
      .get()
  );
  await assertFails(
    otherDb.doc(`users/${ADMIN_UID}/staff_submissions/sub_other`).set({
      userId: ADMIN_UID,
      submittedByAuthUid: OTHER_UID,
      submittedByManagerId: "mgr_x",
      submittedByName: "Other",
      name: "Attacker",
      mobile: "",
      proposedSalaryPkr: 0,
      joiningDate: "03-12-2026",
      status: "PENDING",
      assignedEmployeeId: "",
      assignedEmployeeCode: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin can list all staff_submissions and mark SYNCED with MT-002
  await assertSucceeds(adminDb.collection(`users/${ADMIN_UID}/staff_submissions`).get());
  await assertSucceeds(
    adminDb.doc(`users/${ADMIN_UID}/staff_submissions/sub_1`).update({
      status: "SYNCED",
      assignedEmployeeId: "emp_2",
      assignedEmployeeCode: "MT-002",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Day Close locks attendance edits for Manager while Admin retains full edit and reopen control", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.doc(`manager_logins/${VALID_TOKEN}`).set({
      adminUid: ADMIN_UID,
      managerId: "mgr_1",
      managerName: "Bilal Manager",
      mobile: "03001234567",
      companyName: "MashaAllah Traders",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    managerDb.doc(`users/${ADMIN_UID}/manager_memberships/${MANAGER_UID}`).set({
      adminUid: ADMIN_UID,
      memberUid: MANAGER_UID,
      managerId: "mgr_1",
      managerName: "Bilal Manager",
      loginToken: VALID_TOKEN,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Manager marks attendance before closing the day
  await assertSucceeds(
    managerDb.doc(`users/${ADMIN_UID}/attendance/2026-12-03_emp_1`).set({
      userId: ADMIN_UID,
      employeeId: "emp_1",
      employeeCode: "MT-001",
      employeeName: "Zain Ali",
      dateIso: "2026-12-03",
      monthKey: "2026-12",
      status: "PRESENT",
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Manager closes the day before midnight
  await assertSucceeds(
    managerDb.doc(`users/${ADMIN_UID}/day_closes/2026-12-03`).set({
      userId: ADMIN_UID,
      dateIso: "2026-12-03",
      monthKey: "2026-12",
      closed: true,
      closedByRole: "MANAGER",
      closedByName: "Bilal Manager",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Manager can no longer edit attendance or reopen the closed day
  await assertFails(
    managerDb.doc(`users/${ADMIN_UID}/attendance/2026-12-03_emp_1`).update({
      status: "ABSENT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    managerDb.doc(`users/${ADMIN_UID}/daily_attendance/2026-12-03`).set({
      userId: ADMIN_UID,
      dateIso: "2026-12-03",
      monthKey: "2026-12",
      markedByRole: "MANAGER",
      markedByName: "Bilal Manager",
      marks: [],
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    managerDb.doc(`users/${ADMIN_UID}/day_closes/2026-12-03`).update({
      closed: false,
      closedByRole: "MANAGER",
      closedByName: "Bilal Manager",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can still edit attendance on the closed day and can reopen it
  await assertSucceeds(
    adminDb.doc(`users/${ADMIN_UID}/attendance/2026-12-03_emp_1`).update({
      status: "PAID_LEAVE",
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertSucceeds(
    adminDb.doc(`users/${ADMIN_UID}/day_closes/2026-12-03`).update({
      closed: false,
      closedByRole: "ADMIN",
      closedByName: "Admin",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Once reopened by Admin, Manager can edit again
  await assertSucceeds(
    managerDb.doc(`users/${ADMIN_UID}/attendance/2026-12-03_emp_1`).update({
      status: "PRESENT",
      updatedAt: new Date(Date.now() - 700),
    })
  );
});
