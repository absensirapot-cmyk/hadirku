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
  computeStatus,
  downloadPrintableQrCard,
  downloadText,
  drawQrOnCanvas,
  effectiveQr,
  esc,
  exportReportCsv,
  exportStudentsCsv,
  exportTeachersCsv,
  generateSchoolCode,
  normalizeQr,
  nowTimeText,
  parseStudentsCsv,
  parseTeachersCsv,
  sanitizeDocId,
  studentRegistryKey,
  todayKey
} from "./qr-csv.js";

const DEFAULT_META = {
  authDomain: "gen-lang-client-0354652702.firebaseapp.com",
  projectId: "gen-lang-client-0354652702",
  storageBucket: "gen-lang-client-0354652702.firebasestorage.app",
  messagingSenderId: "247936677011",
  databaseId: "ai-studio-android-hadirku-8b46e7da-687c-498e-8fa3-88b00f59b20c"
};
const STORAGE_KEY = "hadirku_web_firebase_config_v1";

const TITLE_LABELS = {
  ADMIN: "Admin",
  WALAS: "Wali Kelas",
  KETUA_KELAS: "Ketua Kelas",
  WAKIL_KETUA: "Wakil Ketua",
  SEKRETARIS: "Sekretaris",
  PENGURUS: "Pengurus Kelas",
  SISWA: "Siswa"
};

const appRoot = document.getElementById("app");
const modalRoot = document.getElementById("modal-root");
const toastEl = document.getElementById("toast");

let toastTimer = null;
function toast(msg) {
  toastEl.textContent = msg;
  toastEl.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toastEl.classList.add("hidden"), 3200);
}

let auth = null;
let db = null;
let unsubs = [];
let scanStream = null;
let scanTimer = null;

const state = {
  configReady: false,
  user: null,
  profile: null,
  settings: { schoolName: "SMK Kesehatan Nusantara", latitude: -6.2088, longitude: 106.8456, radiusMeters: 150, lateAfterHour: 7, lateAfterMinute: 15 },
  students: [],
  teachers: [],
  officers: [],
  attendance: [],
  ownStudent: null,
  ownAttendance: [],
  tab: "home",
  adminTab: "school",
  studentSearch: "",
  studentClass: "Semua",
  reportRange: "MONTH",
  scanClass: "Semua"
};

function clearUnsubs() {
  unsubs.forEach((fn) => { try { fn(); } catch {} });
  unsubs = [];
  clearWsUnsubs();
  stopScanner();
}

function activeWorkspace() {
  const uid = state.user?.uid || "";
  const p = state.profile;
  if (p && p.activeOwnerId && p.activeOwnerId !== uid) {
    const title = p.title || "PENGURUS";
    const isStudent = title === "SISWA" && !!p.studentId;
    return {
      ownerId: p.activeOwnerId,
      isOwner: false,
      schoolCode: p.schoolCode || "",
      officerName: p.officerName || state.user?.displayName || "Petugas",
      title,
      assignedClass: p.assignedClass || null,
      studentId: p.studentId || null,
      isStudentPortal: isStudent,
      canManageSchool: title === "ADMIN",
      canViewReports: title === "ADMIN" || title === "WALAS",
      isClassScoped: title !== "ADMIN" && !isStudent
    };
  }
  return {
    ownerId: uid,
    isOwner: true,
    schoolCode: p?.schoolCode || "",
    officerName: state.user?.displayName || state.user?.email?.split("@")[0] || "Admin",
    title: "ADMIN",
    assignedClass: null,
    studentId: null,
    isStudentPortal: false,
    canManageSchool: true,
    canViewReports: true,
    isClassScoped: false
  };
}

async function loadFirebaseConfig() {
  try {
    const mod = await import("./firebase-config.js");
    if (mod.FIREBASE_CONFIG?.apiKey && mod.FIREBASE_CONFIG?.appId) {
      return { ...DEFAULT_META, ...mod.FIREBASE_CONFIG };
    }
  } catch {}
  try {
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || "null");
    if (saved?.apiKey && saved?.appId) return { ...DEFAULT_META, ...saved };
  } catch {}
  return null;
}

function initFirebase(cfg) {
  const app = initializeApp(cfg);
  auth = getAuth(app);
  db = cfg.databaseId ? getFirestore(app, cfg.databaseId) : getFirestore(app);
  state.configReady = true;
  onAuthStateChanged(auth, (user) => {
    clearUnsubs();
    state.user = user;
    state.profile = null;
    state.students = [];
    state.teachers = [];
    state.officers = [];
    state.attendance = [];
    state.ownStudent = null;
    state.ownAttendance = [];
    state.tab = "home";
    if (user) {
      subscribeUserProfile(user.uid);
    }
    render();
  });
}

function subscribeUserProfile(uid) {
  const ref = doc(db, "users", uid, "profile", "workspace");
  let lastKey = "";
  const u = onSnapshot(ref, (snap) => {
    state.profile = snap.exists() ? snap.data() : null;
    const ws = activeWorkspace();
    const key = `${ws.ownerId}|${ws.isStudentPortal}|${ws.studentId || ""}`;
    if (key !== lastKey) {
      lastKey = key;
      subscribeWorkspaceData(ws);
    }
    render();
  }, (err) => {
    console.warn("profile snapshot error", err);
    subscribeWorkspaceData(activeWorkspace());
    render();
  });
  unsubs.push(u);
}

let wsUnsubs = [];
function clearWsUnsubs() {
  wsUnsubs.forEach((fn) => { try { fn(); } catch {} });
  wsUnsubs = [];
}

function subscribeWorkspaceData(ws) {
  clearWsUnsubs();
  if (!ws.ownerId) return;

  wsUnsubs.push(onSnapshot(doc(db, "users", ws.ownerId, "settings", "school"), (snap) => {
    if (snap.exists()) state.settings = { ...state.settings, ...snap.data() };
    render();
  }, () => {}));

  if (ws.isStudentPortal && ws.studentId) {
    wsUnsubs.push(onSnapshot(doc(db, "users", ws.ownerId, "students", ws.studentId), (snap) => {
      state.ownStudent = snap.exists() ? { id: snap.id, ...snap.data() } : null;
      render();
    }, () => {}));
    const q = query(collection(db, "users", ws.ownerId, "attendance"), where("studentId", "==", ws.studentId));
    wsUnsubs.push(onSnapshot(q, (snap) => {
      state.ownAttendance = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => `${b.dateKey} ${b.timeText}`.localeCompare(`${a.dateKey} ${a.timeText}`));
      render();
    }, () => {}));
    return;
  }

  wsUnsubs.push(onSnapshot(collection(db, "users", ws.ownerId, "students"), (snap) => {
    state.students = snap.docs
      .map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => (a.className || "").localeCompare(b.className || "") || (a.name || "").localeCompare(b.name || ""));
    render();
  }, () => {}));

  wsUnsubs.push(onSnapshot(collection(db, "users", ws.ownerId, "teachers"), (snap) => {
    state.teachers = snap.docs
      .map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => (a.name || "").localeCompare(b.name || ""));
    render();
  }, () => {}));

  wsUnsubs.push(onSnapshot(collection(db, "users", ws.ownerId, "officers"), (snap) => {
    state.officers = snap.docs
      .map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => Number(!a.active) - Number(!b.active) || (a.name || "").localeCompare(b.name || ""));
    render();
  }, () => {}));

  wsUnsubs.push(onSnapshot(collection(db, "users", ws.ownerId, "attendance"), (snap) => {
    state.attendance = snap.docs
      .map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => `${b.dateKey} ${b.timeText}`.localeCompare(`${a.dateKey} ${a.timeText}`));
    render();
  }, () => {}));
}

function visibleStudents() {
  const ws = activeWorkspace();
  if (ws.isClassScoped && ws.assignedClass) return state.students.filter((s) => s.className === ws.assignedClass);
  return state.students;
}

function visibleAttendance() {
  const ws = activeWorkspace();
  if (ws.isClassScoped && ws.assignedClass) return state.attendance.filter((r) => r.className === ws.assignedClass);
  return state.attendance;
}

