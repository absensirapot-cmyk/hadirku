import { initializeApp } from "https://www.gstatic.com/firebasejs/10.14.1/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signOut
} from "https://www.gstatic.com/firebasejs/10.14.1/firebase-auth.js";
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  getFirestore,
  onSnapshot,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch
} from "https://www.gstatic.com/firebasejs/10.14.1/firebase-firestore.js";
import {
  effectiveQr,
  generateSchoolCode,
  nowTimeText,
  sanitizeDocId,
  studentRegistryKey,
  todayKey
} from "./qr-csv.js";

export const DEFAULT_META = {
  authDomain: "gen-lang-client-0354652702.firebaseapp.com",
  projectId: "gen-lang-client-0354652702",
  storageBucket: "gen-lang-client-0354652702.firebasestorage.app",
  messagingSenderId: "247936677011",
  databaseId: "ai-studio-android-hadirku-8b46e7da-687c-498e-8fa3-88b00f59b20c"
};

export const CONFIG_STORAGE_KEY = "hadirku_web_firebase_config_v1";
export const LOGIN_BRANDING_KEY = "hadirku_login_branding_v1";

export const TITLE_LABELS = {
  ADMIN: "Admin",
  WALAS: "Wali Kelas",
  KETUA_KELAS: "Ketua Kelas",
  WAKIL_KETUA: "Wakil Ketua",
  SEKRETARIS: "Sekretaris",
  PENGURUS: "Pengurus Kelas",
  SISWA: "Siswa"
};

export const DEFAULT_SETTINGS = {
  schoolName: "SMK Kesehatan Nusantara",
  latitude: -6.2088,
  longitude: 106.8456,
  radiusMeters: 150,
  lateAfterHour: 7,
  lateAfterMinute: 15,
  logoDataUrl: "",
  foundationLogoDataUrl: "",
  letterheadHeader: "",
  letterheadAddress: "",
  letterheadContact: "",
  departments: "Asisten Keperawatan, Asisten Farmasi",
  fontFamily: "SANS",
  fontScalePercent: 100,
  homeHeadline: "",
  homeSubtitle: "",
  homeBannerNote: "",
  homeBannerUrl: "",
  loginBannerUrl: ""
};

export function saveLoginBrandingCache(loginBannerUrl, schoolName) {
  try {
    const cleanUrl = isValidLogoValue(String(loginBannerUrl || "").trim())
      ? String(loginBannerUrl || "").trim()
      : "";
    const cleanName = String(schoolName || "").trim().slice(0, 100);
    localStorage.setItem(LOGIN_BRANDING_KEY, JSON.stringify({
      loginBannerUrl: cleanUrl,
      schoolName: cleanName
    }));
  } catch {}
}

export function loadLoginBrandingCache() {
  try {
    const saved = JSON.parse(localStorage.getItem(LOGIN_BRANDING_KEY) || "null");
    if (saved && typeof saved === "object") {
      return {
        loginBannerUrl: isValidLogoValue(String(saved.loginBannerUrl || "").trim())
          ? String(saved.loginBannerUrl || "").trim()
          : "",
        schoolName: String(saved.schoolName || "").trim()
      };
    }
  } catch {}
  return { loginBannerUrl: "", schoolName: "" };
}

let authInstance = null;
let dbInstance = null;

export async function loadSavedConfig() {
  try {
    const mod = await import("./firebase-config.js");
    if (mod.FIREBASE_CONFIG?.apiKey && mod.FIREBASE_CONFIG?.appId) {
      return { ...DEFAULT_META, ...mod.FIREBASE_CONFIG };
    }
  } catch {}
  try {
    const saved = JSON.parse(localStorage.getItem(CONFIG_STORAGE_KEY) || "null");
    if (saved?.apiKey && saved?.appId) return { ...DEFAULT_META, ...saved };
  } catch {}
  return null;
}

export function saveConfigLocally(apiKey, appId) {
  const cfg = { ...DEFAULT_META, apiKey: apiKey.trim(), appId: appId.trim() };
  localStorage.setItem(CONFIG_STORAGE_KEY, JSON.stringify(cfg));
  return cfg;
}

