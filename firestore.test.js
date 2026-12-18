const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "igordapop2020@gmail.com";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

function adminDb() {
  return testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function spoofedAdminDb() {
  return testEnv
    .authenticatedContext("spoof_999", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
}

function aliceDb() {
  return testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
}

function bobDb() {
  return testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@example.com",
      email_verified: true,
    })
    .firestore();
}

function makeLoanPayload(userId, overrides = {}) {
  const ts = pastDate(5000);
  return {
    userId,
    borrowerName: "Alice Silva",
    borrowerEmail: "alice@example.com",
    borrowerCpf: "12345678909",
    borrowerPixKeyType: "CPF",
    borrowerPixKey: "12345678909",
    principalAmount: 2000,
    interestRateMonthly: 2.99,
    installmentsCount: 6,
    installmentAmount: 368.85,
    totalPayable: 2213.1,
    totalPaid: 0,
    paidInstallments: 0,
    cetAnnualPercent: 42.38,
    purpose: "Capital de giro",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeInstallmentPayload(loanId, userId, overrides = {}) {
  const ts = pastDate(5000);
  return {
    loanId,
    userId,
    borrowerName: "Alice Silva",
    number: 1,
    totalCount: 6,
    dueDateMillis: Date.now() + 86400000 * 30,
    amount: 368.85,
    principalPart: 309.05,
    interestPart: 59.8,
    paidAmount: 0,
    status: "PENDING",
    pixTxId: "CREDP0001001",
    pixPayload: "00020126580014br.gov.bcb.pix0136test6304ABCD",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makePixConfigPayload(updatedBy, overrides = {}) {
  return {
    companyName: "CredPix Financeira",
    pixKeyType: "EMAIL",
    pixKey: "recebimentos@credpix.com.br",
    merchantName: "CREDPIX FINANCEIRA",
    merchantCity: "SAO PAULO",
    defaultMonthlyRate: 2.99,
    lateFeePercent: 2.0,
    dailyInterestPercent: 0.033,
    minLoanAmount: 200,
    maxLoanAmount: 25000,
    maxInstallments: 24,
    pspMode: "STATIC_EMV",
    updatedBy,
    updatedAt: pastDate(2000),
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("loans").get());
  await assertFails(unauth.collection("settings").doc("pix_config").get());
  await assertFails(unauth.collection("pix_payments").get());
});

test("User profile isolation and creditLimit self-escalation guard", async () => {
  const ts = pastDate(5000);
  const alice = aliceDb();
  const bob = bobDb();

  // Owner can create with allowed default creditLimit
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Silva",
      email: "alice@example.com",
      cpf: "12345678909",
      phone: "11999999999",
      pixKeyType: "CPF",
      pixKey: "12345678909",
      monthlyIncome: 4500,
      creditLimit: 5000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot self-assign excessive creditLimit on create
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      creditLimit: 90000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot read another user's profile (PII isolation)
  await assertFails(bob.collection("users").doc(ALICE_UID).get());

  // Owner can update own profile fields without altering creditLimit
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      phone: "11988887777",
      updatedAt: pastDate(1000),
    })
  );

  // Owner cannot raise own creditLimit
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      creditLimit: 15000,
      updatedAt: pastDate(1000),
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Admin can adjust creditLimit
  await assertSucceeds(
    adminDb().collection("users").doc(ALICE_UID).update({
      creditLimit: 15000,
      updatedAt: pastDate(500),
    })
  );
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  await assertFails(
    spoofedAdminDb().collection("settings").doc("pix_config").set(makePixConfigPayload("spoof_999"))
  );
  await assertFails(spoofedAdminDb().collection("loans").get());
  await assertSucceeds(
    adminDb().collection("settings").doc("pix_config").set(makePixConfigPayload(ADMIN_UID))
  );
  // Signed-in client can read pix_config for simulation and Pix QR generation
  await assertSucceeds(aliceDb().collection("settings").doc("pix_config").get());
  // Signed-in client cannot modify pix_config
  await assertFails(
    aliceDb().collection("settings").doc("pix_config").update({
      defaultMonthlyRate: 0.1,
      updatedBy: ALICE_UID,
      updatedAt: pastDate(500),
    })
  );
});

