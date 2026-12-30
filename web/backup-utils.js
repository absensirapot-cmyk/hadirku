export const BACKUP_FORMAT = "hadirku-backup-v1";
const LAST_BACKUP_PREFIX = "hadirku_last_backup_";

export function buildBackupFileName(schoolName) {
  const slug = String(schoolName || "sekolah")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 28) || "sekolah";
  const d = new Date();
  const datePart = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
  return `hadirku_backup_${slug}_${datePart}.json`;
}

export function saveLastBackupTimestamp(ownerId, nowMs = Date.now()) {
  if (!ownerId) return;
  try {
    localStorage.setItem(`${LAST_BACKUP_PREFIX}${ownerId}`, String(nowMs));
  } catch {}
}

export function loadLastBackupLabel(ownerId) {
  if (!ownerId) return "";
  try {
    const ts = Number(localStorage.getItem(`${LAST_BACKUP_PREFIX}${ownerId}`) || 0);
    if (!Number.isFinite(ts) || ts <= 0) return "";
    return new Date(ts).toLocaleString("id-ID", {
      day: "2-digit",
      month: "short",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit"
    });
  } catch {
    return "";
  }
}

function cleanOpt(v, maxLen) {
  if (v == null) return undefined;
  const s = String(v).trim().slice(0, maxLen);
  return s || undefined;
}

