import { initializeApp } from "https://www.gstatic.com/firebasejs/10.14.1/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signOut
} from "https://www.gstatic.com/firebasejs/10.14.1/firebase-auth.js";
import {
  arrayUnion,
  collection,
  deleteDoc,
  deleteField,
  doc,
  getDoc,
  getDocs,
  getFirestore,
  limit,
  onSnapshot,
  query,
  runTransaction,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch
} from "https://www.gstatic.com/firebasejs/10.14.1/firebase-firestore.js";
import {
  computeStatus,
  effectiveQr,
  emailInviteId,
  generateQrSessionToken,
  generateSchoolCode,
  matchesAssignedClass,
  normalizeClassList,
  nowTimeText,
  safeLogoSrc,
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
export const AUTOJOIN_DISMISSED_PREFIX = "hadirku_autojoin_dismissed_";

export function isAutoJoinDismissed(uid) {
  if (!uid) return false;
  try { return localStorage.getItem(`${AUTOJOIN_DISMISSED_PREFIX}${uid}`) === "1"; } catch { return false; }
}

export function setAutoJoinDismissed(uid, dismissed) {
  if (!uid) return;
  try {
    if (dismissed) localStorage.setItem(`${AUTOJOIN_DISMISSED_PREFIX}${uid}`, "1");
    else localStorage.removeItem(`${AUTOJOIN_DISMISSED_PREFIX}${uid}`);
  } catch {}
}

function normalizedSchoolCode(raw) {
  const clean = String(raw || "").trim().toUpperCase().replace(/[^A-Z0-9]/g, "");
  return /^[A-Z0-9]{4,16}$/.test(clean) ? clean : "AUTO";
}

async function upsertEmailInvite(ownerId, opts) {
  const cleanEmail = String(opts.email || "").trim().toLowerCase().slice(0, 100);
  const invId = await emailInviteId(cleanEmail);
  if (!invId) return;
  const ref = doc(dbInstance, "emailInvites", invId);
  let snap = null;
  try { snap = await getDoc(ref); } catch {}
  const data = {
    ownerId,
    schoolCode: normalizedSchoolCode(opts.schoolCode),
    schoolName: (String(opts.schoolName || "Sekolah").trim() || "Sekolah").slice(0, 100),
    email: cleanEmail,
    role: opts.role === "STUDENT" ? "STUDENT" : "OFFICER",
    title: opts.title || (opts.role === "STUDENT" ? "SISWA" : "WALAS"),
    displayName: (String(opts.displayName || "").trim() || cleanEmail.split("@")[0]).slice(0, 80),
    active: opts.active !== false,
    updatedAt: serverTimestamp()
  };
  if (opts.officerId) data.officerId = String(opts.officerId).slice(0, 100);
  if (opts.studentId) data.studentId = String(opts.studentId).slice(0, 100);
  if (opts.studentNis) data.studentNis = String(opts.studentNis).slice(0, 30);
  if (opts.assignedClass) data.assignedClass = normalizeClassList(opts.assignedClass);
  if (snap?.exists()) {
    const existingOwner = snap.data()?.ownerId || "";
    if (existingOwner && existingOwner !== ownerId) {
      throw new Error(`Email ${cleanEmail} sudah terdaftar di sekolah lain.`);
    }
    const { ownerId: _ownerId, ...updateData } = data;
    await updateDoc(ref, updateData);
  } else {
    await setDoc(ref, { ...data, createdAt: serverTimestamp() });
  }
}

async function deleteEmailInvite(rawEmail) {
  const invId = await emailInviteId(rawEmail);
  if (!invId) return;
  try { await deleteDoc(doc(dbInstance, "emailInvites", invId)); } catch {}
}

export async function hasOwnSchoolData(uid) {
  if (!uid || !dbInstance) return false;
  try {
    const setSnap = await getDoc(doc(dbInstance, "users", uid, "settings", "school"));
    if (setSnap.exists()) return true;
  } catch {}
  try {
    const stuSnap = await getDocs(query(collection(dbInstance, "users", uid, "students"), limit(1)));
    if (!stuSnap.empty) return true;
  } catch {}
  try {
    const offSnap = await getDocs(query(collection(dbInstance, "users", uid, "officers"), limit(1)));
    if (!offSnap.empty) return true;
  } catch {}
  try {
    const tchSnap = await getDocs(query(collection(dbInstance, "users", uid, "teachers"), limit(1)));
    if (!tchSnap.empty) return true;
  } catch {}
  return false;
}

export const TITLE_LABELS = {
  ADMIN: "Admin",
  WALAS: "Wali Kelas",
  KETUA_KELAS: "Ketua Kelas",
  WAKIL_KETUA: "Wakil Ketua",
  SEKRETARIS: "Sekretaris",
  PENGURUS: "Petugas Kelas",
  SISWA: "Siswa"
};

export const DEFAULT_SETTINGS = {
  schoolName: "HadirKu",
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
  loginBannerUrl: "",
  academicYear: "2026/2027",
  defaultExamTitle: "PAS Ganjil",
  defaultExamRoom: "",
  examCardPublished: false,
  weekendDaysOff: "6,7",
  holidaysText: "",
  pklEnabled: false,
  pklTargetClasses: "",
  pklStartDate: "",
  pklEndDate: "",
  pklAllowStudentSelfCheckIn: false,
  pklShiftsJson: ""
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
  const cred = await signInWithPopup(authInstance, new GoogleAuthProvider());
  if (cred?.user?.uid) {
    setAutoJoinDismissed(cred.user.uid, false);
  }
  return cred?.user || null;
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
      (snap) => {
        if (snap.exists()) {
          handlers.onSettings({ ...DEFAULT_SETTINGS, ...snap.data() });
        } else {
          handlers.onSettings({ ...DEFAULT_SETTINGS });
        }
      },
      (err) => {
        console.warn("settings err", err);
        handlers.onSettingsError?.(err);
      }
    )
  );

  if (ws.isStudentPortal) {
    if (!ws.studentId) {
      handlers.onOwnStudent?.(null);
      handlers.onOwnStudentStatus?.("missing", "ID siswa belum tertaut pada akun ini.");
      return () => unsubs.forEach((u) => u());
    }
    unsubs.push(
      onSnapshot(
        doc(dbInstance, "users", ws.ownerId, "students", ws.studentId),
        (snap) => {
          if (snap.exists()) {
            handlers.onOwnStudent({ id: snap.id, ...snap.data() });
            handlers.onOwnStudentStatus?.("ready", "");
          } else {
            handlers.onOwnStudent(null);
            handlers.onOwnStudentStatus?.("missing", "Data siswa tidak ditemukan di sekolah ini.");
          }
        },
        (err) => {
          console.warn("ownStudent err", err);
          handlers.onOwnStudent(null);
          const msg =
            err?.code === "permission-denied"
              ? "Akses profil siswa ditolak (tautan akun mungkin direset oleh Admin atau belum sinkron)."
              : err?.message || "Gagal memuat profil siswa.";
          handlers.onOwnStudentStatus?.("error", msg);
        }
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
    if (handlers.onPresence) {
      unsubs.push(
        onSnapshot(
          collection(dbInstance, "users", ws.ownerId, "presence"),
          (snap) => handlers.onPresence(snap.docs.map((d) => ({ id: d.id, uid: d.id, ...d.data() }))),
          () => handlers.onPresence([])
        )
      );
    }
    if (handlers.onMessages && authInstance?.currentUser?.uid) {
      const uid = authInstance.currentUser.uid;
      const colRef = collection(dbInstance, "users", ws.ownerId, "messages");
      let receivedDocs = [];
      let sentDocs = [];
      const emitMerged = () => {
        const byId = new Map();
        [...receivedDocs, ...sentDocs].forEach((d) => byId.set(d.id, d));
        const merged = Array.from(byId.values()).sort(
          (a, b) => (b.createdAt?.toMillis?.() || b.updatedAt?.toMillis?.() || 0) - (a.createdAt?.toMillis?.() || a.updatedAt?.toMillis?.() || 0)
        );
        handlers.onMessages(merged);
      };
      unsubs.push(
        onSnapshot(
          query(colRef, where("recipientUid", "in", [uid, "ALL"])),
          (snap) => {
            receivedDocs = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
            emitMerged();
          },
          () => {
            receivedDocs = [];
            emitMerged();
          }
        )
      );
      unsubs.push(
        onSnapshot(
          query(colRef, where("senderUid", "==", uid)),
          (snap) => {
            sentDocs = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
            emitMerged();
          },
          () => {
            sentDocs = [];
            emitMerged();
          }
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

  if (handlers.onPresence) {
    unsubs.push(
      onSnapshot(
        collection(dbInstance, "users", ws.ownerId, "presence"),
        (snap) => handlers.onPresence(snap.docs.map((d) => ({ id: d.id, uid: d.id, ...d.data() }))),
        () => handlers.onPresence([])
      )
    );
  }
  if (handlers.onMessages && authInstance?.currentUser?.uid) {
    const uid = authInstance.currentUser.uid;
    const colRef = collection(dbInstance, "users", ws.ownerId, "messages");
    if (ws.canManageSchool) {
      unsubs.push(
        onSnapshot(
          colRef,
          (snap) =>
            handlers.onMessages(
              snap.docs
                .map((d) => ({ id: d.id, ...d.data() }))
                .sort((a, b) => (b.createdAt?.toMillis?.() || b.updatedAt?.toMillis?.() || 0) - (a.createdAt?.toMillis?.() || a.updatedAt?.toMillis?.() || 0))
            ),
          () => handlers.onMessages([])
        )
      );
    } else {
      let receivedDocs = [];
      let sentDocs = [];
      const emitMerged = () => {
        const byId = new Map();
        [...receivedDocs, ...sentDocs].forEach((d) => byId.set(d.id, d));
        const merged = Array.from(byId.values()).sort(
          (a, b) => (b.createdAt?.toMillis?.() || b.updatedAt?.toMillis?.() || 0) - (a.createdAt?.toMillis?.() || a.updatedAt?.toMillis?.() || 0)
        );
        handlers.onMessages(merged);
      };
      unsubs.push(
        onSnapshot(
          query(colRef, where("recipientUid", "in", [uid, "ALL"])),
          (snap) => {
            receivedDocs = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
            emitMerged();
          },
          () => {
            receivedDocs = [];
            emitMerged();
          }
        )
      );
      unsubs.push(
        onSnapshot(
          query(colRef, where("senderUid", "==", uid)),
          (snap) => {
            sentDocs = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
            emitMerged();
          },
          () => {
            sentDocs = [];
            emitMerged();
          }
        )
      );
    }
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
    schoolName: (String(data.schoolName || "").trim() || "HadirKu").slice(0, 100),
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
    academicYear: String(data.academicYear ?? "2026/2027").trim().slice(0, 30),
    defaultExamTitle: String(data.defaultExamTitle ?? "PAS Ganjil").trim().slice(0, 80),
    defaultExamRoom: String(data.defaultExamRoom ?? "").trim().slice(0, 40),
    examCardPublished: Boolean(data.examCardPublished),
    weekendDaysOff: String(data.weekendDaysOff ?? "6,7").trim().slice(0, 30) || "NONE",
    holidaysText: String(data.holidaysText ?? "").trim().slice(0, 16000),
    pklEnabled: Boolean(data.pklEnabled),
    pklTargetClasses: String(data.pklTargetClasses ?? "").trim().slice(0, 240),
    pklStartDate: String(data.pklStartDate ?? "").trim().slice(0, 10),
    pklEndDate: String(data.pklEndDate ?? "").trim().slice(0, 10),
    pklAllowStudentSelfCheckIn: Boolean(data.pklAllowStudentSelfCheckIn),
    pklShiftsJson: String(data.pklShiftsJson ?? "").trim().slice(0, 16000),
    updatedAt: serverTimestamp()
  };
  if (snap.exists()) await updateDoc(ref, payload);
  else await setDoc(ref, { ...payload, createdAt: serverTimestamp() });
  saveLoginBrandingCache(cleanLoginBanner, payload.schoolName);
}

export async function recordAttendance(ws, user, student, opts) {
  const dateKey = todayKey();
  const timeText = nowTimeText();
  const attCol = collection(dbInstance, "users", ws.ownerId, "attendance");
  const detId = sanitizeDocId("att", `${dateKey}_${student.id}`);
  const detRef = doc(attCol, detId);

  const existingSnap = await getDocs(query(attCol, where("studentId", "==", student.id)));
  const existingToday = existingSnap.docs.find((d) => d.data()?.dateKey === dateKey);
  if (existingToday) {
    const ex = existingToday.data() || {};
    const exStatus = ex.status || "HADIR";
    const exTime = ex.timeText ? ` pukul ${ex.timeText}` : "";
    throw new Error(`${student.name} sudah absen hari ini (${exStatus}${exTime}).`);
  }

  const payload = {
    userId: ws.ownerId,
    studentId: student.id,
    studentName: String(student.name || "").slice(0, 80),
    studentNis: String(student.nis || "").slice(0, 30),
    className: String(student.className || "").slice(0, 40),
    dateKey,
    timeText,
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
  if (opts.pklShiftId && String(opts.pklShiftId).trim()) payload.pklShiftId = String(opts.pklShiftId).trim().slice(0, 40);
  if (opts.pklShiftName && String(opts.pklShiftName).trim()) payload.pklShiftName = String(opts.pklShiftName).trim().slice(0, 60);
  if (opts.attendanceType === "PKL" || opts.attendanceType === "REGULER") payload.attendanceType = opts.attendanceType;

  await runTransaction(dbInstance, async (tx) => {
    const cur = await tx.get(detRef);
    if (cur.exists()) {
      const ex = cur.data() || {};
      const exStatus = ex.status || "HADIR";
      const exTime = ex.timeText ? ` pukul ${ex.timeText}` : "";
      throw new Error(`${student.name} sudah absen hari ini (${exStatus}${exTime}).`);
    }
    tx.set(detRef, payload);
  });

  if (opts.faceVerified && !student.faceEnrolled && ws.canManageSchool) {
    await updateDoc(doc(dbInstance, "users", ws.ownerId, "students", student.id), {
      faceEnrolled: true,
      updatedAt: serverTimestamp()
    });
  }
}

export async function updateAttendanceRecord(ownerId, recordId, fields) {
  const dateKey = String(fields.dateKey || "").trim();
  const timeText = String(fields.timeText || "").trim();
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dateKey)) throw new Error("Format tanggal harus YYYY-MM-DD.");
  if (!/^\d{2}:\d{2}$/.test(timeText)) throw new Error("Format jam harus HH:MM (mis. 07:15).");
  const status = ["HADIR", "TERLAMBAT", "IZIN", "SAKIT", "ALPA"].includes(fields.status) ? fields.status : "HADIR";
  const notes = String(fields.notes || "").trim().slice(0, 200);
  await updateDoc(doc(dbInstance, "users", ownerId, "attendance", recordId), {
    dateKey,
    timeText,
    status,
    notes,
    updatedAt: serverTimestamp()
  });
}

export async function deleteAttendanceRecordsBatch(ownerId, recordIds) {
  const ids = Array.from(new Set((recordIds || []).filter(Boolean)));
  let deleted = 0;
  for (let i = 0; i < ids.length; i += 380) {
    const batch = writeBatch(dbInstance);
    const chunk = ids.slice(i, i + 380);
    chunk.forEach((id) => batch.delete(doc(dbInstance, "users", ownerId, "attendance", id)));
    await batch.commit();
    deleted += chunk.length;
  }
  return deleted;
}

export async function bulkRecordAttendance(ws, user, targetStudents, opts, existingRecords = []) {
  const dateKey = String(opts.dateKey || todayKey()).trim();
  const timeText = String(opts.timeText || nowTimeText()).trim();
  if (!targetStudents || !targetStudents.length) throw new Error("Pilih minimal 1 siswa.");
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dateKey)) throw new Error("Format tanggal harus YYYY-MM-DD.");
  if (!/^\d{2}:\d{2}$/.test(timeText)) throw new Error("Format jam harus HH:MM.");
  const validStatuses = ["HADIR", "TERLAMBAT", "IZIN", "SAKIT", "ALPA"];
  const fallbackStatus = validStatuses.includes(opts.status) ? opts.status : "HADIR";
  const statusMap = opts.statusByStudentId && typeof opts.statusByStudentId === "object" ? opts.statusByStudentId : {};
  const roleLabel = String(TITLE_LABELS[ws.title] || ws.title).slice(0, 40);
  const notes = (String(opts.notes || "").trim() || `Dicatat manual oleh ${roleLabel}`).slice(0, 200);
  const existingMap = new Map();
  (existingRecords || []).forEach((r) => {
    if (r.dateKey === dateKey && r.studentId) existingMap.set(r.studentId, r);
  });

  const uniqueStudents = [];
  const seen = new Set();
  for (const stu of targetStudents) {
    if (!stu?.id || seen.has(stu.id)) continue;
    if (!ws.canManageSchool && ws.assignedClass && !matchesAssignedClass(ws.assignedClass, stu.className)) continue;
    seen.add(stu.id);
    uniqueStudents.push(stu);
  }

  const onlyUnchecked = opts.onlyUnchecked !== false;
  const canUpdateOthers = Boolean(ws.canManageSchool || ws.title === "WALAS");

  let saved = 0;
  for (let i = 0; i < uniqueStudents.length; i += 350) {
    const batch = writeBatch(dbInstance);
    let chunkWrites = 0;
    const chunk = uniqueStudents.slice(i, i + 350);
    chunk.forEach((student) => {
      const chosenRaw = statusMap[student.id];
      const status = validStatuses.includes(chosenRaw) ? chosenRaw : fallbackStatus;
      const existing = existingMap.get(student.id);
      if (existing?.id) {
        if (onlyUnchecked) return;
        if (!canUpdateOthers && existing.recordedByUid && existing.recordedByUid !== user.uid) return;
        batch.update(doc(dbInstance, "users", ws.ownerId, "attendance", existing.id), {
          studentName: String(student.name || "").slice(0, 80),
          studentNis: String(student.nis || "").slice(0, 30),
          className: String(student.className || "").slice(0, 40),
          dateKey,
          timeText,
          status,
          method: "MANUAL",
          notes,
          recordedByUid: user.uid,
          recordedByName: String(ws.officerName || "Petugas").slice(0, 80),
          recordedByRole: roleLabel,
          updatedAt: serverTimestamp()
        });
        chunkWrites++;
        saved++;
      } else {
        const id = sanitizeDocId("att", `${dateKey}_${student.id}`);
        batch.set(doc(dbInstance, "users", ws.ownerId, "attendance", id), {
          userId: ws.ownerId,
          studentId: student.id,
          studentName: String(student.name || "").slice(0, 80),
          studentNis: String(student.nis || "").slice(0, 30),
          className: String(student.className || "").slice(0, 40),
          dateKey,
          timeText,
          status,
          method: "MANUAL",
          locationVerified: false,
          faceVerified: false,
          qrVerified: false,
          notes,
          recordedByUid: user.uid,
          recordedByName: String(ws.officerName || "Petugas").slice(0, 80),
          recordedByRole: roleLabel,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        });
        chunkWrites++;
        saved++;
      }
    });
    if (chunkWrites > 0) {
      await batch.commit();
    }
  }
  return saved;
}

export async function bulkAssignExamRoom(ownerId, targetStudents, room) {
  const cleanRoom = String(room || "").trim().slice(0, 40);
  const unique = Array.from(new Map((targetStudents || []).filter((s) => s?.id).map((s) => [s.id, s])).values());
  if (!unique.length) throw new Error("Tidak ada siswa yang dipilih.");
  let updated = 0;
  for (let i = 0; i < unique.length; i += 350) {
    const batch = writeBatch(dbInstance);
    const chunk = unique.slice(i, i + 350);
    chunk.forEach((stu) => {
      batch.update(doc(dbInstance, "users", ownerId, "students", stu.id), {
        examRoom: cleanRoom,
        updatedAt: serverTimestamp()
      });
    });
    await batch.commit();
    updated += chunk.length;
  }
  return updated;
}

export async function bulkAssignExamRoomMap(ownerId, assignments) {
  const entries = Object.entries(assignments || {})
    .map(([id, room]) => [String(id || "").trim(), String(room || "").trim().slice(0, 40)])
    .filter(([id, room]) => id && room);
  if (!entries.length) throw new Error("Tidak ada siswa untuk dibagi ruang.");
  let updated = 0;
  for (let i = 0; i < entries.length; i += 350) {
    const batch = writeBatch(dbInstance);
    const chunk = entries.slice(i, i + 350);
    chunk.forEach(([id, room]) => {
      batch.update(doc(dbInstance, "users", ownerId, "students", id), {
        examRoom: room,
        updatedAt: serverTimestamp()
      });
    });
    await batch.commit();
    updated += chunk.length;
  }
  return updated;
}

export async function upsertStudent(ownerId, existing, input, inviteCtx = null) {
  const nis = String(input.nis || "").trim().slice(0, 30);
  const nisn = String(input.nisn || "").trim().slice(0, 30);
  const name = String(input.name || "").trim().slice(0, 80);
  const className = String(input.className || "").trim().slice(0, 40);
  const qrCode = effectiveQr(input.qrCode || "", nis).slice(0, 80);
  const sid = existing ? existing.id : sanitizeDocId("stu", nis);
  const isAlreadyLinked = Boolean(existing?.linkedUid);
  const rawLinkedEmail = String(input.linkedEmail ?? "").trim().toLowerCase().slice(0, 100);
  const validNewEmail = rawLinkedEmail.includes("@") && rawLinkedEmail.length >= 5 ? rawLinkedEmail : "";
  const myEmailLower = String(authInstance?.currentUser?.email || "").trim().toLowerCase();
  if (!isAlreadyLinked && validNewEmail && myEmailLower && validNewEmail === myEmailLower) {
    throw new Error("Jangan gunakan email Admin sendiri untuk akun siswa.");
  }
  const prevEmail = String(existing?.linkedEmail || "").trim().toLowerCase();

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
  if (!isAlreadyLinked && "linkedEmail" in input) {
    stuData.linkedEmail = validNewEmail;
  }
  if ("photoUrl" in input) {
    const cleanPhoto = String(input.photoUrl || "").trim();
    if (!isValidLogoValue(cleanPhoto)) {
      throw new Error("Foto profil siswa harus berupa gambar PNG/JPG/WebP (< 110 KB) atau URL https:// yang valid.");
    }
    stuData.photoUrl = cleanPhoto;
  }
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

  if (!isAlreadyLinked && "linkedEmail" in input) {
    if (prevEmail && prevEmail !== validNewEmail) {
      await deleteEmailInvite(prevEmail);
    }
    if (validNewEmail) {
      await upsertEmailInvite(ownerId, {
        schoolCode: inviteCtx?.schoolCode,
        schoolName: inviteCtx?.schoolName,
        email: validNewEmail,
        role: "STUDENT",
        title: "SISWA",
        displayName: name,
        studentId: sid,
        studentNis: nis,
        assignedClass: className,
        active: true
      });
    }
  }
}

export async function importStudentsBatch(ownerId, rows, existingStudents, inviteCtx = null) {
  const existingById = new Map(existingStudents.map((s) => [s.id, s]));
  const existingIds = new Set(existingStudents.map((s) => s.id));
  const regSnap = await getDocs(collection(dbInstance, "users", ownerId, "studentRegistry"));
  const existingRegIds = new Set(regSnap.docs.map((d) => d.id));
  const pendingInvites = [];

  for (let i = 0; i < rows.length; i += 170) {
    const batch = writeBatch(dbInstance);
    for (const r of rows.slice(i, i + 170)) {
      const sid = sanitizeDocId("stu", r.nipd);
      const stuRef = doc(dbInstance, "users", ownerId, "students", sid);
      const existingStu = existingById.get(sid);
      const cleanEmail = String(r.email || "").trim().toLowerCase().slice(0, 100);
      const validEmail = cleanEmail.includes("@") && cleanEmail.length >= 5 ? cleanEmail : "";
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
      if (validEmail && !existingStu?.linkedUid) {
        stuData.linkedEmail = validEmail;
        pendingInvites.push({
          email: validEmail,
          name: r.name,
          studentId: sid,
          studentNis: r.nipd,
          className: r.className
        });
      }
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

  for (const inv of pendingInvites) {
    await upsertEmailInvite(ownerId, {
      schoolCode: inviteCtx?.schoolCode,
      schoolName: inviteCtx?.schoolName,
      email: inv.email,
      role: "STUDENT",
      title: "SISWA",
      displayName: inv.name,
      studentId: inv.studentId,
      studentNis: inv.studentNis,
      assignedClass: inv.className,
      active: true
    });
  }
}

export async function bulkPrelinkStudentEmails(ws, rows, students, schoolName) {
  const byNipd = new Map(
    students.map((s) => [String(s.nis || "").trim().toLowerCase(), s])
  );
  let linkedCount = 0;
  let skippedCount = 0;
  for (const r of rows) {
    const stu = byNipd.get(String(r.nipd || "").trim().toLowerCase());
    const email = String(r.email || "").trim().toLowerCase().slice(0, 100);
    if (!stu || !email.includes("@") || stu.linkedUid) {
      skippedCount++;
      continue;
    }
    const prevEmail = String(stu.linkedEmail || "").trim().toLowerCase();
    if (prevEmail && prevEmail !== email) await deleteEmailInvite(prevEmail);
    await updateDoc(doc(dbInstance, "users", ws.ownerId, "students", stu.id), {
      linkedEmail: email,
      updatedAt: serverTimestamp()
    });
    await upsertEmailInvite(ws.ownerId, {
      schoolCode: ws.schoolCode,
      schoolName,
      email,
      role: "STUDENT",
      title: "SISWA",
      displayName: stu.name,
      studentId: stu.id,
      studentNis: stu.nis,
      assignedClass: stu.className,
      active: true
    });
    linkedCount++;
  }
  return { linkedCount, skippedCount };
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
  if (student.linkedEmail) {
    await deleteEmailInvite(student.linkedEmail);
  }
}

export async function setStudentAccountEmail(ws, student, rawEmail, schoolName) {
  const cleanEmail = String(rawEmail || "").trim().toLowerCase().slice(0, 100);
  if (!cleanEmail) {
    await resetStudentAccountLink(ws.ownerId, student);
    return "";
  }
  if (!cleanEmail.includes("@") || cleanEmail.length < 5) {
    throw new Error("Masukkan alamat email Google yang valid.");
  }
  const myEmailLower = String(authInstance?.currentUser?.email || "").trim().toLowerCase();
  if (myEmailLower && cleanEmail === myEmailLower) {
    throw new Error("Jangan gunakan email Admin sendiri untuk akun siswa.");
  }
  const prevEmail = String(student.linkedEmail || "").trim().toLowerCase();
  const oldUid = String(student.linkedUid || "").trim();
  const emailChanged = prevEmail !== cleanEmail;

  if (emailChanged && oldUid) {
    try { await deleteDoc(doc(dbInstance, "users", ws.ownerId, "studentMembers", oldUid)); } catch {}
  }
  if (emailChanged && prevEmail) {
    await deleteEmailInvite(prevEmail);
  }

  const updates = {
    linkedEmail: cleanEmail,
    updatedAt: serverTimestamp()
  };
  if (emailChanged || !oldUid) {
    updates.linkedUid = "";
  }
  await updateDoc(doc(dbInstance, "users", ws.ownerId, "students", student.id), updates);

  await upsertEmailInvite(ws.ownerId, {
    schoolCode: ws.schoolCode,
    schoolName,
    email: cleanEmail,
    role: "STUDENT",
    title: "SISWA",
    displayName: student.name,
    studentId: student.id,
    studentNis: student.nis,
    assignedClass: student.className,
    active: true
  });
  return cleanEmail;
}

export async function syncStudentEmailInvites(ws, students, schoolName) {
  const myEmailLower = String(authInstance?.currentUser?.email || "").trim().toLowerCase();
  let synced = 0;
  let skipped = 0;
  for (const stu of students || []) {
    const cleanEmail = String(stu.linkedEmail || "").trim().toLowerCase().slice(0, 100);
    if (!cleanEmail.includes("@") || cleanEmail.length < 5) continue;
    if (myEmailLower && cleanEmail === myEmailLower) {
      skipped++;
      continue;
    }
    await upsertEmailInvite(ws.ownerId, {
      schoolCode: ws.schoolCode,
      schoolName,
      email: cleanEmail,
      role: "STUDENT",
      title: "SISWA",
      displayName: stu.name,
      studentId: stu.id,
      studentNis: stu.nis,
      assignedClass: stu.className,
      active: true
    });
    synced++;
  }
  return { synced, skipped };
}

async function syncTeacherOfficerInvite(ownerId, teacher, inviteCtx = null) {
  const email = String(teacher?.email || "").trim().toLowerCase().slice(0, 100);
  if (!email.includes("@") || email.length < 5) return false;
  const myEmail = String(authInstance?.currentUser?.email || "").trim().toLowerCase();
  if (myEmail && email === myEmail) return false;

  const role = String(teacher?.role || "GURU").toUpperCase();
  const title = role === "ADMIN" ? "ADMIN" : "WALAS";
  const assignedClass =
    title !== "ADMIN" ? normalizeClassList(teacher?.homeroomClass || "") : "";
  const name = String(teacher?.name || "Guru").trim().slice(0, 80);
  const oid = sanitizeDocId("off", email);
  const ref = doc(dbInstance, "users", ownerId, "officers", oid);
  const snap = await getDoc(ref);

  const data = {
    userId: ownerId,
    name: name.length >= 2 ? name : "Guru",
    email,
    title,
    active: true,
    updatedAt: serverTimestamp()
  };

  if (snap.exists()) {
    const updatePayload = { ...data };
    if (assignedClass) {
      updatePayload.assignedClass = assignedClass;
    } else if ("assignedClass" in (snap.data() || {})) {
      updatePayload.assignedClass = deleteField();
    }
    await updateDoc(ref, updatePayload);
  } else {
    if (assignedClass) data.assignedClass = assignedClass;
    await setDoc(ref, { ...data, createdAt: serverTimestamp() });
  }

  await upsertEmailInvite(ownerId, {
    schoolCode: inviteCtx?.schoolCode,
    schoolName: inviteCtx?.schoolName,
    email,
    role: "OFFICER",
    title,
    displayName: data.name,
    officerId: oid,
    assignedClass: assignedClass || undefined,
    active: true
  });
  return true;
}

export async function syncTeacherEmailInvites(ws, teachers, schoolName) {
  let synced = 0;
  let skipped = 0;
  for (const t of teachers || []) {
    try {
      const ok = await syncTeacherOfficerInvite(ws.ownerId, t, {
        schoolCode: ws.schoolCode,
        schoolName
      });
      if (ok) synced++;
      else skipped++;
    } catch (err) {
      console.warn("syncTeacherEmailInvites err", t?.email, err);
      skipped++;
    }
  }
  return { synced, skipped };
}

export async function upsertTeacher(ownerId, existing, input, inviteCtx = null) {
  const nip = String(input.nip || "").trim().slice(0, 40);
  const name = String(input.name || "").trim().slice(0, 80);
  if (!nip) throw new Error("NIP / NUPTK wajib diisi.");
  if (name.length < 2) throw new Error("Nama guru minimal 2 karakter.");

  const data = {
    userId: ownerId,
    nip,
    name,
    role: input.role || "GURU",
    homeroomClass: normalizeClassList(input.homeroomClass || ""),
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

  if (data.email.includes("@")) {
    await syncTeacherOfficerInvite(ownerId, data, inviteCtx);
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

export async function importTeachersBatch(ownerId, rows, existingTeachers, inviteCtx = null) {
  const col = collection(dbInstance, "users", ownerId, "teachers");
  const existingByNipName = new Map(
    existingTeachers.map((t) => [
      `${String(t.nip || "").trim().toLowerCase()}||${String(t.name || "").trim().toLowerCase()}`,
      t.id
    ])
  );
  const toSync = [];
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
        homeroomClass: normalizeClassList(r.homeroomClass || ""),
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
      if (data.email.includes("@")) toSync.push(data);
    }
    await batch.commit();
  }
  for (const t of toSync) {
    try {
      await syncTeacherOfficerInvite(ownerId, t, inviteCtx);
    } catch (err) {
      console.warn("importTeachersBatch invite sync err", t?.email, err);
    }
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

export async function saveOfficer(ownerId, input, inviteCtx = null) {
  const email = String(input.email || "").trim().toLowerCase();
  const oid = sanitizeDocId("off", email);
  const ref = doc(dbInstance, "users", ownerId, "officers", oid);
  const snap = await getDoc(ref);
  const name = String(input.name || "").trim().slice(0, 80);
  const assignedClass = input.title !== "ADMIN" && input.assignedClass ? normalizeClassList(input.assignedClass) : "";
  const data = {
    userId: ownerId,
    name,
    email,
    title: input.title,
    active: true,
    updatedAt: serverTimestamp()
  };
  if (assignedClass) data.assignedClass = assignedClass;
  if (input.studentId) data.studentId = input.studentId;
  if (snap.exists()) await updateDoc(ref, data);
  else await setDoc(ref, { ...data, createdAt: serverTimestamp() });

  await upsertEmailInvite(ownerId, {
    schoolCode: inviteCtx?.schoolCode,
    schoolName: inviteCtx?.schoolName,
    email,
    role: "OFFICER",
    title: input.title,
    displayName: name,
    officerId: oid,
    assignedClass: assignedClass || undefined,
    active: true
  });
}

export async function bulkSaveOfficers(ws, rows, schoolName) {
  let savedCount = 0;
  for (const r of rows) {
    const email = String(r.email || "").trim().toLowerCase();
    const name = String(r.name || "").trim();
    if (!email.includes("@") || name.length < 2) continue;
    await saveOfficer(
      ws.ownerId,
      { name, email, title: r.title || "WALAS", assignedClass: r.assignedClass || "" },
      { schoolCode: ws.schoolCode, schoolName }
    );
    savedCount++;
  }
  return savedCount;
}

export async function toggleOfficerActive(ownerId, officer, inviteCtx = null) {
  const nextActive = !officer.active;
  await updateDoc(doc(dbInstance, "users", ownerId, "officers", officer.id), {
    active: nextActive,
    updatedAt: serverTimestamp()
  });
  if (officer.email) {
    await upsertEmailInvite(ownerId, {
      schoolCode: inviteCtx?.schoolCode,
      schoolName: inviteCtx?.schoolName,
      email: officer.email,
      role: "OFFICER",
      title: officer.title,
      displayName: officer.name,
      officerId: officer.id,
      assignedClass: officer.assignedClass || undefined,
      active: nextActive
    });
  }
}

export async function deleteOfficer(ownerId, officer) {
  await deleteDoc(doc(dbInstance, "users", ownerId, "officers", officer.id));
  if (officer.email) {
    await deleteEmailInvite(officer.email);
  }
}

export async function deleteEntity(ownerId, subcollection, id) {
  await deleteDoc(doc(dbInstance, "users", ownerId, subcollection, id));
}

export async function autoJoinByEmail(user, forceManual = false) {
  const emailLower = String(user?.email || "").trim().toLowerCase();
  if (!user?.uid || !emailLower.includes("@")) return null;
  if (!forceManual && isAutoJoinDismissed(user.uid)) return null;
  if (!forceManual && (await hasOwnSchoolData(user.uid))) return null;

  const invId = await emailInviteId(emailLower);
  if (!invId) return null;

  let invSnap;
  try {
    invSnap = await getDoc(doc(dbInstance, "emailInvites", invId));
  } catch {
    return null;
  }
  if (!invSnap.exists()) return null;
  const inv = invSnap.data();
  if (!inv || inv.active !== true || !inv.ownerId) return null;
  if (inv.ownerId === user.uid) return null;

  const profRef = doc(dbInstance, "users", user.uid, "profile", "workspace");
  const profSnap = await getDoc(profRef);
  const schoolCode = normalizedSchoolCode(inv.schoolCode);

  if (inv.role === "OFFICER") {
    const officerId = inv.officerId || sanitizeDocId("off", emailLower);
    let effTitle = inv.title || "WALAS";
    let effClass = inv.assignedClass ? normalizeClassList(inv.assignedClass) : "";
    let effName = (inv.displayName || user.displayName || "Petugas").slice(0, 80);
    try {
      const offSnap = await getDoc(doc(dbInstance, "users", inv.ownerId, "officers", officerId));
      if (!offSnap.exists() || offSnap.data()?.active !== true) {
        return null;
      }
      const offData = offSnap.data();
      effTitle = offData.title || effTitle;
      effClass = offData.assignedClass ? normalizeClassList(offData.assignedClass) : "";
      effName = String(offData.name || effName).trim().slice(0, 80);
    } catch (err) {
      console.warn("autoJoin officer lookup err", err);
    }

    const memberRef = doc(dbInstance, "users", inv.ownerId, "members", user.uid);
    const existingMember = await getDoc(memberRef);
    const existingData = existingMember.exists() ? existingMember.data() : null;
    if (existingData && existingData.active === false) {
      throw new Error("Akun petugas/guru ini sedang dinonaktifkan oleh Admin.");
    }

    const existingClass = existingData?.assignedClass ? String(existingData.assignedClass).trim() : "";
    const needsMemberRecreate =
      !existingMember.exists() ||
      existingData.officerId !== officerId ||
      existingData.title !== effTitle ||
      existingClass !== effClass;

    if (existingMember.exists() && needsMemberRecreate) {
      await deleteDoc(memberRef);
    }

    const memberPayload = {
      ownerId: inv.ownerId,
      memberUid: user.uid,
      officerId,
      email: emailLower,
      name: effName,
      title: effTitle,
      active: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    };
    if (effClass) memberPayload.assignedClass = effClass;

    const profData = {
      userId: user.uid,
      activeOwnerId: inv.ownerId,
      schoolCode,
      officerId,
      officerName: effName,
      title: effTitle,
      updatedAt: serverTimestamp()
    };
    if (effClass) {
      profData.assignedClass = effClass;
    } else if (profSnap.exists() && "assignedClass" in (profSnap.data() || {})) {
      profData.assignedClass = deleteField();
    }

    const batch = writeBatch(dbInstance);
    if (needsMemberRecreate) {
      batch.set(memberRef, memberPayload);
    }
    if (profSnap.exists()) batch.update(profRef, profData);
    else batch.set(profRef, { ...profData, createdAt: serverTimestamp() });
    await batch.commit();
    setAutoJoinDismissed(user.uid, false);
    return {
      role: "OFFICER",
      title: effTitle,
      name: effName,
      ownerId: inv.ownerId,
      officerId,
      schoolCode,
      schoolName: inv.schoolName || "Sekolah"
    };
  }

  if (inv.role === "STUDENT" && inv.studentId) {
    const stuName = (inv.displayName || user.displayName || "Siswa").slice(0, 80);
    const stuNis = String(inv.studentNis || "0").slice(0, 30);
    const stuClass = String(inv.assignedClass || "-").slice(0, 40);
    const memberRef = doc(dbInstance, "users", inv.ownerId, "studentMembers", user.uid);
    const existingMember = await getDoc(memberRef);
    const profData = {
      userId: user.uid,
      activeOwnerId: inv.ownerId,
      schoolCode,
      officerId: `student_${user.uid}`.slice(0, 100),
      officerName: stuName,
      title: "SISWA",
      assignedClass: stuClass,
      studentId: inv.studentId,
      studentNis: stuNis,
      updatedAt: serverTimestamp()
    };

    const existingData = existingMember.exists() ? existingMember.data() : null;
    if (existingData && existingData.active === false) {
      throw new Error("Akun siswa ini sedang dinonaktifkan oleh Admin.");
    }

    const needsMemberRecreate = !existingMember.exists() || existingData.studentId !== inv.studentId;
    if (existingMember.exists() && existingData.studentId !== inv.studentId) {
      await deleteDoc(memberRef);
    }

    const batch = writeBatch(dbInstance);
    if (needsMemberRecreate) {
      batch.set(memberRef, {
        ownerId: inv.ownerId,
        memberUid: user.uid,
        regKey: invId,
        studentId: inv.studentId,
        nis: stuNis,
        name: stuName,
        className: stuClass,
        email: emailLower,
        active: true,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      batch.update(doc(dbInstance, "users", inv.ownerId, "students", inv.studentId), {
        linkedUid: user.uid,
        linkedEmail: emailLower,
        updatedAt: serverTimestamp()
      });
    }
    if (profSnap.exists()) batch.update(profRef, profData);
    else batch.set(profRef, { ...profData, createdAt: serverTimestamp() });
    await batch.commit();
    setAutoJoinDismissed(user.uid, false);
    return {
      role: "STUDENT",
      title: "SISWA",
      name: stuName,
      ownerId: inv.ownerId,
      studentId: inv.studentId,
      schoolCode,
      schoolName: inv.schoolName || "Sekolah"
    };
  }

  return null;
}

export async function fetchStudentWorkspaceData(ownerId, studentId) {
  let settings = null;
  let settingsError = null;
  try {
    const sSnap = await getDoc(doc(dbInstance, "users", ownerId, "settings", "school"));
    if (sSnap.exists()) settings = { ...DEFAULT_SETTINGS, ...sSnap.data() };
  } catch (err) {
    console.warn("fetchStudent settings err", err);
    settingsError = err;
  }

  if (!studentId) {
    return {
      student: null,
      status: "missing",
      error: "ID siswa belum tertaut pada akun ini.",
      settings,
      settingsError
    };
  }

  try {
    const stuSnap = await getDoc(doc(dbInstance, "users", ownerId, "students", studentId));
    if (stuSnap.exists()) {
      return {
        student: { id: stuSnap.id, ...stuSnap.data() },
        status: "ready",
        error: "",
        settings,
        settingsError
      };
    }
    return {
      student: null,
      status: "missing",
      error: "Data siswa tidak ditemukan di sekolah ini. Hubungi Admin untuk memeriksa data siswa.",
      settings,
      settingsError
    };
  } catch (err) {
    console.warn("fetchStudent err", err);
    const code = err?.code || "";
    const msg =
      code === "permission-denied"
        ? "Akses profil siswa ditolak oleh aturan database. Minta Admin klik Sinkron Akun Email lalu muat ulang."
        : err?.message || "Gagal memuat profil siswa.";
    return {
      student: null,
      status: "error",
      error: code && code !== "permission-denied" ? `${msg} (${code})` : msg,
      settings,
      settingsError
    };
  }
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
  const payload = {
    name: fields.name.trim().slice(0, 80),
    phone: fields.phone.trim().slice(0, 30),
    parentPhone: fields.parentPhone.trim().slice(0, 30),
    address: fields.address.trim().slice(0, 200),
    bio: fields.bio.trim().slice(0, 200),
    updatedAt: serverTimestamp()
  };
  if ("photoUrl" in fields) {
    const cleanPhoto = String(fields.photoUrl || "").trim();
    if (!isValidLogoValue(cleanPhoto)) {
      throw new Error("Foto profil siswa harus berupa gambar PNG/JPG/WebP (< 110 KB) atau URL https:// yang valid.");
    }
    payload.photoUrl = cleanPhoto;
  }
  await updateDoc(doc(dbInstance, "users", ws.ownerId, "students", ws.studentId), payload);
}

export async function leaveSchool(user, ws) {
  await markPresenceOffline(ws, user);
  if (!ws.isOwner) {
    const col = ws.isStudentPortal ? "studentMembers" : "members";
    try { await deleteDoc(doc(dbInstance, "users", ws.ownerId, col, user.uid)); } catch {}
  }
  await deleteDoc(doc(dbInstance, "users", user.uid, "profile", "workspace"));
}

export async function upsertPresenceLogin(ws, user, photoUrl = null) {
  if (!dbInstance || !ws?.ownerId || !user?.uid) return;
  const cleanName = (String(ws.officerName || user.displayName || (user.email || "").split("@")[0] || "Pengguna").trim() || "Pengguna").slice(0, 80);
  const cleanEmail = String(user.email || "").trim().toLowerCase().slice(0, 100);
  const cleanClass = normalizeClassList(ws.assignedClass);
  const safePhoto = photoUrl != null ? safeLogoSrc(String(photoUrl).trim()) : "";
  const payload = {
    ownerId: ws.ownerId,
    uid: user.uid,
    displayName: cleanName,
    title: ws.title || "ADMIN",
    platform: "WEB",
    online: true,
    lastLoginAt: serverTimestamp(),
    lastSeenAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  if (cleanEmail) payload.email = cleanEmail;
  if (cleanClass) payload.assignedClass = cleanClass;
  if (safePhoto) payload.photoUrl = safePhoto;
  try {
    await setDoc(doc(dbInstance, "users", ws.ownerId, "presence", user.uid), payload);
  } catch (err) {
    console.warn("upsertPresenceLogin err", err);
  }
}

export async function heartbeatPresence(ws, user, photoUrl = null) {
  if (!dbInstance || !ws?.ownerId || !user?.uid) return;
  const cleanName = (String(ws.officerName || user.displayName || (user.email || "").split("@")[0] || "Pengguna").trim() || "Pengguna").slice(0, 80);
  const cleanEmail = String(user.email || "").trim().toLowerCase().slice(0, 100);
  const cleanClass = normalizeClassList(ws.assignedClass);
  const updateData = {
    displayName: cleanName,
    title: ws.title || "ADMIN",
    platform: "WEB",
    online: true,
    lastSeenAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  if (cleanEmail) updateData.email = cleanEmail;
  if (cleanClass) updateData.assignedClass = cleanClass;
  if (photoUrl != null) {
    updateData.photoUrl = safeLogoSrc(String(photoUrl).trim());
  }
  try {
    await updateDoc(doc(dbInstance, "users", ws.ownerId, "presence", user.uid), updateData);
  } catch {
    await upsertPresenceLogin(ws, user, photoUrl);
  }
}

export async function markPresenceOffline(ws, user) {
  if (!dbInstance || !ws?.ownerId || !user?.uid) return;
  try {
    await updateDoc(doc(dbInstance, "users", ws.ownerId, "presence", user.uid), {
      online: false,
      lastSeenAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  } catch {}
}

export async function sendSchoolMessage(ws, user, input) {
  if (!dbInstance || !ws?.ownerId || !user?.uid) {
    throw new Error("Sesi pengguna belum siap.");
  }
  const replyToMessageId = String(input.replyToMessageId || "").trim().slice(0, 128);
  const isReply = Boolean(replyToMessageId);
  if (!ws.canManageSchool && !isReply) {
    throw new Error("Hanya Admin sekolah yang dapat mengirim pesan baru.");
  }
  const title = String(input.title || "").trim().slice(0, 100);
  const body = String(input.body || "").trim().slice(0, 1500);
  if (!title) throw new Error("Judul pesan wajib diisi.");
  if (!body) throw new Error("Isi pesan tidak boleh kosong.");
  const recipientUid = String(input.recipientUid || "ALL").trim().slice(0, 128) || "ALL";
  const isBroadcast = recipientUid === "ALL";
  if (!ws.canManageSchool && (isBroadcast || recipientUid === user.uid)) {
    throw new Error("Balasan hanya dapat dikirim ke pengirim pesan.");
  }
  const recipientName = (isBroadcast ? "Semua Pengguna" : String(input.recipientName || "Pengguna").trim()).slice(0, 80);
  const priority = input.priority === "PENTING" ? "PENTING" : "NORMAL";
  const fallbackRole = ws.isStudentPortal ? "Siswa" : (TITLE_LABELS[ws.title] || "Pengguna");
  const senderName = (String(input.senderName || ws.officerName || user.displayName || (user.email || "").split("@")[0] || "Pengguna").trim() || "Pengguna").slice(0, 80);
  const senderRole = String(input.senderRole || fallbackRole).trim().slice(0, 40) || "Pengguna";

  const payload = {
    ownerId: ws.ownerId,
    senderUid: user.uid,
    senderName,
    senderRole,
    recipientUid,
    recipientName,
    title,
    body,
    priority,
    allowReply: input.allowReply !== false,
    readByUids: [],
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  const senderClass = normalizeClassList(input.senderClass || "").slice(0, 240);
  const recTitle = isBroadcast ? "ALL" : String(input.recipientTitle || "").trim().slice(0, 40);
  const recClass = isBroadcast ? "" : normalizeClassList(input.recipientClass || "").slice(0, 240);
  const replyToTitle = String(input.replyToTitle || "").trim().slice(0, 100);
  if (senderClass) payload.senderClass = senderClass;
  if (recTitle) payload.recipientTitle = recTitle;
  if (recClass) payload.recipientClass = recClass;
  if (replyToMessageId) payload.replyToMessageId = replyToMessageId;
  if (replyToTitle) payload.replyToTitle = replyToTitle;

  const ref = doc(collection(dbInstance, "users", ws.ownerId, "messages"));
  await setDoc(ref, payload);
  return ref.id;
}

export async function replyToSchoolMessage(ws, user, parent, input, ownStudent = null) {
  if (!parent?.id || !parent?.senderUid) {
    throw new Error("Pesan asal tidak valid untuk dibalas.");
  }
  if (parent.senderUid === user?.uid) {
    throw new Error("Tidak dapat membalas pesan sendiri.");
  }
  if (parent.allowReply === false) {
    throw new Error("Pesan ini bersifat pemberitahuan dan tidak dapat dibalas.");
  }
  const rawTitle = String(parent.title || "Pesan").trim() || "Pesan";
  const replyTitle = (/^re:/i.test(rawTitle) ? rawTitle : `Re: ${rawTitle}`).slice(0, 100);
  const isStudent = Boolean(ws?.isStudentPortal || ws?.role === "STUDENT");
  const senderName = isStudent
    ? (ownStudent?.name || user?.displayName || "Siswa")
    : (ws?.officerName || user?.displayName || "Pengguna");
  const senderRole = isStudent ? "Siswa" : (TITLE_LABELS[ws?.title] || "Pengguna");
  const senderClass = isStudent ? (ownStudent?.className || "") : (ws?.assignedClass || "");

  const id = await sendSchoolMessage(ws, user, {
    senderName,
    senderRole,
    senderClass,
    recipientUid: parent.senderUid,
    recipientName: parent.senderName || "Pengguna",
    recipientTitle: parent.senderRole || "",
    recipientClass: parent.senderClass || "",
    replyToMessageId: parent.id,
    replyToTitle: rawTitle.slice(0, 100),
    title: replyTitle,
    body: input.body,
    priority: input.priority || "NORMAL",
    allowReply: true
  });
  if (!(Array.isArray(parent.readByUids) && parent.readByUids.includes(user.uid))) {
    await markMessageRead(ws, user, parent.id);
  }
  return id;
}

export async function markMessageRead(ws, user, messageId) {
  if (!dbInstance || !ws?.ownerId || !user?.uid || !messageId) return;
  try {
    await updateDoc(doc(dbInstance, "users", ws.ownerId, "messages", messageId), {
      readByUids: arrayUnion(user.uid),
      updatedAt: serverTimestamp()
    });
  } catch (err) {
    console.warn("markMessageRead err", err);
  }
}

export async function markAllMessagesRead(ws, user, messages = []) {
  if (!dbInstance || !ws?.ownerId || !user?.uid) return 0;
  const unread = messages.filter(
    (m) =>
      m?.id &&
      m.senderUid !== user.uid &&
      (m.recipientUid === "ALL" || m.recipientUid === user.uid) &&
      !(Array.isArray(m.readByUids) && m.readByUids.includes(user.uid))
  );
  if (!unread.length) return 0;
  let updated = 0;
  for (let i = 0; i < unread.length; i += 350) {
    const batch = writeBatch(dbInstance);
    const chunk = unread.slice(i, i + 350);
    chunk.forEach((m) => {
      batch.update(doc(dbInstance, "users", ws.ownerId, "messages", m.id), {
        readByUids: arrayUnion(user.uid),
        updatedAt: serverTimestamp()
      });
    });
    await batch.commit();
    updated += chunk.length;
  }
  return updated;
}

export async function deleteSchoolMessage(ws, messageId) {
  if (!dbInstance || !ws?.ownerId || !messageId) return;
  await deleteDoc(doc(dbInstance, "users", ws.ownerId, "messages", messageId));
}

async function commitWebBatchedOps(ops) {
  for (let i = 0; i < ops.length; i += 300) {
    const batch = writeBatch(dbInstance);
    ops.slice(i, i + 300).forEach((op) => {
      if (op.isUpdate) batch.update(op.ref, op.data);
      else batch.set(op.ref, op.data);
    });
    await batch.commit();
  }
}

function stripUndefined(obj) {
  const out = {};
  Object.keys(obj).forEach((k) => {
    if (obj[k] !== undefined && obj[k] !== null) out[k] = obj[k];
  });
  return out;
}

export async function restoreSchoolBackup(ownerId, backup, { includeSettings = true, includeAttendance = true } = {}) {
  if (!dbInstance || !ownerId) throw new Error("Sekolah tidak valid.");
  const idRe = /^[a-zA-Z0-9_\-]{1,128}$/;
  let skippedCount = 0;
  let settingsUpdated = false;

  if (includeSettings && backup.settings) {
    await saveSchoolSettings(ownerId, backup.settings);
    settingsUpdated = true;
  }

  // 1. Students & studentRegistry (commit before attendance)
  const stuSnap = await getDocs(collection(dbInstance, "users", ownerId, "students"));
  const existingStudentIds = new Set();
  const studentIdByNis = new Map();
  const studentClassById = new Map();
  stuSnap.docs.forEach((d) => {
    const data = d.data() || {};
    existingStudentIds.add(d.id);
    if (data.nis) studentIdByNis.set(String(data.nis).trim().toLowerCase(), d.id);
    if (data.className) studentClassById.set(d.id, String(data.className).trim());
  });
  const regSnap = await getDocs(collection(dbInstance, "users", ownerId, "studentRegistry"));
  const existingRegIds = new Set(regSnap.docs.map((d) => d.id));

  const studentOps = [];
  const regOps = [];
  const studentIdRemap = new Map();
  let studentsCount = 0;

  for (const s of backup.students || []) {
    const nis = String(s.nis || "").trim().slice(0, 30);
    const name = String(s.name || "").trim().slice(0, 80);
    const cls = String(s.className || "").trim().slice(0, 40);
    if (!nis || name.length < 2 || !cls) { skippedCount++; continue; }
    const validId = idRe.test(String(s.id || "").trim()) ? String(s.id).trim() : null;
    const targetId =
      (validId && existingStudentIds.has(validId) ? validId : null) ||
      studentIdByNis.get(nis.toLowerCase()) ||
      validId ||
      sanitizeDocId("stu", nis);
    if (validId) studentIdRemap.set(validId, targetId);
    studentIdByNis.set(nis.toLowerCase(), targetId);
    studentClassById.set(targetId, cls);

    const isUpdate = existingStudentIds.has(targetId);
    const ref = doc(dbInstance, "users", ownerId, "students", targetId);
    const fields = stripUndefined({
      nis,
      nisn: s.nisn ? String(s.nisn).trim().slice(0, 30) : undefined,
      name,
      className: cls,
      qrCode: effectiveQr(s.qrCode, nis).slice(0, 80),
      faceEnrolled: Boolean(s.faceEnrolled),
      linkedEmail: s.linkedEmail ? String(s.linkedEmail).trim().toLowerCase().slice(0, 100) : undefined,
      phone: s.phone ? String(s.phone).trim().slice(0, 30) : undefined,
      parentPhone: s.parentPhone ? String(s.parentPhone).trim().slice(0, 30) : undefined,
      address: s.address ? String(s.address).trim().slice(0, 200) : undefined,
      bio: s.bio ? String(s.bio).trim().slice(0, 200) : undefined,
      examRoom: s.examRoom ? String(s.examRoom).trim().slice(0, 40) : undefined,
      examNumber: s.examNumber ? String(s.examNumber).trim().slice(0, 40) : undefined,
      photoUrl: s.photoUrl || undefined,
      updatedAt: serverTimestamp()
    });
    if (fields.qrCode.length < 3) fields.qrCode = `${fields.qrCode}000`.slice(0, 3);
    if (!isUpdate) {
      fields.userId = ownerId;
      fields.createdAt = serverTimestamp();
      existingStudentIds.add(targetId);
    }
    studentOps.push({ isUpdate, ref, data: fields });
    studentsCount++;

    const nisn = String(s.nisn || "").trim().slice(0, 30);
    if (nisn) {
      const regKey = studentRegistryKey(nis, nisn);
      const regRef = doc(dbInstance, "users", ownerId, "studentRegistry", regKey);
      const regUpdate = existingRegIds.has(regKey);
      const regData = {
        studentId: targetId,
        nis,
        nisn,
        name,
        className: cls,
        updatedAt: serverTimestamp()
      };
      if (!regUpdate) {
        regData.ownerId = ownerId;
        regData.createdAt = serverTimestamp();
        existingRegIds.add(regKey);
      }
      regOps.push({ isUpdate: regUpdate, ref: regRef, data: regData });
    }
  }
  await commitWebBatchedOps(studentOps);
  await commitWebBatchedOps(regOps);

  // 2. Teachers
  const tchSnap = await getDocs(collection(dbInstance, "users", ownerId, "teachers"));
  const existingTchIds = new Set(tchSnap.docs.map((d) => d.id));
  const tchByNip = new Map();
  tchSnap.docs.forEach((d) => {
    const nip = String(d.data()?.nip || "").trim().toLowerCase();
    if (nip) tchByNip.set(nip, d.id);
  });
  const tchOps = [];
  let teachersCount = 0;
  for (const t of backup.teachers || []) {
    const nip = String(t.nip || "").trim().slice(0, 40);
    const name = String(t.name || "").trim().slice(0, 80);
    if (!nip || name.length < 2) { skippedCount++; continue; }
    const validId = idRe.test(String(t.id || "").trim()) ? String(t.id).trim() : null;
    const targetId =
      (validId && existingTchIds.has(validId) ? validId : null) ||
      tchByNip.get(nip.toLowerCase()) ||
      validId ||
      sanitizeDocId("tch", nip);
    tchByNip.set(nip.toLowerCase(), targetId);
    const isUpdate = existingTchIds.has(targetId);
    const ref = doc(dbInstance, "users", ownerId, "teachers", targetId);
    const fields = stripUndefined({
      nip,
      name,
      role: ["ADMIN", "WALAS", "GURU"].includes(t.role) ? t.role : "GURU",
      homeroomClass: t.homeroomClass ? normalizeClassList(t.homeroomClass) : undefined,
      email: t.email ? String(t.email).trim().toLowerCase().slice(0, 100) : undefined,
      subject: t.subject ? String(t.subject).trim().slice(0, 80) : undefined,
      phone: t.phone ? String(t.phone).trim().slice(0, 30) : undefined,
      updatedAt: serverTimestamp()
    });
    if (!isUpdate) {
      fields.userId = ownerId;
      fields.createdAt = serverTimestamp();
      existingTchIds.add(targetId);
    }
    tchOps.push({ isUpdate, ref, data: fields });
    teachersCount++;
  }
  await commitWebBatchedOps(tchOps);

  // 3. Subjects
  const subSnap = await getDocs(collection(dbInstance, "users", ownerId, "subjects"));
  const existingSubIds = new Set(subSnap.docs.map((d) => d.id));
  const subByCode = new Map();
  subSnap.docs.forEach((d) => {
    const code = String(d.data()?.code || "").trim().toLowerCase();
    if (code) subByCode.set(code, d.id);
  });
  const subOps = [];
  let subjectsCount = 0;
  for (const m of backup.subjects || []) {
    const code = String(m.code || "").trim().slice(0, 20);
    const name = String(m.name || "").trim().slice(0, 80);
    if (!code || name.length < 2) { skippedCount++; continue; }
    const validId = idRe.test(String(m.id || "").trim()) ? String(m.id).trim() : null;
    const targetId =
      (validId && existingSubIds.has(validId) ? validId : null) ||
      subByCode.get(code.toLowerCase()) ||
      validId ||
      sanitizeDocId("sub", code);
    subByCode.set(code.toLowerCase(), targetId);
    const isUpdate = existingSubIds.has(targetId);
    const ref = doc(dbInstance, "users", ownerId, "subjects", targetId);
    const fields = stripUndefined({
      code,
      name,
      className: m.className ? String(m.className).trim().slice(0, 40) : undefined,
      teacherName: m.teacherName ? String(m.teacherName).trim().slice(0, 80) : undefined,
      kkm: Math.min(100, Math.max(0, Math.round(Number(m.kkm ?? 75)))),
      notes: m.notes ? String(m.notes).trim().slice(0, 200) : undefined,
      updatedAt: serverTimestamp()
    });
    if (!isUpdate) {
      fields.userId = ownerId;
      fields.createdAt = serverTimestamp();
      existingSubIds.add(targetId);
    }
    subOps.push({ isUpdate, ref, data: fields });
    subjectsCount++;
  }
  await commitWebBatchedOps(subOps);

  // 4. Exam schedules
  const exmSnap = await getDocs(collection(dbInstance, "users", ownerId, "examSchedules"));
  const existingExmIds = new Set(exmSnap.docs.map((d) => d.id));
  const exmOps = [];
  let examsCount = 0;
  for (const ex of backup.examSchedules || []) {
    const validId = idRe.test(String(ex.id || "").trim()) ? String(ex.id).trim() : null;
    const targetId = validId || sanitizeDocId("exm", `${ex.dateKey}_${ex.startTime}_${ex.subjectName}`);
    const isUpdate = existingExmIds.has(targetId);
    const ref = doc(dbInstance, "users", ownerId, "examSchedules", targetId);
    const fields = stripUndefined({
      examTitle: String(ex.examTitle || "").trim().slice(0, 80),
      subjectCode: ex.subjectCode ? String(ex.subjectCode).trim().slice(0, 20) : undefined,
      subjectName: String(ex.subjectName || "").trim().slice(0, 80),
      className: String(ex.className || "").trim().slice(0, 40),
      dateKey: String(ex.dateKey || "").trim(),
      startTime: String(ex.startTime || "").trim(),
      endTime: String(ex.endTime || "").trim(),
      room: String(ex.room || "").trim().slice(0, 40),
      proctorName: ex.proctorName ? String(ex.proctorName).trim().slice(0, 80) : undefined,
      notes: ex.notes ? String(ex.notes).trim().slice(0, 200) : undefined,
      updatedAt: serverTimestamp()
    });
    if (!isUpdate) {
      fields.userId = ownerId;
      fields.createdAt = serverTimestamp();
      existingExmIds.add(targetId);
    }
    exmOps.push({ isUpdate, ref, data: fields });
    examsCount++;
  }
  await commitWebBatchedOps(exmOps);

  // 5. Officers
  const offSnap = await getDocs(collection(dbInstance, "users", ownerId, "officers"));
  const existingOffIds = new Set(offSnap.docs.map((d) => d.id));
  const offByEmail = new Map();
  offSnap.docs.forEach((d) => {
    const em = String(d.data()?.email || "").trim().toLowerCase();
    if (em) offByEmail.set(em, d.id);
  });
  const offOps = [];
  let officersCount = 0;
  for (const o of backup.officers || []) {
    const email = String(o.email || "").trim().toLowerCase().slice(0, 100);
    const name = String(o.name || "").trim().slice(0, 80);
    if (name.length < 2 || !email.includes("@") || email.length < 5) { skippedCount++; continue; }
    const validId = idRe.test(String(o.id || "").trim()) ? String(o.id).trim() : null;
    const targetId =
      (validId && existingOffIds.has(validId) ? validId : null) ||
      offByEmail.get(email) ||
      validId ||
      sanitizeDocId("off", email);
    offByEmail.set(email, targetId);
    const isUpdate = existingOffIds.has(targetId);
    const ref = doc(dbInstance, "users", ownerId, "officers", targetId);
    const fields = stripUndefined({
      name,
      email,
      title: o.title === "SISWA" ? "PENGURUS" : (o.title || "PENGURUS"),
      assignedClass: o.assignedClass ? normalizeClassList(o.assignedClass) : undefined,
      studentId: o.studentId && idRe.test(o.studentId) ? o.studentId : undefined,
      active: o.active !== false,
      updatedAt: serverTimestamp()
    });
    if (!isUpdate) {
      fields.userId = ownerId;
      fields.createdAt = serverTimestamp();
      existingOffIds.add(targetId);
    }
    offOps.push({ isUpdate, ref, data: fields });
    officersCount++;
  }
  await commitWebBatchedOps(offOps);

  // 6. Attendance
  let attendanceCount = 0;
  if (includeAttendance && (backup.attendance || []).length > 0) {
    const attSnap = await getDocs(collection(dbInstance, "users", ownerId, "attendance"));
    const existingAttIds = new Set(attSnap.docs.map((d) => d.id));
    const attOps = [];
    for (const a of backup.attendance) {
      const resolvedId =
        studentIdRemap.get(a.studentId) ||
        studentIdByNis.get(String(a.studentNis || "").trim().toLowerCase()) ||
        (existingStudentIds.has(a.studentId) ? a.studentId : null);
      if (!resolvedId || !studentClassById.has(resolvedId)) {
        skippedCount++;
        continue;
      }
      const actualClass = studentClassById.get(resolvedId) || a.className;
      const validId = idRe.test(String(a.id || "").trim()) ? String(a.id).trim() : null;
      const targetId = validId || sanitizeDocId("att", `${resolvedId}_${a.dateKey}`);
      const isUpdate = existingAttIds.has(targetId);
      const ref = doc(dbInstance, "users", ownerId, "attendance", targetId);
      const fields = stripUndefined({
        studentName: String(a.studentName || "Siswa").trim().slice(0, 80),
        studentNis: String(a.studentNis || "").trim().slice(0, 30),
        className: String(actualClass).slice(0, 40),
        dateKey: String(a.dateKey || "").trim(),
        timeText: String(a.timeText || "").trim(),
        status: a.status || "HADIR",
        method: a.method || "MANUAL",
        latitude: typeof a.latitude === "number" ? a.latitude : undefined,
        longitude: typeof a.longitude === "number" ? a.longitude : undefined,
        distanceMeters: typeof a.distanceMeters === "number" ? Math.round(a.distanceMeters) : undefined,
        locationVerified: Boolean(a.locationVerified),
        faceVerified: Boolean(a.faceVerified),
        qrVerified: Boolean(a.qrVerified),
        notes: a.notes ? String(a.notes).trim().slice(0, 200) : undefined,
        recordedByUid: a.recordedByUid ? String(a.recordedByUid).trim().slice(0, 128) : undefined,
        recordedByName: a.recordedByName ? String(a.recordedByName).trim().slice(0, 80) : undefined,
        recordedByRole: a.recordedByRole ? String(a.recordedByRole).trim().slice(0, 40) : undefined,
        updatedAt: serverTimestamp()
      });
      if (!isUpdate) {
        fields.userId = ownerId;
        fields.studentId = resolvedId;
        fields.createdAt = serverTimestamp();
        existingAttIds.add(targetId);
      }
      attOps.push({ isUpdate, ref, data: fields });
      attendanceCount++;
    }
    await commitWebBatchedOps(attOps);
  }

  return {
    settingsUpdated,
    studentsCount,
    teachersCount,
    subjectsCount,
    examsCount,
    officersCount,
    attendanceCount,
    skippedCount
  };
}

export function subscribeUserAvatar(uid, cb) {
  if (!dbInstance || !uid) return () => {};
  const ref = doc(dbInstance, "users", uid, "profile", "avatar");
  return onSnapshot(
    ref,
    (snap) => {
      cb(snap.exists() ? String(snap.data()?.photoUrl || "") : "");
    },
    () => cb("")
  );
}

export async function saveUserAvatar(user, ws, photoUrl) {
  if (!dbInstance || !user?.uid) throw new Error("Pengguna belum login.");
  const cleanPhoto = String(photoUrl || "").trim();
  if (!isValidLogoValue(cleanPhoto)) {
    throw new Error("Foto profil harus berupa gambar PNG/JPG/WebP (< 110 KB) atau URL https:// yang valid.");
  }
  const ref = doc(dbInstance, "users", user.uid, "profile", "avatar");
  await setDoc(ref, {
    userId: user.uid,
    photoUrl: cleanPhoto,
    updatedAt: serverTimestamp()
  });
  if (ws?.ownerId && !ws.isStudentPortal) {
    try {
      await updateDoc(doc(dbInstance, "users", ws.ownerId, "presence", user.uid), {
        photoUrl: cleanPhoto,
        updatedAt: serverTimestamp()
      });
    } catch {}
  }
  return cleanPhoto;
}

export function subscribeQrSessions(ownerId, cb) {
  if (!dbInstance || !ownerId) return () => {};
  const col = collection(dbInstance, "users", ownerId, "qrSessions");
  return onSnapshot(
    col,
    (snap) => {
      const items = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => (Number(b.expiresAtMs) || 0) - (Number(a.expiresAtMs) || 0));
      cb(items);
    },
    () => cb([])
  );
}

export async function createQrSession(ws, user, opts = {}) {
  if (!dbInstance || !ws?.ownerId || !user?.uid) {
    throw new Error("Sesi pengguna belum siap.");
  }
  if (ws.isStudentPortal) {
    throw new Error("Hanya Admin, Walas, atau Petugas yang dapat membuat sesi QR absensi.");
  }
  const durationMinutes = Math.min(720, Math.max(5, Math.round(Number(opts.durationMinutes) || 120)));
  const cleanTarget = String(opts.targetClass || "ALL").trim().slice(0, 80) || "ALL";
  const effectiveTarget = ws.isClassScoped && ws.assignedClass
    ? (cleanTarget.toUpperCase() === "ALL" || !matchesAssignedClass(ws.assignedClass, cleanTarget) ? ws.assignedClass : cleanTarget)
    : cleanTarget;
  const sessionId = sanitizeDocId("qrs", `${todayKey().replaceAll("-", "")}_${user.uid.slice(0, 8)}_${Date.now().toString(36)}`);
  const token = generateQrSessionToken(16);
  const expiresAtMs = Date.now() + durationMinutes * 60 * 1000;
  const payload = {
    ownerId: ws.ownerId,
    sessionId,
    token,
    createdByUid: user.uid,
    createdByName: String(ws.officerName || user.displayName || "Petugas").trim().slice(0, 80),
    createdByRole: String(TITLE_LABELS[ws.title] || ws.title || "Petugas").trim().slice(0, 40),
    targetClass: effectiveTarget,
    dateKey: todayKey(),
    active: true,
    requireGps: Boolean(opts.requireGps),
    expiresAtMs,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  await setDoc(doc(dbInstance, "users", ws.ownerId, "qrSessions", sessionId), payload);
  return { id: sessionId, ...payload };
}

export async function updateQrSession(ws, session, patch = {}) {
  if (!dbInstance || !ws?.ownerId || !session) throw new Error("Sesi QR tidak valid.");
  const docId = session.sessionId || session.id;
  if (!docId) throw new Error("ID sesi QR tidak ditemukan.");
  const updateData = { updatedAt: serverTimestamp() };
  if (typeof patch.token === "string" && patch.token.length >= 8) updateData.token = patch.token;
  if (typeof patch.targetClass === "string" && patch.targetClass.trim()) {
    updateData.targetClass = patch.targetClass.trim().slice(0, 80);
  }
  if (typeof patch.active === "boolean") updateData.active = patch.active;
  if (typeof patch.requireGps === "boolean") updateData.requireGps = patch.requireGps;
  if (typeof patch.expiresAtMs === "number" && patch.expiresAtMs > 0) updateData.expiresAtMs = patch.expiresAtMs;
  await updateDoc(doc(dbInstance, "users", ws.ownerId, "qrSessions", docId), updateData);
  return { ...session, ...patch };
}

export async function studentCheckInByQrSession(ws, user, student, parsedQr, settings, locationState) {
  if (!dbInstance || !ws?.ownerId || !user?.uid) {
    throw new Error("Sesi siswa belum siap.");
  }
  if (parsedQr.ownerId !== ws.ownerId) {
    throw new Error("QR Absensi ini bukan milik sekolah Anda.");
  }
  const sessionRef = doc(dbInstance, "users", ws.ownerId, "qrSessions", parsedQr.sessionId);
  const sessionSnap = await getDoc(sessionRef);
  if (!sessionSnap.exists()) {
    throw new Error("Sesi QR Absensi tidak ditemukan atau sudah dihapus.");
  }
  const session = sessionSnap.data() || {};
  if (!session.active) {
    throw new Error("Sesi QR Absensi sudah ditutup oleh petugas.");
  }
  if (String(session.token || "") !== parsedQr.token) {
    throw new Error("Kode QR sudah diperbarui oleh petugas. Silakan scan QR terbaru.");
  }
  const dKey = todayKey();
  if (String(session.dateKey || "") !== dKey) {
    throw new Error("Sesi QR Absensi ini bukan untuk hari ini.");
  }
  if (Number(session.expiresAtMs) > 0 && Date.now() > Number(session.expiresAtMs)) {
    throw new Error("Sesi QR Absensi sudah kedaluwarsa.");
  }
  const targetClass = String(session.targetClass || "ALL").trim();
  if (targetClass.toUpperCase() !== "ALL" && !matchesAssignedClass(targetClass, student.className)) {
    throw new Error(`QR ini khusus untuk kelas ${targetClass}, bukan kelas ${student.className}.`);
  }
  const locOk = Boolean(locationState?.withinRadius);
  if (session.requireGps && !locOk) {
    throw new Error("Sesi QR ini mewajibkan Anda berada di dalam radius GPS sekolah. Aktifkan GPS lalu tekan Perbarui.");
  }

  const attCol = collection(dbInstance, "users", ws.ownerId, "attendance");
  const existingSnap = await getDocs(query(attCol, where("studentId", "==", student.id)));
  const existingToday = existingSnap.docs.find((d) => d.data()?.dateKey === dKey);
  if (existingToday) {
    const ex = existingToday.data() || {};
    throw new Error(`Anda sudah absen hari ini (${ex.status || "HADIR"} pukul ${ex.timeText || "-"}).`);
  }

  const status = computeStatus(settings || {});
  const timeText = nowTimeText();
  const detId = sanitizeDocId("qr", `${dKey}_${student.id}`);
  const payload = stripUndefined({
    userId: ws.ownerId,
    studentId: student.id,
    studentName: String(student.name || "").slice(0, 80),
    studentNis: String(student.nis || "").slice(0, 30),
    className: String(student.className || "").slice(0, 40),
    dateKey: dKey,
    timeText,
    status,
    method: locOk ? "QR_GPS" : "QR",
    latitude: typeof locationState?.lat === "number" ? locationState.lat : undefined,
    longitude: typeof locationState?.lon === "number" ? locationState.lon : undefined,
    distanceMeters: typeof locationState?.distanceMeters === "number" ? Math.round(locationState.distanceMeters) : undefined,
    locationVerified: locOk,
    faceVerified: false,
    qrVerified: true,
    qrSessionId: parsedQr.sessionId,
    qrSessionToken: parsedQr.token,
    notes: `Scan QR petugas (${session.createdByName || "Petugas"})`.slice(0, 200),
    recordedByUid: user.uid,
    recordedByName: String(student.name || "Siswa").slice(0, 80),
    recordedByRole: "SISWA",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  await setDoc(doc(attCol, detId), payload);
  return { id: detId, ...payload };
}

export async function studentSelfCheckInPkl(ws, user, student, shift, computedStatus, locationState, notes) {
  if (!ws?.ownerId || !user?.uid || !student?.id || !shift?.name) {
    throw new Error("Data siswa atau shift PKL tidak lengkap.");
  }
  const dKey = todayKey();
  const timeText = nowTimeText();
  const attCol = collection(dbInstance, "users", ws.ownerId, "attendance");
  const detId = sanitizeDocId("att", `${dKey}_${student.id}`);
  const detRef = doc(attCol, detId);

  const existingSnap = await getDocs(query(attCol, where("studentId", "==", student.id)));
  const existingToday = existingSnap.docs.find((d) => d.data()?.dateKey === dKey);
  if (existingToday) {
    const ex = existingToday.data() || {};
    throw new Error(`Anda sudah absen hari ini (${ex.status || "HADIR"} pukul ${ex.timeText || "-"}).`);
  }

  const locOk = Boolean(locationState?.withinRadius);
  const status = computedStatus === "TERLAMBAT" ? "TERLAMBAT" : "HADIR";
  const shiftId = String(shift.id || shift.name)
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9_-]/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 40) || "shift";
  const shiftName = String(shift.name).trim().slice(0, 60);
  const extra = String(notes || "").trim();
  const mergedNotes = `PKL ${shiftName} (${shift.startTime}–${shift.endTime})${extra ? ` • ${extra}` : ""}`.slice(0, 200);

  const payload = stripUndefined({
    userId: ws.ownerId,
    studentId: student.id,
    studentName: String(student.name || "").slice(0, 80),
    studentNis: String(student.nis || "").slice(0, 30),
    className: String(student.className || "").slice(0, 40),
    dateKey: dKey,
    timeText,
    status,
    method: locOk ? "MAP" : "MANUAL",
    latitude: typeof locationState?.lat === "number" ? locationState.lat : undefined,
    longitude: typeof locationState?.lon === "number" ? locationState.lon : undefined,
    distanceMeters: typeof locationState?.distanceMeters === "number" ? Math.max(0, Math.round(locationState.distanceMeters)) : undefined,
    locationVerified: locOk,
    faceVerified: false,
    qrVerified: false,
    notes: mergedNotes,
    pklShiftId: shiftId,
    pklShiftName: shiftName,
    attendanceType: "PKL",
    recordedByUid: user.uid,
    recordedByName: String(student.name || "Siswa").slice(0, 80),
    recordedByRole: "SISWA",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });

  await setDoc(detRef, payload);
  return { id: detId, ...payload };
}