function filterByRange(records, range) {
  const today = todayKey();
  if (range === "TODAY") return records.filter((r) => r.dateKey === today);
  if (range === "WEEK") {
    const d = new Date();
    d.setDate(d.getDate() - 6);
    const start = todayKey(d);
    return records.filter((r) => r.dateKey >= start);
  }
  if (range === "MONTH") {
    const prefix = today.slice(0, 7);
    return records.filter((r) => (r.dateKey || "").startsWith(prefix));
  }
  return records;
}

/* ==================== RENDERING ==================== */
function render() {
  if (!state.configReady) return renderSetupScreen();
  if (!state.user) return renderAuthScreen();
  const ws = activeWorkspace();
  const nav = ws.isStudentPortal
    ? [
        { id: "home", label: "Beranda" },
        { id: "qr", label: "Kartu QR" },
        { id: "profile", label: "Profil" }
      ]
    : ws.canViewReports
    ? [
        { id: "home", label: "Beranda" },
        { id: "checkin", label: "Absen" },
        { id: "admin", label: ws.canManageSchool ? "Admin" : "Walas" },
        { id: "reports", label: "Laporan" },
        { id: "history", label: "Riwayat" }
      ]
    : [
        { id: "home", label: "Beranda" },
        { id: "checkin", label: "Absen" },
        { id: "history", label: "Riwayat" }
      ];

  if (!nav.some((n) => n.id === state.tab)) state.tab = "home";

  const navButtons = nav
    .map((n) => `<button class="nav-btn ${state.tab === n.id ? "active" : ""}" data-nav="${n.id}">${esc(n.label)}</button>`)
    .join("");

  let bodyHtml = "";
  if (ws.isStudentPortal) {
    bodyHtml = renderStudentPortal(ws);
  } else if (state.tab === "home") {
    bodyHtml = renderHomeTab(ws);
  } else if (state.tab === "checkin") {
    bodyHtml = renderCheckInTab(ws);
  } else if (state.tab === "admin") {
    bodyHtml = renderAdminTab(ws);
  } else if (state.tab === "reports") {
    bodyHtml = renderReportsTab();
  } else if (state.tab === "history") {
    bodyHtml = renderHistoryTab(ws);
  }

  appRoot.innerHTML = `
    <div class="app-shell">
      <aside class="sidebar">
        <div class="sidebar-brand">
          <div class="sidebar-logo">H</div>
          <div>
            <strong>HadirKu Web</strong>
            <span>${esc(TITLE_LABELS[ws.title] || ws.title)}</span>
          </div>
        </div>
        ${navButtons}
        <div class="sidebar-footer">
          <div class="user-pill">
            <strong>${esc(ws.officerName)}</strong>
            <span>${esc(state.user.email || "")}</span>
          </div>
          ${ws.isOwner ? `<button class="btn soft sm" id="btn-open-join">Gabung Sekolah</button>` : `<button class="btn outline sm" id="btn-leave-school">Keluar dari Sekolah</button>`}
          <button class="btn danger sm" id="btn-sign-out">Keluar Akun</button>
        </div>
      </aside>
      <main class="main-area">${bodyHtml}</main>
      <nav class="bottom-nav">${navButtons}</nav>
    </div>
  `;

  bindCommonEvents();
  if (ws.isStudentPortal && state.tab === "qr" && state.ownStudent) {
    const c = document.getElementById("student-qr-canvas");
    drawQrOnCanvas(c, effectiveQr(state.ownStudent.qrCode, state.ownStudent.nis), 220);
  }
}

function renderSetupScreen() {
  appRoot.innerHTML = `
    <div class="center-screen">
      <div class="auth-card">
        <div class="brand-mark">H</div>
        <h1>Hubungkan HadirKu Web</h1>
        <p class="subtitle">
          Masukkan <strong>apiKey</strong> dan <strong>appId</strong> dari Firebase Console
          (<em>Project Settings → Your apps → Web App</em>) untuk terhubung ke database Firestore yang sama dengan aplikasi Android.
        </p>
        <div class="field">
          <label>Project ID</label>
          <input value="${esc(DEFAULT_META.projectId)}" disabled />
        </div>
        <div class="field">
          <label>Database ID</label>
          <input value="${esc(DEFAULT_META.databaseId)}" disabled />
        </div>
        <div class="field">
          <label for="cfg-apikey">Firebase Web API Key</label>
          <input id="cfg-apikey" placeholder="AIzaSy..." autocomplete="off" />
        </div>
        <div class="field">
          <label for="cfg-appid">Firebase Web App ID</label>
          <input id="cfg-appid" placeholder="1:247936677011:web:..." autocomplete="off" />
        </div>
        <button class="btn full" id="btn-save-cfg">Simpan &amp; Lanjutkan</button>
      </div>
    </div>
  `;
  document.getElementById("btn-save-cfg").addEventListener("click", () => {
    const apiKey = document.getElementById("cfg-apikey").value.trim();
    const appId = document.getElementById("cfg-appid").value.trim();
    if (!apiKey || !appId) {
      toast("API Key dan App ID wajib diisi.");
      return;
    }
    const cfg = { ...DEFAULT_META, apiKey, appId };
    localStorage.setItem(STORAGE_KEY, JSON.stringify(cfg));
    initFirebase(cfg);
  });
}

function renderAuthScreen() {
  appRoot.innerHTML = `
    <div class="center-screen">
      <div class="auth-card">
        <div class="brand-mark">H</div>
        <h1>HadirKu Web</h1>
        <p class="subtitle">
          Portal web absensi siswa real-time untuk <strong>Admin</strong>, <strong>Wali Kelas / Petugas</strong>, dan <strong>Siswa</strong>.
          Data tersinkron langsung dengan aplikasi Android.
        </p>
        <button class="btn full" id="btn-google-login">Masuk dengan Google</button>
        <div style="margin-top:12px;text-align:center;">
          <button class="btn outline sm" id="btn-reset-cfg">Ubah Konfigurasi Firebase</button>
        </div>
      </div>
    </div>
  `;
  document.getElementById("btn-google-login").addEventListener("click", async () => {
    try {
      await signInWithPopup(auth, new GoogleAuthProvider());
    } catch (e) {
      toast(`Login gagal: ${e.message || e}`);
    }
  });
  document.getElementById("btn-reset-cfg").addEventListener("click", () => {
    localStorage.removeItem(STORAGE_KEY);
    location.reload();
  });
}

function renderHomeTab(ws) {
  const students = visibleStudents();
  const records = visibleAttendance();
  const today = todayKey();
  const todayRecs = records.filter((r) => r.dateKey === today);
  const hadir = todayRecs.filter((r) => r.status === "HADIR").length;
  const terlambat = todayRecs.filter((r) => r.status === "TERLAMBAT").length;
  const izinSakit = todayRecs.filter((r) => r.status === "IZIN" || r.status === "SAKIT").length;
  const alpa = todayRecs.filter((r) => r.status === "ALPA").length;
  const pct = students.length ? Math.round(((hadir + terlambat) / students.length) * 100) : 0;

  return `
    <div class="hero">
      <div>
        <span class="hero-badge">${esc(TITLE_LABELS[ws.title] || ws.title)}${ws.assignedClass ? ` • ${esc(ws.assignedClass)}` : ""}${ws.schoolCode ? ` • KODE: ${esc(ws.schoolCode)}` : ""}</span>
        <h1>${esc(state.settings.schoolName)}</h1>
        <p>Hari ini (${esc(today)}) • ${todayRecs.length} catatan dari ${students.length} siswa</p>
      </div>
      <div class="ring-wrap" style="--pct:${pct}%">
        <div class="ring-inner">
          <strong>${pct}%</strong>
          <span>Hadir</span>
        </div>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi"><div class="val">${students.length}</div><div class="lbl">Total Siswa</div><div class="sub">Terdaftar</div></div>
      <div class="kpi green"><div class="val">${hadir}</div><div class="lbl">Hadir</div><div class="sub">Hari ini</div></div>
      <div class="kpi amber"><div class="val">${terlambat}</div><div class="lbl">Terlambat</div><div class="sub">Hari ini</div></div>
      <div class="kpi red"><div class="val">${alpa}</div><div class="lbl">Alpa</div><div class="sub">${izinSakit} izin/sakit</div></div>
    </div>

    <div class="card">
      <div class="btn-row">
        <button class="btn" data-nav="checkin">Mulai Absensi / Scan QR</button>
        ${ws.isOwner ? `<button class="btn outline" id="home-join-btn">Gabung Sekolah (Petugas / Siswa)</button>` : ""}
        ${ws.canViewReports ? `<button class="btn soft" data-nav="reports">Lihat Laporan &amp; Persentase</button>` : ""}
      </div>
    </div>

    <div class="card">
      <h3>Absensi Terbaru</h3>
      ${renderAttendanceTable(todayRecs.slice(0, 12), false)}
    </div>
  `;
}