export function clearLocalConfig() {
  localStorage.removeItem(CONFIG_STORAGE_KEY);
}

export function initFirebaseServices(cfg) {
  const app = initializeApp(cfg);
  authInstance = getAuth(app);
  dbInstance = cfg.databaseId ? getFirestore(app, cfg.databaseId) : getFirestore(app);
  return { auth: authInstance, db: dbInstance };
}

export function watchAuth(cb) {
  return onAuthStateChanged(authInstance, cb);
}

export async function loginWithGoogle() {
  await signInWithPopup(authInstance, new GoogleAuthProvider());
}

export async function logoutGoogle() {
  await signOut(authInstance);
}

export function computeWorkspace(user, profile) {
  const uid = user?.uid || "";
  if (profile && profile.activeOwnerId && profile.activeOwnerId !== uid) {
    const title = profile.title || "PENGURUS";
    const isStudentPortal = title === "SISWA" && !!profile.studentId;
    return {
      ownerId: profile.activeOwnerId,
      isOwner: false,
      schoolCode: profile.schoolCode || "",
      officerName: profile.officerName || user?.displayName || "Petugas",
      title,
      assignedClass: profile.assignedClass || null,
      studentId: profile.studentId || null,
      isStudentPortal,
      canManageSchool: title === "ADMIN",
      canViewReports: title === "ADMIN" || title === "WALAS",
      isClassScoped: title !== "ADMIN" && !isStudentPortal
    };
  }
  return {
    ownerId: uid,
    isOwner: true,
    schoolCode: profile?.schoolCode || "",
    officerName: user?.displayName || user?.email?.split("@")[0] || "Admin",
    title: "ADMIN",
    assignedClass: null,
    studentId: null,
    isStudentPortal: false,
    canManageSchool: true,
    canViewReports: true,
    isClassScoped: false
  };
}

export function subscribeProfile(uid, cb, onErr) {
  return onSnapshot(
    doc(dbInstance, "users", uid, "profile", "workspace"),
    (snap) => cb(snap.exists() ? snap.data() : null),
    onErr
  );
}