function safeLogo(raw) {
  const s = String(raw || "").trim();
  if (!s || s.length > 150000) return "";
  if (/^data:image\/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+$/.test(s)) return s;
  if (/^https:\/\/[^\s"'<>]+$/.test(s)) return s;
  return "";
}

export function buildBackupJson({ settings = {}, students = [], teachers = [], subjects = [], examSchedules = [], officers = [], attendance = [] }) {
  const payload = {
    format: BACKUP_FORMAT,
    app: "HadirKu",
    exportedAt: new Date().toISOString().replace(/\.\d{3}Z$/, "Z"),
    schoolName: settings.schoolName || "Sekolah",
    settings: {
      schoolName: settings.schoolName || "Sekolah",
      latitude: Number(settings.latitude ?? -6.2088),
      longitude: Number(settings.longitude ?? 106.8456),
      radiusMeters: Number(settings.radiusMeters ?? 150),
      lateAfterHour: Number(settings.lateAfterHour ?? 7),
      lateAfterMinute: Number(settings.lateAfterMinute ?? 15),
      logoDataUrl: settings.logoDataUrl || "",
      foundationLogoDataUrl: settings.foundationLogoDataUrl || "",
      letterheadHeader: settings.letterheadHeader || "",
      letterheadAddress: settings.letterheadAddress || "",
      letterheadContact: settings.letterheadContact || "",
      departments: settings.departments || "",
      fontFamily: settings.fontFamily || "SANS",
      fontScalePercent: Number(settings.fontScalePercent ?? 100),
      homeHeadline: settings.homeHeadline || "",
      homeSubtitle: settings.homeSubtitle || "",
      homeBannerNote: settings.homeBannerNote || "",
      homeBannerUrl: settings.homeBannerUrl || "",
      loginBannerUrl: settings.loginBannerUrl || "",
      academicYear: settings.academicYear || "2026/2027",
      defaultExamTitle: settings.defaultExamTitle || "PAS Ganjil",
      defaultExamRoom: settings.defaultExamRoom || "",
      examCardPublished: Boolean(settings.examCardPublished),
      weekendDaysOff: settings.weekendDaysOff ?? "6,7",
      holidaysText: settings.holidaysText || "",
      pklEnabled: Boolean(settings.pklEnabled),
      pklTargetClasses: settings.pklTargetClasses || "",
      pklStartDate: settings.pklStartDate || "",
      pklEndDate: settings.pklEndDate || "",
      pklAllowStudentSelfCheckIn: Boolean(settings.pklAllowStudentSelfCheckIn),
      pklShiftsJson: settings.pklShiftsJson || ""
    },
    students: students.map((s) => {
      const o = {
        id: s.id || "",
        nis: s.nis || "",
        name: s.name || "",
        className: s.className || "",
        qrCode: s.qrCode || "",
        faceEnrolled: Boolean(s.faceEnrolled)
      };
      ["nisn", "linkedEmail", "phone", "parentPhone", "address", "bio", "examRoom", "examNumber", "photoUrl"].forEach((k) => {
        if (s[k]) o[k] = s[k];
      });
      return o;
    }),
    teachers: teachers.map((t) => {
      const o = { id: t.id || "", nip: t.nip || "", name: t.name || "", role: t.role || "GURU" };
      ["homeroomClass", "email", "subject", "phone"].forEach((k) => {
        if (t[k]) o[k] = t[k];
      });
      return o;
    }),
    subjects: subjects.map((m) => {
      const o = { id: m.id || "", code: m.code || "", name: m.name || "", kkm: Number(m.kkm ?? 75) };
      ["className", "teacherName", "notes"].forEach((k) => {
        if (m[k]) o[k] = m[k];
      });
      return o;
    }),
    examSchedules: examSchedules.map((ex) => {
      const o = {
        id: ex.id || "",
        examTitle: ex.examTitle || "",
        subjectName: ex.subjectName || "",
        className: ex.className || "",
        dateKey: ex.dateKey || "",
        startTime: ex.startTime || "",
        endTime: ex.endTime || "",
        room: ex.room || ""
      };
      ["subjectCode", "proctorName", "notes"].forEach((k) => {
        if (ex[k]) o[k] = ex[k];
      });
      return o;
    }),
    officers: officers.map((ofc) => {
      const o = {
        id: ofc.id || "",
        name: ofc.name || "",
        email: ofc.email || "",
        title: ofc.title || "PENGURUS",
        active: ofc.active !== false
      };
      ["assignedClass", "studentId"].forEach((k) => {
        if (ofc[k]) o[k] = ofc[k];
      });
      return o;
    }),
    attendance: attendance.map((a) => {
      const o = {
        id: a.id || "",
        studentId: a.studentId || "",
        studentName: a.studentName || "",
        studentNis: a.studentNis || "",
        className: a.className || "",
        dateKey: a.dateKey || "",
        timeText: a.timeText || "",
        status: a.status || "HADIR",
        method: a.method || "MANUAL",
        locationVerified: Boolean(a.locationVerified),
        faceVerified: Boolean(a.faceVerified),
        qrVerified: Boolean(a.qrVerified)
      };
      if (typeof a.latitude === "number" && Number.isFinite(a.latitude)) o.latitude = a.latitude;
      if (typeof a.longitude === "number" && Number.isFinite(a.longitude)) o.longitude = a.longitude;
      if (typeof a.distanceMeters === "number" && Number.isFinite(a.distanceMeters)) o.distanceMeters = Math.round(a.distanceMeters);
      ["notes", "recordedByUid", "recordedByName", "recordedByRole", "pklShiftId", "pklShiftName", "attendanceType"].forEach((k) => {
        if (a[k]) o[k] = a[k];
      });
      return o;
    })
  };
  return JSON.stringify(payload, null, 2);
}

export function parseBackupJson(rawText) {
  const trimmed = String(rawText || "").trim().replace(/^\uFEFF/, "");
  if (!trimmed.startsWith("{")) {
    throw new Error("File backup bukan format JSON HadirKu yang valid.");
  }
  let root;
  try {
    root = JSON.parse(trimmed);
  } catch {
    throw new Error("Isi file JSON rusak atau tidak dapat dibaca.");
  }
  const hasAny =
    root &&
    (root.settings ||
      Array.isArray(root.students) ||
      Array.isArray(root.teachers) ||
      Array.isArray(root.subjects) ||
      Array.isArray(root.examSchedules) ||
      Array.isArray(root.officers) ||
      Array.isArray(root.attendance));
  if (root?.format !== BACKUP_FORMAT && !hasAny) {
    throw new Error("Format file backup tidak dikenali. Pastikan memilih file backup JSON HadirKu.");
  }

  const fontChoices = ["SANS", "SERIF", "MONO", "ROUNDED"];
  let settings = null;
  if (root.settings && typeof root.settings === "object") {
    const s = root.settings;
    const rawFont = String(s.fontFamily || "SANS").toUpperCase();
    settings = {
      schoolName: String(s.schoolName || "Sekolah").trim().slice(0, 100) || "Sekolah",
      latitude: Number.isFinite(Number(s.latitude)) && Number(s.latitude) >= -90 && Number(s.latitude) <= 90 ? Number(s.latitude) : -6.2088,
      longitude: Number.isFinite(Number(s.longitude)) && Number(s.longitude) >= -180 && Number(s.longitude) <= 180 ? Number(s.longitude) : 106.8456,
      radiusMeters: Math.min(5000, Math.max(20, Math.round(Number(s.radiusMeters ?? 150) || 150))),
      lateAfterHour: Math.min(23, Math.max(0, Math.round(Number(s.lateAfterHour ?? 7) || 0))),
      lateAfterMinute: Math.min(59, Math.max(0, Math.round(Number(s.lateAfterMinute ?? 15) || 0))),
      logoDataUrl: safeLogo(s.logoDataUrl),
      foundationLogoDataUrl: safeLogo(s.foundationLogoDataUrl),
      letterheadHeader: String(s.letterheadHeader || "").slice(0, 120),
      letterheadAddress: String(s.letterheadAddress || "").slice(0, 200),
      letterheadContact: String(s.letterheadContact || "").slice(0, 150),
      departments: String(s.departments || "").slice(0, 200),
      fontFamily: fontChoices.includes(rawFont) ? rawFont : "SANS",
      fontScalePercent: Math.min(125, Math.max(85, Math.round(Number(s.fontScalePercent ?? 100) || 100))),
      homeHeadline: String(s.homeHeadline || "").slice(0, 100),
      homeSubtitle: String(s.homeSubtitle || "").slice(0, 200),
      homeBannerNote: String(s.homeBannerNote || "").slice(0, 220),
      homeBannerUrl: safeLogo(s.homeBannerUrl),
      loginBannerUrl: safeLogo(s.loginBannerUrl),
      academicYear: String(s.academicYear || "2026/2027").slice(0, 30),
      defaultExamTitle: String(s.defaultExamTitle || "PAS Ganjil").slice(0, 80),
      defaultExamRoom: String(s.defaultExamRoom || "").slice(0, 40),
      examCardPublished: Boolean(s.examCardPublished),
      weekendDaysOff: String(s.weekendDaysOff ?? "6,7").slice(0, 30),
      holidaysText: String(s.holidaysText || "").slice(0, 16000),
      pklEnabled: Boolean(s.pklEnabled),
      pklTargetClasses: String(s.pklTargetClasses || "").slice(0, 240),
      pklStartDate: String(s.pklStartDate || "").slice(0, 10),
      pklEndDate: String(s.pklEndDate || "").slice(0, 10),
      pklAllowStudentSelfCheckIn: Boolean(s.pklAllowStudentSelfCheckIn),
      pklShiftsJson: String(s.pklShiftsJson || "").slice(0, 16000)
    };
  }

  const dateRe = /^\d{4}-\d{2}-\d{2}$/;
  const timeRe = /^\d{2}:\d{2}$/;
  const idRe = /^[a-zA-Z0-9_\-]{1,128}$/;

  const students = (Array.isArray(root.students) ? root.students : [])
    .map((o) => {
      if (!o || typeof o !== "object") return null;
      const nis = String(o.nis || "").trim().slice(0, 30);
      const name = String(o.name || "").trim().slice(0, 80);
      const className = String(o.className || "").trim().slice(0, 40);
      if (!nis || name.length < 2 || !className) return null;
      let qr = String(o.qrCode || "").trim().slice(0, 80);
      if (!qr || qr.toUpperCase().startsWith("HKR:")) qr = nis;
      if (qr.length < 3) qr = `${qr}000`.slice(0, 3);
      const emailRaw = String(o.linkedEmail || "").trim().toLowerCase().slice(0, 100);
      return {
        id: String(o.id || "").trim(),
        nis,
        nisn: cleanOpt(o.nisn, 30),
        name,
        className,
        qrCode: qr,
        faceEnrolled: Boolean(o.faceEnrolled),
        linkedEmail: emailRaw.includes("@") && emailRaw.length >= 5 ? emailRaw : undefined,
        phone: cleanOpt(o.phone, 30),
        parentPhone: cleanOpt(o.parentPhone, 30),
        address: cleanOpt(o.address, 200),
        bio: cleanOpt(o.bio, 200),
        examRoom: cleanOpt(o.examRoom, 40),
        examNumber: cleanOpt(o.examNumber, 40),
        photoUrl: safeLogo(o.photoUrl) || undefined
      };
    })
    .filter(Boolean);

  const allowedTeacherRoles = ["ADMIN", "WALAS", "GURU"];
  const teachers = (Array.isArray(root.teachers) ? root.teachers : [])
    .map((o) => {
      if (!o || typeof o !== "object") return null;
      const nip = String(o.nip || "").trim().slice(0, 40);
      const name = String(o.name || "").trim().slice(0, 80);
      if (!nip || name.length < 2) return null;
      const rawRole = String(o.role || "GURU").trim().toUpperCase();
      return {
        id: String(o.id || "").trim(),
        nip,
        name,
        role: allowedTeacherRoles.includes(rawRole) ? rawRole : "GURU",
        homeroomClass: cleanOpt(o.homeroomClass, 240),
        email: cleanOpt(o.email, 100)?.toLowerCase(),
        subject: cleanOpt(o.subject, 80),
        phone: cleanOpt(o.phone, 30)
      };
    })
    .filter(Boolean);

  const subjects = (Array.isArray(root.subjects) ? root.subjects : [])
    .map((o) => {
      if (!o || typeof o !== "object") return null;
      const code = String(o.code || "").trim().slice(0, 20);
      const name = String(o.name || "").trim().slice(0, 80);
      if (!code || name.length < 2) return null;
      return {
        id: String(o.id || "").trim(),
        code,
        name,
        className: cleanOpt(o.className, 40),
        teacherName: cleanOpt(o.teacherName, 80),
        kkm: Math.min(100, Math.max(0, Math.round(Number(o.kkm ?? 75) || 0))),
        notes: cleanOpt(o.notes, 200)
      };
    })
    .filter(Boolean);

  const examSchedules = (Array.isArray(root.examSchedules) ? root.examSchedules : [])
    .map((o) => {
      if (!o || typeof o !== "object") return null;
      const examTitle = String(o.examTitle || "").trim().slice(0, 80);
      const subjectName = String(o.subjectName || "").trim().slice(0, 80);
      const className = String(o.className || "").trim().slice(0, 40);
      const dateKey = String(o.dateKey || "").trim();
      const startTime = String(o.startTime || "").trim();
      const endTime = String(o.endTime || "").trim();
      const room = String(o.room || "").trim().slice(0, 40);
      if (examTitle.length < 2 || subjectName.length < 2 || !className || !dateRe.test(dateKey) || !timeRe.test(startTime) || !timeRe.test(endTime) || !room) {
        return null;
      }
      return {
        id: String(o.id || "").trim(),
        examTitle,
        subjectCode: cleanOpt(o.subjectCode, 20),
        subjectName,
        className,
        dateKey,
        startTime,
        endTime,
        room,
        proctorName: cleanOpt(o.proctorName, 80),
        notes: cleanOpt(o.notes, 200)
      };
    })
    .filter(Boolean);

  const allowedOfficerTitles = ["ADMIN", "WALAS", "KETUA_KELAS", "WAKIL_KETUA", "SEKRETARIS", "PENGURUS"];
  const officers = (Array.isArray(root.officers) ? root.officers : [])
    .map((o) => {
      if (!o || typeof o !== "object") return null;
      const name = String(o.name || "").trim().slice(0, 80);
      const email = String(o.email || "").trim().toLowerCase().slice(0, 100);
      if (name.length < 2 || !email.includes("@") || email.length < 5) return null;
      const rawTitle = String(o.title || "PENGURUS").trim().toUpperCase();
      return {
        id: String(o.id || "").trim(),
        name,
        email,
        title: allowedOfficerTitles.includes(rawTitle) ? rawTitle : "PENGURUS",
        assignedClass: cleanOpt(o.assignedClass, 240),
        studentId: cleanOpt(o.studentId, 100),
        active: o.active !== false
      };
    })
    .filter(Boolean);

  const allowedStatuses = ["HADIR", "TERLAMBAT", "IZIN", "SAKIT", "ALPA"];
  const allowedMethods = ["QR", "FACE", "MAP", "QR_MAP_FACE", "MANUAL"];
  const attendance = (Array.isArray(root.attendance) ? root.attendance : [])
    .map((o) => {
      if (!o || typeof o !== "object") return null;
      const studentId = String(o.studentId || "").trim();
      const studentName = String(o.studentName || "").trim().slice(0, 80);
      const studentNis = String(o.studentNis || "").trim().slice(0, 30);
      const className = String(o.className || "").trim().slice(0, 40);
      const dateKey = String(o.dateKey || "").trim();
      const timeText = String(o.timeText || "").trim();
      if (!idRe.test(studentId) || !studentName || !studentNis || !className || !dateRe.test(dateKey) || !timeRe.test(timeText)) {
        return null;
      }
      const rawStatus = String(o.status || "HADIR").trim().toUpperCase();
      const rawMethod = String(o.method || "MANUAL").trim().toUpperCase();
      const rec = {
        id: String(o.id || "").trim(),
        studentId,
        studentName,
        studentNis,
        className,
        dateKey,
        timeText,
        status: allowedStatuses.includes(rawStatus) ? rawStatus : "HADIR",
        method: allowedMethods.includes(rawMethod) ? rawMethod : "MANUAL",
        locationVerified: Boolean(o.locationVerified),
        faceVerified: Boolean(o.faceVerified),
        qrVerified: Boolean(o.qrVerified),
        notes: cleanOpt(o.notes, 200),
        recordedByUid: cleanOpt(o.recordedByUid, 128),
        recordedByName: cleanOpt(o.recordedByName, 80),
        recordedByRole: cleanOpt(o.recordedByRole, 40),
        pklShiftId: cleanOpt(o.pklShiftId, 40),
        pklShiftName: cleanOpt(o.pklShiftName, 60),
        attendanceType: o.attendanceType === "PKL" || o.attendanceType === "REGULER" ? o.attendanceType : undefined
      };
      if (typeof o.latitude === "number" && Number.isFinite(o.latitude) && o.latitude >= -90 && o.latitude <= 90) rec.latitude = o.latitude;
      if (typeof o.longitude === "number" && Number.isFinite(o.longitude) && o.longitude >= -180 && o.longitude <= 180) rec.longitude = o.longitude;
      if (typeof o.distanceMeters === "number" && Number.isFinite(o.distanceMeters)) {
        rec.distanceMeters = Math.min(20000000, Math.max(0, Math.round(o.distanceMeters)));
      }
      return rec;
    })
    .filter(Boolean);

  return {
    format: String(root.format || BACKUP_FORMAT),
    exportedAt: String(root.exportedAt || ""),
    schoolName: String(root.schoolName || settings?.schoolName || "Sekolah"),
    settings,
    students,
    teachers,
    subjects,
    examSchedules,
    officers,
    attendance
  };
}
