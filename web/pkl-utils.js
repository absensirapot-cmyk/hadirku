const TIME_RE = /^([01]\d|2[0-3]):[0-5]\d$/;
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;

const DAY_LABELS = {
  1: "Sen",
  2: "Sel",
  3: "Rab",
  4: "Kam",
  5: "Jum",
  6: "Sab",
  7: "Min"
};

export const ALL_DAY_ENTRIES = [
  [1, "Sen"],
  [2, "Sel"],
  [3, "Rab"],
  [4, "Kam"],
  [5, "Jum"],
  [6, "Sab"],
  [7, "Min"]
];

export const DEFAULT_PKL_PRESETS = [
  {
    id: "pagi",
    name: "Shift Pagi",
    startTime: "07:00",
    lateAfterTime: "07:15",
    endTime: "15:00",
    activeDays: "1,2,3,4,5,6",
    classes: "",
    enabled: true
  },
  {
    id: "siang",
    name: "Shift Siang",
    startTime: "14:00",
    lateAfterTime: "14:15",
    endTime: "21:00",
    activeDays: "1,2,3,4,5,6",
    classes: "",
    enabled: true
  },
  {
    id: "malam",
    name: "Shift Malam",
    startTime: "21:00",
    lateAfterTime: "21:15",
    endTime: "05:00",
    activeDays: "1,2,3,4,5,6,7",
    classes: "",
    enabled: true
  }
];

export function isValidTime(raw) {
  return TIME_RE.test(String(raw || "").trim());
}

export function isValidDateOrEmpty(raw) {
  const clean = String(raw || "").trim();
  return !clean || DATE_RE.test(clean);
}

export function sanitizeShiftId(raw) {
  const cleaned = String(raw || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9_-]/g, "_")
    .replace(/_+/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 40);
  return cleaned || `shift_${Date.now().toString(36)}`;
}

export function timeToMinutes(hhmm, fallback = 7 * 60) {
  const parts = String(hhmm || "").trim().split(":");
  if (parts.length !== 2) return fallback;
  const h = Number(parts[0]);
  const m = Number(parts[1]);
  if (!Number.isFinite(h) || !Number.isFinite(m)) return fallback;
  return Math.min(23, Math.max(0, Math.floor(h))) * 60 + Math.min(59, Math.max(0, Math.floor(m)));
}

export function parseActiveDays(raw) {
  const set = new Set();
  String(raw || "")
    .split(/[,;\s]+/)
    .forEach((tok) => {
      const n = Number(tok.trim());
      if (Number.isInteger(n) && n >= 1 && n <= 7) set.add(n);
    });
  if (set.size === 0) return [1, 2, 3, 4, 5, 6];
  return Array.from(set).sort((a, b) => a - b);
}

export function serializeActiveDays(days) {
  return Array.from(new Set((days || []).map(Number).filter((n) => Number.isInteger(n) && n >= 1 && n <= 7)))
    .sort((a, b) => a - b)
    .join(",");
}

export function formatShiftDays(activeDays) {
  const sorted = parseActiveDays(activeDays);
  if (sorted.length === 7) return "Setiap hari";
  if (sorted.join(",") === "1,2,3,4,5") return "Sen–Jum";
  if (sorted.join(",") === "1,2,3,4,5,6") return "Sen–Sab";
  return sorted.map((d) => DAY_LABELS[d]).filter(Boolean).join(", ");
}

export function parseClassTokens(raw) {
  return String(raw || "")
    .split(/[,;\n]+/)
    .map((s) => s.trim())
    .filter(Boolean);
}

export function normalizeClassTokens(list) {
  const seen = new Set();
  const out = [];
  (Array.isArray(list) ? list : parseClassTokens(list)).forEach((c) => {
    const clean = String(c || "").trim();
    const key = clean.toLowerCase();
    if (clean && !seen.has(key)) {
      seen.add(key);
      out.push(clean);
    }
  });
  return out.sort((a, b) => a.localeCompare(b)).join(",");
}

export function matchesClassList(rawList, className) {
  const target = String(className || "").trim().toLowerCase();
  if (!target) return false;
  const tokens = parseClassTokens(rawList);
  if (!tokens.length) return true;
  return tokens.some((t) => {
    const low = t.toLowerCase();
    return low === "all" || low === target;
  });
}

export function parsePklShifts(rawJson) {
  const text = String(rawJson || "").trim();
  if (!text) return [];
  try {
    const arr = JSON.parse(text);
    if (!Array.isArray(arr)) return [];
    const out = [];
    for (const o of arr) {
      if (!o || typeof o !== "object") continue;
      const name = String(o.name || "").trim().slice(0, 60);
      if (!name) continue;
      const startTime = isValidTime(o.startTime) ? String(o.startTime).trim() : "07:00";
      const lateAfterTime = isValidTime(o.lateAfterTime) ? String(o.lateAfterTime).trim() : startTime;
      const endTime = isValidTime(o.endTime) ? String(o.endTime).trim() : "15:00";
      out.push({
        id: sanitizeShiftId(o.id || name),
        name,
        startTime,
        lateAfterTime,
        endTime,
        activeDays: serializeActiveDays(parseActiveDays(o.activeDays || "1,2,3,4,5,6")),
        classes: normalizeClassTokens(o.classes || ""),
        enabled: o.enabled !== false
      });
    }
    return out;
  } catch {
    return [];
  }
}