function renderCheckInTab(ws) {
  const students = visibleStudents();
  const classes = ["Semua", ...Array.from(new Set(students.map((s) => s.className))).sort()];
  const filtered = state.scanClass === "Semua" ? students : students.filter((s) => s.className === state.scanClass);

  return `
    <div class="page-header">
      <div>
        <h2>Absensi Real-Time</h2>
        <p>Scan QR NIPD lewat kamera browser atau masukkan NIPD / pilih siswa secara manual.</p>
      </div>
    </div>

    <div class="two-col">
      <div class="card">
        <h3>Scan QR Code (NIPD)</h3>
        <div class="btn-row">
          <button class="btn" id="btn-start-scan">Buka Kamera Scan</button>
          <button class="btn outline" id="btn-stop-scan">Tutup Kamera</button>
        </div>
        <video id="scanner-video" class="scanner-video hidden" playsinline muted></video>
        <p class="muted" style="font-size:12px;">Scan kamera otomatis didukung di Chrome/Edge. Atau ketik/scan alat barcode ke kolom di bawah:</p>
        <div class="btn-row">
          <input id="manual-nipd" placeholder="Ketik / Scan NIPD siswa..." style="flex:1;min-width:180px;border:1px solid var(--border);border-radius:12px;padding:10px 12px;min-height:44px;" />
          <button class="btn" id="btn-nipd-submit">Catat Hadir</button>
        </div>
      </div>

      <div class="card">
        <h3>Absen Cepat per Kelas</h3>
        <div class="chip-row">
          ${classes.map((c) => `<button class="chip ${state.scanClass === c ? "active" : ""}" data-scan-class="${esc(c)}">${esc(c)}</button>`).join("")}
        </div>
        <div style="max-height:360px;overflow-y:auto;">
          ${filtered.map((s) => `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;padding:10px 0;border-bottom:1px solid var(--border);">
              <div style="min-width:0;">
                <strong style="display:block;font-size:14px;">${esc(s.name)}</strong>
                <span class="mono muted">${esc(s.nis)} • ${esc(s.className)}</span>
              </div>
              <div class="btn-row">
                <button class="btn sm soft" data-mark="${esc(s.id)}" data-status="HADIR">H</button>
                <button class="btn sm outline" data-mark="${esc(s.id)}" data-status="TERLAMBAT">T</button>
                <button class="btn sm outline" data-mark="${esc(s.id)}" data-status="IZIN">I</button>
                <button class="btn sm outline" data-mark="${esc(s.id)}" data-status="SAKIT">S</button>
                <button class="btn sm danger" data-mark="${esc(s.id)}" data-status="ALPA">A</button>
              </div>
            </div>
          `).join("") || `<p class="muted">Belum ada siswa pada kelas ini.</p>`}
        </div>
      </div>
    </div>
  `;
}

