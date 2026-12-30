import React, { useEffect, useMemo, useRef, useState } from "https://esm.sh/react@18.3.1";
import { createRoot } from "https://esm.sh/react-dom@18.3.1/client";
import { JoinSchoolModal, NavIcon, QrCardModal, SchoolLogo, html } from "./components.js";
import { OnlinePresenceModal } from "./components-presence.js";
import { ComposeMessageModal, InboxModal, ReplyMessageModal } from "./views-messages.js";
import { ShowQrSessionModal, StaffProfilePhotoModal, StudentScanQrModal } from "./views-qr-session.js";
import { StudentPklCheckInModal } from "./views-pkl.js";
import { computePklStatus } from "./pkl-utils.js";
import {
  DEFAULT_META,
  DEFAULT_SETTINGS,
  TITLE_LABELS,
  autoJoinByEmail,
  bulkAssignExamRoom,
  bulkAssignExamRoomMap,
  bulkPrelinkStudentEmails,
  bulkRecordAttendance,
  bulkSaveOfficers,
  clearLocalConfig,
  computeWorkspace,
  createQrSession,
  deleteAttendanceRecordsBatch,
  deleteEntity,
  deleteOfficer,
  deleteSchoolMessage,
  fetchStudentWorkspaceData,
  hasOwnSchoolData,
  heartbeatPresence,
  importStudentsBatch,
  importTeachersBatch,
  initFirebaseServices,
  isAutoJoinDismissed,
  joinAsOfficer,
  joinAsStudent,
  leaveSchool,
  loadLoginBrandingCache,
  loadSavedConfig,
  loginWithGoogle,
  logoutGoogle,
  markAllMessagesRead,
  markMessageRead,
  markPresenceOffline,
  recordAttendance,
  regenerateSchoolCode,
  replyToSchoolMessage,
  resetStudentAccountLink,
  restoreSchoolBackup,
  saveConfigLocally,
  saveLoginBrandingCache,
  saveOfficer,
  saveSchoolSettings,
  saveUserAvatar,
  sendSchoolMessage,
  setAutoJoinDismissed,
  setStudentAccountEmail,
  studentCheckInByQrSession,
  studentSelfCheckInPkl,
  subscribeProfile,
  subscribeQrSessions,
  subscribeUserAvatar,
  subscribeWorkspace,
  syncStudentEmailInvites,
  syncTeacherEmailInvites,
  toggleOfficerActive,
  updateAttendanceRecord,
  updateOwnStudentProfile,
  updateQrSession,
  upsertExamSchedule,
  upsertPresenceLogin,
  upsertStudent,
  upsertSubject,
  upsertTeacher,
  watchAuth
} from "./firebase-service.js";
import { DISTINCT_CLASSES, INITIAL_STUDENTS } from "./initial-students.js";
import {
  buildLoginGreeting,
  calculateDistanceMeters,
  formatClassList,
  generateQrSessionToken,
  getHolidayGreeting,
  matchesAssignedClass,
  parseCheckInQrPayload,
  parseClassList,
  resolveFontStack,
  safeLogoSrc,
  timeGreetingId,
  todayKey
} from "./qr-csv.js";
import { AdminView } from "./views-admin.js";
import { CheckInView } from "./views-checkin.js";
import { ExamCardModal } from "./views-exam.js";
import { KioskView } from "./views-kiosk.js";
import { BulkAttendanceModal, HistoryView, HomeView, ReportsView, WalasView } from "./views-staff.js";
import { StudentPortal } from "./views-student.js";
import { UnregisteredAccountScreen } from "./views-unregistered.js";