export function serializePklShifts(shifts) {
  const out = [];
  for (const s of shifts || []) {
    const name = String(s.name || "").trim().slice(0, 60);
    if (!name) continue;
    out.push({
      id: sanitizeShiftId(s.id || name),
      name,
      startTime: isValidTime(s.startTime) ? String(s.startTime).trim() : "07:00",
      lateAfterTime: isValidTime(s.lateAfterTime) ? String(s.lateAfterTime).trim() : "07:15",
      endTime: isValidTime(s.endTime) ? String(s.endTime).trim() : "15:00",
      activeDays: serializeActiveDays(parseActiveDays(s.activeDays || "1,2,3,4,5,6")),
      classes: normalizeClassTokens(s.classes || ""),
      enabled: s.enabled !== false
    });
  }
  return out.length ? JSON.stringify(out).slice(0, 16000) : "";
}

export function isoWeekdayForDateKey(dateKey) {
  const parts = String(dateKey || "").trim().split("-").map(Number);
  if (parts.length !== 3 || parts.some((n) => !Number.isFinite(n))) return 1;
  const d = new Date(parts[0], parts[1] - 1, parts[2]);
  const jsDay = d.getDay(); // 0=Sun..6=Sat
  return jsDay === 0 ? 7 : jsDay;
}

export function todayDateKey() {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

export function isDateInPklRange(settings, dateKey = todayDateKey()) {
  const start = String(settings?.pklStartDate || "").trim();
  const end = String(settings?.pklEndDate || "").trim();
  if (start && DATE_RE.test(start) && dateKey < start) return false;
  if (end && DATE_RE.test(end) && dateKey > end) return false;
  return true;
}

export function isClassTargetedForPkl(settings, className) {
  const raw = String(settings?.pklTargetClasses || "").trim();
  if (!raw || raw.toUpperCase() === "ALL") return true;
  return matchesClassList(raw, className);
}

export function isPklActiveForClass(settings, className, dateKey = todayDateKey()) {
  if (!settings?.pklEnabled) return false;
  if (!isDateInPklRange(settings, dateKey)) return false;
  return isClassTargetedForPkl(settings, className);
}

export function getAvailableShiftsForClass(settings, className, dateKey = todayDateKey()) {
  if (!isPklActiveForClass(settings, className, dateKey)) return [];
  const weekday = isoWeekdayForDateKey(dateKey);
  return parsePklShifts(settings?.pklShiftsJson).filter((shift) => {
    if (!shift.enabled) return false;
    if (!parseActiveDays(shift.activeDays).includes(weekday)) return false;
    const cls = String(shift.classes || "").trim();
    if (cls && cls.toUpperCase() !== "ALL") {
      return matchesClassList(cls, className);
    }
    return true;
  });
}

export function computePklStatus(shift, nowHour, nowMinute) {
  const now = new Date();
  const h = Number.isFinite(nowHour) ? nowHour : now.getHours();
  const m = Number.isFinite(nowMinute) ? nowMinute : now.getMinutes();
  const nowMin = h * 60 + m;
  const startMin = timeToMinutes(shift?.startTime, 7 * 60);
  const lateMin = timeToMinutes(shift?.lateAfterTime, startMin + 15);
  const endMin = timeToMinutes(shift?.endTime, 15 * 60);
  const isOvernight = endMin <= startMin;

  if (!isOvernight) {
    return nowMin > lateMin ? "TERLAMBAT" : "HADIR";
  }
  const lateWrapsPastMidnight = lateMin < startMin;
  if (!lateWrapsPastMidnight) {
    return nowMin > lateMin || nowMin <= endMin ? "TERLAMBAT" : "HADIR";
  }
  return nowMin > lateMin && nowMin <= endMin ? "TERLAMBAT" : "HADIR";
}

export function getShiftStatusLabel(shift) {
  const now = new Date();
  const nowMin = now.getHours() * 60 + now.getMinutes();
  const startMin = timeToMinutes(shift?.startTime, 7 * 60);
  const endMin = timeToMinutes(shift?.endTime, 15 * 60);
  const isOvernight = endMin <= startMin;
  const inProgress = !isOvernight
    ? nowMin >= startMin && nowMin <= endMin
    : nowMin >= startMin || nowMin <= endMin;
  if (inProgress) return "Sedang berlangsung";
  if (!isOvernight && nowMin < startMin) return "Belum mulai";
  if (!isOvernight && nowMin > endMin) return "Sudah selesai";
  return "Shift malam";
}