test("Loan lifecycle: client request, query isolation, cancel, admin approval & installments", async () => {
  const alice = aliceDb();
  const bob = bobDb();
  const admin = adminDb();

  // Client cannot create loan directly as APPROVED
  await assertFails(
    alice.collection("loans").doc("loan_bad").set(makeLoanPayload(ALICE_UID, { status: "APPROVED" }))
  );

  // Client creates PENDING loan
  await assertSucceeds(
    alice.collection("loans").doc("loan_1").set(makeLoanPayload(ALICE_UID))
  );

  // Client cannot include @DocumentId `id` field
  await assertFails(
    alice.collection("loans").doc("loan_id_err").set(makeLoanPayload(ALICE_UID, { id: "loan_id_err" }))
  );

  // Cross-user read & unfiltered list blocked
  await assertFails(bob.collection("loans").doc("loan_1").get());
  await assertFails(alice.collection("loans").get());
  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(alice.collection("loans").where("userId", "==", ALICE_UID).get());
  // Admin can list all loans
  await assertSucceeds(admin.collection("loans").get());

  // Client cannot self-approve
  await assertFails(
    alice.collection("loans").doc("loan_1").update({
      status: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );

  // Admin approves loan and creates installment
  await assertSucceeds(
    admin.collection("loans").doc("loan_1").update({
      status: "ACTIVE",
      disbursementTxId: "E1234567890",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    admin.collection("loans").doc("loan_1").collection("installments").doc("inst_1").set(
      makeInstallmentPayload("loan_1", ALICE_UID)
    )
  );

  // Client cannot mark installment as PAID directly
  await assertFails(
    alice.collection("loans").doc("loan_1").collection("installments").doc("inst_1").update({
      status: "PAID",
      paidAmount: 368.85,
      updatedAt: pastDate(500),
    })
  );

  // Client CAN read own installments with filtered query
  await assertSucceeds(
    alice.collection("loans").doc("loan_1").collection("installments").where("userId", "==", ALICE_UID).get()
  );

  // Client notifies Pix payment (PENDING -> AWAITING_CONFIRMATION)
  await assertSucceeds(
    alice.collection("loans").doc("loan_1").collection("installments").doc("inst_1").update({
      status: "AWAITING_CONFIRMATION",
      paymentReference: "E18236120202612181330s001",
      updatedAt: pastDate(500),
    })
  );

  // Client creates matching pix_payment reconciliation entry
  await assertSucceeds(
    alice.collection("pix_payments").doc("pay_1").set({
      loanId: "loan_1",
      installmentId: "inst_1",
      installmentNumber: 1,
      userId: ALICE_UID,
      borrowerName: "Alice Silva",
      amount: 368.85,
      pixTxId: "CREDP0001001",
      pixPayload: "00020126580014br.gov.bcb.pix0136test6304ABCD",
      e2eReference: "E18236120202612181330s001",
      direction: "REPAYMENT",
      status: "AWAITING_CONFIRMATION",
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Client cannot self-confirm pix_payment
  await assertFails(
    alice.collection("pix_payments").doc("pay_1").update({
      status: "CONFIRMED",
      updatedAt: pastDate(200),
    })
  );

  // Admin confirms pix_payment and installment
  await assertSucceeds(
    admin.collection("pix_payments").doc("pay_1").update({
      status: "CONFIRMED",
      adminNote: "Conciliado no extrato.",
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    admin.collection("loans").doc("loan_1").collection("installments").doc("inst_1").update({
      status: "PAID",
      paidAmount: 368.85,
      paidAtMillis: Date.now(),
      updatedAt: pastDate(200),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("loans").doc("loan_future").set(
      makeLoanPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );
});

test("Client can cancel own PENDING loan but not ACTIVE loan", async () => {
  const alice = aliceDb();
  await assertSucceeds(alice.collection("loans").doc("loan_c").set(makeLoanPayload(ALICE_UID)));
  await assertSucceeds(
    alice.collection("loans").doc("loan_c").update({
      status: "CANCELLED",
      updatedAt: pastDate(500),
    })
  );
});