export function subscribeWorkspace(ws, handlers) {
  const unsubs = [];
  if (!ws.ownerId) return () => {};

  unsubs.push(
    onSnapshot(
      doc(dbInstance, "users", ws.ownerId, "settings", "school"),
      (snap) => handlers.onSettings(snap.exists() ? { ...DEFAULT_SETTINGS, ...snap.data() } : { ...DEFAULT_SETTINGS }),
      () => {}
    )
  );

  if (ws.isStudentPortal && ws.studentId) {
    unsubs.push(
      onSnapshot(
        doc(dbInstance, "users", ws.ownerId, "students", ws.studentId),
        (snap) => handlers.onOwnStudent(snap.exists() ? { id: snap.id, ...snap.data() } : null),
        () => {}
      )
    );
    const q = query(
      collection(dbInstance, "users", ws.ownerId, "attendance"),
      where("studentId", "==", ws.studentId)
    );
    unsubs.push(
      onSnapshot(
        q,
      (snap) =>
        handlers.onOwnAttendance(
          snap.docs
            .map((d) => ({ id: d.id, ...d.data() }))
            .sort((a, b) => `${b.dateKey} ${b.timeText}`.localeCompare(`${a.dateKey} ${a.timeText}`))
        ),
        () => {}
      )
    );
    if (handlers.onSubjects) {
      unsubs.push(
        onSnapshot(
          collection(dbInstance, "users", ws.ownerId, "subjects"),
          (snap) =>
            handlers.onSubjects(
              snap.docs
                .map((d) => ({ id: d.id, ...d.data() }))
                .sort((a, b) => (a.name || "").localeCompare(b.name || ""))
            ),
          () => {}
        )
      );
    }
    if (handlers.onExamSchedules) {
      unsubs.push(
        onSnapshot(
          collection(dbInstance, "users", ws.ownerId, "examSchedules"),
          (snap) =>
            handlers.onExamSchedules(
              snap.docs
                .map((d) => ({ id: d.id, ...d.data() }))
                .sort((a, b) => `${a.dateKey} ${a.startTime}`.localeCompare(`${b.dateKey} ${b.startTime}`))
            ),
          () => {}
        )
      );
    }
    return () => unsubs.forEach((fn) => { try { fn(); } catch {} });
  }

  unsubs.push(
    onSnapshot(
      collection(dbInstance, "users", ws.ownerId, "students"),
      (snap) =>
        handlers.onStudents(
          snap.docs
            .map((d) => ({ id: d.id, ...d.data() }))
            .sort((a, b) => (a.className || "").localeCompare(b.className || "") || (a.name || "").localeCompare(b.name || ""))
        ),
      () => {}
    )
  );
  unsubs.push(
    onSnapshot(
      collection(dbInstance, "users", ws.ownerId, "teachers"),
      (snap) =>
        handlers.onTeachers(
          snap.docs
            .map((d) => ({ id: d.id, ...d.data() }))
            .sort((a, b) => (a.name || "").localeCompare(b.name || ""))
        ),
      () => {}
    )
  );
  unsubs.push(
    onSnapshot(
      collection(dbInstance, "users", ws.ownerId, "officers"),
      (snap) =>
        handlers.onOfficers(
          snap.docs
            .map((d) => ({ id: d.id, ...d.data() }))
            .sort((a, b) => Number(!a.active) - Number(!b.active) || (a.name || "").localeCompare(b.name || ""))
        ),
      () => {}
    )
  );
  unsubs.push(
    onSnapshot(
      collection(dbInstance, "users", ws.ownerId, "attendance"),
      (snap) =>
        handlers.onAttendance(
          snap.docs
            .map((d) => ({ id: d.id, ...d.data() }))
            .sort((a, b) => `${b.dateKey} ${b.timeText}`.localeCompare(`${a.dateKey} ${a.timeText}`))
        ),
      () => {}
    )
  );
  if (handlers.onSubjects) {
    unsubs.push(
      onSnapshot(
        collection(dbInstance, "users", ws.ownerId, "subjects"),
        (snap) =>
          handlers.onSubjects(
            snap.docs
              .map((d) => ({ id: d.id, ...d.data() }))
              .sort((a, b) => (a.name || "").localeCompare(b.name || ""))
          ),
        () => {}
      )
    );
  }
  if (handlers.onExamSchedules) {
    unsubs.push(
      onSnapshot(
        collection(dbInstance, "users", ws.ownerId, "examSchedules"),
        (snap) =>
          handlers.onExamSchedules(
            snap.docs
              .map((d) => ({ id: d.id, ...d.data() }))
              .sort((a, b) => `${a.dateKey} ${a.startTime}`.localeCompare(`${b.dateKey} ${b.startTime}`))
          ),
        () => {}
      )
    );
  }

  return () => unsubs.forEach((fn) => { try { fn(); } catch {} });
}