function App() {
  const [configReady, setConfigReady] = useState(false);
  const [booting, setBooting] = useState(true);
  const [user, setUser] = useState(null);
  const [profile, setProfile] = useState(null);
  const [settings, setSettings] = useState(DEFAULT_SETTINGS);
  const [settingsLoaded, setSettingsLoaded] = useState(false);
  const [cachedBranding, setCachedBranding] = useState(() => loadLoginBrandingCache());
  const [students, setStudents] = useState([]);
  const [teachers, setTeachers] = useState([]);
  const [officers, setOfficers] = useState([]);
  const [subjects, setSubjects] = useState([]);
  const [examSchedules, setExamSchedules] = useState([]);
  const [attendance, setAttendance] = useState([]);
  const [ownStudent, setOwnStudent] = useState(null);
  const [ownStudentStatus, setOwnStudentStatus] = useState("loading");
  const [ownStudentError, setOwnStudentError] = useState("");
  const [ownAttendance, setOwnAttendance] = useState([]);
  const [presences, setPresences] = useState([]);
  const [messages, setMessages] = useState([]);
  const [customAvatarUrl, setCustomAvatarUrl] = useState("");
  const [qrSessions, setQrSessions] = useState([]);

  const [tab, setTab] = useState("home");
  const [appMode, setAppMode] = useState("ADMIN"); // ADMIN | WALAS
  const [selectedClass, setSelectedClass] = useState(DISTINCT_CLASSES[0]);
  const [busy, setBusy] = useState(false);
  const [showJoin, setShowJoin] = useState(false);
  const [showKiosk, setShowKiosk] = useState(false);
  const [showQrSession, setShowQrSession] = useState(false);
  const [showStudentScanQr, setShowStudentScanQr] = useState(false);
  const [showStudentPkl, setShowStudentPkl] = useState(false);
  const [showStaffPhoto, setShowStaffPhoto] = useState(false);
  const [showHomeBulk, setShowHomeBulk] = useState(false);
  const [showMobileMenu, setShowMobileMenu] = useState(false);
  const [showPresence, setShowPresence] = useState(false);
  const [showInbox, setShowInbox] = useState(false);
  const [composeState, setComposeState] = useState({ open: false, target: null });
  const [replyTarget, setReplyTarget] = useState(null);
  const [welcomeDismissed, setWelcomeDismissed] = useState(false);
  const [qrStudent, setQrStudent] = useState(null);
  const [examCardTarget, setExamCardTarget] = useState(null);
  const [toastMsg, setToastMsg] = useState("");
  const [checkingRole, setCheckingRole] = useState(false);
  const [needsSchoolAccess, setNeedsSchoolAccess] = useState(false);
  const [workspaceRefresh, setWorkspaceRefresh] = useState(0);
  const activeUidRef = useRef("");
  const autoJoinTriedUid = useRef("");
  const autoJoinInFlight = useRef(false);
  const selfHealKeyRef = useRef("");
  const lastStudentKeyRef = useRef("");
  const lastPresenceKeyRef = useRef("");
  const greetingShownKeyRef = useRef("");
  const messagesInitRef = useRef(false);
  const seenMessageIdsRef = useRef(new Set());
  const [locationState, setLocationState] = useState({
    lat: null,
    lon: null,
    distanceMeters: null,
    withinRadius: false,
    locating: false,
    error: null
  });

  const toastTimer = useRef(null);
  const notify = (msg) => {
    setToastMsg(msg);
    clearTimeout(toastTimer.current);
    toastTimer.current = setTimeout(() => setToastMsg(""), 3200);
  };

  useEffect(() => {
    (async () => {
      const cfg = await loadSavedConfig();
      if (cfg) {
        initFirebaseServices(cfg);
        setConfigReady(true);
      }
      setBooting(false);
    })();
  }, []);

  useEffect(() => {
    if (!configReady) return;
    return watchAuth((u) => {
      setUser(u);
      setProfile(null);
      setSettingsLoaded(false);
      setCachedBranding(loadLoginBrandingCache());
      setStudents([]);
      setTeachers([]);
      setOfficers([]);
      setSubjects([]);
      setExamSchedules([]);
      setAttendance([]);
      setOwnStudent(null);
      setOwnStudentStatus("loading");
      setOwnStudentError("");
      setOwnAttendance([]);
      setPresences([]);
      setMessages([]);
      setCustomAvatarUrl("");
      setQrSessions([]);
      setShowQrSession(false);
      setShowStudentScanQr(false);
      setShowStaffPhoto(false);
      setShowInbox(false);
      setComposeState({ open: false, target: null });
      messagesInitRef.current = false;
      seenMessageIdsRef.current = new Set();
      setExamCardTarget(null);
      setShowKiosk(false);
      autoJoinTriedUid.current = "";
      autoJoinInFlight.current = false;
      selfHealKeyRef.current = "";
      lastStudentKeyRef.current = "";
      setWorkspaceRefresh(0);
      activeUidRef.current = u?.uid || "";
      setNeedsSchoolAccess(false);
      setCheckingRole(Boolean(u));
      setTab("home");
    });
  }, [configReady]);

  useEffect(() => {
    if (!configReady || !user) {
      setCheckingRole(false);
      setNeedsSchoolAccess(false);
      return;
    }
    const uid = user.uid;
    activeUidRef.current = uid;
    const verifyAccess = async (p) => {
      if (activeUidRef.current !== uid) return;
      const alreadyMember = Boolean(p?.activeOwnerId && p.activeOwnerId !== uid);
      if (alreadyMember) {
        setNeedsSchoolAccess(false);
        return;
      }
      const hasOwn = await hasOwnSchoolData(uid);
      if (activeUidRef.current !== uid) return;
      setNeedsSchoolAccess(!hasOwn);
    };
    return subscribeProfile(
      uid,
      (p) => {
        setProfile(p);
        const isSelfDefaultAdmin = !p || (p.activeOwnerId === uid && (!p.title || p.title === "ADMIN"));
        if (isSelfDefaultAdmin && autoJoinTriedUid.current !== uid && !isAutoJoinDismissed(uid)) {
          autoJoinTriedUid.current = uid;
          autoJoinInFlight.current = true;
          setCheckingRole(true);
          const timeoutPromise = new Promise((_, reject) =>
            setTimeout(() => reject(new Error("Pengecekan undangan email melebihi batas waktu. Coba lagi lewat menu Gabung Sekolah.")), 12000)
          );
          Promise.race([autoJoinByEmail(user, false), timeoutPromise])
            .then(async (res) => {
              if (activeUidRef.current !== uid) return;
              if (res) {
                if (res.schoolName && res.schoolName !== "Sekolah") {
                  setSettings((prev) => (settingsLoaded ? prev : { ...prev, schoolName: res.schoolName }));
                }
                setNeedsSchoolAccess(false);
                setWorkspaceRefresh((n) => n + 1);
                notify(`Terhubung otomatis sebagai ${TITLE_LABELS[res.title] || res.title} di ${res.schoolName}.`);
              } else {
                await verifyAccess(p);
              }
            })
            .catch(async (err) => {
              console.warn("autoJoin err", err);
              notify(err?.message || "Gagal menghubungkan akun otomatis.");
              await verifyAccess(p);
            })
            .finally(() => {
              autoJoinInFlight.current = false;
              if (activeUidRef.current === uid) setCheckingRole(false);
            });
        } else if (!autoJoinInFlight.current) {
          verifyAccess(p).finally(() => {
            if (activeUidRef.current === uid) setCheckingRole(false);
          });
        }
      },
      (err) => {
        console.warn("profile err", err);
        setProfile(null);
        if (!autoJoinInFlight.current) {
          verifyAccess(null).finally(() => {
            if (activeUidRef.current === uid) setCheckingRole(false);
          });
        }
      }
    );
  }, [configReady, user?.uid]);

  const ws = useMemo(() => computeWorkspace(user, profile), [user, profile]);

  const hydrateStudentWorkspace = async (ownerId, studentId, fallbackSchoolName = "") => {
    if (!ownerId) return null;
    if (fallbackSchoolName && fallbackSchoolName !== "Sekolah") {
      setSettings((prev) => (settingsLoaded ? prev : { ...prev, schoolName: fallbackSchoolName }));
    }
    const fetched = await fetchStudentWorkspaceData(ownerId, studentId);
    if (fetched.settings) {
      setSettings(fetched.settings);
      setSettingsLoaded(true);
    }
    setOwnStudent(fetched.student);
    setOwnStudentStatus(fetched.status);
    setOwnStudentError(fetched.error || "");
    setWorkspaceRefresh((n) => n + 1);
    return fetched;
  };

  useEffect(() => {
    if (!configReady || !user || !ws.ownerId || checkingRole || needsSchoolAccess) return;
    const studentKey = ws.isStudentPortal ? `${ws.ownerId}_${ws.studentId || ""}` : "";
    if (ws.isStudentPortal && lastStudentKeyRef.current !== studentKey) {
      lastStudentKeyRef.current = studentKey;
      setOwnStudentStatus("loading");
      setOwnStudentError("");
    }
    return subscribeWorkspace(ws, {
      onSettings: (nextSettings) => {
        setSettings(nextSettings);
        setSettingsLoaded(true);
      },
      onSettingsError: (err) => {
        if (ws.isStudentPortal && err?.code === "permission-denied") {
          setOwnStudentError((prev) =>
            prev || "Akses data sekolah ditolak. Coba tekan Coba Muat Ulang atau minta Admin klik Sinkron Akun Email."
          );
        }
      },
      onStudents: setStudents,
      onTeachers: setTeachers,
      onOfficers: setOfficers,
      onSubjects: setSubjects,
      onExamSchedules: setExamSchedules,
      onAttendance: setAttendance,
      onOwnStudent: setOwnStudent,
      onOwnStudentStatus: (status, errMsg) => {
        setOwnStudentStatus(status);
        setOwnStudentError(errMsg || "");
      },
      onOwnAttendance: setOwnAttendance,
      onPresence: setPresences,
      onMessages: setMessages
    });
  }, [configReady, user?.uid, ws.ownerId, ws.isStudentPortal, ws.studentId, workspaceRefresh, checkingRole, needsSchoolAccess]);

  useEffect(() => {
    if (!configReady || !user?.uid) {
      setCustomAvatarUrl("");
      return;
    }
    return subscribeUserAvatar(user.uid, setCustomAvatarUrl);
  }, [configReady, user?.uid]);

  useEffect(() => {
    if (!configReady || !user?.uid || !ws.ownerId || ws.isStudentPortal || checkingRole || needsSchoolAccess) {
      setQrSessions([]);
      return;
    }
    return subscribeQrSessions(ws.ownerId, setQrSessions);
  }, [configReady, user?.uid, ws.ownerId, ws.isStudentPortal, checkingRole, needsSchoolAccess]);

  useEffect(() => {
    messagesInitRef.current = false;
    seenMessageIdsRef.current = new Set();
  }, [ws.ownerId]);

  useEffect(() => {
    if (!user || checkingRole || needsSchoolAccess) return;
    const inbox = messages.filter((m) => m?.recipientUid === "ALL" || m?.recipientUid === user.uid);
    const currentIds = new Set(inbox.map((m) => m.id).filter(Boolean));
    if (!messagesInitRef.current) {
      seenMessageIdsRef.current = currentIds;
      messagesInitRef.current = true;
      return;
    }
    const newlyArrived = inbox.find(
      (m) =>
        m.id &&
        !seenMessageIdsRef.current.has(m.id) &&
        m.senderUid !== user.uid &&
        !(Array.isArray(m.readByUids) && m.readByUids.includes(user.uid))
    );
    seenMessageIdsRef.current = currentIds;
    if (newlyArrived) {
      notify(`Pesan baru dari ${newlyArrived.senderName || "Admin"}: ${newlyArrived.title}`);
    }
  }, [messages, user?.uid, checkingRole, needsSchoolAccess]);

  const effectiveStaffPhoto = ws.isStudentPortal
    ? (ownStudent?.photoUrl || "")
    : (customAvatarUrl || user?.photoURL || "");

  useEffect(() => {
    if (!configReady || !user || checkingRole || needsSchoolAccess || !ws.ownerId) return;
    const effectiveName = (ws.isStudentPortal && ownStudent?.name) ? ownStudent.name : (ws.officerName || user.displayName || "Pengguna");
    const wsForPresence = { ...ws, officerName: effectiveName };
    const presenceKey = `${user.uid}_${ws.ownerId}_${ws.title}_${ws.assignedClass || ""}_${effectiveStaffPhoto.length}`;
    if (lastPresenceKeyRef.current !== presenceKey) {
      lastPresenceKeyRef.current = presenceKey;
      upsertPresenceLogin(wsForPresence, user, effectiveStaffPhoto);
    }
    const toastKey = `${user.uid}_${ws.ownerId}_${ws.title}`;
    if (greetingShownKeyRef.current !== toastKey) {
      greetingShownKeyRef.current = toastKey;
      setWelcomeDismissed(false);
      const holidayGreeting = getHolidayGreeting(todayKey(), settings);
      notify(buildLoginGreeting(effectiveName, TITLE_LABELS[ws.title] || ws.title, settings.schoolName, ws.assignedClass, user.email || "", holidayGreeting));
    }
    const interval = setInterval(() => {
      if (document.visibilityState === "visible") {
        heartbeatPresence(wsForPresence, user, effectiveStaffPhoto);
      }
    }, 120000);
    const onVisChange = () => {
      if (document.visibilityState === "visible") heartbeatPresence(wsForPresence, user, effectiveStaffPhoto);
    };
    const onPageHide = () => {
      markPresenceOffline(wsForPresence, user);
    };
    document.addEventListener("visibilitychange", onVisChange);
    window.addEventListener("pagehide", onPageHide);
    return () => {
      clearInterval(interval);
      document.removeEventListener("visibilitychange", onVisChange);
      window.removeEventListener("pagehide", onPageHide);
    };
  }, [configReady, user?.uid, checkingRole, needsSchoolAccess, ws.ownerId, ws.title, ws.assignedClass, ownStudent?.name, effectiveStaffPhoto]);

  const handleLogout = async () => {
    try {
      await markPresenceOffline(ws, user);
    } catch {}
    lastPresenceKeyRef.current = "";
    greetingShownKeyRef.current = "";
    setPresences([]);
    setMessages([]);
    messagesInitRef.current = false;
    seenMessageIdsRef.current = new Set();
    await logoutGoogle();
  };

  useEffect(() => {
    if (!configReady || !user || !ws.isStudentPortal) return;
    if (ownStudentStatus !== "missing" && ownStudentStatus !== "error") return;
    const healKey = `${user.uid}_${ws.ownerId}_${ws.studentId || ""}`;
    if (selfHealKeyRef.current === healKey) return;
    selfHealKeyRef.current = healKey;
    autoJoinByEmail(user, true)
      .then(async (res) => {
        if (res && res.role === "STUDENT") {
          await hydrateStudentWorkspace(res.ownerId || ws.ownerId, res.studentId || ws.studentId, res.schoolName);
          notify(`Tautan akun ${res.name} diperbarui otomatis.`);
        } else if (res) {
          setWorkspaceRefresh((n) => n + 1);
        }
      })
      .catch((err) => {
        console.warn("selfHeal student err", err);
        setOwnStudentError((prev) => err?.message || prev);
      });
  }, [configReady, user, ws.isStudentPortal, ws.ownerId, ws.studentId, ownStudentStatus]);

  useEffect(() => {
    if (!settingsLoaded || needsSchoolAccess) return;
    saveLoginBrandingCache(settings.loginBannerUrl, settings.schoolName);
    setCachedBranding(loadLoginBrandingCache());
  }, [settingsLoaded, needsSchoolAccess, settings.loginBannerUrl, settings.schoolName]);

  useEffect(() => {
    const root = document.documentElement;
    const scale = Math.min(125, Math.max(85, Number(settings.fontScalePercent) || 100)) / 100;
    root.style.setProperty("--app-font", resolveFontStack(settings.fontFamily));
    root.style.setProperty("--font-scale", String(scale));
    return () => {
      root.style.removeProperty("--app-font");
      root.style.removeProperty("--font-scale");
    };
  }, [settings.fontFamily, settings.fontScalePercent]);

  const requestLocation = (onPicked) => {
    if (!navigator.geolocation) {
      setLocationState((s) => ({ ...s, error: "Browser tidak mendukung GPS." }));
      return;
    }
    setLocationState((s) => ({ ...s, locating: true, error: null }));
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const lat = pos.coords.latitude;
        const lon = pos.coords.longitude;
        const dist = calculateDistanceMeters(lat, lon, settings.latitude, settings.longitude);
        setLocationState({
          lat,
          lon,
          distanceMeters: dist,
          withinRadius: dist <= Number(settings.radiusMeters || 150),
          locating: false,
          error: null
        });
        if (typeof onPicked === "function") onPicked(lat, lon);
      },
      (err) => {
        setLocationState((s) => ({ ...s, locating: false, error: err.message || "Gagal membaca GPS." }));
        notify("Izin lokasi GPS ditolak atau tidak tersedia.");
      },
      { enableHighAccuracy: true, timeout: 10000 }
    );
  };

  useEffect(() => {
    if (locationState.lat != null && locationState.lon != null) {
      const dist = calculateDistanceMeters(locationState.lat, locationState.lon, settings.latitude, settings.longitude);
      setLocationState((s) => ({
        ...s,
        distanceMeters: dist,
        withinRadius: dist <= Number(settings.radiusMeters || 150)
      }));
    }
  }, [settings.latitude, settings.longitude, settings.radiusMeters]);

  const runBusy = async (fn, okMsg) => {
    setBusy(true);
    try {
      const res = await fn();
      if (okMsg) notify(typeof okMsg === "function" ? okMsg(res) : okMsg);
      return res;
    } catch (e) {
      notify(e?.message || "Terjadi kesalahan.");
    } finally {
      setBusy(false);
    }
  };

  if (booting) {
    return html`<div className="center-screen"><div className="auth-card"><h1>Memuat HadirKu...</h1></div></div>`;
  }

  if (!configReady) {
    return html`<${SetupScreen} onSave=${(apiKey, appId) => {
      const cfg = saveConfigLocally(apiKey, appId);
      initFirebaseServices(cfg);
      setConfigReady(true);
    }} />`;
  }

  if (!user) {
    const loginPhoto = safeLogoSrc(cachedBranding.loginBannerUrl) || "./img-smk-login.jpg";
    const loginBadge = cachedBranding.schoolName || "HadirKu • Absensi SMK";
    return html`
      <div className="center-screen">
        <div className="auth-card auth-rich">
          <div className="auth-hero-wrap">
            <img src=${loginPhoto} alt="Siswa SMK di sekolah" className="auth-hero-img" />
            <div className="auth-hero-scrim"></div>
            <span className="auth-hero-badge">${loginBadge}</span>
          </div>
          <div className="auth-body">
            <div className="auth-brand-row">
              <div className="brand-mark">H</div>
              <div>
                <h1>HadirKu Web</h1>
                <span>Absensi Siswa Presisi, Cepat & Terverifikasi</span>
              </div>
            </div>
            <p className="subtitle" style=${{ marginBottom: 14 }}>
              Masuk untuk Admin, Wali Kelas/Petugas, dan Siswa dengan sinkronisasi real-time ke aplikasi Android.
            </p>
            <div className="auth-pills">
              <div className="auth-pill">Scan QR</div>
              <div className="auth-pill">Peta GPS</div>
              <div className="auth-pill">Wajah</div>
            </div>
            <button className="btn full" onClick=${() => runBusy(async () => {
              await loginWithGoogle();
              if (user?.uid) setAutoJoinDismissed(user.uid, false);
            })}>Masuk dengan Google</button>
            <div style=${{ marginTop: 12, textAlign: "center" }}>
              <button className="btn outline sm" onClick=${() => { clearLocalConfig(); location.reload(); }}>Ubah Konfigurasi Firebase</button>
            </div>
          </div>
        </div>
      </div>
    `;
  }

  if (checkingRole) {
    return html`
      <div className="center-screen">
        <div className="auth-card">
          <h1>Memeriksa peran akun...</h1>
          <p className="subtitle" style=${{ marginTop: 8 }}>Mohon tunggu sebentar, sistem sedang mencocokkan email Anda dengan data sekolah.</p>
          <div style=${{ marginTop: 14 }}>
            <button className="btn outline sm" onClick=${() => { autoJoinInFlight.current = false; setCheckingRole(false); }}>Lewati</button>
          </div>
        </div>
      </div>
    `;
  }

  const handleLeaveSchool = () =>
    runBusy(async () => {
      setAutoJoinDismissed(user.uid, true);
      await leaveSchool(user, ws);
      const own = await hasOwnSchoolData(user.uid);
      setNeedsSchoolAccess(!own);
      setWorkspaceRefresh((n) => n + 1);
    }, "Berhasil keluar dari sekolah.");

  const renderJoinModal = () =>
    showJoin
      ? html`
          <${JoinSchoolModal}
            userEmail=${user.email || ""}
            busy=${busy}
            onClose=${() => setShowJoin(false)}
            onJoinOfficer=${(code) =>
              runBusy(async () => {
                const o = await joinAsOfficer(user, code);
                setNeedsSchoolAccess(false);
                setWorkspaceRefresh((n) => n + 1);
                setShowJoin(false);
                setTab("home");
                return o;
              }, (o) => `Terhubung sebagai ${TITLE_LABELS[o.title] || o.title}.`)
            }
            onJoinStudent=${(code, nipd, nisn) =>
              runBusy(async () => {
                const reg = await joinAsStudent(user, code, nipd, nisn);
                setNeedsSchoolAccess(false);
                setWorkspaceRefresh((n) => n + 1);
                setShowJoin(false);
                setTab("home");
                return reg;
              }, (reg) => `Selamat datang, ${reg.name}!`)
            }
            onCheckAutoJoin=${() =>
              runBusy(async () => {
                setAutoJoinDismissed(user.uid, false);
                const res = await autoJoinByEmail(user, true);
                if (!res) {
                  throw new Error("Belum ada undangan aktif untuk email Google ini.");
                }
                setNeedsSchoolAccess(false);
                setWorkspaceRefresh((n) => n + 1);
                setShowJoin(false);
                setTab("home");
                return res;
              }, (res) => `Terhubung otomatis sebagai ${TITLE_LABELS[res.title] || res.title} di ${res.schoolName}.`)
            }
          />
        `
      : null;

  if (needsSchoolAccess) {
    return html`
      <div>
        <${UnregisteredAccountScreen}
          user=${user}
          busy=${busy}
          onRetryCheck=${() =>
            runBusy(async () => {
              setAutoJoinDismissed(user.uid, false);
              const res = await autoJoinByEmail(user, true);
              if (res) {
                setNeedsSchoolAccess(false);
                setWorkspaceRefresh((n) => n + 1);
                setTab("home");
                return res;
              }
              const own = await hasOwnSchoolData(user.uid);
              if (own) {
                setNeedsSchoolAccess(false);
                setWorkspaceRefresh((n) => n + 1);
                setTab("home");
                return { title: "ADMIN", schoolName: settings.schoolName || "HadirKu" };
              }
              throw new Error("Email ini belum terdaftar di sekolah mana pun. Hubungi Admin sekolah Anda.");
            }, (res) =>
              res?.role
                ? `Terhubung otomatis sebagai ${TITLE_LABELS[res.title] || res.title} di ${res.schoolName}.`
                : "Akses sekolah berhasil dimuat."
            )
          }
          onOpenJoin=${() => setShowJoin(true)}
          onCreateSchool=${(schoolName, onDone) =>
            runBusy(async () => {
              await saveSchoolSettings(user.uid, { ...DEFAULT_SETTINGS, schoolName });
              setSettings((prev) => ({ ...prev, schoolName }));
              setSettingsLoaded(true);
              setNeedsSchoolAccess(false);
              setAppMode("ADMIN");
              setWorkspaceRefresh((n) => n + 1);
              setTab("home");
              if (onDone) onDone();
            }, () => `Sekolah "${schoolName}" berhasil dibuat. Anda masuk sebagai Admin.`)
          }
          onSignOut=${handleLogout}
        />
        ${renderJoinModal()}
        ${toastMsg && html`<div className="toast" role="status">${toastMsg}</div>`}
      </div>
    `;
  }

  const effectiveMode = ws.canManageSchool ? appMode : "WALAS";
  const assignedClasses = ws.isClassScoped ? parseClassList(ws.assignedClass) : [];
  const visibleStudents = ws.isClassScoped && assignedClasses.length > 0 ? students.filter((s) => matchesAssignedClass(ws.assignedClass, s.className)) : students;
  const visibleRecords = ws.isClassScoped && assignedClasses.length > 0 ? attendance.filter((r) => matchesAssignedClass(ws.assignedClass, r.className)) : attendance;

  const navItems = ws.isStudentPortal
    ? [
        { id: "home", label: "Beranda", icon: "home" },
        { id: "qr", label: "Kartu QR", icon: "qr" },
        { id: "exam", label: "Ujian", icon: "exam" },
        { id: "profile", label: "Profil", icon: "profile" }
      ]
    : ws.canViewReports
    ? [
        { id: "home", label: "Beranda", icon: "home" },
        { id: "checkin", label: "Absen", icon: "checkin" },
        { id: "panel", label: effectiveMode === "ADMIN" ? "Admin" : "Walas", icon: "panel" },
        { id: "reports", label: "Laporan", icon: "reports" },
        { id: "history", label: "Riwayat", icon: "history" }
      ]
    : [
        { id: "home", label: "Beranda", icon: "home" },
        { id: "checkin", label: "Absen", icon: "checkin" },
        { id: "history", label: "Riwayat", icon: "history" }
      ];

  const activeTab = navItems.some((n) => n.id === tab) ? tab : "home";
  const unreadInboxCount = messages.filter(
    (m) =>
      m.senderUid !== user.uid &&
      (m?.recipientUid === "ALL" || m?.recipientUid === user.uid) &&
      !(Array.isArray(m.readByUids) && m.readByUids.includes(user.uid))
  ).length;

  if (showKiosk && !ws.isStudentPortal) {
    return html`
      <div>
        <${KioskView}
          settings=${settings}
          students=${visibleStudents}
          records=${visibleRecords}
          locationState=${locationState}
          onRecordKiosk=${async (student, status, loc) => {
            await recordAttendance(ws, user, student, {
              status,
              method: "QR",
              qrVerified: true,
              locationVerified: Boolean(loc?.withinRadius),
              faceVerified: false,
              latitude: loc?.lat ?? undefined,
              longitude: loc?.lon ?? undefined,
              distanceMeters: loc?.distanceMeters ?? undefined,
              notes: "Mode Kios QR"
            });
          }}
          onExit=${() => setShowKiosk(false)}
        />
        ${toastMsg && html`<div className="toast" role="status">${toastMsg}</div>`}
      </div>
    `;
  }

  return html`
    <div className="app-shell">
      <aside className="sidebar">
        <div className="sidebar-brand">
          <${SchoolLogo} logoDataUrl=${settings.logoDataUrl} schoolName=${settings.schoolName} size=${40} rounded=${11} />
          <div style=${{ minWidth: 0 }}>
            <strong style=${{ whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>HadirKu Web</strong>
            <span>${TITLE_LABELS[ws.title] || ws.title}</span>
          </div>
        </div>

        ${ws.canManageSchool && !ws.isStudentPortal && html`
          <div className="mode-switch">
            <button className=${effectiveMode === "ADMIN" ? "active" : ""} onClick=${() => setAppMode("ADMIN")}>Admin</button>
            <button className=${effectiveMode === "WALAS" ? "active" : ""} onClick=${() => setAppMode("WALAS")}>Walas</button>
          </div>
        `}

        ${navItems.map((n) => html`
          <button key=${n.id} className=${`nav-btn ${activeTab === n.id ? "active" : ""}`} onClick=${() => setTab(n.id)}>
            <${NavIcon} name=${n.icon} active=${activeTab === n.id} size=${20} />
            <span>${n.label}</span>
          </button>
        `)}

        <button type="button" className="nav-btn sidebar-msg-btn" onClick=${() => setShowInbox(true)}>
          <${NavIcon} name="mail" size=${20} />
          <span style=${{ flex: 1, textAlign: "left" }}>Kotak Pesan</span>
          ${unreadInboxCount > 0 && html`<span className="msg-badge">${unreadInboxCount > 99 ? "99+" : unreadInboxCount}</span>`}
        </button>

        <div className="sidebar-footer">
          <div className="user-pill">
            <strong>${ws.officerName}</strong>
            <span>${user.email || ""}</span>
          </div>
          ${!ws.isStudentPortal && html`<button className="btn outline sm" onClick=${() => setShowStaffPhoto(true)}>Foto Profil</button>`}
          ${ws.isOwner
            ? html`<button className="btn soft sm" onClick=${() => setShowJoin(true)}>Gabung Sekolah</button>`
            : html`<button className="btn outline sm" onClick=${handleLeaveSchool}>Keluar dari Sekolah</button>`}
          <button className="btn danger sm" onClick=${handleLogout}>Keluar Akun</button>
        </div>
      </aside>

      <header className="mobile-topbar no-print">
        <div className="mobile-topbar-brand">
          <${SchoolLogo} logoDataUrl=${settings.logoDataUrl} schoolName=${settings.schoolName} size=${34} rounded=${10} />
          <div style=${{ minWidth: 0 }}>
            <strong>HadirKu</strong>
            <span>${TITLE_LABELS[ws.title] || ws.title} • ${settings.schoolName || "Sekolah"}</span>
          </div>
        </div>
        <div className="mobile-topbar-actions">
          ${ws.canManageSchool && !ws.isStudentPortal && html`
            <div className="mobile-mode-pill" role="group" aria-label="Pilih mode panel">
              <button className=${effectiveMode === "ADMIN" ? "active" : ""} onClick=${() => { setAppMode("ADMIN"); setTab("panel"); }}>Admin</button>
              <button className=${effectiveMode === "WALAS" ? "active" : ""} onClick=${() => { setAppMode("WALAS"); setTab("panel"); }}>Walas</button>
            </div>
          `}
          <button
            className="mobile-icon-btn mobile-inbox-btn"
            aria-label="Kotak Pesan"
            onClick=${() => setShowInbox(true)}
          >
            <${NavIcon} name="mail" size=${20} />
            ${unreadInboxCount > 0 && html`<span className="mobile-badge-dot">${unreadInboxCount > 9 ? "9+" : unreadInboxCount}</span>`}
          </button>
          <button
            className="mobile-icon-btn"
            aria-label="Menu akun"
            onClick=${() => setShowMobileMenu(true)}
          >
            <${NavIcon} name="menu" size=${20} />
          </button>
        </div>
      </header>

      <main className="main-area">
        ${ws.isStudentPortal && html`
          <${StudentPortal}
            tab=${activeTab}
            ws=${ws}
            student=${ownStudent}
            studentStatus=${ownStudentStatus}
            studentError=${ownStudentError}
            userEmail=${user.email || ""}
            settings=${settings}
            schoolName=${settings.schoolName}
            records=${ownAttendance}
            examSchedules=${examSchedules}
            busy=${busy}
            onChangeTab=${setTab}
            onSaveProfile=${(fields) => runBusy(() => updateOwnStudentProfile(ws, fields), "Profil berhasil diperbarui.")}
            onLeaveSchool=${handleLeaveSchool}
            onRetryJoin=${() => runBusy(async () => {
              selfHealKeyRef.current = `${user.uid}_${ws.ownerId}_${ws.studentId || ""}`;
              setOwnStudentStatus("loading");
              setOwnStudentError("");
              setAutoJoinDismissed(user.uid, false);
              const res = await autoJoinByEmail(user, true);
              if (!res) {
                const msg = "Belum ada undangan aktif untuk email Google ini. Hubungi Admin untuk klik Sinkron Akun Email.";
                setOwnStudentStatus("missing");
                setOwnStudentError(msg);
                throw new Error(msg);
              }
              if (res.role === "STUDENT") {
                const fetched = await hydrateStudentWorkspace(
                  res.ownerId || ws.ownerId,
                  res.studentId || ws.studentId,
                  res.schoolName
                );
                if (fetched && fetched.status !== "ready") {
                  throw new Error(fetched.error || "Profil siswa belum bisa dimuat.");
                }
              } else {
                setWorkspaceRefresh((n) => n + 1);
              }
              return res;
            }, (res) => `Profil ${res.name} berhasil dimuat ulang.`)}
            onSignOut=${handleLogout}
            onNotify=${notify}
            presences=${presences}
            currentUid=${user.uid}
            welcomeTitle=${!welcomeDismissed ? `${timeGreetingId()}, ${String(ownStudent?.name || ws.officerName || "Siswa").trim()}!` : ""}
            welcomeSubtitle=${`Login sebagai: ${String(ownStudent?.name || ws.officerName || "Siswa").trim()}${user.email ? ` (${user.email})` : ""} • ${TITLE_LABELS[ws.title] || ws.title} di ${settings.schoolName || "HadirKu"}.`}
            onDismissWelcome=${() => setWelcomeDismissed(true)}
            onOpenPresence=${() => setShowPresence(true)}
            messages=${messages}
            onOpenInbox=${() => setShowInbox(true)}
            onOpenScanQr=${() => setShowStudentScanQr(true)}
            onOpenPklCheckIn=${() => {
              if (locationState.lat == null) requestLocation();
              setShowStudentPkl(true);
            }}
          />
        `}

        ${!ws.isStudentPortal && activeTab === "home" && html`
          <${HomeView}
            ws=${ws}
            settings=${settings}
            students=${visibleStudents}
            records=${visibleRecords}
            locationState=${locationState}
            presences=${presences}
            currentUid=${user.uid}
            welcomeTitle=${!welcomeDismissed ? `${timeGreetingId()}, ${String(ws.officerName || user.displayName || "Pengguna").trim()}!` : ""}
            welcomeSubtitle=${`Login sebagai: ${String(ws.officerName || user.displayName || "Pengguna").trim()}${user.email ? ` (${user.email})` : ""} • ${TITLE_LABELS[ws.title] || ws.title}${ws.assignedClass ? ` (${formatClassList(ws.assignedClass)})` : ""} di ${settings.schoolName || "HadirKu"}.`}
            onDismissWelcome=${() => setWelcomeDismissed(true)}
            onOpenPresence=${() => setShowPresence(true)}
            messages=${messages}
            onOpenInbox=${() => setShowInbox(true)}
            onNavigate=${setTab}
            onOpenJoin=${() => setShowJoin(true)}
            onOpenKiosk=${() => setShowKiosk(true)}
            onOpenBulk=${() => setShowHomeBulk(true)}
            userPhotoUrl=${effectiveStaffPhoto}
            onOpenProfilePhoto=${() => setShowStaffPhoto(true)}
          />
        `}

        ${!ws.isStudentPortal && activeTab === "checkin" && html`
          <${CheckInView}
            settings=${settings}
            students=${visibleStudents}
            records=${visibleRecords}
            locationState=${locationState}
            busy=${busy}
            onRequestLocation=${() => requestLocation()}
            onSaveAttendance=${(student, opts, onDone) =>
              runBusy(async () => {
                await recordAttendance(ws, user, student, opts);
                if (onDone) onDone();
              }, `Absensi ${student.name} tercatat (${opts.status}).`)
            }
            onOpenStudents=${() => setTab(ws.canViewReports ? "panel" : "home")}
            onOpenKiosk=${() => setShowKiosk(true)}
            onOpenShowQr=${() => setShowQrSession(true)}
            onNotify=${notify}
          />
        `}

        ${!ws.isStudentPortal && activeTab === "panel" && (
          effectiveMode === "ADMIN"
            ? html`
                <${AdminView}
                  ws=${ws}
                  userEmail=${user.email || ""}
                  settings=${settings}
                  students=${students}
                  teachers=${teachers}
                  officers=${officers}
                  subjects=${subjects}
                  examSchedules=${examSchedules}
                  locationState=${locationState}
                  busy=${busy}
                  onSaveSettings=${(data) => runBusy(() => saveSchoolSettings(ws.ownerId, data), "Pengaturan sekolah disimpan.")}
                  onSeedStudents=${() => runBusy(() => importStudentsBatch(ws.ownerId, INITIAL_STUDENTS, students, { schoolCode: ws.schoolCode, schoolName: settings.schoolName }), `Berhasil memuat ${INITIAL_STUDENTS.length} siswa & registrasi akun.`)}
                  onImportStudents=${(rows) => rows.length ? runBusy(() => importStudentsBatch(ws.ownerId, rows, students, { schoolCode: ws.schoolCode, schoolName: settings.schoolName }), `Berhasil impor ${rows.length} siswa.`) : notify("CSV siswa tidak valid.")}
                  onBulkPrelinkStudents=${(rows) => rows.length
                    ? runBusy(
                        () => bulkPrelinkStudentEmails(ws, rows, students, settings.schoolName),
                        (r) => `Berhasil menyiapkan ${r.linkedCount} email auto-login siswa (${r.skippedCount} dilewati).`
                      )
                    : notify("CSV email siswa tidak valid. Format: NIPD, Email")}
                  onSyncStudentEmailInvites=${() => runBusy(
                    () => syncStudentEmailInvites(ws, students, settings.schoolName),
                    (r) => `Sinkron selesai: ${r.synced} undangan email siswa aktif (${r.skipped} dilewati).`
                  )}
                  onSaveStudent=${(existing, data, onDone) => runBusy(async () => { await upsertStudent(ws.ownerId, existing, data, { schoolCode: ws.schoolCode, schoolName: settings.schoolName }); onDone(); }, "Data siswa disimpan.")}
                  onDeleteStudent=${(s) => { if (confirm(`Hapus siswa "${s.name}"?`)) runBusy(() => deleteEntity(ws.ownerId, "students", s.id), "Siswa dihapus."); }}
                  onResetStudentLink=${(s) => { if (confirm(`Reset tautan akun Google dari "${s.name}"?`)) runBusy(() => resetStudentAccountLink(ws.ownerId, s), "Tautan akun siswa direset."); }}
                  onSetStudentAccountEmail=${(s, email, onDone) => runBusy(async () => {
                    const saved = await setStudentAccountEmail(ws, s, email, settings.schoolName);
                    if (onDone) onDone();
                    return saved;
                  }, (saved) => saved ? `Akun ${s.name} diatur ke ${saved} (siap auto-login).` : `Akun siswa ${s.name} diputuskan.`)}
                  onShowQr=${setQrStudent}
                  onShowExamCard=${(student, titleFilter = "Semua") => setExamCardTarget({ student, titleFilter })}
                  onSaveTeacher=${(existing, data, onDone) => runBusy(async () => { await upsertTeacher(ws.ownerId, existing, data, { schoolCode: ws.schoolCode, schoolName: settings.schoolName }); onDone(); }, "Data guru disimpan & akun login disinkronkan.")}
                  onDeleteTeacher=${(t) => { if (confirm(`Hapus guru "${t.name}"?`)) runBusy(() => deleteEntity(ws.ownerId, "teachers", t.id), "Data guru dihapus."); }}
                  onImportTeachers=${(rows) => rows.length ? runBusy(() => importTeachersBatch(ws.ownerId, rows, teachers, { schoolCode: ws.schoolCode, schoolName: settings.schoolName }), `Berhasil impor ${rows.length} guru & akun email disinkronkan.`) : notify("CSV guru tidak valid.")}
                  onSyncTeacherEmailInvites=${() => runBusy(
                    () => syncTeacherEmailInvites(ws, teachers, settings.schoolName),
                    (r) => `Sinkron selesai: ${r.synced} akun guru siap login (${r.skipped} dilewati).`
                  )}
                  onSaveSubject=${(existing, data, onDone) => runBusy(async () => { await upsertSubject(ws.ownerId, existing, data); onDone(); }, "Mata pelajaran disimpan.")}
                  onDeleteSubject=${(m) => { if (confirm(`Hapus mata pelajaran "${m.name}"?`)) runBusy(() => deleteEntity(ws.ownerId, "subjects", m.id), "Mata pelajaran dihapus."); }}
                  onSaveExamSchedule=${(existing, data, onDone) => runBusy(async () => { await upsertExamSchedule(ws.ownerId, existing, data); onDone(); }, "Jadwal ujian disimpan.")}
                  onDeleteExamSchedule=${(sc) => { if (confirm(`Hapus jadwal ujian "${sc.subjectName}" (${sc.dateKey})?`)) runBusy(() => deleteEntity(ws.ownerId, "examSchedules", sc.id), "Jadwal ujian dihapus."); }}
                  onRegenerateCode=${() => runBusy(() => regenerateSchoolCode(user, ws, settings.schoolName), (code) => `Kode Sekolah baru: ${code}`)}
                  onSaveOfficer=${(data, onDone) => runBusy(async () => { await saveOfficer(ws.ownerId, data, { schoolCode: ws.schoolCode, schoolName: settings.schoolName }); onDone(); }, "Petugas disimpan & siap auto-login.")}
                  onBulkSaveOfficers=${(rows) => rows.length
                    ? runBusy(
                        () => bulkSaveOfficers(ws, rows, settings.schoolName),
                        (count) => `Berhasil menyimpan ${count} petugas siap auto-login.`
                      )
                    : notify("CSV petugas tidak valid. Format: Nama, Email, Jabatan, Kelas")}
                  onToggleOfficer=${(o) => runBusy(() => toggleOfficerActive(ws.ownerId, o, { schoolCode: ws.schoolCode, schoolName: settings.schoolName }), "Status petugas diperbarui.")}
                  onDeleteOfficer=${(o) => { if (confirm(`Hapus petugas "${o.name}"?`)) runBusy(() => deleteOfficer(ws.ownerId, o), "Petugas dihapus."); }}
                  onBulkAssignExamRoom=${(targets, room) => runBusy(() => bulkAssignExamRoom(ws.ownerId, targets, room), (n) => `Ruang ujian ${n} siswa berhasil diperbarui.`)}
                  onBulkDistributeExamRooms=${(assignments, summary) => runBusy(() => bulkAssignExamRoomMap(ws.ownerId, assignments), () => summary || "Ruang ujian berhasil dibagi otomatis.")}
                  onRequestLocation=${requestLocation}
                  onSignOut=${logoutGoogle}
                  onNotify=${notify}
                  presences=${presences}
                  messages=${messages}
                  currentUid=${user.uid}
                  onSendMessage=${(payload, onDone) => runBusy(async () => {
                    await sendSchoolMessage(ws, user, payload);
                    if (onDone) onDone();
                  }, payload.recipientUid === "ALL" ? "Pesan siaran terkirim ke semua pengguna." : `Pesan terkirim ke ${payload.recipientName}.`)}
                  onReplyMessage=${(m) => {
                    markMessageRead(ws, user, m.id);
                    setReplyTarget(m);
                  }}
                  onMarkReadMessage=${(m) => markMessageRead(ws, user, m.id)}
                  onDeleteMessage=${(m) => runBusy(() => deleteSchoolMessage(ws, m.id), "Pesan dihapus.")}
                  attendance=${attendance}
                  onRestoreBackup=${(backup, opts, onDone) => runBusy(async () => {
                    const sum = await restoreSchoolBackup(ws.ownerId, backup, opts);
                    setWorkspaceRefresh((n) => n + 1);
                    if (onDone) onDone();
                    return sum;
                  }, (sum) => {
                    const parts = [];
                    if (sum.settingsUpdated) parts.push("pengaturan");
                    if (sum.studentsCount) parts.push(`${sum.studentsCount} siswa`);
                    if (sum.teachersCount) parts.push(`${sum.teachersCount} guru`);
                    if (sum.subjectsCount) parts.push(`${sum.subjectsCount} mapel`);
                    if (sum.examsCount) parts.push(`${sum.examsCount} ujian`);
                    if (sum.officersCount) parts.push(`${sum.officersCount} petugas`);
                    if (sum.attendanceCount) parts.push(`${sum.attendanceCount} absensi`);
                    const skip = sum.skippedCount ? ` (${sum.skippedCount} dilewati)` : "";
                    return parts.length
                      ? `Update backup selesai: ${parts.join(", ")}${skip}.`
                      : `Tidak ada data baru untuk diperbarui${skip}.`;
                  })}
                  onRefreshData=${() => {
                    setWorkspaceRefresh((n) => n + 1);
                    notify("Data sekolah disegarkan dari server.");
                  }}
                />
              `
            : html`
                <${WalasView}
                  settings=${settings}
                  students=${visibleStudents}
                  teachers=${teachers}
                  records=${visibleRecords}
                  selectedClass=${ws.isClassScoped && assignedClasses.length > 0 ? (assignedClasses.includes(selectedClass) ? selectedClass : assignedClasses[0]) : selectedClass}
                  assignedClasses=${ws.isClassScoped && assignedClasses.length > 0 ? assignedClasses : null}
                  busy=${busy}
                  onSelectClass=${(cls) => { if (!ws.isClassScoped || assignedClasses.length === 0 || assignedClasses.includes(cls)) setSelectedClass(cls); }}
                  onQuickMark=${(s, status) =>
                    runBusy(() => recordAttendance(ws, user, s, {
                      status,
                      method: "MANUAL",
                      qrVerified: false,
                      locationVerified: false,
                      faceVerified: false,
                      notes: `Dicatat oleh ${TITLE_LABELS[ws.title] || ws.title}`
                    }), `${s.name} tercatat (${status}).`)
                  }
                  onBulkMark=${(targets, opts, onDone) => runBusy(async () => {
                    const n = await bulkRecordAttendance(ws, user, targets, opts, attendance);
                    if (onDone) onDone();
                    return n;
                  }, (n) => `Absen manual tersimpan untuk ${n} siswa.`)}
                  onShowQr=${setQrStudent}
                  onShowExamCard=${(student, titleFilter = "Semua") => setExamCardTarget({ student, titleFilter })}
                  onNotify=${notify}
                />
              `
        )}

        ${!ws.isStudentPortal && activeTab === "reports" && html`
          <${ReportsView}
            settings=${settings}
            students=${visibleStudents}
            records=${visibleRecords}
            onNotify=${notify}
          />
        `}

        ${!ws.isStudentPortal && activeTab === "history" && html`
          <${HistoryView}
            records=${visibleRecords}
            students=${visibleStudents}
            currentUid=${user.uid}
            isAdmin=${ws.canManageSchool}
            isWalas=${ws.title === "WALAS"}
            assignedClass=${ws.assignedClass}
            busy=${busy}
            onDeleteRecord=${(r) => { if (confirm("Hapus riwayat absensi ini?")) runBusy(() => deleteEntity(ws.ownerId, "attendance", r.id), "Riwayat dihapus."); }}
            onDeleteAllRecords=${(list) => runBusy(() => deleteAttendanceRecordsBatch(ws.ownerId, list.map((r) => r.id)), (n) => `${n} catatan absensi berhasil dihapus.`)}
            onEditRecord=${(rec, fields, onDone) => runBusy(async () => {
              await updateAttendanceRecord(ws.ownerId, rec.id, fields);
              if (onDone) onDone();
            }, `Absensi ${rec.studentName} diperbarui.`)}
            onBulkRecordAttendance=${(targets, opts, onDone) => runBusy(async () => {
              const n = await bulkRecordAttendance(ws, user, targets, opts, attendance);
              if (onDone) onDone();
              return n;
            }, (n) => `Absen manual tersimpan untuk ${n} siswa.`)}
          />
        `}
      </main>

      <nav className="bottom-nav" aria-label="Navigasi utama">
        ${navItems.map((n) => html`
          <button key=${n.id} className=${`nav-btn ${activeTab === n.id ? "active" : ""}`} onClick=${() => setTab(n.id)}>
            <span className="nav-icon-pill">
              <${NavIcon} name=${n.icon} active=${activeTab === n.id} size=${21} />
            </span>
            <span className="nav-label">${n.label}</span>
          </button>
        `)}
      </nav>

      ${showMobileMenu && html`
        <div className="modal-backdrop" onClick=${() => setShowMobileMenu(false)}>
          <div className="modal" onClick=${(e) => e.stopPropagation()}>
            <div className="sheet-handle"></div>
            <h3>Akun & Sekolah</h3>
            <div className="card soft-primary" style=${{ marginBottom: 14 }}>
              <strong style=${{ display: "block", fontSize: 15 }}>${ws.officerName}</strong>
              <span className="muted" style=${{ fontSize: 13 }}>${user.email || ""}</span>
              <div style=${{ marginTop: 6 }}>
                <span className="badge IZIN">${TITLE_LABELS[ws.title] || ws.title}</span>
              </div>
            </div>
            <div style=${{ display: "flex", flexDirection: "column", gap: 8 }}>
              ${!ws.isStudentPortal && html`<button className="btn outline full" onClick=${() => { setShowMobileMenu(false); setShowStaffPhoto(true); }}>Foto Profil</button>`}
              ${ws.isOwner
                ? html`<button className="btn soft full" onClick=${() => { setShowMobileMenu(false); setShowJoin(true); }}>Gabung Sekolah Lain</button>`
                : html`<button className="btn outline full" onClick=${() => { setShowMobileMenu(false); handleLeaveSchool(); }}>Keluar dari Sekolah</button>`}
              <button className="btn danger full" onClick=${() => { setShowMobileMenu(false); handleLogout(); }}>
                <${NavIcon} name="logout" size=${18} />
                <span>Keluar Akun</span>
              </button>
              <button className="btn outline full" onClick=${() => setShowMobileMenu(false)}>Tutup</button>
            </div>
          </div>
        </div>
      `}

      ${renderJoinModal()}

      ${showHomeBulk && !ws.isStudentPortal && html`
        <${BulkAttendanceModal}
          students=${visibleStudents}
          records=${visibleRecords}
          isAdmin=${ws.canManageSchool}
          assignedClass=${ws.assignedClass}
          defaultClass=${ws.isClassScoped && assignedClasses.length === 1 ? assignedClasses[0] : null}
          busy=${busy}
          onClose=${() => setShowHomeBulk(false)}
          onSubmit=${(targets, opts) =>
            runBusy(async () => {
              const n = await bulkRecordAttendance(ws, user, targets, opts, attendance);
              setShowHomeBulk(false);
              return n;
            }, (n) => `Absen manual tersimpan untuk ${n} siswa.`)
          }
        />
      `}

      ${qrStudent && html`
        <${QrCardModal}
          student=${qrStudent}
          settings=${settings}
          schoolName=${settings.schoolName}
          onClose=${() => setQrStudent(null)}
          onNotify=${notify}
        />
      `}

      ${examCardTarget && html`
        <${ExamCardModal}
          student=${examCardTarget.student}
          settings=${settings}
          examSchedules=${examSchedules}
          examTitleFilter=${examCardTarget.titleFilter || "Semua"}
          onClose=${() => setExamCardTarget(null)}
          onNotify=${notify}
        />
      `}

      ${showPresence && html`
        <${OnlinePresenceModal}
          presences=${presences}
          currentUid=${user.uid}
          canSeeEmail=${!ws.isStudentPortal}
          canSendMessage=${ws.canManageSchool}
          onSendMessageTo=${(target) => {
            setShowPresence(false);
            setComposeState({ open: true, target });
          }}
          onClose=${() => setShowPresence(false)}
        />
      `}

      ${showInbox && html`
        <${InboxModal}
          messages=${messages}
          currentUid=${user.uid}
          canCompose=${ws.canManageSchool}
          onMarkRead=${(m) => markMessageRead(ws, user, m.id)}
          onMarkAllRead=${(list) => runBusy(() => markAllMessagesRead(ws, user, list), "Semua pesan ditandai sudah dibaca.")}
          onOpenCompose=${() => {
            setShowInbox(false);
            setComposeState({ open: true, target: null });
          }}
          onReplyMessage=${(m) => {
            markMessageRead(ws, user, m.id);
            setReplyTarget(m);
          }}
          onClose=${() => setShowInbox(false)}
        />
      `}

      ${replyTarget && html`
        <${ReplyMessageModal}
          parent=${replyTarget}
          busy=${busy}
          onSend=${(payload, onDone) => runBusy(async () => {
            await replyToSchoolMessage(ws, user, replyTarget, payload, ownStudent);
            if (onDone) onDone();
          }, `Balasan terkirim ke ${replyTarget.senderName || "pengirim"}.`)}
          onClose=${() => setReplyTarget(null)}
        />
      `}

      ${composeState.open && ws.canManageSchool && html`
        <${ComposeMessageModal}
          presences=${presences}
          currentUid=${user.uid}
          initialRecipient=${composeState.target}
          busy=${busy}
          onSend=${(payload, onDone) => runBusy(async () => {
            await sendSchoolMessage(ws, user, payload);
            if (onDone) onDone();
          }, payload.recipientUid === "ALL" ? "Pesan siaran terkirim ke semua pengguna." : `Pesan terkirim ke ${payload.recipientName}.`)}
          onClose=${() => setComposeState({ open: false, target: null })}
        />
      `}

      ${showQrSession && !ws.isStudentPortal && html`
        <${ShowQrSessionModal}
          ws=${ws}
          students=${students}
          qrSessions=${qrSessions}
          records=${visibleRecords}
          currentUid=${user.uid}
          busy=${busy}
          onCreateSession=${(opts) => runBusy(() => createQrSession(ws, user, opts), "QR Absensi siap ditampilkan untuk di-scan siswa.")}
          onRotateSession=${(session, durationMinutes) =>
            runBusy(() => updateQrSession(ws, session, {
              token: generateQrSessionToken(16),
              active: true,
              expiresAtMs: Date.now() + durationMinutes * 60 * 1000
            }), "Kode QR berhasil diperbarui.")
          }
          onUpdateOptions=${(session, opts) =>
            runBusy(() => updateQrSession(ws, session, {
              targetClass: opts.targetClass,
              requireGps: opts.requireGps,
              active: true,
              expiresAtMs: Date.now() + (Number(opts.durationMinutes) || 120) * 60 * 1000
            }))
          }
          onCloseSession=${(session) =>
            runBusy(() => updateQrSession(ws, session, { active: false }), "Sesi QR absensi ditutup.")
          }
          onClose=${() => setShowQrSession(false)}
        />
      `}

      ${showStudentScanQr && ws.isStudentPortal && ownStudent && html`
        <${StudentScanQrModal}
          locationState=${locationState}
          busy=${busy}
          onRequestLocation=${() => requestLocation()}
          onScanQr=${async (raw) => {
            const parsed = parseCheckInQrPayload(raw);
            if (!parsed) throw new Error("Format QR tidak dikenali. Pastikan scan QR Absensi dari layar petugas.");
            setBusy(true);
            try {
              const rec = await studentCheckInByQrSession(ws, user, ownStudent, parsed, settings, locationState);
              notify(`Absensi berhasil: ${rec.status} pukul ${rec.timeText}.`);
              return rec;
            } finally {
              setBusy(false);
            }
          }}
          onClose=${() => setShowStudentScanQr(false)}
        />
      `}

      ${showStudentPkl && ws.isStudentPortal && ownStudent && html`
        <${StudentPklCheckInModal}
          settings=${settings}
          className=${ownStudent.className}
          locationState=${locationState}
          busy=${busy}
          onRequestLocation=${() => requestLocation()}
          onSubmit=${(shift, notes) =>
            runBusy(async () => {
              const status = computePklStatus(shift);
              const rec = await studentSelfCheckInPkl(ws, user, ownStudent, shift, status, locationState, notes);
              setShowStudentPkl(false);
              return rec;
            }, (rec) => `Absensi PKL ${shift.name} tercatat (${rec.status}).`)
          }
          onClose=${() => setShowStudentPkl(false)}
        />
      `}

      ${showStaffPhoto && !ws.isStudentPortal && html`
        <${StaffProfilePhotoModal}
          userName=${ws.officerName || user.displayName || ""}
          userEmail=${user.email || ""}
          roleLabel=${TITLE_LABELS[ws.title] || ws.title}
          photoUrl=${effectiveStaffPhoto}
          busy=${busy}
          onSave=${(url) =>
            runBusy(async () => {
              await saveUserAvatar(user, ws, url);
              setCustomAvatarUrl(url);
              setShowStaffPhoto(false);
            }, url ? "Foto profil berhasil diperbarui." : "Foto profil dihapus.")
          }
          onNotify=${notify}
          onClose=${() => setShowStaffPhoto(false)}
        />
      `}

      ${toastMsg && html`<div className="toast" role="status">${toastMsg}</div>`}
    </div>
  `;
}

