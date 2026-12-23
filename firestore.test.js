const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid";
const KETUA_UID = "ketua_uid";
const KETUA_EMAIL = "ketua.xii@gmail.com";
const WALAS_UID = "walas_uid";
const WALAS_EMAIL = "walas.xi@gmail.com";
const STRANGER_UID = "stranger_uid";
const STRANGER_EMAIL = "stranger@gmail.com";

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

async function seedSchoolAndOfficers() {
  const now = new Date(Date.now() - 5000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "admin@sekolah.sch.id",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminDb.collection("schoolCodes").doc("HK7M2P").set({
      ownerId: ADMIN_UID,
      schoolName: "SMK Kesehatan Nusantara",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xii").set({
      userId: ADMIN_UID,
      nis: "24.25.10.001",
      nisn: "0094701443",
      name: "A'inun Latifah",
      className: "XII Asisten Farmasi",
      qrCode: "24.25.10.001",
      faceEnrolled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xi").set({
      userId: ADMIN_UID,
      nis: "25.26.10.001",
      nisn: "3102094423",
      name: "Airin Tazkiatul Ummah",
      className: "XI Asisten Keperawatan",
      qrCode: "25.26.10.001",
      faceEnrolled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("officers").doc("off_ketua").set({
      userId: ADMIN_UID,
      name: "A'inun Latifah",
      email: KETUA_EMAIL,
      title: "KETUA_KELAS",
      assignedClass: "XII Asisten Farmasi",
      studentId: "s_xii",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("officers").doc("off_walas").set({
      userId: ADMIN_UID,
      name: "Bu Ratna",
      email: WALAS_EMAIL,
      title: "WALAS",
      assignedClass: "XI Asisten Keperawatan",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  return { adminDb, now };
}

test("Unauthenticated users and strangers cannot list schoolCodes or read school data", async () => {
  await seedSchoolAndOfficers();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, {
    email: STRANGER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertFails(unauthDb.collection("schoolCodes").doc("HK7M2P").get());
  await assertFails(strangerDb.collection("schoolCodes").get());
  await assertSucceeds(strangerDb.collection("schoolCodes").doc("HK7M2P").get());
  await assertFails(strangerDb.collection("users").doc(ADMIN_UID).collection("students").get());
  await assertFails(strangerDb.collection("users").doc(ADMIN_UID).collection("attendance").get());
  await assertFails(
    strangerDb.collection("users").doc(ADMIN_UID).collection("officers").where("email", "==", KETUA_EMAIL).get()
  );
  // Stranger cannot forge membership
  await assertFails(
    strangerDb.collection("users").doc(ADMIN_UID).collection("members").doc(STRANGER_UID).set({
      ownerId: ADMIN_UID,
      memberUid: STRANGER_UID,
      officerId: "off_ketua",
      email: STRANGER_EMAIL,
      name: "Evil",
      title: "KETUA_KELAS",
      assignedClass: "XII Asisten Farmasi",
      active: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Invited Ketua Kelas joins real-time workspace with strict class-scoped attendance RBAC", async () => {
  const { adminDb, now } = await seedSchoolAndOfficers();
  const ketuaDb = testEnv.authenticatedContext(KETUA_UID, {
    email: KETUA_EMAIL,
    email_verified: true,
  }).firestore();

  // Discover own invite via exact email query
  const invites = await assertSucceeds(
    ketuaDb.collection("users").doc(ADMIN_UID).collection("officers").where("email", "==", KETUA_EMAIL).get()
  );
  if (invites.empty) throw new Error("Expected invite for Ketua Kelas");

  // Join school by creating verified member doc
  await assertSucceeds(
    ketuaDb.collection("users").doc(ADMIN_UID).collection("members").doc(KETUA_UID).set({
      ownerId: ADMIN_UID,
      memberUid: KETUA_UID,
      officerId: "off_ketua",
      email: KETUA_EMAIL,
      name: "A'inun Latifah",
      title: "KETUA_KELAS",
      assignedClass: "XII Asisten Farmasi",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Can read students & attendance in real time
  await assertSucceeds(ketuaDb.collection("users").doc(ADMIN_UID).collection("students").get());
  await assertSucceeds(ketuaDb.collection("users").doc(ADMIN_UID).collection("attendance").get());

  // Can record attendance for OWN class with own recordedByUid
  await assertSucceeds(
    ketuaDb.collection("users").doc(ADMIN_UID).collection("attendance").doc("att_ok").set({
      userId: ADMIN_UID,
      studentId: "s_xii",
      studentName: "A'inun Latifah",
      studentNis: "24.25.10.001",
      className: "XII Asisten Farmasi",
      dateKey: "2026-12-20",
      timeText: "07:05",
      status: "HADIR",
      method: "QR",
      locationVerified: false,
      faceVerified: false,
      qrVerified: true,
      recordedByUid: KETUA_UID,
      recordedByName: "A'inun Latifah",
      recordedByRole: "Ketua Kelas",
      createdAt: now,
      updatedAt: now,
    })
  );

  // CANNOT record attendance for another class
  await assertFails(
    ketuaDb.collection("users").doc(ADMIN_UID).collection("attendance").doc("att_wrong_class").set({
      userId: ADMIN_UID,
      studentId: "s_xi",
      studentName: "Airin Tazkiatul Ummah",
      studentNis: "25.26.10.001",
      className: "XI Asisten Keperawatan",
      dateKey: "2026-12-20",
      timeText: "07:05",
      status: "HADIR",
      method: "QR",
      locationVerified: false,
      faceVerified: false,
      qrVerified: true,
      recordedByUid: KETUA_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // CANNOT forge className to bypass class check
  await assertFails(
    ketuaDb.collection("users").doc(ADMIN_UID).collection("attendance").doc("att_forge").set({
      userId: ADMIN_UID,
      studentId: "s_xi",
      studentName: "Airin Tazkiatul Ummah",
      studentNis: "25.26.10.001",
      className: "XII Asisten Farmasi",
      dateKey: "2026-12-20",
      timeText: "07:05",
      status: "HADIR",
      method: "QR",
      locationVerified: false,
      faceVerified: false,
      qrVerified: true,
      recordedByUid: KETUA_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // CANNOT modify students or school settings
  await assertFails(
    ketuaDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xii").update({
      name: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Instant revocation when Admin disables officer
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("officers").doc("off_ketua").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(ketuaDb.collection("users").doc(ADMIN_UID).collection("attendance").get());
  await assertFails(
    ketuaDb.collection("users").doc(ADMIN_UID).collection("attendance").doc("att_after_revoke").set({
      userId: ADMIN_UID,
      studentId: "s_xii",
      studentName: "A'inun Latifah",
      studentNis: "24.25.10.001",
      className: "XII Asisten Farmasi",
      dateKey: "2026-12-20",
      timeText: "07:06",
      status: "HADIR",
      method: "QR",
      locationVerified: false,
      faceVerified: false,
      qrVerified: true,
      recordedByUid: KETUA_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Walas can manage attendance inside assigned class and owner has full CRUD", async () => {
  const { adminDb, now } = await seedSchoolAndOfficers();
  const walasDb = testEnv.authenticatedContext(WALAS_UID, {
    email: WALAS_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    walasDb.collection("users").doc(ADMIN_UID).collection("members").doc(WALAS_UID).set({
      ownerId: ADMIN_UID,
      memberUid: WALAS_UID,
      officerId: "off_walas",
      email: WALAS_EMAIL,
      name: "Bu Ratna",
      title: "WALAS",
      assignedClass: "XI Asisten Keperawatan",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates a record in XI
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("attendance").doc("att_xi").set({
      userId: ADMIN_UID,
      studentId: "s_xi",
      studentName: "Airin Tazkiatul Ummah",
      studentNis: "25.26.10.001",
      className: "XI Asisten Keperawatan",
      dateKey: "2026-12-20",
      timeText: "07:10",
      status: "HADIR",
      method: "MANUAL",
      locationVerified: false,
      faceVerified: false,
      qrVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Walas can update record in own class
  await assertSucceeds(
    walasDb.collection("users").doc(ADMIN_UID).collection("attendance").doc("att_xi").update({
      status: "SAKIT",
      notes: "Surat dokter",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Student self-claim via NIPD+NISN registry isolates own attendance and profile edits", async () => {
  const { adminDb, now } = await seedSchoolAndOfficers();
  const studentUid = "student_ainun_uid";
  const studentEmail = "ainun.siswa@gmail.com";
  const thiefUid = "thief_uid";
  const thiefEmail = "thief@gmail.com";
  const regKey = "reg_24_25_10_001__0094701443";

  // Admin populates studentRegistry and attendance records
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("studentRegistry").doc(regKey).set({
      ownerId: ADMIN_UID,
      studentId: "s_xii",
      nis: "24.25.10.001",
      nisn: "0094701443",
      name: "A'inun Latifah",
      className: "XII Asisten Farmasi",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("attendance").doc("att_mine").set({
      userId: ADMIN_UID,
      studentId: "s_xii",
      studentName: "A'inun Latifah",
      studentNis: "24.25.10.001",
      className: "XII Asisten Farmasi",
      dateKey: "2026-12-20",
      timeText: "07:05",
      status: "HADIR",
      method: "QR",
      locationVerified: true,
      faceVerified: true,
      qrVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("attendance").doc("att_other").set({
      userId: ADMIN_UID,
      studentId: "s_xi",
      studentName: "Airin Tazkiatul Ummah",
      studentNis: "25.26.10.001",
      className: "XI Asisten Keperawatan",
      dateKey: "2026-12-20",
      timeText: "07:10",
      status: "HADIR",
      method: "QR",
      locationVerified: true,
      faceVerified: false,
      qrVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  const studentDb = testEnv.authenticatedContext(studentUid, {
    email: studentEmail,
    email_verified: true,
  }).firestore();
  const thiefDb = testEnv.authenticatedContext(thiefUid, {
    email: thiefEmail,
    email_verified: true,
  }).firestore();

  // Cannot list studentRegistry
  await assertFails(studentDb.collection("users").doc(ADMIN_UID).collection("studentRegistry").get());
  // Exact get works
  await assertSucceeds(studentDb.collection("users").doc(ADMIN_UID).collection("studentRegistry").doc(regKey).get());

  // Atomic batch claim: create studentMembers + link students/{studentId}
  const claimBatch = studentDb.batch();
  claimBatch.set(
    studentDb.collection("users").doc(ADMIN_UID).collection("studentMembers").doc(studentUid),
    {
      ownerId: ADMIN_UID,
      memberUid: studentUid,
      regKey,
      studentId: "s_xii",
      nis: "24.25.10.001",
      name: "A'inun Latifah",
      className: "XII Asisten Farmasi",
      email: studentEmail,
      active: true,
      createdAt: now,
      updatedAt: now,
    }
  );
  claimBatch.update(
    studentDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xii"),
    {
      linkedUid: studentUid,
      linkedEmail: studentEmail,
      updatedAt: new Date(Date.now() - 1000),
    }
  );
  await assertSucceeds(claimBatch.commit());

  // Thief CANNOT hijack already-linked student
  const stealBatch = thiefDb.batch();
  stealBatch.set(
    thiefDb.collection("users").doc(ADMIN_UID).collection("studentMembers").doc(thiefUid),
    {
      ownerId: ADMIN_UID,
      memberUid: thiefUid,
      regKey,
      studentId: "s_xii",
      nis: "24.25.10.001",
      name: "A'inun Latifah",
      className: "XII Asisten Farmasi",
      email: thiefEmail,
      active: true,
      createdAt: now,
      updatedAt: now,
    }
  );
  stealBatch.update(
    thiefDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xii"),
    {
      linkedUid: thiefUid,
      linkedEmail: thiefEmail,
      updatedAt: new Date(Date.now() - 500),
    }
  );
  await assertFails(stealBatch.commit());

  // Student CAN read own profile & own attendance only
  await assertSucceeds(studentDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xii").get());
  await assertFails(studentDb.collection("users").doc(ADMIN_UID).collection("students").get());
  await assertFails(studentDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xi").get());
  await assertSucceeds(
    studentDb.collection("users").doc(ADMIN_UID).collection("attendance").where("studentId", "==", "s_xii").get()
  );
  await assertFails(
    studentDb.collection("users").doc(ADMIN_UID).collection("attendance").where("studentId", "==", "s_xi").get()
  );
  await assertFails(studentDb.collection("users").doc(ADMIN_UID).collection("attendance").get());

  // Student CAN edit own profile fields
  await assertSucceeds(
    studentDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xii").update({
      phone: "081234567890",
      parentPhone: "081298765432",
      address: "Jl. Kesehatan No. 10",
      bio: "Siswa XII Farmasi",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Student CANNOT modify immutable identity (nis / className / qrCode) or create attendance
  await assertFails(
    studentDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xii").update({
      className: "XII Asisten Keperawatan",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    studentDb.collection("users").doc(ADMIN_UID).collection("attendance").doc("att_fake").set({
      userId: ADMIN_UID,
      studentId: "s_xii",
      studentName: "A'inun Latifah",
      studentNis: "24.25.10.001",
      className: "XII Asisten Farmasi",
      dateKey: "2026-12-20",
      timeText: "07:00",
      status: "HADIR",
      method: "MANUAL",
      locationVerified: true,
      faceVerified: true,
      qrVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Admin can save valid school logo and kop sekolah; invalid logos and unauthorized edits are rejected", async () => {
  const { adminDb, now } = await seedSchoolAndOfficers();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, {
    email: STRANGER_EMAIL,
    email_verified: true,
  }).firestore();
  const settingsRef = adminDb.collection("users").doc(ADMIN_UID).collection("settings").doc("school");

  // Valid create with data URL logo and kop sekolah
  await assertSucceeds(
    settingsRef.set({
      userId: ADMIN_UID,
      schoolName: "SMK Kesehatan Nusantara",
      latitude: -6.2088,
      longitude: 106.8456,
      radiusMeters: 150,
      lateAfterHour: 7,
      lateAfterMinute: 15,
      logoDataUrl: "data:image/png;base64,iVBORw0KGgo=",
      foundationLogoDataUrl: "data:image/png;base64,iVBORw0KGgo=",
      letterheadHeader: "YAYASAN PENDIDIKAN NUSANTARA",
      letterheadAddress: "Jl. Raya Kesehatan No. 12, Jakarta",
      letterheadContact: "Telp. (021) 123456 • info@sekolah.sch.id",
      departments: "Asisten Keperawatan, Asisten Farmasi",
      fontFamily: "SERIF",
      fontScalePercent: 105,
      homeHeadline: "Selamat Datang di HadirKu",
      homeSubtitle: "Sistem Absensi Digital Terpadu",
      homeBannerNote: "Harap hadir sebelum pukul 07.15 WIB.",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid update with https:// logo URL
  await assertSucceeds(
    settingsRef.update({
      logoDataUrl: "https://sekolah.sch.id/logo.png",
      foundationLogoDataUrl: "https://yayasan.sch.id/logo.png",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject unsafe javascript: logo URL
  await assertFails(
    settingsRef.update({
      logoDataUrl: "javascript:alert(1)",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Reject invalid fontFamily / fontScalePercent
  await assertFails(
    settingsRef.update({
      fontFamily: "COMIC_SANS",
      updatedAt: new Date(Date.now() - 850),
    })
  );
  await assertFails(
    settingsRef.update({
      fontScalePercent: 250,
      updatedAt: new Date(Date.now() - 840),
    })
  );

  // Reject SVG data URL (XSS risk)
  await assertFails(
    settingsRef.update({
      logoDataUrl: "data:image/svg+xml;base64,PHN2Zz4=",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Reject stranger overwriting logo/kop
  await assertFails(
    strangerDb.collection("users").doc(ADMIN_UID).collection("settings").doc("school").update({
      letterheadHeader: "HACKED",
      updatedAt: new Date(Date.now() - 700),
    })
  );
});

test("Admin manages subjects, exam schedules, student exam identity, and teacher subject; students read only", async () => {
  const { adminDb, now } = await seedSchoolAndOfficers();
  const studentUid = "student_exam_uid";
  const studentEmail = "exam.siswa@gmail.com";
  const regKey = "reg_24_25_10_001__0094701443";

  // Admin updates student examRoom/examNumber and creates teacher with subject/phone
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xii").update({
      examRoom: "Ruang 01 - Lab Farmasi",
      examNumber: "UJ-2026-001",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("teachers").doc("tch_1").set({
      userId: ADMIN_UID,
      nip: "198501012010011001",
      name: "Drs. Hendra Wijaya",
      role: "GURU",
      subject: "Farmakologi Dasar",
      phone: "081234567890",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates/updates subject and examSchedule
  const subjRef = adminDb.collection("users").doc(ADMIN_UID).collection("subjects").doc("subj_far");
  await assertSucceeds(
    subjRef.set({
      userId: ADMIN_UID,
      code: "FAR-101",
      name: "Farmakologi Dasar",
      className: "XII Asisten Farmasi",
      teacherName: "Drs. Hendra Wijaya",
      kkm: 75,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("users").doc(ADMIN_UID).collection("subjects").doc("subj_bad").set({
      userId: ADMIN_UID,
      code: "BAD",
      name: "Invalid KKM",
      kkm: 150,
      createdAt: now,
      updatedAt: now,
    })
  );

  const examRef = adminDb.collection("users").doc(ADMIN_UID).collection("examSchedules").doc("exam_1");
  await assertSucceeds(
    examRef.set({
      userId: ADMIN_UID,
      examTitle: "PAS Ganjil 2026",
      subjectCode: "FAR-101",
      subjectName: "Farmakologi Dasar",
      className: "XII Asisten Farmasi",
      dateKey: "2026-12-28",
      startTime: "07:30",
      endTime: "09:30",
      room: "Ruang 01",
      proctorName: "Drs. Hendra Wijaya",
      notes: "Bawa alat tulis lengkap",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("users").doc(ADMIN_UID).collection("examSchedules").doc("exam_bad").set({
      userId: ADMIN_UID,
      examTitle: "PAS",
      subjectName: "Bad Date",
      className: "XII Asisten Farmasi",
      dateKey: "28-12-2026",
      startTime: "07:30",
      endTime: "09:30",
      room: "Ruang 01",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Enroll student member
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).collection("studentRegistry").doc(regKey).set({
      ownerId: ADMIN_UID,
      studentId: "s_xii",
      nis: "24.25.10.001",
      nisn: "0094701443",
      name: "A'inun Latifah",
      className: "XII Asisten Farmasi",
      createdAt: now,
      updatedAt: now,
    })
  );
  const studentDb = testEnv.authenticatedContext(studentUid, {
    email: studentEmail,
    email_verified: true,
  }).firestore();
  const batch = studentDb.batch();
  batch.set(
    studentDb.collection("users").doc(ADMIN_UID).collection("studentMembers").doc(studentUid),
    {
      ownerId: ADMIN_UID,
      memberUid: studentUid,
      regKey,
      studentId: "s_xii",
      nis: "24.25.10.001",
      name: "A'inun Latifah",
      className: "XII Asisten Farmasi",
      email: studentEmail,
      active: true,
      createdAt: now,
      updatedAt: now,
    }
  );
  batch.update(
    studentDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xii"),
    {
      linkedUid: studentUid,
      linkedEmail: studentEmail,
      updatedAt: new Date(Date.now() - 800),
    }
  );
  await assertSucceeds(batch.commit());

  // Student CAN read subjects & examSchedules, CANNOT write or alter own examRoom
  await assertSucceeds(studentDb.collection("users").doc(ADMIN_UID).collection("subjects").get());
  await assertSucceeds(studentDb.collection("users").doc(ADMIN_UID).collection("examSchedules").get());
  await assertFails(
    studentDb.collection("users").doc(ADMIN_UID).collection("examSchedules").doc("exam_1").update({
      room: "Ruang VIP",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    studentDb.collection("users").doc(ADMIN_UID).collection("students").doc("s_xii").update({
      examRoom: "Ruang VIP",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Stranger CANNOT read subjects or examSchedules
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, {
    email: STRANGER_EMAIL,
    email_verified: true,
  }).firestore();
  await assertFails(strangerDb.collection("users").doc(ADMIN_UID).collection("subjects").get());
  await assertFails(strangerDb.collection("users").doc(ADMIN_UID).collection("examSchedules").get());
});