const isValidLogoValue = (val) =>
  !val ||
  (val.length <= 150000 &&
    (/^data:image\/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+$/.test(val) ||
      /^https:\/\/[^\s"'<>]+$/.test(val)));

export async function saveSchoolSettings(ownerId, data) {
  const ref = doc(dbInstance, "users", ownerId, "settings", "school");
  const snap = await getDoc(ref);
  const cleanLogo = String(data.logoDataUrl || "").trim();
  const cleanFoundationLogo = String(data.foundationLogoDataUrl || "").trim();
  const cleanHomeBanner = String(data.homeBannerUrl || "").trim();
  const cleanLoginBanner = String(data.loginBannerUrl || "").trim();
  if (!isValidLogoValue(cleanLogo) || !isValidLogoValue(cleanFoundationLogo)) {
    throw new Error("Logo sekolah/yayasan harus berupa gambar PNG/JPG/WebP (< 110 KB) atau URL https:// yang valid.");
  }
  if (!isValidLogoValue(cleanHomeBanner) || !isValidLogoValue(cleanLoginBanner)) {
    throw new Error("Foto beranda/login harus berupa gambar JPG/PNG/WebP (< 110 KB) atau URL https:// yang valid.");
  }
  const rawFont = String(data.fontFamily || "SANS").toUpperCase();
  const safeFont = ["SANS", "SERIF", "MONO", "ROUNDED"].includes(rawFont) ? rawFont : "SANS";
  const safeScale = Math.min(125, Math.max(85, Math.round(Number(data.fontScalePercent) || 100)));
  const payload = {
    userId: ownerId,
    schoolName: (String(data.schoolName || "").trim() || "SMK Kesehatan Nusantara").slice(0, 100),
    latitude: Number(data.latitude),
    longitude: Number(data.longitude),
    radiusMeters: Math.min(5000, Math.max(20, Math.round(Number(data.radiusMeters) || 150))),
    lateAfterHour: Math.min(23, Math.max(0, Math.round(Number(data.lateAfterHour) || 7))),
    lateAfterMinute: Math.min(59, Math.max(0, Math.round(Number(data.lateAfterMinute) || 15))),
    logoDataUrl: cleanLogo,
    foundationLogoDataUrl: cleanFoundationLogo,
    letterheadHeader: String(data.letterheadHeader || "").trim().slice(0, 120),
    letterheadAddress: String(data.letterheadAddress || "").trim().slice(0, 200),
    letterheadContact: String(data.letterheadContact || "").trim().slice(0, 150),
    departments: String(data.departments || "").trim().slice(0, 200),
    fontFamily: safeFont,
    fontScalePercent: safeScale,
    homeHeadline: String(data.homeHeadline || "").trim().slice(0, 100),
    homeSubtitle: String(data.homeSubtitle || "").trim().slice(0, 200),
    homeBannerNote: String(data.homeBannerNote || "").trim().slice(0, 220),
    homeBannerUrl: cleanHomeBanner,
    loginBannerUrl: cleanLoginBanner,
    updatedAt: serverTimestamp()
  };
  if (snap.exists()) await updateDoc(ref, payload);
  else await setDoc(ref, { ...payload, createdAt: serverTimestamp() });
  saveLoginBrandingCache(cleanLoginBanner, payload.schoolName);
}

export async function recordAttendance(ws, user, student, opts) {
  const id = sanitizeDocId("att", `${todayKey()}_${student.nis}_${Date.now()}`);
  const payload = {
    userId: ws.ownerId,
    studentId: student.id,
    studentName: String(student.name || "").slice(0, 80),
    studentNis: String(student.nis || "").slice(0, 30),
    className: String(student.className || "").slice(0, 40),
    dateKey: todayKey(),
    timeText: nowTimeText(),
    status: opts.status,
    method: opts.method,
    locationVerified: !!opts.locationVerified,
    faceVerified: !!opts.faceVerified,
    qrVerified: !!opts.qrVerified,
    recordedByUid: user.uid,
    recordedByName: String(ws.officerName || "Petugas").slice(0, 80),
    recordedByRole: String(TITLE_LABELS[ws.title] || ws.title).slice(0, 40),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  if (Number.isFinite(opts.latitude)) payload.latitude = opts.latitude;
  if (Number.isFinite(opts.longitude)) payload.longitude = opts.longitude;
  if (Number.isFinite(opts.distanceMeters)) payload.distanceMeters = Math.max(0, Math.round(opts.distanceMeters));
  if (opts.notes && String(opts.notes).trim()) payload.notes = String(opts.notes).trim().slice(0, 200);

  await setDoc(doc(dbInstance, "users", ws.ownerId, "attendance", id), payload);
  if (opts.faceVerified && !student.faceEnrolled && ws.canManageSchool) {
    await updateDoc(doc(dbInstance, "users", ws.ownerId, "students", student.id), {
      faceEnrolled: true,
      updatedAt: serverTimestamp()
    });
  }
}

export async function upsertStudent(ownerId, existing, input) {
  const nis = String(input.nis || "").trim().slice(0, 30);
  const nisn = String(input.nisn || "").trim().slice(0, 30);
  const name = String(input.name || "").trim().slice(0, 80);
  const className = String(input.className || "").trim().slice(0, 40);
  const qrCode = effectiveQr(input.qrCode || "", nis).slice(0, 80);
  const sid = existing ? existing.id : sanitizeDocId("stu", nis);

  const stuRef = doc(dbInstance, "users", ownerId, "students", sid);
  const stuSnap = existing ? { exists: () => true } : await getDoc(stuRef);
  const regKey = nisn ? studentRegistryKey(nis, nisn) : null;
  const regRef = regKey ? doc(dbInstance, "users", ownerId, "studentRegistry", regKey) : null;
  const regSnap = regRef ? await getDoc(regRef) : null;

  const batch = writeBatch(dbInstance);
  const stuData = {
    userId: ownerId,
    nis,
    nisn,
    name,
    className,
    qrCode,
    faceEnrolled: existing?.faceEnrolled || false,
    examRoom: String(input.examRoom || "").trim().slice(0, 40),
    examNumber: String(input.examNumber || "").trim().slice(0, 40),
    updatedAt: serverTimestamp()
  };
  if (stuSnap.exists()) batch.update(stuRef, stuData);
  else batch.set(stuRef, { ...stuData, createdAt: serverTimestamp() });

  if (regRef) {
    const regData = {
      ownerId,
      studentId: sid,
      nis,
      nisn,
      name,
      className,
      updatedAt: serverTimestamp()
    };
    if (regSnap.exists()) batch.update(regRef, regData);
    else batch.set(regRef, { ...regData, createdAt: serverTimestamp() });
  }
  await batch.commit();
}

export async function importStudentsBatch(ownerId, rows, existingStudents) {
  const existingIds = new Set(existingStudents.map((s) => s.id));
  const regSnap = await getDocs(collection(dbInstance, "users", ownerId, "studentRegistry"));
  const existingRegIds = new Set(regSnap.docs.map((d) => d.id));

  for (let i = 0; i < rows.length; i += 170) {
    const batch = writeBatch(dbInstance);
    for (const r of rows.slice(i, i + 170)) {
      const sid = sanitizeDocId("stu", r.nipd);
      const stuRef = doc(dbInstance, "users", ownerId, "students", sid);
      const stuData = {
        userId: ownerId,
        nis: r.nipd,
        nisn: r.nisn || "",
        name: r.name,
        className: r.className,
        qrCode: r.nipd,
        faceEnrolled: false,
        updatedAt: serverTimestamp()
      };
      if (existingIds.has(sid)) {
        const { faceEnrolled: _keep, ...updateFields } = stuData;
        batch.update(stuRef, updateFields);
      } else {
        batch.set(stuRef, { ...stuData, createdAt: serverTimestamp() });
        existingIds.add(sid);
      }

      if (r.nisn) {
        const rKey = studentRegistryKey(r.nipd, r.nisn);
        const regRef = doc(dbInstance, "users", ownerId, "studentRegistry", rKey);
        const regData = {
          ownerId,
          studentId: sid,
          nis: r.nipd,
          nisn: r.nisn,
          name: r.name,
          className: r.className,
          updatedAt: serverTimestamp()
        };
        if (existingRegIds.has(rKey)) batch.update(regRef, regData);
        else {
          batch.set(regRef, { ...regData, createdAt: serverTimestamp() });
          existingRegIds.add(rKey);
        }
      }
    }
    await batch.commit();
  }
}

export async function resetStudentAccountLink(ownerId, student) {
  const batch = writeBatch(dbInstance);
  if (student.linkedUid) {
    batch.delete(doc(dbInstance, "users", ownerId, "studentMembers", student.linkedUid));
  }
  batch.update(doc(dbInstance, "users", ownerId, "students", student.id), {
    linkedUid: "",
    linkedEmail: "",
    updatedAt: serverTimestamp()
  });
  await batch.commit();
}

export async function upsertTeacher(ownerId, existing, input) {
  const nip = String(input.nip || "").trim().slice(0, 40);
  const name = String(input.name || "").trim().slice(0, 80);
  if (!nip) throw new Error("NIP / NUPTK wajib diisi.");
  if (name.length < 2) throw new Error("Nama guru minimal 2 karakter.");

  const data = {
    userId: ownerId,
    nip,
    name,
    role: input.role || "GURU",
    homeroomClass: String(input.homeroomClass || "").trim().slice(0, 40),
    email: String(input.email || "").trim().toLowerCase().slice(0, 100),
    subject: String(input.subject || "").trim().slice(0, 80),
    phone: String(input.phone || "").trim().slice(0, 30),
    updatedAt: serverTimestamp()
  };

  if (existing?.id) {
    const ref = doc(dbInstance, "users", ownerId, "teachers", existing.id);
    await updateDoc(ref, data);
  } else {
    const ref = doc(collection(dbInstance, "users", ownerId, "teachers"));
    await setDoc(ref, { ...data, createdAt: serverTimestamp() });
  }
}

export async function upsertSubject(ownerId, existing, input) {
  const code = String(input.code || "").trim().toUpperCase().slice(0, 20);
  const name = String(input.name || "").trim().slice(0, 80);
  if (!code || name.length < 2) throw new Error("Kode dan nama mata pelajaran wajib diisi.");
  const sid = existing ? existing.id : sanitizeDocId("subj", `${code}_${Date.now()}`);
  const ref = doc(dbInstance, "users", ownerId, "subjects", sid);
  const rawKkm = Number(input.kkm);
  const kkm = Number.isFinite(rawKkm) ? Math.min(100, Math.max(0, Math.round(rawKkm))) : 75;
  const data = {
    userId: ownerId,
    code,
    name,
    className: String(input.className || "").trim().slice(0, 40),
    teacherName: String(input.teacherName || "").trim().slice(0, 80),
    kkm,
    notes: String(input.notes || "").trim().slice(0, 200),
    updatedAt: serverTimestamp()
  };
  if (existing) await updateDoc(ref, data);
  else await setDoc(ref, { ...data, createdAt: serverTimestamp() });
}

export async function upsertExamSchedule(ownerId, existing, input) {
  const examTitle = String(input.examTitle || "").trim().slice(0, 80);
  const subjectName = String(input.subjectName || "").trim().slice(0, 80);
  const className = String(input.className || "").trim().slice(0, 40) || "Semua Kelas";
  const dateKey = String(input.dateKey || "").trim();
  const startTime = String(input.startTime || "").trim();
  const endTime = String(input.endTime || "").trim();
  const room = String(input.room || "").trim().slice(0, 40);
  if (examTitle.length < 2 || subjectName.length < 2) throw new Error("Nama ujian dan mata pelajaran wajib diisi.");
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dateKey)) throw new Error("Format tanggal harus YYYY-MM-DD.");
  if (!/^\d{2}:\d{2}$/.test(startTime) || !/^\d{2}:\d{2}$/.test(endTime)) throw new Error("Format jam harus HH:MM.");
  if (!room) throw new Error("Ruang ujian wajib diisi.");
  const eid = existing ? existing.id : sanitizeDocId("exam", `${dateKey}_${Date.now()}`);
  const ref = doc(dbInstance, "users", ownerId, "examSchedules", eid);
  const data = {
    userId: ownerId,
    examTitle,
    subjectCode: String(input.subjectCode || "").trim().toUpperCase().slice(0, 20),
    subjectName,
    className,
    dateKey,
    startTime,
    endTime,
    room,
    proctorName: String(input.proctorName || "").trim().slice(0, 80),
    notes: String(input.notes || "").trim().slice(0, 200),
    updatedAt: serverTimestamp()
  };
  if (existing) await updateDoc(ref, data);
  else await setDoc(ref, { ...data, createdAt: serverTimestamp() });
}

export async function importTeachersBatch(ownerId, rows, existingTeachers) {
  const col = collection(dbInstance, "users", ownerId, "teachers");
  const existingByNipName = new Map(
    existingTeachers.map((t) => [
      `${String(t.nip || "").trim().toLowerCase()}||${String(t.name || "").trim().toLowerCase()}`,
      t.id
    ])
  );
  for (let i = 0; i < rows.length; i += 300) {
    const batch = writeBatch(dbInstance);
    for (const r of rows.slice(i, i + 300)) {
      const nip = String(r.nip || "").trim().slice(0, 40);
      const name = String(r.name || "").trim().slice(0, 80);
      if (!nip || name.length < 2) continue;
      const key = `${nip.toLowerCase()}||${name.toLowerCase()}`;
      const existingId = existingByNipName.get(key);
      const data = {
        userId: ownerId,
        nip,
        name,
        role: r.role || "GURU",
        homeroomClass: String(r.homeroomClass || "").trim().slice(0, 40),
        email: String(r.email || "").trim().toLowerCase().slice(0, 100),
        updatedAt: serverTimestamp()
      };
      if (existingId) {
        batch.update(doc(col, existingId), data);
      } else {
        const ref = doc(col);
        batch.set(ref, { ...data, createdAt: serverTimestamp() });
        existingByNipName.set(key, ref.id);
      }
    }
    await batch.commit();
  }
}

export async function regenerateSchoolCode(user, ws, schoolName) {
  const newCode = generateSchoolCode();
  if (ws.schoolCode) {
    try { await deleteDoc(doc(dbInstance, "schoolCodes", ws.schoolCode)); } catch {}
  }
  await setDoc(doc(dbInstance, "schoolCodes", newCode), {
    ownerId: ws.ownerId,
    schoolName: (schoolName || "Sekolah").slice(0, 100),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  const profRef = doc(dbInstance, "users", user.uid, "profile", "workspace");
  const profSnap = await getDoc(profRef);
  const data = {
    userId: user.uid,
    activeOwnerId: user.uid,
    schoolCode: newCode,
    officerId: "owner",
    officerName: ws.officerName,
    title: "ADMIN",
    updatedAt: serverTimestamp()
  };
  if (profSnap.exists()) await updateDoc(profRef, data);
  else await setDoc(profRef, { ...data, createdAt: serverTimestamp() });
  return newCode;
}

export async function saveOfficer(ownerId, input) {
  const email = String(input.email || "").trim().toLowerCase();
  const oid = sanitizeDocId("off", email);
  const ref = doc(dbInstance, "users", ownerId, "officers", oid);
  const snap = await getDoc(ref);
  const data = {
    userId: ownerId,
    name: String(input.name || "").trim().slice(0, 80),
    email,
    title: input.title,
    active: true,
    updatedAt: serverTimestamp()
  };
  if (input.title !== "ADMIN" && input.assignedClass) data.assignedClass = input.assignedClass.slice(0, 40);
  if (input.studentId) data.studentId = input.studentId;
  if (snap.exists()) await updateDoc(ref, data);
  else await setDoc(ref, { ...data, createdAt: serverTimestamp() });
}

export async function toggleOfficerActive(ownerId, officer) {
  await updateDoc(doc(dbInstance, "users", ownerId, "officers", officer.id), {
    active: !officer.active,
    updatedAt: serverTimestamp()
  });
}

export async function deleteEntity(ownerId, subcollection, id) {
  await deleteDoc(doc(dbInstance, "users", ownerId, subcollection, id));
}

export async function joinAsOfficer(user, rawCode) {
  const code = rawCode.trim().toUpperCase();
  const codeSnap = await getDoc(doc(dbInstance, "schoolCodes", code));
  if (!codeSnap.exists()) throw new Error("Kode Sekolah tidak ditemukan.");
  const ownerId = codeSnap.data().ownerId;
  const emailLower = (user.email || "").toLowerCase();

  const offSnap = await getDocs(
    query(collection(dbInstance, "users", ownerId, "officers"), where("email", "==", emailLower))
  );
  const officerDoc = offSnap.docs.find((d) => d.data().active === true);
  if (!officerDoc) throw new Error("Email Google Anda belum terdaftar sebagai petugas aktif.");
  const o = officerDoc.data();

  const memberPayload = {
    ownerId,
    memberUid: user.uid,
    officerId: officerDoc.id,
    email: emailLower,
    name: o.name,
    title: o.title,
    active: true,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  if (o.assignedClass) memberPayload.assignedClass = o.assignedClass;

  const profRef = doc(dbInstance, "users", user.uid, "profile", "workspace");
  const profSnap = await getDoc(profRef);
  const profData = {
    userId: user.uid,
    activeOwnerId: ownerId,
    schoolCode: code,
    officerId: officerDoc.id,
    officerName: o.name,
    title: o.title,
    updatedAt: serverTimestamp()
  };
  if (o.assignedClass) profData.assignedClass = o.assignedClass;

  const batch = writeBatch(dbInstance);
  batch.set(doc(dbInstance, "users", ownerId, "members", user.uid), memberPayload);
  if (profSnap.exists()) batch.update(profRef, profData);
  else batch.set(profRef, { ...profData, createdAt: serverTimestamp() });
  await batch.commit();
  return o;
}

export async function joinAsStudent(user, rawCode, rawNipd, rawNisn) {
  const code = rawCode.trim().toUpperCase();
  const nipd = rawNipd.trim();
  const nisn = rawNisn.trim();
  const codeSnap = await getDoc(doc(dbInstance, "schoolCodes", code));
  if (!codeSnap.exists()) throw new Error("Kode Sekolah tidak ditemukan.");
  const ownerId = codeSnap.data().ownerId;
  const regKey = studentRegistryKey(nipd, nisn);
  const regSnap = await getDoc(doc(dbInstance, "users", ownerId, "studentRegistry", regKey));
  if (!regSnap.exists()) throw new Error("Kombinasi NIPD & NISN tidak ditemukan. Minta Admin menekan Muat Data Siswa terlebih dahulu.");
  const reg = regSnap.data();
  const emailLower = (user.email || "").toLowerCase();

  const profRef = doc(dbInstance, "users", user.uid, "profile", "workspace");
  const profSnap = await getDoc(profRef);
  const profData = {
    userId: user.uid,
    activeOwnerId: ownerId,
    schoolCode: code,
    officerId: "student",
    officerName: reg.name,
    title: "SISWA",
    studentId: reg.studentId,
    studentNis: reg.nis,
    updatedAt: serverTimestamp()
  };

  const batch = writeBatch(dbInstance);
  batch.set(doc(dbInstance, "users", ownerId, "studentMembers", user.uid), {
    ownerId,
    memberUid: user.uid,
    regKey,
    studentId: reg.studentId,
    nis: reg.nis,
    name: reg.name,
    className: reg.className,
    email: emailLower,
    active: true,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  batch.update(doc(dbInstance, "users", ownerId, "students", reg.studentId), {
    linkedUid: user.uid,
    linkedEmail: emailLower,
    updatedAt: serverTimestamp()
  });
  if (profSnap.exists()) batch.update(profRef, profData);
  else batch.set(profRef, { ...profData, createdAt: serverTimestamp() });
  await batch.commit();
  return reg;
}

export async function updateOwnStudentProfile(ws, fields) {
  await updateDoc(doc(dbInstance, "users", ws.ownerId, "students", ws.studentId), {
    name: fields.name.trim().slice(0, 80),
    phone: fields.phone.trim().slice(0, 30),
    parentPhone: fields.parentPhone.trim().slice(0, 30),
    address: fields.address.trim().slice(0, 200),
    bio: fields.bio.trim().slice(0, 200),
    updatedAt: serverTimestamp()
  });
}

export async function leaveSchool(user, ws) {
  if (!ws.isOwner) {
    const col = ws.isStudentPortal ? "studentMembers" : "members";
    try { await deleteDoc(doc(dbInstance, "users", ws.ownerId, col, user.uid)); } catch {}
  }
  await deleteDoc(doc(dbInstance, "users", user.uid, "profile", "workspace"));
}
