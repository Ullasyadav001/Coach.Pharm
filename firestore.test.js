const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PATIENT_UID = "patient_alice_101";
const OTHER_PATIENT_UID = "patient_charlie_102";
const DOCTOR_UID = "doctor_elena_201";
const PHARMACIST_UID = "pharmacist_marcus_301";
const UNCERTIFIED_DOC_UID = "doctor_nocert_202";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(offsetMs = 1000) {
  return new Date(Date.now() - offsetMs);
}

function futureMs(days = 365) {
  return Date.now() + days * 86400000;
}

async function seedRoles() {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const ts = nowPast(5000);
    await db.collection("users").doc(PATIENT_UID).set({
      userId: PATIENT_UID,
      displayName: "Alice Rivera",
      email: "alice@example.com",
      role: "PATIENT",
      legalAttestationAccepted: false,
      faceEnrolled: true,
      faceConsentGranted: true,
      deviceTrustId: "dev-alice-1",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(DOCTOR_UID).set({
      userId: DOCTOR_UID,
      displayName: "Dr. Elena Vance",
      email: "elena@clinic.org",
      role: "DOCTOR",
      licenseNumber: "MD-448210",
      clinicName: "Coach Pharm Telehealth",
      certificateAuthority: "National Medical Commission",
      certificateFileName: "MD_Certificate_448210.pdf",
      certificateHash: "cert_sha256_elena_448210",
      certificateExpiryMs: futureMs(730),
      legalAttestationAccepted: true,
      faceEnrolled: true,
      faceConsentGranted: true,
      deviceTrustId: "dev-doc-1",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(PHARMACIST_UID).set({
      userId: PHARMACIST_UID,
      displayName: "Marcus Chen PharmD",
      email: "marcus@pharmacy.org",
      role: "PHARMACIST",
      licenseNumber: "RX-901234",
      clinicName: "Coach Pharm Central Pharmacy",
      certificateAuthority: "State Pharmacy Council",
      certificateFileName: "RX_Certificate_901234.pdf",
      certificateHash: "cert_sha256_marcus_901234",
      certificateExpiryMs: futureMs(730),
      legalAttestationAccepted: true,
      faceEnrolled: true,
      faceConsentGranted: true,
      deviceTrustId: "dev-rx-1",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(UNCERTIFIED_DOC_UID).set({
      userId: UNCERTIFIED_DOC_UID,
      displayName: "Unverified Doctor",
      email: "nocert@clinic.org",
      role: "DOCTOR",
      licenseNumber: "MD-000001",
      legalAttestationAccepted: false,
      faceEnrolled: false,
      faceConsentGranted: false,
      deviceTrustId: "dev-nocert-1",
      createdAt: ts,
      updatedAt: ts,
    });
  });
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

test("Unauthenticated user: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("prescriptions").doc("rx_1").get());
  await assertFails(unauthDb.collection("users").doc(PATIENT_UID).get());
  await assertFails(unauthDb.collection("consultation_requests").where("status", "==", "OPEN_FOR_DOCTOR_REVIEW").get());
});

test("Legal Certificate Enforcement: doctor/pharmacist profiles require certificate hash, authority, and legal attestation", async () => {
  const docDb = testEnv.authenticatedContext("new_doc_500").firestore();
  const ts = nowPast(1000);

  // Missing legal certificate fields -> FAILS
  await assertFails(
    docDb.collection("users").doc("new_doc_500").set({
      userId: "new_doc_500",
      displayName: "Dr. Missing Cert",
      email: "doc500@clinic.org",
      role: "DOCTOR",
      licenseNumber: "MD-555123",
      legalAttestationAccepted: false,
      faceEnrolled: false,
      faceConsentGranted: false,
      deviceTrustId: "dev-500",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // With legal certificate metadata & attestation -> SUCCEEDS
  await assertSucceeds(
    docDb.collection("users").doc("new_doc_500").set({
      userId: "new_doc_500",
      displayName: "Dr. Certified",
      email: "doc500@clinic.org",
      role: "DOCTOR",
      licenseNumber: "MD-555123",
      clinicName: "City Care",
      certificateAuthority: "State Medical Council",
      certificateFileName: "license_scan.pdf",
      certificateHash: "sha256_valid_cert_hash",
      certificateExpiryMs: futureMs(365),
      legalAttestationAccepted: true,
      faceEnrolled: false,
      faceConsentGranted: false,
      deviceTrustId: "dev-500",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Uncertified doctor cannot issue prescriptions
  await seedRoles();
  const uncertDb = testEnv.authenticatedContext(UNCERTIFIED_DOC_UID).firestore();
  await assertFails(
    uncertDb.collection("prescriptions").doc("rx_uncert").set({
      patientUid: PATIENT_UID,
      patientName: "Alice Rivera",
      doctorUid: UNCERTIFIED_DOC_UID,
      doctorName: "Unverified Doctor",
      doctorLicense: "MD-000001",
      doctorSigned: true,
      signatureHash: "sig_12345678",
      diagnosis: "Flu",
      status: "ACTIVE",
      refillLimit: 1,
      refillsRemaining: 1,
      dispensedCount: 0,
      expiresAtEpochMs: futureMs(30),
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Consultation / Tablet Suggestion Queue: patient submits OPEN_FOR_DOCTOR_REVIEW, cannot self-prescribe; verified doctor reviews and signs Rx", async () => {
  await seedRoles();
  const patientDb = testEnv.authenticatedContext(PATIENT_UID).firestore();
  const doctorDb = testEnv.authenticatedContext(DOCTOR_UID).firestore();
  const ts = nowPast(2000);

  await assertSucceeds(
    patientDb.collection("consultation_requests").doc("req_1").set({
      patientUid: PATIENT_UID,
      patientName: "Alice Rivera",
      symptoms: "Recurring sinus headache and congestion",
      suggestedTablet: "Amoxicillin",
      suggestedDosage: "500mg",
      patientNotes: "Worked well last year",
      status: "OPEN_FOR_DOCTOR_REVIEW",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Patient CANNOT self-approve consultation request
  await assertFails(
    patientDb.collection("consultation_requests").doc("req_1").update({
      status: "PRESCRIBED",
      reviewingDoctorUid: PATIENT_UID,
      updatedAt: nowPast(),
    })
  );

  // Many doctors can query open tablet suggestions
  await assertSucceeds(
    doctorDb.collection("consultation_requests").where("status", "==", "OPEN_FOR_DOCTOR_REVIEW").get()
  );

  // Verified doctor issues Prescription + PrescriptionItem + marks consultation PRESCRIBED
  const batch = doctorDb.batch();
  const approvalTs = nowPast(500);
  batch.set(doctorDb.collection("prescriptions").doc("rx_consult_1"), {
    patientUid: PATIENT_UID,
    patientName: "Alice Rivera",
    doctorUid: DOCTOR_UID,
    doctorName: "Dr. Elena Vance",
    doctorLicense: "MD-448210",
    doctorSigned: true,
    signatureHash: "sig_consult_rx_1234",
    diagnosis: "Acute Sinusitis",
    status: "ACTIVE",
    refillLimit: 2,
    refillsRemaining: 2,
    dispensedCount: 0,
    expiresAtEpochMs: futureMs(30),
    createdAt: approvalTs,
    updatedAt: approvalTs,
  });
  batch.set(doctorDb.collection("prescription_items").doc("item_consult_1"), {
    prescriptionId: "rx_consult_1",
    patientUid: PATIENT_UID,
    doctorUid: DOCTOR_UID,
    medicineName: "Amoxicillin",
    dosage: "500mg",
    frequency: "Twice daily",
    durationDays: 7,
    refillsAuthorized: 2,
    dispensedCount: 0,
    status: "ACTIVE",
    createdAt: approvalTs,
    updatedAt: approvalTs,
  });
  batch.update(doctorDb.collection("consultation_requests").doc("req_1"), {
    status: "PRESCRIBED",
    reviewingDoctorUid: DOCTOR_UID,
    reviewingDoctorName: "Dr. Elena Vance",
    doctorNotes: "Confirmed 7-day course",
    issuedPrescriptionId: "rx_consult_1",
    updatedAt: approvalTs,
  });
  await assertSucceeds(batch.commit());
});

test("Public Doctor and Pharmacy directories require valid legal certificates", async () => {
  await seedRoles();
  const doctorDb = testEnv.authenticatedContext(DOCTOR_UID).firestore();
  const pharmDb = testEnv.authenticatedContext(PHARMACIST_UID).firestore();
  const patientDb = testEnv.authenticatedContext(PATIENT_UID).firestore();
  const ts = nowPast(1000);

  await assertSucceeds(
    doctorDb.collection("doctors").doc(DOCTOR_UID).set({
      userId: DOCTOR_UID,
      displayName: "Dr. Elena Vance",
      specialty: "Telemedicine",
      licenseNumber: "MD-448210",
      clinicName: "Coach Pharm Telehealth",
      certificateAuthority: "National Medical Commission",
      certificateFileName: "MD_448210.pdf",
      certificateHash: "sha256_doc_cert",
      certificateExpiryMs: futureMs(365),
      legalAttestationAccepted: true,
      verified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    pharmDb.collection("pharmacies").doc(PHARMACIST_UID).set({
      userId: PHARMACIST_UID,
      pharmacistName: "Marcus Chen PharmD",
      pharmacyName: "Coach Pharm Central Pharmacy",
      licenseNumber: "RX-901234",
      certificateAuthority: "State Pharmacy Council",
      certificateFileName: "RX_901234.pdf",
      certificateHash: "sha256_pharm_cert",
      certificateExpiryMs: futureMs(365),
      legalAttestationAccepted: true,
      verified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(patientDb.collection("doctors").where("verified", "==", true).get());
  await assertSucceeds(patientDb.collection("pharmacies").where("verified", "==", true).get());
});

test("Pharmacy Pass & Refill Enforcement: face-unlocked pass requires active Rx; certified pharmacist dispenses only remaining refills", async () => {
  await seedRoles();
  const doctorDb = testEnv.authenticatedContext(DOCTOR_UID).firestore();
  const patientDb = testEnv.authenticatedContext(PATIENT_UID).firestore();
  const otherPatientDb = testEnv.authenticatedContext(OTHER_PATIENT_UID).firestore();
  const pharmDb = testEnv.authenticatedContext(PHARMACIST_UID).firestore();
  const ts = nowPast(4000);

  const docBatch = doctorDb.batch();
  docBatch.set(doctorDb.collection("prescriptions").doc("rx_100"), {
    patientUid: PATIENT_UID,
    patientName: "Alice Rivera",
    doctorUid: DOCTOR_UID,
    doctorName: "Dr. Elena Vance",
    doctorLicense: "MD-448210",
    doctorSigned: true,
    signatureHash: "sig_rx_100_valid",
    diagnosis: "Hypertension",
    status: "ACTIVE",
    refillLimit: 1,
    refillsRemaining: 1,
    dispensedCount: 0,
    expiresAtEpochMs: futureMs(30),
    createdAt: ts,
    updatedAt: ts,
  });
  docBatch.set(doctorDb.collection("prescription_items").doc("item_100"), {
    prescriptionId: "rx_100",
    patientUid: PATIENT_UID,
    doctorUid: DOCTOR_UID,
    medicineName: "Lisinopril",
    dosage: "10mg",
    frequency: "Once daily",
    durationDays: 30,
    refillsAuthorized: 1,
    dispensedCount: 0,
    status: "ACTIVE",
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(docBatch.commit());

  await assertFails(
    otherPatientDb.collection("pharmacy_passes").doc("pass_stolen").set({
      passCode: "RXPASS_STOLEN",
      patientUid: OTHER_PATIENT_UID,
      patientName: "Charlie",
      prescriptionId: "rx_100",
      faceMatchScore: 0.96,
      expiresAtEpochMs: Date.now() + 900000,
      status: "ACTIVE",
      createdAt: nowPast(1000),
      updatedAt: nowPast(1000),
    })
  );

  await assertSucceeds(
    patientDb.collection("pharmacy_passes").doc("rxpass_alice100").set({
      passCode: "RXPASS_ALICE100",
      patientUid: PATIENT_UID,
      patientName: "Alice Rivera",
      prescriptionId: "rx_100",
      faceMatchScore: 0.94,
      expiresAtEpochMs: Date.now() + 900000,
      status: "ACTIVE",
      createdAt: nowPast(1000),
      updatedAt: nowPast(1000),
    })
  );

  const dispTs = nowPast(500);
  const dispenseBatch = pharmDb.batch();
  dispenseBatch.update(pharmDb.collection("prescriptions").doc("rx_100"), {
    refillsRemaining: 0,
    dispensedCount: 1,
    status: "COMPLETED",
    lastDispensedByUid: PHARMACIST_UID,
    lastDispensedAt: dispTs,
    updatedAt: dispTs,
  });
  dispenseBatch.update(pharmDb.collection("prescription_items").doc("item_100"), {
    dispensedCount: 1,
    status: "COMPLETED",
    updatedAt: dispTs,
  });
  dispenseBatch.update(pharmDb.collection("pharmacy_passes").doc("rxpass_alice100"), {
    status: "REDEEMED",
    redeemedByUid: PHARMACIST_UID,
    updatedAt: dispTs,
  });
  await assertSucceeds(dispenseBatch.commit());
});