function renderAdminTab(ws) {
  const canManage = ws.canManageSchool;
  if (!canManage) state.adminTab = "students";
  const tabs = canManage
    ? [
        { id: "school", label: "Sekolah" },
        { id: "students", label: `Siswa (${state.students.length})` },
        { id: "teachers", label: `Guru (${state.teachers.length})` },
        { id: "officers", label: `Petugas (${state.officers.length})` }
      ]
    : [{ id: "students", label: `Daftar Siswa (${visibleStudents().length})` }];

  let inner = "";
  if (state.adminTab === "school" && canManage) {
    inner = `
      <div class="card">
        <h3>Pengaturan Sekolah</h3>
        <div class="field"><label>Nama Sekolah</label><input id="set-name" value="${esc(state.settings.schoolName)}" /></div>
        <div class="two-col">
          <div class="field"><label>Latitude</label><input id="set-lat" type="number" step="any" value="${esc(state.settings.latitude)}" /></div>
          <div class="field"><label>Longitude</label><input id="set-lon" type="number" step="any" value="${esc(state.settings.longitude)}" /></div>
        </div>
        <div class="two-col">
          <div class="field"><label>Radius Geofence (meter)</label><input id="set-rad" type="number" value="${esc(state.settings.radiusMeters)}" /></div>
          <div class="field"><label>Jam Batas Terlambat (JJ:MM)</label><input id="set-cut" type="time" value="${String(state.settings.lateAfterHour ?? 7).padStart(2, "0")}:${String(state.settings.lateAfterMinute ?? 15).padStart(2, "0")}" /></div>
        </div>
        <button class="btn" id="btn-save-settings">Simpan Pengaturan Sekolah</button>
      </div>
    `;
  } else if (state.adminTab === "students") {
    const list = canManage ? state.students : visibleStudents();
    const classes = ["Semua", ...Array.from(new Set(list.map((s) => s.className))).sort()];
    const q = state.studentSearch.trim().toLowerCase();
    const filtered = list.filter((s) => {
      const okC = state.studentClass === "Semua" || s.className === state.studentClass;
      const okQ = !q || (s.name || "").toLowerCase().includes(q) || (s.nis || "").toLowerCase().includes(q) || (s.nisn || "").toLowerCase().includes(q);
      return okC && okQ;
    });
    inner = `
      <div class="card">
        <div class="btn-row" style="margin-bottom:12px;">
          ${canManage ? `
            <button class="btn sm" id="btn-add-student">+ Tambah Siswa</button>
            <label class="btn sm outline" style="cursor:pointer;">Impor CSV<input type="file" id="inp-import-students" accept=".csv,text/csv" hidden /></label>
          ` : ""}
          <button class="btn sm soft" id="btn-export-students">Ekspor CSV</button>
          <input id="inp-search-student" placeholder="Cari nama, NIPD, NISN..." value="${esc(state.studentSearch)}" style="flex:1;min-width:180px;border:1px solid var(--border);border-radius:10px;padding:8px 12px;" />
        </div>
        <div class="chip-row">
          ${classes.map((c) => `<button class="chip ${state.studentClass === c ? "active" : ""}" data-stu-class="${esc(c)}">${esc(c)}</button>`).join("")}
        </div>
        <div class="table-wrap">
          <table>
            <thead><tr><th>NIPD</th><th>NISN</th><th>Nama Siswa</th><th>Kelas</th><th>Akun</th><th>Aksi</th></tr></thead>
            <tbody>
              ${filtered.map((s) => `
                <tr>
                  <td class="mono">${esc(s.nis)}</td>
                  <td class="mono">${esc(s.nisn || "-")}</td>
                  <td><strong>${esc(s.name)}</strong></td>
                  <td>${esc(s.className)}</td>
                  <td>${s.linkedEmail ? `<span class="badge HADIR">${esc(s.linkedEmail)}</span>` : `<span class="muted">Belum</span>`}</td>
                  <td>
                    <div class="btn-row">
                      <button class="btn sm soft" data-qr-student="${esc(s.id)}">QR PNG</button>
                      ${canManage && s.linkedEmail ? `<button class="btn sm outline" data-reset-link="${esc(s.id)}">Reset</button>` : ""}
                      ${canManage ? `<button class="btn sm outline" data-edit-student="${esc(s.id)}">Ubah</button><button class="btn sm danger" data-del-student="${esc(s.id)}">Hapus</button>` : ""}
                    </div>
                  </td>
                </tr>
              `).join("") || `<tr><td colspan="6" class="muted">Tidak ada data siswa.</td></tr>`}
            </tbody>
          </table>
        </div>
      </div>
    `;
  } else if (state.adminTab === "teachers" && canManage) {
    inner = `
      <div class="card">
        <div class="btn-row" style="margin-bottom:12px;">
          <button class="btn sm" id="btn-add-teacher">+ Tambah Guru</button>
          <label class="btn sm outline" style="cursor:pointer;">Impor CSV<input type="file" id="inp-import-teachers" accept=".csv,text/csv" hidden /></label>
          <button class="btn sm soft" id="btn-export-teachers">Ekspor CSV</button>
        </div>
        <div class="table-wrap">
          <table>
            <thead><tr><th>NIP</th><th>Nama Guru</th><th>Role</th><th>Kelas Binaan</th><th>Email</th><th>Aksi</th></tr></thead>
            <tbody>
              ${state.teachers.map((t) => `
                <tr>
                  <td class="mono">${esc(t.nip)}</td>
                  <td><strong>${esc(t.name)}</strong></td>
                  <td>${esc(t.role)}</td>
                  <td>${esc(t.homeroomClass || "-")}</td>
                  <td class="mono">${esc(t.email || "-")}</td>
                  <td><button class="btn sm danger" data-del-teacher="${esc(t.id)}">Hapus</button></td>
                </tr>
              `).join("") || `<tr><td colspan="6" class="muted">Belum ada data guru.</td></tr>`}
            </tbody>
          </table>
        </div>
      </div>
    `;
  } else if (state.adminTab === "officers" && canManage) {
    inner = `
      <div class="card" style="background:var(--primary-soft);">
        <h3>Kode Sekolah Real-Time</h3>
        <p class="muted" style="font-size:13px;margin-top:0;">Bagikan kode ini ke Petugas (Ketua/Wakil/Walas) dan Siswa agar bisa bergabung dari HP/PC.</p>
        <div class="btn-row">
          <span class="code-box">${esc(ws.schoolCode || "BELUM ADA")}</span>
          <button class="btn sm" id="btn-gen-code">${ws.schoolCode ? "Buat Kode Baru" : "Buat Kode Sekolah"}</button>
          ${ws.schoolCode ? `<button class="btn sm outline" id="btn-copy-code">Salin Kode</button>` : ""}
        </div>
      </div>
      <div class="card">
        <div class="btn-row" style="margin-bottom:12px;">
          <button class="btn sm" id="btn-add-officer">+ Tambah Petugas</button>
        </div>
        <div class="table-wrap">
          <table>
            <thead><tr><th>Nama</th><th>Email Google</th><th>Jabatan</th><th>Kelas</th><th>Status</th><th>Aksi</th></tr></thead>
            <tbody>
              ${state.officers.map((o) => `
                <tr>
                  <td><strong>${esc(o.name)}</strong></td>
                  <td class="mono">${esc(o.email)}</td>
                  <td>${esc(TITLE_LABELS[o.title] || o.title)}</td>
                  <td>${esc(o.assignedClass || "Semua")}</td>
                  <td>${o.active ? `<span class="badge HADIR">Aktif</span>` : `<span class="badge ALPA">Nonaktif</span>`}</td>
                  <td>
                    <div class="btn-row">
                      <button class="btn sm outline" data-toggle-officer="${esc(o.id)}">${o.active ? "Nonaktifkan" : "Aktifkan"}</button>
                      <button class="btn sm danger" data-del-officer="${esc(o.id)}">Hapus</button>
                    </div>
                  </td>
                </tr>
              `).join("") || `<tr><td colspan="6" class="muted">Belum ada petugas terdaftar.</td></tr>`}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  return `
    <div class="page-header">
      <div>
        <h2>${canManage ? "Panel Admin" : "Panel Wali Kelas"}</h2>
        <p>Kelola data secara real-time tersinkron ke seluruh perangkat Android &amp; Web.</p>
      </div>
    </div>
    <div class="chip-row">
      ${tabs.map((t) => `<button class="chip ${state.adminTab === t.id ? "active" : ""}" data-admin-tab="${t.id}">${esc(t.label)}</button>`).join("")}
    </div>
    ${inner}
  `;
}

function renderReportsTab() {
  const students = visibleStudents();
  const filtered = filterByRange(visibleAttendance(), state.reportRange);
  const ranges = [
    { id: "TODAY", label: "Hari Ini" },
    { id: "WEEK", label: "7 Hari" },
    { id: "MONTH", label: "Bulan Ini" },
    { id: "ALL", label: "Semua" }
  ];
  const rows = students.map((student) => {
    const recs = filtered.filter((r) => r.studentId === student.id);
    const hadir = recs.filter((r) => r.status === "HADIR").length;
    const terlambat = recs.filter((r) => r.status === "TERLAMBAT").length;
    const izin = recs.filter((r) => r.status === "IZIN").length;
    const sakit = recs.filter((r) => r.status === "SAKIT").length;
    const alpa = recs.filter((r) => r.status === "ALPA").length;
    const total = recs.length;
    const pct = total ? ((hadir + terlambat) / total) * 100 : 0;
    return { student, hadir, terlambat, izin, sakit, alpa, total, pct };
  });
  const classes = Array.from(new Set(students.map((s) => s.className))).sort();
  const classSummaries = classes.map((cls) => {
    const clsRows = rows.filter((r) => r.student.className === cls);
    const sumH = clsRows.reduce((a, r) => a + r.hadir + r.terlambat, 0);
    const sumTot = clsRows.reduce((a, r) => a + r.total, 0);
    return { cls, count: clsRows.length, pct: sumTot ? (sumH / sumTot) * 100 : 0 };
  });

  window.__lastReportRows = rows;
  return `
    <div class="page-header">
      <div>
        <h2>Laporan &amp; Persentase</h2>
        <p>Rekap real-time berdasarkan periode.</p>
      </div>
      <div class="btn-row no-print">
        <button class="btn sm soft" id="btn-export-report-csv">Ekspor CSV</button>
        <button class="btn sm outline" onclick="window.print()">Cetak / PDF</button>
      </div>
    </div>
    <div class="chip-row no-print">
      ${ranges.map((r) => `<button class="chip ${state.reportRange === r.id ? "active" : ""}" data-range="${r.id}">${esc(r.label)}</button>`).join("")}
    </div>
    <div class="two-col" style="margin-bottom:14px;">
      ${classSummaries.map((c) => `
        <div class="card" style="margin:0;">
          <div style="display:flex;justify-content:space-between;"><strong>${esc(c.cls)}</strong><strong style="color:var(--primary);">${c.pct.toFixed(1)}%</strong></div>
          <div class="bar"><div style="width:${Math.min(100, c.pct)}%"></div></div>
          <span class="muted" style="font-size:12px;">${c.count} siswa</span>
        </div>
      `).join("")}
    </div>
    <div class="table-wrap">
      <table>
        <thead><tr><th>NIPD</th><th>Nama</th><th>Kelas</th><th>H</th><th>T</th><th>I</th><th>S</th><th>A</th><th>%</th></tr></thead>
        <tbody>
          ${rows.map((r) => `
            <tr>
              <td class="mono">${esc(r.student.nis)}</td>
              <td><strong>${esc(r.student.name)}</strong></td>
              <td>${esc(r.student.className)}</td>
              <td>${r.hadir}</td><td>${r.terlambat}</td><td>${r.izin}</td><td>${r.sakit}</td><td>${r.alpa}</td>
              <td><strong style="color:var(--primary);">${r.pct.toFixed(1)}%</strong></td>
            </tr>
          `).join("") || `<tr><td colspan="9" class="muted">Belum ada data.</td></tr>`}
        </tbody>
      </table>
    </div>
  `;
}

function renderHistoryTab(ws) {
  return `
    <div class="page-header">
      <div>
        <h2>Riwayat Absensi</h2>
        <p>${visibleAttendance().length} catatan tersinkron real-time.</p>
      </div>
    </div>
    <div class="card">${renderAttendanceTable(visibleAttendance(), true, ws.canManageSchool)}</div>
  `;
}

function renderAttendanceTable(records, allowDelete = false, isAdmin = false) {
  if (!records.length) return `<p class="muted">Belum ada riwayat absensi.</p>`;
  return `
    <div class="table-wrap">
      <table>
        <thead><tr><th>Tanggal</th><th>Jam</th><th>Siswa</th><th>Kelas</th><th>Status</th><th>Metode</th><th>Petugas</th>${allowDelete ? "<th>Aksi</th>" : ""}</tr></thead>
        <tbody>
          ${records.map((r) => `
            <tr>
              <td class="mono">${esc(r.dateKey)}</td>
              <td class="mono">${esc(r.timeText)}</td>
              <td><strong>${esc(r.studentName)}</strong><br/><span class="mono muted">${esc(r.studentNis)}</span></td>
              <td>${esc(r.className)}</td>
              <td><span class="badge ${esc(r.status)}">${esc(r.status)}</span></td>
              <td>${esc(r.method)}</td>
              <td>${esc(r.recordedByName || "-")}<br/><span class="muted" style="font-size:11px;">${esc(r.recordedByRole || "")}</span></td>
              ${allowDelete ? `<td>${(isAdmin || r.recordedByUid === state.user?.uid) ? `<button class="btn sm danger" data-del-att="${esc(r.id)}">Hapus</button>` : "-"}</td>` : ""}
            </tr>
          `).join("")}
        </tbody>
      </table>
    </div>
  `;
}

function renderStudentPortal(ws) {
  const s = state.ownStudent;
  if (!s) {
    return `<div class="card"><h3>Memuat profil siswa...</h3><p class="muted">Jika tautan akun direset oleh Admin, silakan keluar dan gabung ulang.</p><button class="btn outline" id="btn-leave-school">Keluar dari Sekolah</button></div>`;
  }
  const recs = state.ownAttendance;
  const h = recs.filter((r) => r.status === "HADIR").length;
  const t = recs.filter((r) => r.status === "TERLAMBAT").length;
  const i = recs.filter((r) => r.status === "IZIN").length;
  const sk = recs.filter((r) => r.status === "SAKIT").length;
  const a = recs.filter((r) => r.status === "ALPA").length;
  const pct = recs.length ? ((h + t) / recs.length) * 100 : 0;

  if (state.tab === "qr") {
    return `
      <div class="page-header"><div><h2>Kartu QR Saya</h2><p>Download ulang kartu QR PNG atau tunjukkan saat absensi.</p></div></div>
      <div class="qr-card">
        <div class="qr-card-head"><strong>${esc(state.settings.schoolName)}</strong><span>KARTU ABSENSI SISWA • HADIRKU</span></div>
        <div class="qr-box"><canvas id="student-qr-canvas" width="220" height="220"></canvas></div>
        <div class="qr-card-body">
          <h3 style="margin:6px 0 2px;">${esc(s.name)}</h3>
          <div style="color:var(--primary);font-weight:700;margin-bottom:8px;">${esc(s.className)}</div>
          <div class="mono muted">NIPD: ${esc(s.nis)}${s.nisn ? `<br/>NISN: ${esc(s.nisn)}` : ""}</div>
        </div>
      </div>
      <div class="btn-row" style="justify-content:center;">
        <button class="btn" id="btn-download-own-qr">Download Kartu QR (PNG)</button>
      </div>
    `;
  }

  if (state.tab === "profile") {
    return `
      <div class="page-header"><div><h2>Profil Siswa</h2><p>NIPD, NISN, dan kelas dikelola oleh Admin.</p></div></div>
      <div class="card" style="max-width:580px;">
        <div class="user-pill" style="margin-bottom:14px;">
          <strong>${esc(s.className)} • NIPD ${esc(s.nis)}${s.nisn ? ` • NISN ${esc(s.nisn)}` : ""}</strong>
          <span>Email Google: ${esc(state.user.email || s.linkedEmail || "")}</span>
        </div>
        <div class="field"><label>Nama Lengkap</label><input id="pf-name" value="${esc(s.name)}" /></div>
        <div class="field"><label>No. HP Siswa</label><input id="pf-phone" value="${esc(s.phone || "")}" /></div>
        <div class="field"><label>No. HP Orang Tua / Wali</label><input id="pf-parent" value="${esc(s.parentPhone || "")}" /></div>
        <div class="field"><label>Alamat</label><textarea id="pf-addr" rows="2">${esc(s.address || "")}</textarea></div>
        <div class="field"><label>Bio / Catatan</label><textarea id="pf-bio" rows="2">${esc(s.bio || "")}</textarea></div>
        <button class="btn" id="btn-save-student-profile">Simpan Profil</button>
      </div>
    `;
  }

  return `
    <div class="hero">
      <div>
        <span class="hero-badge">AKUN SISWA • ${esc(ws.schoolCode)}</span>
        <h1>${esc(s.name)}</h1>
        <p>${esc(s.className)} • NIPD ${esc(s.nis)} • ${esc(state.settings.schoolName)}</p>
      </div>
      <div class="ring-wrap" style="--pct:${pct.toFixed(0)}%">
        <div class="ring-inner"><strong>${pct.toFixed(0)}%</strong><span>Hadir</span></div>
      </div>
    </div>
    <div class="kpi-grid">
      <div class="kpi green"><div class="val">${h}</div><div class="lbl">Hadir</div></div>
      <div class="kpi amber"><div class="val">${t}</div><div class="lbl">Terlambat</div></div>
      <div class="kpi"><div class="val">${i}</div><div class="lbl">Izin</div></div>
      <div class="kpi"><div class="val">${sk}</div><div class="lbl">Sakit</div></div>
      <div class="kpi red"><div class="val">${a}</div><div class="lbl">Alpa</div></div>
    </div>
    <div class="card">
      <h3>Riwayat Kehadiran Saya</h3>
      ${renderAttendanceTable(recs, false)}
    </div>
  `;
}

/* ==================== EVENTS & ACTIONS ==================== */
function bindCommonEvents() {
  document.querySelectorAll("[data-nav]").forEach((btn) => {
    btn.addEventListener("click", () => { stopScanner(); state.tab = btn.dataset.nav; render(); });
  });
  document.getElementById("btn-sign-out")?.addEventListener("click", () => signOut(auth));
  document.getElementById("btn-open-join")?.addEventListener("click", openJoinModal);
  document.getElementById("home-join-btn")?.addEventListener("click", openJoinModal);
  document.getElementById("btn-leave-school")?.addEventListener("click", leaveSchool);

  document.querySelectorAll("[data-scan-class]").forEach((b) => b.addEventListener("click", () => { state.scanClass = b.dataset.scanClass; render(); }));
  document.querySelectorAll("[data-admin-tab]").forEach((b) => b.addEventListener("click", () => { state.adminTab = b.dataset.adminTab; render(); }));
  document.querySelectorAll("[data-stu-class]").forEach((b) => b.addEventListener("click", () => { state.studentClass = b.dataset.stuClass; render(); }));
  document.querySelectorAll("[data-range]").forEach((b) => b.addEventListener("click", () => { state.reportRange = b.dataset.range; render(); }));

  document.getElementById("inp-search-student")?.addEventListener("input", (e) => {
    state.studentSearch = e.target.value;
    render();
    const el = document.getElementById("inp-search-student");
    if (el) { el.focus(); el.setSelectionRange(el.value.length, el.value.length); }
  });

  document.getElementById("btn-start-scan")?.addEventListener("click", startScanner);
  document.getElementById("btn-stop-scan")?.addEventListener("click", stopScanner);
  document.getElementById("btn-nipd-submit")?.addEventListener("click", () => {
    const val = normalizeQr(document.getElementById("manual-nipd").value);
    const match = visibleStudents().find((s) => effectiveQr(s.qrCode, s.nis).toLowerCase() === val.toLowerCase() || s.nis.toLowerCase() === val.toLowerCase());
    if (!match) return toast(`Siswa dengan NIPD "${val}" tidak ditemukan.`);
    recordAttendance(match, computeStatus(state.settings), "QR", true);
    document.getElementById("manual-nipd").value = "";
  });

  document.querySelectorAll("[data-mark]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const stu = visibleStudents().find((s) => s.id === btn.dataset.mark);
      if (stu) recordAttendance(stu, btn.dataset.status, "MANUAL", false);
    });
  });

  document.getElementById("btn-save-settings")?.addEventListener("click", saveSchoolSettings);
  document.getElementById("btn-add-student")?.addEventListener("click", () => openStudentModal(null));
  document.querySelectorAll("[data-edit-student]").forEach((b) => b.addEventListener("click", () => openStudentModal(state.students.find((s) => s.id === b.dataset.editStudent))));
  document.querySelectorAll("[data-del-student]").forEach((b) => b.addEventListener("click", () => deleteStudent(b.dataset.delStudent)));
  document.querySelectorAll("[data-reset-link]").forEach((b) => b.addEventListener("click", () => resetStudentLink(b.dataset.resetLink)));
  document.querySelectorAll("[data-qr-student]").forEach((b) => b.addEventListener("click", () => {
    const s = state.students.find((x) => x.id === b.dataset.qrStudent);
    if (s) downloadPrintableQrCard(s, state.settings.schoolName);
  }));

  document.getElementById("inp-import-students")?.addEventListener("change", async (e) => {
    const f = e.target.files?.[0];
    if (!f) return;
    await importStudents(parseStudentsCsv(await f.text()));
  });
  document.getElementById("btn-export-students")?.addEventListener("click", () => downloadText("data_siswa_hadirku.csv", exportStudentsCsv(visibleStudents())));

  document.getElementById("btn-add-teacher")?.addEventListener("click", openTeacherModal);
  document.querySelectorAll("[data-del-teacher]").forEach((b) => b.addEventListener("click", () => deleteDocByPath("teachers", b.dataset.delTeacher, "Data guru dihapus.")));
  document.getElementById("inp-import-teachers")?.addEventListener("change", async (e) => {
    const f = e.target.files?.[0];
    if (!f) return;
    await importTeachers(parseTeachersCsv(await f.text()));
  });
  document.getElementById("btn-export-teachers")?.addEventListener("click", () => downloadText("data_guru_hadirku.csv", exportTeachersCsv(state.teachers)));

  document.getElementById("btn-gen-code")?.addEventListener("click", regenerateSchoolCode);
  document.getElementById("btn-copy-code")?.addEventListener("click", async () => {
    await navigator.clipboard.writeText(activeWorkspace().schoolCode);
    toast("Kode Sekolah disalin.");
  });
  document.getElementById("btn-add-officer")?.addEventListener("click", openOfficerModal);
  document.querySelectorAll("[data-toggle-officer]").forEach((b) => b.addEventListener("click", () => toggleOfficer(b.dataset.toggleOfficer)));
  document.querySelectorAll("[data-del-officer]").forEach((b) => b.addEventListener("click", () => deleteDocByPath("officers", b.dataset.delOfficer, "Petugas dihapus.")));
  document.querySelectorAll("[data-del-att]").forEach((b) => b.addEventListener("click", () => deleteDocByPath("attendance", b.dataset.delAtt, "Riwayat absensi dihapus.")));
  document.getElementById("btn-export-report-csv")?.addEventListener("click", () => downloadText("laporan_absensi_hadirku.csv", exportReportCsv(state.reportRange, window.__lastReportRows || [])));

  document.getElementById("btn-download-own-qr")?.addEventListener("click", () => {
    if (state.ownStudent) downloadPrintableQrCard(state.ownStudent, state.settings.schoolName);
  });
  document.getElementById("btn-save-student-profile")?.addEventListener("click", saveOwnStudentProfile);
}

/* ==================== FIRESTORE WRITES ==================== */
async function saveSchoolSettings() {
  const ws = activeWorkspace();
  const [hh, mm] = (document.getElementById("set-cut").value || "07:15").split(":").map(Number);
  const payload = {
    userId: ws.ownerId,
    schoolName: (document.getElementById("set-name").value.trim() || "SMK Kesehatan Nusantara").slice(0, 100),
    latitude: Number(document.getElementById("set-lat").value) || -6.2088,
    longitude: Number(document.getElementById("set-lon").value) || 106.8456,
    radiusMeters: Math.min(5000, Math.max(20, Math.round(Number(document.getElementById("set-rad").value) || 150))),
    lateAfterHour: Number.isFinite(hh) ? hh : 7,
    lateAfterMinute: Number.isFinite(mm) ? mm : 15,
    updatedAt: serverTimestamp()
  };
  const ref = doc(db, "users", ws.ownerId, "settings", "school");
  const snap = await getDoc(ref);
  try {
    if (snap.exists()) await updateDoc(ref, payload);
    else await setDoc(ref, { ...payload, createdAt: serverTimestamp() });
    toast("Pengaturan sekolah disimpan.");
  } catch (e) { toast(`Gagal simpan: ${e.message}`); }
}

async function recordAttendance(student, status, method, qrVerified) {
  const ws = activeWorkspace();
  const id = sanitizeDocId("att", `${todayKey()}_${student.nis}_${Date.now()}`);
  try {
    await setDoc(doc(db, "users", ws.ownerId, "attendance", id), {
      userId: ws.ownerId,
      studentId: student.id,
      studentName: student.name,
      studentNis: student.nis,
      className: student.className,
      dateKey: todayKey(),
      timeText: nowTimeText(),
      status,
      method,
      locationVerified: false,
      faceVerified: false,
      qrVerified: !!qrVerified,
      recordedByUid: state.user.uid,
      recordedByName: ws.officerName,
      recordedByRole: TITLE_LABELS[ws.title] || ws.title,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    toast(`Absensi ${student.name} tercatat (${status}).`);
  } catch (e) { toast(`Gagal simpan absensi: ${e.message}`); }
}

async function deleteDocByPath(sub, id, okMsg) {
  try {
    await deleteDoc(doc(db, "users", activeWorkspace().ownerId, sub, id));
    toast(okMsg);
  } catch (e) { toast(`Gagal hapus: ${e.message}`); }
}

async function deleteStudent(id) {
  const stu = state.students.find((s) => s.id === id);
  if (!stu || !confirm(`Hapus siswa "${stu.name}"?`)) return;
  await deleteDocByPath("students", id, `Siswa "${stu.name}" dihapus.`);
}

async function resetStudentLink(id) {
  const stu = state.students.find((s) => s.id === id);
  if (!stu || !confirm(`Reset tautan akun Google dari "${stu.name}"?`)) return;
  const ws = activeWorkspace();
  try {
    const batch = writeBatch(db);
    if (stu.linkedUid) {
      batch.delete(doc(db, "users", ws.ownerId, "studentMembers", stu.linkedUid));
    }
    batch.update(doc(db, "users", ws.ownerId, "students", stu.id), {
      linkedUid: "",
      linkedEmail: "",
      updatedAt: serverTimestamp()
    });
    await batch.commit();
    toast(`Tautan akun ${stu.name} direset.`);
  } catch (e) { toast(`Gagal reset tautan: ${e.message}`); }
}

async function importStudents(rows) {
  if (!rows.length) return toast("Tidak ada baris siswa valid di CSV.");
  const ownerId = activeWorkspace().ownerId;
  try {
    for (let i = 0; i < rows.length; i += 170) {
      const batch = writeBatch(db);
      for (const r of rows.slice(i, i + 170)) {
        const sid = sanitizeDocId("stu", r.nipd);
        batch.set(doc(db, "users", ownerId, "students", sid), {
          userId: ownerId,
          nis: r.nipd,
          nisn: r.nisn || "",
          name: r.name,
          className: r.className,
          qrCode: r.nipd,
          faceEnrolled: false,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        }, { merge: true });
        if (r.nisn) {
          batch.set(doc(db, "users", ownerId, "studentRegistry", studentRegistryKey(r.nipd, r.nisn)), {
            ownerId,
            studentId: sid,
            nis: r.nipd,
            nisn: r.nisn,
            name: r.name,
            className: r.className,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp()
          }, { merge: true });
        }
      }
      await batch.commit();
    }
    toast(`Berhasil impor ${rows.length} siswa.`);
  } catch (e) { toast(`Gagal impor siswa: ${e.message}`); }
}

async function importTeachers(rows) {
  if (!rows.length) return toast("Tidak ada baris guru valid di CSV.");
  const ownerId = activeWorkspace().ownerId;
  try {
    for (let i = 0; i < rows.length; i += 300) {
      const batch = writeBatch(db);
      for (const r of rows.slice(i, i + 300)) {
        const tid = sanitizeDocId("tch", r.nip);
        batch.set(doc(db, "users", ownerId, "teachers", tid), {
          userId: ownerId,
          nip: r.nip,
          name: r.name,
          role: r.role,
          homeroomClass: r.homeroomClass || "",
          email: r.email || "",
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        }, { merge: true });
      }
      await batch.commit();
    }
    toast(`Berhasil impor ${rows.length} guru.`);
  } catch (e) { toast(`Gagal impor guru: ${e.message}`); }
}

async function regenerateSchoolCode() {
  const ws = activeWorkspace();
  if (!ws.isOwner) return;
  const newCode = generateSchoolCode();
  try {
    if (ws.schoolCode) {
      try { await deleteDoc(doc(db, "schoolCodes", ws.schoolCode)); } catch {}
    }
    await setDoc(doc(db, "schoolCodes", newCode), {
      ownerId: ws.ownerId,
      schoolName: state.settings.schoolName || "Sekolah",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    const profRef = doc(db, "users", state.user.uid, "profile", "workspace");
    const profSnap = await getDoc(profRef);
    const profPayload = {
      userId: state.user.uid,
      activeOwnerId: state.user.uid,
      schoolCode: newCode,
      officerId: "owner",
      officerName: ws.officerName,
      title: "ADMIN",
      updatedAt: serverTimestamp()
    };
    if (profSnap.exists()) await updateDoc(profRef, profPayload);
    else await setDoc(profRef, { ...profPayload, createdAt: serverTimestamp() });
    toast(`Kode Sekolah baru: ${newCode}`);
  } catch (e) { toast(`Gagal buat kode: ${e.message}`); }
}

async function toggleOfficer(id) {
  const o = state.officers.find((x) => x.id === id);
  if (!o) return;
  try {
    await updateDoc(doc(db, "users", activeWorkspace().ownerId, "officers", id), {
      active: !o.active,
      updatedAt: serverTimestamp()
    });
    toast(`Status ${o.name} diperbarui.`);
  } catch (e) { toast(`Gagal ubah status: ${e.message}`); }
}

async function saveOwnStudentProfile() {
  const ws = activeWorkspace();
  const name = document.getElementById("pf-name").value.trim();
  if (name.length < 2) return toast("Nama minimal 2 karakter.");
  try {
    await updateDoc(doc(db, "users", ws.ownerId, "students", ws.studentId), {
      name,
      phone: document.getElementById("pf-phone").value.trim().slice(0, 30),
      parentPhone: document.getElementById("pf-parent").value.trim().slice(0, 30),
      address: document.getElementById("pf-addr").value.trim().slice(0, 200),
      bio: document.getElementById("pf-bio").value.trim().slice(0, 200),
      updatedAt: serverTimestamp()
    });
    toast("Profil berhasil diperbarui.");
  } catch (e) { toast(`Gagal simpan profil: ${e.message}`); }
}

async function leaveSchool() {
  const ws = activeWorkspace();
  try {
    if (!ws.isOwner) {
      const col = ws.isStudentPortal ? "studentMembers" : "members";
      try { await deleteDoc(doc(db, "users", ws.ownerId, col, state.user.uid)); } catch {}
    }
    await deleteDoc(doc(db, "users", state.user.uid, "profile", "workspace"));
    toast("Berhasil keluar dari sekolah.");
  } catch (e) { toast(`Gagal keluar: ${e.message}`); }
}

/* ==================== MODALS ==================== */
function closeModal() { modalRoot.innerHTML = ""; }

function openJoinModal() {
  let mode = "officer";
  const draw = () => {
    modalRoot.innerHTML = `
      <div class="modal-backdrop" id="mb">
        <div class="modal">
          <h3>Gabung Sekolah</h3>
          <div class="chip-row">
            <button class="chip ${mode === "officer" ? "active" : ""}" id="m-off">Petugas</button>
            <button class="chip ${mode === "student" ? "active" : ""}" id="m-stu">Siswa</button>
          </div>
          <div class="field"><label>Kode Sekolah</label><input id="j-code" placeholder="Mis. HK7M2P" /></div>
          ${mode === "student" ? `
            <div class="field"><label>NIPD</label><input id="j-nipd" placeholder="Mis. 24.25.10.001" /></div>
            <div class="field"><label>NISN</label><input id="j-nisn" placeholder="Mis. 0094701443" /></div>
          ` : `<p class="muted" style="font-size:12px;">Email Google (${esc(state.user.email)}) harus sudah didaftarkan oleh Admin sebagai petugas.</p>`}
          <div class="btn-row" style="justify-content:flex-end;">
            <button class="btn outline sm" id="j-cancel">Batal</button>
            <button class="btn sm" id="j-submit">Gabung</button>
          </div>
        </div>
      </div>
    `;
    document.getElementById("m-off").onclick = () => { mode = "officer"; draw(); };
    document.getElementById("m-stu").onclick = () => { mode = "student"; draw(); };
    document.getElementById("j-cancel").onclick = closeModal;
    document.getElementById("j-submit").onclick = async () => {
      const code = document.getElementById("j-code").value.trim().toUpperCase();
      if (code.length < 4) return toast("Kode sekolah minimal 4 karakter.");
      try {
        const codeSnap = await getDoc(doc(db, "schoolCodes", code));
        if (!codeSnap.exists()) return toast("Kode Sekolah tidak ditemukan.");
        const ownerId = codeSnap.data().ownerId;
        const emailLower = (state.user.email || "").toLowerCase();

        if (mode === "student") {
          const nipd = document.getElementById("j-nipd").value.trim();
          const nisn = document.getElementById("j-nisn").value.trim();
          if (!nipd || !nisn) return toast("NIPD dan NISN wajib diisi.");
          const regKey = studentRegistryKey(nipd, nisn);
          const regSnap = await getDoc(doc(db, "users", ownerId, "studentRegistry", regKey));
          if (!regSnap.exists()) return toast("Kombinasi NIPD & NISN tidak ditemukan.");
          const reg = regSnap.data();
          const profRef = doc(db, "users", state.user.uid, "profile", "workspace");
          const profSnap = await getDoc(profRef);
          const stuMemberRef = doc(db, "users", ownerId, "studentMembers", state.user.uid);
          const batch = writeBatch(db);
          batch.set(stuMemberRef, {
            ownerId,
            memberUid: state.user.uid,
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
          batch.update(doc(db, "users", ownerId, "students", reg.studentId), {
            linkedUid: state.user.uid,
            linkedEmail: emailLower,
            updatedAt: serverTimestamp()
          });
          const stuProfData = {
            userId: state.user.uid,
            activeOwnerId: ownerId,
            schoolCode: code,
            officerId: "student",
            officerName: reg.name,
            title: "SISWA",
            studentId: reg.studentId,
            studentNis: reg.nis,
            updatedAt: serverTimestamp()
          };
          if (profSnap.exists()) batch.update(profRef, stuProfData);
          else batch.set(profRef, { ...stuProfData, createdAt: serverTimestamp() });
          await batch.commit();
          toast(`Selamat datang, ${reg.name}!`);
        } else {
          const q = query(collection(db, "users", ownerId, "officers"), where("email", "==", emailLower));
          const offSnap = await getDocs(q);
          const officerDoc = offSnap.docs.find((d) => d.data().active === true);
          if (!officerDoc) return toast("Email Google Anda belum terdaftar sebagai petugas aktif.");
          const o = officerDoc.data();
          const memberPayload = {
            ownerId,
            memberUid: state.user.uid,
            officerId: officerDoc.id,
            email: emailLower,
            name: o.name,
            title: o.title,
            active: true,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp()
          };
          if (o.assignedClass) memberPayload.assignedClass = o.assignedClass;
          const profilePayload = {
            userId: state.user.uid,
            activeOwnerId: ownerId,
            schoolCode: code,
            officerId: officerDoc.id,
            officerName: o.name,
            title: o.title,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp()
          };
          if (o.assignedClass) profilePayload.assignedClass = o.assignedClass;
          const profRef = doc(db, "users", state.user.uid, "profile", "workspace");
          const profSnap = await getDoc(profRef);
          const batch = writeBatch(db);
          batch.set(doc(db, "users", ownerId, "members", state.user.uid), memberPayload);
          if (profSnap.exists()) {
            const { createdAt: _ignore, ...updateData } = profilePayload;
            batch.update(profRef, updateData);
          } else {
            batch.set(profRef, profilePayload);
          }
          await batch.commit();
          toast(`Terhubung sebagai ${TITLE_LABELS[o.title] || o.title}.`);
        }
        closeModal();
      } catch (e) { toast(`Gagal bergabung: ${e.message}`); }
    };
  };
  draw();
}

function openStudentModal(existing) {
  modalRoot.innerHTML = `
    <div class="modal-backdrop">
      <div class="modal">
        <h3>${existing ? "Ubah Data Siswa" : "Tambah Siswa"}</h3>
        <div class="field"><label>NIPD</label><input id="s-nis" value="${esc(existing?.nis || "")}" /></div>
        <div class="field"><label>NISN</label><input id="s-nisn" value="${esc(existing?.nisn || "")}" /></div>
        <div class="field"><label>Nama Lengkap</label><input id="s-name" value="${esc(existing?.name || "")}" /></div>
        <div class="field"><label>Kelas</label><input id="s-cls" value="${esc(existing?.className || "")}" /></div>
        <div class="btn-row" style="justify-content:flex-end;">
          <button class="btn outline sm" id="s-cancel">Batal</button>
          <button class="btn sm" id="s-save">Simpan</button>
        </div>
      </div>
    </div>
  `;
  document.getElementById("s-cancel").onclick = closeModal;
  document.getElementById("s-save").onclick = async () => {
    const nis = document.getElementById("s-nis").value.trim();
    const nisn = document.getElementById("s-nisn").value.trim();
    const name = document.getElementById("s-name").value.trim();
    const className = document.getElementById("s-cls").value.trim();
    if (!nis || name.length < 2 || !className) return toast("NIPD, nama, dan kelas wajib diisi.");
    const ownerId = activeWorkspace().ownerId;
    const sid = existing ? existing.id : sanitizeDocId("stu", nis);
    try {
      const batch = writeBatch(db);
      const data = {
        userId: ownerId,
        nis, nisn, name, className,
        qrCode: nis,
        faceEnrolled: existing?.faceEnrolled || false,
        updatedAt: serverTimestamp()
      };
      if (existing) batch.update(doc(db, "users", ownerId, "students", sid), data);
      else batch.set(doc(db, "users", ownerId, "students", sid), { ...data, createdAt: serverTimestamp() });
      if (nisn) {
        batch.set(doc(db, "users", ownerId, "studentRegistry", studentRegistryKey(nis, nisn)), {
          ownerId, studentId: sid, nis, nisn, name, className,
          createdAt: serverTimestamp(), updatedAt: serverTimestamp()
        }, { merge: true });
      }
      await batch.commit();
      closeModal();
      toast("Data siswa disimpan.");
    } catch (e) { toast(`Gagal simpan: ${e.message}`); }
  };
}

function openTeacherModal() {
  modalRoot.innerHTML = `
    <div class="modal-backdrop">
      <div class="modal">
        <h3>Tambah Guru</h3>
        <div class="field"><label>NIP</label><input id="t-nip" /></div>
        <div class="field"><label>Nama Guru</label><input id="t-name" /></div>
        <div class="field"><label>Role</label><select id="t-role"><option value="WALAS">Wali Kelas</option><option value="GURU">Guru</option><option value="ADMIN">Admin</option></select></div>
        <div class="field"><label>Kelas Binaan</label><input id="t-cls" /></div>
        <div class="field"><label>Email</label><input id="t-email" /></div>
        <div class="btn-row" style="justify-content:flex-end;">
          <button class="btn outline sm" id="t-cancel">Batal</button>
          <button class="btn sm" id="t-save">Simpan</button>
        </div>
      </div>
    </div>
  `;
  document.getElementById("t-cancel").onclick = closeModal;
  document.getElementById("t-save").onclick = async () => {
    const nip = document.getElementById("t-nip").value.trim();
    const name = document.getElementById("t-name").value.trim();
    if (!nip || name.length < 2) return toast("NIP dan nama wajib diisi.");
    const ownerId = activeWorkspace().ownerId;
    try {
      await setDoc(doc(db, "users", ownerId, "teachers", sanitizeDocId("tch", nip)), {
        userId: ownerId,
        nip,
        name,
        role: document.getElementById("t-role").value,
        homeroomClass: document.getElementById("t-cls").value.trim(),
        email: document.getElementById("t-email").value.trim().toLowerCase(),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      closeModal();
      toast("Data guru disimpan.");
    } catch (e) { toast(`Gagal simpan: ${e.message}`); }
  };
}

function openOfficerModal() {
  modalRoot.innerHTML = `
    <div class="modal-backdrop">
      <div class="modal">
        <h3>Tambah Petugas</h3>
        <div class="field"><label>Nama Petugas</label><input id="o-name" /></div>
        <div class="field"><label>Email Google Petugas</label><input id="o-email" placeholder="nama@gmail.com" /></div>
        <div class="field"><label>Jabatan</label><select id="o-title">
          <option value="KETUA_KELAS">Ketua Kelas</option>
          <option value="WAKIL_KETUA">Wakil Ketua</option>
          <option value="SEKRETARIS">Sekretaris</option>
          <option value="PENGURUS">Pengurus Kelas</option>
          <option value="WALAS">Wali Kelas</option>
          <option value="ADMIN">Admin</option>
        </select></div>
        <div class="field"><label>Kelas Tugas (kosongkan jika Admin)</label><input id="o-cls" placeholder="Mis. XII Asisten Farmasi" /></div>
        <div class="btn-row" style="justify-content:flex-end;">
          <button class="btn outline sm" id="o-cancel">Batal</button>
          <button class="btn sm" id="o-save">Simpan</button>
        </div>
      </div>
    </div>
  `;
  document.getElementById("o-cancel").onclick = closeModal;
  document.getElementById("o-save").onclick = async () => {
    const name = document.getElementById("o-name").value.trim();
    const email = document.getElementById("o-email").value.trim().toLowerCase();
    const title = document.getElementById("o-title").value;
    const assignedClass = document.getElementById("o-cls").value.trim();
    if (name.length < 2 || !email.includes("@")) return toast("Nama dan email Google valid wajib diisi.");
    if (title !== "ADMIN" && !assignedClass) return toast("Kelas tugas wajib diisi untuk non-Admin.");
    const ownerId = activeWorkspace().ownerId;
    const payload = {
      userId: ownerId, name, email, title, active: true,
      createdAt: serverTimestamp(), updatedAt: serverTimestamp()
    };
    if (title !== "ADMIN" && assignedClass) payload.assignedClass = assignedClass;
    try {
      await setDoc(doc(db, "users", ownerId, "officers", sanitizeDocId("off", email)), payload);
      closeModal();
      toast("Petugas disimpan.");
    } catch (e) { toast(`Gagal simpan: ${e.message}`); }
  };
}

/* ==================== CAMERA QR SCANNER ==================== */
async function startScanner() {
  const video = document.getElementById("scanner-video");
  if (!video) return;
  if (!("BarcodeDetector" in window)) {
    return toast("Browser ini belum mendukung BarcodeDetector. Gunakan Chrome/Edge atau input NIPD manual.");
  }
  try {
    scanStream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } });
    video.srcObject = scanStream;
    video.classList.remove("hidden");
    await video.play();
    const detector = new window.BarcodeDetector({ formats: ["qr_code"] });
    let lastCode = "";
    let lastTs = 0;
    scanTimer = setInterval(async () => {
      try {
        const codes = await detector.detect(video);
        if (codes.length) {
          const raw = normalizeQr(codes[0].rawValue);
          const now = Date.now();
          if (raw && (raw !== lastCode || now - lastTs > 4000)) {
            lastCode = raw;
            lastTs = now;
            const match = visibleStudents().find((s) => effectiveQr(s.qrCode, s.nis).toLowerCase() === raw.toLowerCase() || s.nis.toLowerCase() === raw.toLowerCase());
            if (match) await recordAttendance(match, computeStatus(state.settings), "QR", true);
            else toast(`QR "${raw}" tidak terdaftar.`);
          }
        }
      } catch {}
    }, 350);
  } catch (e) { toast(`Kamera gagal dibuka: ${e.message}`); }
}

function stopScanner() {
  clearInterval(scanTimer);
  scanTimer = null;
  if (scanStream) {
    scanStream.getTracks().forEach((t) => t.stop());
    scanStream = null;
  }
  const video = document.getElementById("scanner-video");
  if (video) { video.srcObject = null; video.classList.add("hidden"); }
}

/* ==================== BOOT ==================== */
(async function boot() {
  const cfg = await loadFirebaseConfig();
  if (cfg) initFirebase(cfg);
  else render();
})();