function SetupScreen({ onSave }) {
  const [apiKey, setApiKey] = useState("");
  const [appId, setAppId] = useState("");
  const [err, setErr] = useState("");

  return html`
    <div className="center-screen">
      <div className="auth-card">
        <div className="brand-mark">H</div>
        <h1>Hubungkan HadirKu Web</h1>
        <p className="subtitle">
          Masukkan <strong>apiKey</strong> dan <strong>appId</strong> dari Firebase Console
          (<em>Project Settings → Your apps → Web App</em>) agar tersambung ke database Firestore yang sama dengan Android.
        </p>
        <div className="field"><label>Project ID</label><input value=${DEFAULT_META.projectId} disabled /></div>
        <div className="field"><label>Database ID</label><input value=${DEFAULT_META.databaseId} disabled /></div>
        <div className="field"><label>Firebase Web API Key</label><input value=${apiKey} onInput=${(e) => setApiKey(e.target.value)} placeholder="Tempel apiKey Web App Firebase" /></div>
        <div className="field"><label>Firebase Web App ID</label><input value=${appId} onInput=${(e) => setAppId(e.target.value)} placeholder="1:247936677011:web:..." /></div>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <button className="btn full" onClick=${() => {
          if (!apiKey.trim() || !appId.trim()) return setErr("API Key dan App ID wajib diisi.");
          onSave(apiKey, appId);
        }}>Simpan & Lanjutkan</button>
      </div>
    </div>
  `;
}

createRoot(document.getElementById("root")).render(html`<${App} />`);
