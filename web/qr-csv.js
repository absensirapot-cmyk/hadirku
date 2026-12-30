export function esc(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

export function sanitizeDocId(prefix, raw) {
  const cleaned = String(raw ?? "")
    .trim()
    .replace(/[^a-zA-Z0-9_\-]/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 100);
  return cleaned ? `${prefix}_${cleaned}` : `${prefix}_${Date.now()}`;
}

export function studentRegistryKey(nipd, nisn) {
  const cleanNis = String(nipd ?? "").trim().replace(/[^a-zA-Z0-9_\-]/g, "_").replace(/^_+|_+$/g, "");
  const cleanNisn = String(nisn ?? "").trim().replace(/[^a-zA-Z0-9_\-]/g, "_").replace(/^_+|_+$/g, "");
  return `reg_${cleanNis}__${cleanNisn}`.slice(0, 120);
}

export function generateSchoolCode() {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const arr = new Uint8Array(6);
  crypto.getRandomValues(arr);
  return Array.from(arr, (b) => chars[b % chars.length]).join("");
}

export function effectiveQr(qrCode, nipd) {
  const clean = String(qrCode ?? "").trim();
  if (!clean || clean.toUpperCase().startsWith("HKR:")) {
    return String(nipd ?? "").trim();
  }
  return clean;
}

export function normalizeQr(raw) {
  const trimmed = String(raw ?? "").trim();
  return trimmed.toUpperCase().startsWith("HKR:") ? trimmed.slice(4).trim() : trimmed;
}

export function parseCheckInQrPayload(raw) {
  const trimmed = String(raw ?? "").trim();
  if (!trimmed.startsWith("HADIRKU_CHECKIN:")) return null;
  const parts = trimmed.split(":");
  if (parts.length !== 4) return null;
  const ownerId = parts[1].trim();
  const sessionId = parts[2].trim();
  const token = parts[3].trim();
  if (!ownerId || !sessionId || token.length < 8) return null;
  return { ownerId, sessionId, token };
}

export function generateQrSessionToken(length = 16) {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
  const safeLen = Math.max(12, Math.min(32, Number(length) || 16));
  const arr = new Uint8Array(safeLen);
  crypto.getRandomValues(arr);
  return Array.from(arr, (b) => chars[b % chars.length]).join("");
}

export function parseClassList(raw) {
  const seen = new Set();
  const out = [];
  String(raw ?? "")
    .split(/[,;|]+/)
    .map((x) => x.trim())
    .filter(Boolean)
    .forEach((cls) => {
      const k = cls.toLowerCase();
      if (!seen.has(k)) {
        seen.add(k);
        out.push(cls);
      }
    });
  return out;
}

export function normalizeClassList(raw) {
  return parseClassList(raw).join(",").slice(0, 240);
}

export function formatClassList(raw) {
  return parseClassList(raw).join(", ");
}

export function matchesAssignedClass(assignedRaw, className) {
  const list = parseClassList(assignedRaw);
  if (!list.length) return true;
  const target = String(className ?? "").trim().toLowerCase();
  if (!target) return false;
  return list.some((c) => c.toLowerCase() === target);
}

export function todayKey(date = new Date()) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

export function nowTimeText(date = new Date()) {
  const hh = String(date.getHours()).padStart(2, "0");
  const mm = String(date.getMinutes()).padStart(2, "0");
  return `${hh}:${mm}`;
}

export function timeGreetingId(hour = new Date().getHours()) {
  if (hour >= 4 && hour <= 10) return "Selamat pagi";
  if (hour >= 11 && hour <= 14) return "Selamat siang";
  if (hour >= 15 && hour <= 17) return "Selamat sore";
  return "Selamat malam";
}

export function buildLoginGreeting(name, roleLabel, schoolName, assignedClass = "", email = "", holidayGreeting = null) {
  const greeting = timeGreetingId();
  const fullName = String(name || "").trim() || "Pengguna";
  const cleanEmail = String(email || "").trim();
  const identity = cleanEmail ? `${fullName} (${cleanEmail})` : fullName;
  const formattedClass = formatClassList(assignedClass);
  const rolePart = formattedClass ? `${roleLabel} (${formattedClass})` : roleLabel;
  const schoolPart = String(schoolName || "").trim() || "HadirKu";
  const base = `${greeting}! Login sebagai: ${identity} • ${rolePart} di ${schoolPart}.`;
  return holidayGreeting?.headline ? `${base} ${holidayGreeting.headline}` : base;
}

export function toMillisSafe(ts) {
  if (!ts) return 0;
  if (typeof ts.toMillis === "function") return ts.toMillis();
  if (typeof ts.seconds === "number") return ts.seconds * 1000;
  if (typeof ts === "number") return ts;
  return 0;
}

export function isPresenceOnline(entry, nowMs = Date.now()) {
  if (!entry?.online) return false;
  const seen = toMillisSafe(entry.lastSeenAt || entry.updatedAt || entry.lastLoginAt);
  if (!seen) return false;
  return nowMs - seen <= 5 * 60 * 1000;
}

export function formatRelativeTimeId(ts, nowMs = Date.now()) {
  const ms = toMillisSafe(ts);
  if (!ms) return "-";
  const diffSec = Math.max(0, Math.floor((nowMs - ms) / 1000));
  if (diffSec < 60) return "Baru saja";
  if (diffSec < 3600) return `${Math.floor(diffSec / 60)} mnt lalu`;
  if (diffSec < 86400) return `${Math.floor(diffSec / 3600)} jam lalu`;
  if (diffSec < 172800) return "Kemarin";
  const d = new Date(ms);
  return `${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")} ${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
}

export function computeStatus(settings) {
  const now = new Date();
  const nowMin = now.getHours() * 60 + now.getMinutes();
  const cutMin = Number(settings.lateAfterHour ?? 7) * 60 + Number(settings.lateAfterMinute ?? 15);
  return nowMin > cutMin ? "TERLAMBAT" : "HADIR";
}

function csvEscape(value) {
  const safe = String(value ?? "").replaceAll('"', '""');
  return /[",;\n]/.test(safe) ? `"${safe}"` : safe;
}

function detectDelimiter(line) {
  const semi = (line.match(/;/g) || []).length;
  const comma = (line.match(/,/g) || []).length;
  const tab = (line.match(/\t/g) || []).length;
  if (tab >= semi && tab >= comma && tab > 0) return "\t";
  return semi > comma ? ";" : ",";
}

function splitCsvLine(line, delimiter) {
  const out = [];
  let cur = "";
  let inQuotes = false;
  for (let i = 0; i < line.length; i++) {
    const ch = line[i];
    if (ch === '"') {
      if (inQuotes && line[i + 1] === '"') {
        cur += '"';
        i++;
      } else {
        inQuotes = !inQuotes;
      }
    } else if (ch === delimiter && !inQuotes) {
      out.push(cur.trim());
      cur = "";
    } else {
      cur += ch;
    }
  }
  out.push(cur.trim());
  return out;
}

export async function emailInviteId(rawEmail) {
  const clean = String(rawEmail ?? "").trim().toLowerCase();
  if (!clean || !clean.includes("@") || clean.length < 5) return null;
  const buf = new TextEncoder().encode(clean);
  const hash = await crypto.subtle.digest("SHA-256", buf);
  const hex = Array.from(new Uint8Array(hash))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
  return `em_${hex.slice(0, 40)}`;
}

export function parseStudentsCsv(raw) {
  const lines = String(raw ?? "")
    .split(/\r?\n/)
    .map((l) => l.replace(/^\uFEFF/, "").trim())
    .filter(Boolean);
  if (!lines.length) return [];
  const delim = detectDelimiter(lines[0]);
  const head = splitCsvLine(lines[0], delim).map((c) => c.toLowerCase());
  const hasHeader = head.some((c) => c.includes("nipd") || c.includes("nis") || c.includes("nama") || c.includes("kelas"));
  const dataLines = hasHeader ? lines.slice(1) : lines;
  return dataLines.map((line) => {
    const cols = splitCsvLine(line, delim);
    if (cols.length >= 4) {
      const [nipd, nisn, name, className, rawEmail] = cols;
      if (nipd && name && name.length >= 2 && className) {
        const cleanEmail = String(rawEmail ?? "").trim().toLowerCase();
        const email = cleanEmail.includes("@") && cleanEmail.length >= 5 ? cleanEmail.slice(0, 100) : "";
        return {
          nipd: nipd.slice(0, 30),
          nisn: (nisn || "").slice(0, 30),
          name: name.slice(0, 80),
          className: className.slice(0, 40),
          email
        };
      }
    } else if (cols.length === 3) {
      const [nipd, name, className] = cols;
      if (nipd && name && name.length >= 2 && className) {
        return { nipd: nipd.slice(0, 30), nisn: "", name: name.slice(0, 80), className: className.slice(0, 40), email: "" };
      }
    }
    return null;
  }).filter(Boolean);
}

export function parseStudentEmailsCsv(raw) {
  const lines = String(raw ?? "")
    .split(/\r?\n/)
    .map((l) => l.replace(/^\uFEFF/, "").trim())
    .filter(Boolean);
  if (!lines.length) return [];
  const delim = detectDelimiter(lines[0]);
  const head = splitCsvLine(lines[0], delim).map((c) => c.toLowerCase());
  const hasHeader = head.some((c) => c.includes("nipd") || c.includes("nis") || c.includes("email"));
  const dataLines = hasHeader ? lines.slice(1) : lines;
  return dataLines.map((line) => {
    const cols = splitCsvLine(line, delim);
    if (cols.length >= 2) {
      const nipd = String(cols[0] || "").trim().slice(0, 30);
      const email = String(cols[1] || "").trim().toLowerCase().slice(0, 100);
      if (nipd && email.includes("@") && email.length >= 5) {
        return { nipd, email };
      }
    }
    return null;
  }).filter(Boolean);
}

export function parseOfficersCsv(raw) {
  const lines = String(raw ?? "")
    .split(/\r?\n/)
    .map((l) => l.replace(/^\uFEFF/, "").trim())
    .filter(Boolean);
  if (!lines.length) return [];
  const delim = detectDelimiter(lines[0]);
  const head = splitCsvLine(lines[0], delim).map((c) => c.toLowerCase());
  const hasHeader = head.some((c) => c.includes("nama") || c.includes("email") || c.includes("jabatan") || c.includes("kelas"));
  const dataLines = hasHeader ? lines.slice(1) : lines;
  const allowedTitles = ["ADMIN", "WALAS", "KETUA_KELAS", "WAKIL_KETUA", "SEKRETARIS", "PENGURUS"];
  return dataLines.map((line) => {
    const cols = splitCsvLine(line, delim);
    if (cols.length >= 2) {
      const name = String(cols[0] || "").trim().slice(0, 80);
      const email = String(cols[1] || "").trim().toLowerCase().slice(0, 100);
      const rawTitle = String(cols[2] || "WALAS").trim().toUpperCase().replace(/\s+/g, "_");
      const title = allowedTitles.includes(rawTitle)
        ? rawTitle
        : rawTitle.includes("KETUA") && rawTitle.includes("WAKIL")
        ? "WAKIL_KETUA"
        : rawTitle.includes("KETUA")
        ? "KETUA_KELAS"
        : rawTitle.includes("SEKRE")
        ? "SEKRETARIS"
        : rawTitle.includes("ADMIN")
        ? "ADMIN"
        : rawTitle.includes("PENGURUS")
        ? "PENGURUS"
        : "WALAS";
      const assignedClass = title === "ADMIN" ? "" : normalizeClassList(cols[3] || "");
      if (name.length >= 2 && email.includes("@") && email.length >= 5) {
        return { name, email, title, assignedClass };
      }
    }
    return null;
  }).filter(Boolean);
}

export function parseTeachersCsv(raw) {
  const lines = String(raw ?? "")
    .split(/\r?\n/)
    .map((l) => l.replace(/^\uFEFF/, "").trim())
    .filter(Boolean);
  if (!lines.length) return [];
  const delim = detectDelimiter(lines[0]);
  const head = splitCsvLine(lines[0], delim).map((c) => c.toLowerCase());
  const hasHeader = head.some((c) => c.includes("nip") || c.includes("nama") || c.includes("role"));
  const dataLines = hasHeader ? lines.slice(1) : lines;
  return dataLines.map((line) => {
    const cols = splitCsvLine(line, delim);
    if (cols.length >= 2 && cols[0] && cols[1].length >= 2) {
      const rawRole = (cols[2] || "GURU").trim().toUpperCase();
      const role = ["ADMIN", "WALAS", "GURU"].includes(rawRole) ? rawRole : "GURU";
      return {
        nip: cols[0].slice(0, 40),
        name: cols[1].slice(0, 80),
        role,
        homeroomClass: normalizeClassList(cols[3] || ""),
        email: (cols[4] || "").trim().toLowerCase().slice(0, 100)
      };
    }
    return null;
  }).filter(Boolean);
}

export function exportStudentsCsv(students) {
  const rows = ["NIPD,NISN,Nama Siswa,Kelas,Kode QR,Email Akun"];
  students.forEach((s) => {
    rows.push([
      csvEscape(s.nis),
      csvEscape(s.nisn || ""),
      csvEscape(s.name),
      csvEscape(s.className),
      csvEscape(effectiveQr(s.qrCode, s.nis)),
      csvEscape(s.linkedEmail || "")
    ].join(","));
  });
  return rows.join("\n");
}

export function exportTeachersCsv(teachers) {
  const rows = ["NIP,Nama Guru,Role,Kelas Binaan,Email"];
  teachers.forEach((t) => {
    rows.push([
      csvEscape(t.nip),
      csvEscape(t.name),
      csvEscape(t.role),
      csvEscape(t.homeroomClass || ""),
      csvEscape(t.email || "")
    ].join(","));
  });
  return rows.join("\n");
}

export function exportReportCsv(rangeLabel, reportRows, filterSummary = "") {
  const rows = [`Periode: ${rangeLabel}`];
  if (filterSummary) rows.push(`Filter: ${filterSummary}`);
  rows.push("NIPD,NISN,Nama Siswa,Kelas,Hadir,Terlambat,Izin,Sakit,Alpa,Total,Persentase (%)");
  reportRows.forEach((r) => {
    rows.push([
      csvEscape(r.student.nis),
      csvEscape(r.student.nisn || ""),
      csvEscape(r.student.name),
      csvEscape(r.student.className),
      r.hadir, r.terlambat, r.izin, r.sakit, r.alpa, r.total, r.pct.toFixed(1)
    ].join(","));
  });
  return rows.join("\n");
}

export function downloadText(filename, content, mime = "text/csv;charset=utf-8") {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export function drawQrOnCanvas(canvas, text, sizePx = 220) {
  if (!canvas || !window.qrcode) return false;
  try {
    const qr = window.qrcode(0, "M");
    qr.addData(String(text || ""));
    qr.make();
    const count = qr.getModuleCount();
    const margin = 2;
    const total = count + margin * 2;
    canvas.width = sizePx;
    canvas.height = sizePx;
    const ctx = canvas.getContext("2d");
    ctx.fillStyle = "#ffffff";
    ctx.fillRect(0, 0, sizePx, sizePx);
    const cell = sizePx / total;
    ctx.fillStyle = "#0f5c6e";
    for (let r = 0; r < count; r++) {
      for (let c = 0; c < count; c++) {
        if (qr.isDark(r, c)) {
          ctx.fillRect((c + margin) * cell, (r + margin) * cell, Math.ceil(cell), Math.ceil(cell));
        }
      }
    }
    return true;
  } catch {
    return false;
  }
}

export const FONT_STACKS = {
  SANS: 'system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
  SERIF: 'Georgia, "Times New Roman", Times, serif',
  MONO: 'ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace',
  ROUNDED: '"Nunito", "Quicksand", "Varela Round", ui-rounded, system-ui, sans-serif'
};

export function resolveFontStack(key) {
  return FONT_STACKS[String(key || "SANS").toUpperCase()] || FONT_STACKS.SANS;
}

export function parseDepartments(raw) {
  return String(raw || "")
    .split(/[,\n;|]+/)
    .map((x) => x.trim())
    .filter(Boolean)
    .slice(0, 12);
}

export function safeLogoSrc(raw) {
  const s = String(raw || "").trim();
  if (!s || s.length > 150000) return "";
  if (/^data:image\/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+$/.test(s)) return s;
  if (/^https:\/\/[^\s"'<>]+$/.test(s)) return s;
  return "";
}

export function compressLogoFile(file, maxSize = 192) {
  return new Promise((resolve, reject) => {
    if (!file || !/^image\/(png|jpeg|webp|gif|svg\+xml)$/.test(file.type || "")) {
      return reject(new Error("Pilih file gambar PNG, JPG, atau WebP."));
    }
    const reader = new FileReader();
    reader.onerror = () => reject(new Error("Gagal membaca file gambar."));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error("File gambar tidak dapat dimuat."));
      img.onload = () => {
        const trySizes = [maxSize, 160, 128, 96];
        for (const side of trySizes) {
          const scale = Math.min(1, side / Math.max(img.width || 1, img.height || 1));
          const w = Math.max(1, Math.round(img.width * scale));
          const h = Math.max(1, Math.round(img.height * scale));
          const c = document.createElement("canvas");
          c.width = w;
          c.height = h;
          const ctx = c.getContext("2d");
          ctx.clearRect(0, 0, w, h);
          ctx.drawImage(img, 0, 0, w, h);
          const png = c.toDataURL("image/png");
          if (png.length <= 145000) return resolve(png);
          const webp = c.toDataURL("image/webp", 0.85);
          if (webp.startsWith("data:image/webp;base64,") && webp.length <= 145000) return resolve(webp);
          const jpeg = c.toDataURL("image/jpeg", 0.82);
          if (jpeg.length <= 145000) return resolve(jpeg);
        }
        reject(new Error("Ukuran logo terlalu besar setelah dikompres. Gunakan gambar lebih kecil."));
      };
      img.src = String(reader.result || "");
    };
    reader.readAsDataURL(file);
  });
}

export function compressBannerFile(file, maxSide = 760) {
  return new Promise((resolve, reject) => {
    if (!file || !/^image\/(png|jpeg|webp)$/.test(file.type || "")) {
      return reject(new Error("Pilih file foto JPG, PNG, atau WebP."));
    }
    const reader = new FileReader();
    reader.onerror = () => reject(new Error("Gagal membaca file foto."));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error("File foto tidak dapat dimuat."));
      img.onload = () => {
        const trySizes = [maxSide, 640, 540, 440];
        const qualities = [0.78, 0.66, 0.54];
        for (const side of trySizes) {
          const scale = Math.min(1, side / Math.max(img.width || 1, img.height || 1));
          const w = Math.max(1, Math.round(img.width * scale));
          const h = Math.max(1, Math.round(img.height * scale));
          const c = document.createElement("canvas");
          c.width = w;
          c.height = h;
          const ctx = c.getContext("2d");
          ctx.fillStyle = "#ffffff";
          ctx.fillRect(0, 0, w, h);
          ctx.drawImage(img, 0, 0, w, h);
          for (const q of qualities) {
            const jpeg = c.toDataURL("image/jpeg", q);
            if (jpeg.length <= 145000) return resolve(jpeg);
          }
        }
        reject(new Error("Ukuran foto terlalu besar setelah dikompres. Pilih foto lain."));
      };
      img.src = String(reader.result || "");
    };
    reader.readAsDataURL(file);
  });
}

function loadImageOptional(src) {
  return new Promise((resolve) => {
    const safe = safeLogoSrc(src);
    if (!safe) return resolve(null);
    const img = new Image();
    img.crossOrigin = "anonymous";
    img.onload = () => resolve(img);
    img.onerror = () => resolve(null);
    img.src = safe;
  });
}

export async function downloadPrintableQrCard(student, schoolOrSettings) {
  if (!window.qrcode) return false;
  const settings =
    schoolOrSettings && typeof schoolOrSettings === "object"
      ? schoolOrSettings
      : { schoolName: String(schoolOrSettings || "Sekolah") };
  const schoolName = String(settings.schoolName || "Sekolah");
  const headerLine = String(settings.letterheadHeader || "").trim();
  const addressLine = String(settings.letterheadAddress || "").trim();
  const deptLine = parseDepartments(settings.departments).join(" • ");
  const fontStack = resolveFontStack(settings.fontFamily);
  const [foundationImg, logoImg] = await Promise.all([
    loadImageOptional(settings.foundationLogoDataUrl),
    loadImageOptional(settings.logoDataUrl)
  ]);

  const qrValue = effectiveQr(student.qrCode, student.nis);
  const card = document.createElement("canvas");
  card.width = 900;
  card.height = 1220;
  const ctx = card.getContext("2d");

  const roundRect = (x, y, w, h, r) => {
    ctx.beginPath();
    ctx.roundRect(x, y, w, h, r);
  };

  const drawLogoBox = (img, x, y, boxSize = 116) => {
    ctx.save();
    ctx.fillStyle = "#ffffff";
    roundRect(x, y, boxSize, boxSize, 22);
    ctx.fill();
    ctx.beginPath();
    ctx.roundRect(x + 6, y + 6, boxSize - 12, boxSize - 12, 16);
    ctx.clip();
    const inner = boxSize - 12;
    const scale = Math.min(inner / img.width, inner / img.height);
    const dw = img.width * scale;
    const dh = img.height * scale;
    ctx.drawImage(img, x + 6 + (inner - dw) / 2, y + 6 + (inner - dh) / 2, dw, dh);
    ctx.restore();
  };

  ctx.fillStyle = "#f5f9fa";
  ctx.fillRect(0, 0, card.width, card.height);

  ctx.fillStyle = "#ffffff";
  roundRect(36, 36, 828, 1148, 44);
  ctx.fill();

  ctx.fillStyle = "#0f5c6e";
  roundRect(36, 36, 828, 228, 44);
  ctx.fill();
  ctx.fillRect(36, 178, 828, 86);

  if (foundationImg && logoImg) {
    drawLogoBox(logoImg, 64, 86, 114);
    drawLogoBox(foundationImg, 722, 86, 114);
    ctx.textAlign = "center";
    if (headerLine) {
      ctx.fillStyle = "#d9f1f6";
      ctx.font = `600 20px ${fontStack}`;
      ctx.fillText(headerLine.slice(0, 38), 450, 96);
    }
    ctx.fillStyle = "#ffffff";
    ctx.font = `bold 32px ${fontStack}`;
    ctx.fillText(schoolName.slice(0, 26), 450, headerLine ? 138 : 122);
    if (deptLine) {
      ctx.fillStyle = "#fef3c7";
      ctx.font = `600 18px ${fontStack}`;
      ctx.fillText(deptLine.slice(0, 44), 450, headerLine ? 172 : 160);
    }
    ctx.fillStyle = "#d9f1f6";
    ctx.font = `18px ${fontStack}`;
    ctx.fillText(
      addressLine ? addressLine.slice(0, 46) : "KARTU ABSENSI SISWA • HADIRKU",
      450,
      deptLine ? 204 : 186
    );
    if (addressLine) {
      ctx.fillStyle = "#fef3c7";
      ctx.font = `bold 18px ${fontStack}`;
      ctx.fillText("KARTU ABSENSI SISWA • HADIRKU", 450, 234);
    }
  } else if (logoImg || foundationImg) {
    const soloImg = logoImg || foundationImg;
    drawLogoBox(soloImg, 68, 82, 128);
    ctx.textAlign = "left";
    const tx = 220;
    if (headerLine) {
      ctx.fillStyle = "#d9f1f6";
      ctx.font = `600 21px ${fontStack}`;
      ctx.fillText(headerLine.slice(0, 42), tx, 102);
    }
    ctx.fillStyle = "#ffffff";
    ctx.font = `bold 33px ${fontStack}`;
    ctx.fillText(schoolName.slice(0, 29), tx, headerLine ? 142 : 124);
    if (deptLine) {
      ctx.fillStyle = "#fef3c7";
      ctx.font = `600 19px ${fontStack}`;
      ctx.fillText(deptLine.slice(0, 48), tx, headerLine ? 174 : 160);
    }
    ctx.fillStyle = "#d9f1f6";
    ctx.font = `20px ${fontStack}`;
    ctx.fillText(
      addressLine ? addressLine.slice(0, 50) : "KARTU ABSENSI SISWA • HADIRKU",
      tx,
      deptLine ? 204 : 186
    );
    if (addressLine) {
      ctx.fillStyle = "#fef3c7";
      ctx.font = `bold 19px ${fontStack}`;
      ctx.fillText("KARTU ABSENSI SISWA • HADIRKU", tx, 234);
    }
  } else {
    ctx.textAlign = "center";
    if (headerLine) {
      ctx.fillStyle = "#d9f1f6";
      ctx.font = `600 22px ${fontStack}`;
      ctx.fillText(headerLine.slice(0, 48), 450, 94);
    }
    ctx.fillStyle = "#ffffff";
    ctx.font = `bold 38px ${fontStack}`;
    ctx.fillText(schoolName.slice(0, 34), 450, headerLine ? 138 : 120);
    if (deptLine) {
      ctx.fillStyle = "#fef3c7";
      ctx.font = `600 20px ${fontStack}`;
      ctx.fillText(deptLine.slice(0, 54), 450, headerLine ? 172 : 158);
    }
    ctx.fillStyle = "#d9f1f6";
    ctx.font = `21px ${fontStack}`;
    ctx.fillText(
      addressLine ? addressLine.slice(0, 60) : "KARTU ABSENSI SISWA • HADIRKU",
      450,
      deptLine ? 204 : 184
    );
    if (addressLine) {
      ctx.fillStyle = "#fef3c7";
      ctx.font = `bold 20px ${fontStack}`;
      ctx.fillText("KARTU ABSENSI SISWA • HADIRKU", 450, 236);
    }
  }

  ctx.textAlign = "center";
  const qrCanvas = document.createElement("canvas");
  drawQrOnCanvas(qrCanvas, qrValue, 520);
  ctx.strokeStyle = "#d7ecef";
  ctx.lineWidth = 6;
  roundRect(160, 300, 580, 580, 36);
  ctx.stroke();
  ctx.drawImage(qrCanvas, 190, 330);

  ctx.fillStyle = "#0f272e";
  ctx.font = `bold 44px ${fontStack}`;
  ctx.fillText(String(student.name || "").slice(0, 28), 450, 955);

  ctx.fillStyle = "#0f5c6e";
  ctx.font = `bold 32px ${fontStack}`;
  ctx.fillText(String(student.className || "").slice(0, 34), 450, 1008);

  ctx.fillStyle = "#4a6268";
  ctx.font = "29px ui-monospace, monospace";
  ctx.fillText(`NIPD: ${student.nis}`, 450, 1068);
  if (student.nisn) ctx.fillText(`NISN: ${student.nisn}`, 450, 1110);

  ctx.fillStyle = "#82969b";
  ctx.font = `22px ${fontStack}`;
  ctx.fillText("Tunjukkan kode QR ini saat presensi di sekolah", 450, 1158);

  card.toBlob((blob) => {
    if (!blob) return;
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `QR_${String(student.nis || "siswa").replace(/[^A-Za-z0-9_-]/g, "_")}.png`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  }, "image/png");
  return true;
}

export function calculateDistanceMeters(lat1, lon1, lat2, lon2) {
  const R = 6371000;
  const toRad = (d) => (d * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
  return Math.round(R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
}

export function formatDistance(meters) {
  if (meters == null || Number.isNaN(Number(meters))) return "-";
  const m = Number(meters);
  return m >= 1000 ? `${(m / 1000).toFixed(2)} km` : `${Math.round(m)} m`;
}

export function computeMethod(qr, location, face) {
  if (qr && location && face) return "QR_MAP_FACE";
  if (qr && !location && !face) return "QR";
  if (face && !qr && !location) return "FACE";
  if (location && !qr && !face) return "MAP";
  if (qr || location || face) return "QR_MAP_FACE";
  return "MANUAL";
}

export function initials(name) {
  const parts = String(name ?? "").trim().split(/\s+/).filter(Boolean);
  if (!parts.length) return "S";
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[1][0]}`.toUpperCase();
}

export function formatShortDateId(dateKey) {
  if (!dateKey || !/^\d{4}-\d{2}-\d{2}$/.test(dateKey)) return dateKey || "";
  const [y, m, d] = dateKey.split("-").map(Number);
  try {
    return new Date(y, m - 1, d).toLocaleDateString("id-ID", {
      day: "2-digit",
      month: "short",
      year: "numeric"
    });
  } catch {
    return dateKey;
  }
}

export function buildRangeLabel(range, customStart = "", customEnd = "") {
  if (range === "TODAY") return "Hari Ini";
  if (range === "WEEK") return "7 Hari Terakhir";
  if (range === "MONTH") return "Bulan Ini";
  if (range === "CUSTOM") {
    if (customStart && customEnd) return `${formatShortDateId(customStart)} – ${formatShortDateId(customEnd)}`;
    if (customStart) return `Mulai ${formatShortDateId(customStart)}`;
    if (customEnd) return `Sampai ${formatShortDateId(customEnd)}`;
    return "Rentang Tanggal";
  }
  return "Semua Periode";
}

export function filterRecordsByRange(records, range, customStart = "", customEnd = "") {
  const today = todayKey();
  if (range === "TODAY") return records.filter((r) => r.dateKey === today);
  if (range === "WEEK") {
    const d = new Date();
    d.setDate(d.getDate() - 6);
    const start = todayKey(d);
    return records.filter((r) => (r.dateKey || "") >= start);
  }
  if (range === "MONTH") {
    const prefix = today.slice(0, 7);
    return records.filter((r) => (r.dateKey || "").startsWith(prefix));
  }
  if (range === "CUSTOM") {
    const start = String(customStart || "").trim();
    const end = String(customEnd || "").trim();
    return records.filter((r) => {
      const k = r.dateKey || "";
      if (!k) return false;
      if (start && k < start) return false;
      if (end && k > end) return false;
      return true;
    });
  }
  return records;
}

export function filterRecordsByStatus(records, statusFilter = "Semua") {
  if (!statusFilter || statusFilter === "Semua") return records;
  return records.filter((r) => r.status === statusFilter);
}

export const CALENDAR_CATEGORIES = {
  LIBUR_SEMESTER: { id: "LIBUR_SEMESTER", label: "Libur Semester", short: "Semester", isHoliday: true },
  LIBUR_BESAR: { id: "LIBUR_BESAR", label: "Hari Besar / Nasional", short: "Hari Besar", isHoliday: true },
  LIBUR_KHUSUS: { id: "LIBUR_KHUSUS", label: "Libur Khusus Sekolah", short: "Khusus", isHoliday: true },
  HARI_EFEKTIF: { id: "HARI_EFEKTIF", label: "Hari Efektif (Override)", short: "Efektif", isHoliday: false }
};

export const WEEKDAY_ITEMS = [
  { iso: 1, short: "Sen", full: "Senin" },
  { iso: 2, short: "Sel", full: "Selasa" },
  { iso: 3, short: "Rab", full: "Rabu" },
  { iso: 4, short: "Kam", full: "Kamis" },
  { iso: 5, short: "Jum", full: "Jumat" },
  { iso: 6, short: "Sab", full: "Sabtu" },
  { iso: 7, short: "Min", full: "Minggu" }
];

export function isValidDateKey(raw) {
  return /^\d{4}-\d{2}-\d{2}$/.test(String(raw || "").trim());
}

export function parseWeekendDaysOff(raw) {
  if (raw == null) return [6, 7];
  const clean = String(raw).trim();
  if (!clean) return [6, 7];
  if (clean.toUpperCase() === "NONE") return [];
  return Array.from(
    new Set(
      clean
        .split(/[,;\s]+/)
        .map((x) => Number(x.trim()))
        .filter((n) => Number.isInteger(n) && n >= 1 && n <= 7)
    )
  ).sort((a, b) => a - b);
}

export function serializeWeekendDaysOff(days) {
  const clean = Array.from(new Set((days || []).map(Number).filter((n) => n >= 1 && n <= 7))).sort((a, b) => a - b);
  return clean.length ? clean.join(",") : "NONE";
}

export function formatWeekendSummary(raw) {
  const days = parseWeekendDaysOff(raw);
  if (!days.length) return "Tidak ada libur rutin (semua hari aktif)";
  return days.map((iso) => WEEKDAY_ITEMS.find((w) => w.iso === iso)?.full || iso).join(" & ");
}

export function parseCalendarEntries(raw) {
  if (!raw) return [];
  return String(raw)
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter(Boolean)
    .map((line, idx) => {
      const parts = line.split("|");
      if (parts.length < 4) return null;
      const startDate = parts[0].trim();
      if (!isValidDateKey(startDate)) return null;
      const rawEnd = parts[1].trim() || startDate;
      const endDate = isValidDateKey(rawEnd) && rawEnd >= startDate ? rawEnd : startDate;
      const rawCat = String(parts[2] || "").trim().toUpperCase();
      const category = CALENDAR_CATEGORIES[rawCat] ? rawCat : "LIBUR_KHUSUS";
      const label = parts.slice(3).join(" ").trim().slice(0, 500) || CALENDAR_CATEGORIES[category].label;
      return { id: `${idx}_${startDate}_${category}_${label}`, startDate, endDate, category, label };
    })
    .filter(Boolean)
    .sort((a, b) => a.startDate.localeCompare(b.startDate) || a.endDate.localeCompare(b.endDate) || a.label.localeCompare(b.label));
}

export function serializeCalendarEntries(entries, maxLen = 16000) {
  const lines = (entries || [])
    .filter((e) => e && isValidDateKey(e.startDate))
    .map((e) => {
      const end = isValidDateKey(e.endDate) && e.endDate >= e.startDate ? e.endDate : e.startDate;
      const cat = CALENDAR_CATEGORIES[e.category] ? e.category : "LIBUR_KHUSUS";
      const label = String(e.label || CALENDAR_CATEGORIES[cat].label).replace(/[|\r\n]+/g, " ").trim().slice(0, 500) || CALENDAR_CATEGORIES[cat].label;
      return `${e.startDate}|${end}|${cat}|${label}`;
    })
    .sort();
  let out = "";
  for (const line of lines) {
    const next = out ? `${out}\n${line}` : line;
    if (next.length > maxLen) break;
    out = next;
  }
  return out;
}

export function isoDayOfWeek(dateKey) {
  if (!isValidDateKey(dateKey)) return 1;
  const [y, m, d] = dateKey.split("-").map(Number);
  const jsDay = new Date(y, m - 1, d).getDay(); // 0=Sun..6=Sat
  return jsDay === 0 ? 7 : jsDay;
}

export function evaluateDayStatus(dateKey, settings) {
  const entries = parseCalendarEntries(settings?.holidaysText);
  const override = entries.find((e) => e.category === "HARI_EFEKTIF" && dateKey >= e.startDate && dateKey <= e.endDate);
  if (override) {
    return {
      dateKey,
      isHoliday: false,
      isWeekendDefault: false,
      isEffectiveOverride: true,
      title: "Hari Efektif Khusus",
      subtitle: override.label,
      category: "HARI_EFEKTIF"
    };
  }
  const holidayMatches = entries.filter((e) => e.category !== "HARI_EFEKTIF" && dateKey >= e.startDate && dateKey <= e.endDate);
  if (holidayMatches.length > 0) {
    const first = holidayMatches[0];
    const cat = CALENDAR_CATEGORIES[first.category] || CALENDAR_CATEGORIES.LIBUR_KHUSUS;
    return {
      dateKey,
      isHoliday: true,
      isWeekendDefault: false,
      isEffectiveOverride: false,
      title: holidayMatches.length > 1 ? `Hari Libur (${holidayMatches.length} pengumuman)` : `Hari Libur • ${cat.short}`,
      subtitle: holidayMatches.map((h) => h.label).join(" • "),
      category: first.category,
      matchingHolidays: holidayMatches
    };
  }
  const weekendSet = parseWeekendDaysOff(settings?.weekendDaysOff);
  const dow = isoDayOfWeek(dateKey);
  if (weekendSet.includes(dow)) {
    const dayName = WEEKDAY_ITEMS.find((w) => w.iso === dow)?.full || "Akhir Pekan";
    return {
      dateKey,
      isHoliday: true,
      isWeekendDefault: true,
      isEffectiveOverride: false,
      title: `Hari Libur • ${dayName}`,
      subtitle: `Libur rutin mingguan (${dayName})`,
      category: null,
      matchingHolidays: []
    };
  }
  return {
    dateKey,
    isHoliday: false,
    isWeekendDefault: false,
    isEffectiveOverride: false,
    title: "Hari Efektif",
    subtitle: "Kegiatan belajar mengajar normal",
    category: null,
    matchingHolidays: []
  };
}

const FIXED_NATIONAL_HOLIDAYS = {
  "01-01": "Tahun Baru Masehi",
  "05-01": "Hari Buruh Internasional",
  "06-01": "Hari Lahir Pancasila",
  "08-17": "Hari Kemerdekaan Republik Indonesia",
  "12-25": "Hari Raya Natal"
};

function formatCalendarRange(entry) {
  const start = formatShortDateId(entry.startDate);
  return entry.endDate && entry.endDate > entry.startDate
    ? `${start} – ${formatShortDateId(entry.endDate)}`
    : start;
}

export function getHolidayGreeting(dateKey, settings) {
  const status = evaluateDayStatus(dateKey, settings);
  if (status.isEffectiveOverride) return null;

  const mmdd = String(dateKey || "").slice(5, 10);
  const nationalName = FIXED_NATIONAL_HOLIDAYS[mmdd];
  const adminHolidays = Array.isArray(status.matchingHolidays) ? status.matchingHolidays : [];

  if (adminHolidays.length > 0) {
    const items = [];
    if (nationalName) {
      items.push({
        badge: "Hari Besar Nasional",
        dateRange: formatShortDateId(dateKey),
        label: `Memperingati ${nationalName}`
      });
    }
    adminHolidays.forEach((entry) => {
      const cat = CALENDAR_CATEGORIES[entry.category] || CALENDAR_CATEGORIES.LIBUR_KHUSUS;
      items.push({
        badge: cat.label,
        dateRange: formatCalendarRange(entry),
        label: entry.label
      });
    });

    if (items.length === 1) {
      const entry = adminHolidays[0];
      const label = String(entry.label || "").trim();
      if (entry.category === "LIBUR_BESAR") {
        const lower = label.toLowerCase();
        const headline = label.length > 60
          ? "Selamat Hari Besar & Berlibur!"
          : lower.startsWith("selamat ")
          ? (label.endsWith("!") ? label : `${label}!`)
          : lower.startsWith("libur ")
          ? `Selamat ${label}!`
          : `Selamat Memperingati ${label}!`;
        return {
          headline,
          message: `Selamat berlibur! ${label}`,
          badge: "Hari Besar",
          isMajorHoliday: true,
          items
        };
      }
      if (entry.category === "LIBUR_SEMESTER") {
        return {
          headline: "Selamat Berlibur Semester!",
          message: `Selamat menikmati ${label}. Gunakan waktu liburan untuk beristirahat dan kembali dengan semangat baru.`,
          badge: "Libur Semester",
          isMajorHoliday: true,
          items
        };
      }
      return {
        headline: "Selamat Berlibur!",
        message: `Hari ini adalah ${label} yang diatur oleh Admin sekolah. Selamat beristirahat dan menikmati waktu luang.`,
        badge: "Libur Sekolah",
        isMajorHoliday: false,
        items
      };
    }

    const allSemester = adminHolidays.every((e) => e.category === "LIBUR_SEMESTER") && !nationalName;
    const hasMajor = Boolean(nationalName) || adminHolidays.some((e) => e.category === "LIBUR_BESAR" || e.category === "LIBUR_SEMESTER");
    const headline = nationalName
      ? `Selamat ${nationalName} & Berlibur!`
      : allSemester
      ? "Selamat Berlibur Semester!"
      : "Selamat Berlibur!";
    return {
      headline,
      message: `Terdapat ${items.length} pengumuman libur yang berlaku hari ini:`,
      badge: `${items.length} Pengumuman Libur`,
      isMajorHoliday: hasMajor,
      items
    };
  }

  if (nationalName) {
    return {
      headline: `Selamat ${nationalName}!`,
      message: `Selamat berlibur memperingati ${nationalName}. Semoga hari istimewa ini penuh kebahagiaan untuk Anda dan keluarga.`,
      badge: "Hari Besar Nasional",
      isMajorHoliday: true,
      items: []
    };
  }

  if (status.isHoliday && status.isWeekendDefault) {
    const dow = isoDayOfWeek(dateKey);
    const dayName = WEEKDAY_ITEMS.find((w) => w.iso === dow)?.full || "Akhir Pekan";
    return {
      headline: "Selamat Berakhir Pekan & Berlibur!",
      message: `Hari ini adalah hari libur rutin (${dayName}). Selamat beristirahat dan menikmati waktu bersama keluarga.`,
      badge: `Libur ${dayName}`,
      isMajorHoliday: false,
      items: []
    };
  }

  return null;
}

export function countEffectiveAndHolidayDays(startDateKey, endDateKey, settings) {
  if (!isValidDateKey(startDateKey) || !isValidDateKey(endDateKey) || endDateKey < startDateKey) {
    return { effective: 0, holidays: 0 };
  }
  const [sy, sm, sd] = startDateKey.split("-").map(Number);
  const [ey, em, ed] = endDateKey.split("-").map(Number);
  const cur = new Date(sy, sm - 1, sd);
  const end = new Date(ey, em - 1, ed);
  let effective = 0;
  let holidays = 0;
  let guard = 0;
  while (cur <= end && guard < 400) {
    if (evaluateDayStatus(todayKey(cur), settings).isHoliday) holidays++;
    else effective++;
    cur.setDate(cur.getDate() + 1);
    guard++;
  }
  return { effective, holidays };
}

export function countForReportRange(range, customStart, customEnd, settings) {
  const today = todayKey();
  if (range === "TODAY") return countEffectiveAndHolidayDays(today, today, settings);
  if (range === "WEEK") {
    const d = new Date();
    d.setDate(d.getDate() - 6);
    return countEffectiveAndHolidayDays(todayKey(d), today, settings);
  }
  if (range === "MONTH") {
    return countEffectiveAndHolidayDays(`${today.slice(0, 7)}-01`, today, settings);
  }
  if (range === "CUSTOM") return countEffectiveAndHolidayDays(customStart, customEnd, settings);
  return null;
}

export function exportReportHtml(settings, rangeLabel, classSummaries, rows, filterSummary = "") {
  const totalH = rows.reduce((a, r) => a + r.hadir, 0);
  const totalT = rows.reduce((a, r) => a + r.terlambat, 0);
  const totalI = rows.reduce((a, r) => a + r.izin, 0);
  const totalS = rows.reduce((a, r) => a + r.sakit, 0);
  const totalA = rows.reduce((a, r) => a + r.alpa, 0);
  const totalAll = totalH + totalT + totalI + totalS + totalA;
  const overallPct = totalAll === 0 ? 0 : ((totalH + totalT) * 100) / totalAll;
  const generated = new Date().toLocaleDateString("id-ID", {
    weekday: "long",
    day: "numeric",
    month: "long",
    year: "numeric"
  });

  const classCards = classSummaries
    .map(
      (c) => `<div class="cls-card">
        <div class="cls-head"><strong>${esc(c.className)}</strong><span>${c.pct.toFixed(1)}%</span></div>
        <div class="bar"><div class="fill" style="width:${Math.min(100, Math.max(0, c.pct))}%"></div></div>
        <div class="cls-meta">${c.studentCount} siswa • H:${c.hadir} T:${c.terlambat} I:${c.izin} S:${c.sakit} A:${c.alpa}</div>
      </div>`
    )
    .join("\n");

  const tableRows = rows
    .map(
      (r) => `<tr>
        <td class="mono">${esc(r.student.nis)}</td>
        <td class="mono">${esc(r.student.nisn || "")}</td>
        <td>${esc(r.student.name)}</td>
        <td>${esc(r.student.className)}</td>
        <td class="num">${r.hadir}</td>
        <td class="num">${r.terlambat}</td>
        <td class="num">${r.izin}</td>
        <td class="num">${r.sakit}</td>
        <td class="num">${r.alpa}</td>
        <td class="num pct">${r.pct.toFixed(1)}%</td>
      </tr>`
    )
    .join("\n");

  const logoSrc = safeLogoSrc(settings.logoDataUrl);
  const foundationSrc = safeLogoSrc(settings.foundationLogoDataUrl);
  const deptText = parseDepartments(settings.departments).join(" • ");
  const fontStack = resolveFontStack(settings.fontFamily);
  const fontPct = Math.min(125, Math.max(85, Number(settings.fontScalePercent) || 100));
  const hasKop = Boolean(
    logoSrc || foundationSrc || settings.letterheadHeader || deptText || settings.letterheadAddress || settings.letterheadContact
  );
  const leftLogo = logoSrc || (!logoSrc && foundationSrc ? foundationSrc : "");
  const rightLogo = logoSrc && foundationSrc ? foundationSrc : "";
  const needSpacer = Boolean(leftLogo && !rightLogo);

  return `<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Laporan Absensi — ${esc(settings.schoolName)}</title>
<style>
  body{font-family:${fontStack};font-size:${fontPct}%;background:#f6f9fa;color:#102227;margin:0;padding:24px;}
  .wrap{max-width:1120px;margin:0 auto;}
  .kop{background:#fff;border-radius:16px;padding:20px 26px;margin-bottom:16px;display:flex;align-items:center;gap:20px;border-bottom:4px double #102227;box-shadow:0 1px 3px rgba(0,0,0,.05);}
  .kop img{width:84px;height:84px;object-fit:contain;flex-shrink:0;}
  .kop-body{flex:1;text-align:center;}
  .kop-header{font-size:0.82em;font-weight:700;letter-spacing:.6px;color:#0f5c6e;text-transform:uppercase;}
  .kop-name{font-size:1.5em;font-weight:800;color:#102227;margin:2px 0;}
  .kop-dept{font-size:0.8em;font-weight:600;color:#b45309;margin:2px 0;}
  .kop-meta{font-size:0.75em;color:#41585f;margin:2px 0 0;}
  header{background:#0f5c6e;color:#fff;padding:18px 24px;border-radius:16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;}
  header h1{margin:0;font-size:1.25em;}
  header p{margin:4px 0 0;opacity:.88;font-size:0.82em;}
  .badge{background:#fef3c7;color:#522d00;padding:8px 14px;border-radius:999px;font-weight:700;font-size:0.94em;}
  .kpis{display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:12px;margin:18px 0;}
  .kpi{background:#fff;border-radius:14px;padding:16px;box-shadow:0 1px 3px rgba(0,0,0,.06);}
  .kpi .v{font-size:1.75em;font-weight:700;color:#0f5c6e;}
  .kpi .l{font-size:0.82em;color:#41585f;}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;margin-bottom:20px;}
  .cls-card{background:#fff;border-radius:14px;padding:14px;box-shadow:0 1px 3px rgba(0,0,0,.06);}
  .cls-head{display:flex;justify-content:space-between;margin-bottom:8px;font-size:0.88em;}
  .bar{height:8px;background:#e2ecef;border-radius:99px;overflow:hidden;margin-bottom:8px;}
  .fill{height:100%;background:#15803d;border-radius:99px;}
  .cls-meta{font-size:0.75em;color:#41585f;}
  table{width:100%;border-collapse:collapse;background:#fff;border-radius:14px;overflow:hidden;box-shadow:0 1px 3px rgba(0,0,0,.06);}
  th,td{padding:10px 12px;text-align:left;border-bottom:1px solid #e7eff2;font-size:0.82em;}
  th{background:#cdeff4;color:#062c35;font-weight:600;}
  .mono{font-family:ui-monospace,monospace;font-size:0.92em;}
  .num{text-align:center;}
  .pct{font-weight:700;color:#0f5c6e;}
  @media print{body{background:#fff;padding:0;}.kop{box-shadow:none;border-radius:0;}.print-bar{display:none;}}
  .print-bar{display:flex;justify-content:flex-end;margin-bottom:12px;}
  .print-bar button{background:#0f5c6e;color:#fff;border:0;border-radius:10px;padding:10px 18px;font-weight:700;cursor:pointer;}
</style>
</head>
<body>
<div class="wrap">
  <div class="print-bar"><button onclick="window.print()">Cetak / Simpan PDF</button></div>
  ${hasKop ? `<div class="kop">
    ${leftLogo ? `<img src="${esc(leftLogo)}" alt="Logo ${logoSrc ? esc(settings.schoolName) : "Yayasan"}">` : ""}
    <div class="kop-body">
      ${settings.letterheadHeader ? `<div class="kop-header">${esc(settings.letterheadHeader)}</div>` : ""}
      <div class="kop-name">${esc(settings.schoolName)}</div>
      ${deptText ? `<div class="kop-dept">${esc(deptText)}</div>` : ""}
      ${settings.letterheadAddress ? `<p class="kop-meta">${esc(settings.letterheadAddress)}</p>` : ""}
      ${settings.letterheadContact ? `<p class="kop-meta">${esc(settings.letterheadContact)}</p>` : ""}
    </div>
    ${rightLogo ? `<img src="${esc(rightLogo)}" alt="Logo Yayasan">` : needSpacer ? `<div style="width:84px;flex-shrink:0;"></div>` : ""}
  </div>` : ""}
  <header>
    <div>
      <h1>Laporan Absensi Siswa — HadirKu</h1>
      <p>${esc(settings.schoolName)} • Periode: ${esc(rangeLabel)}${filterSummary ? ` • Filter: ${esc(filterSummary)}` : ""} • Dicetak: ${esc(generated)}</p>
    </div>
    <div class="badge">Kehadiran ${overallPct.toFixed(1)}%</div>
  </header>
  <div class="kpis">
    <div class="kpi"><div class="v">${rows.length}</div><div class="l">Total Siswa</div></div>
    <div class="kpi"><div class="v">${totalH}</div><div class="l">Hadir</div></div>
    <div class="kpi"><div class="v">${totalT}</div><div class="l">Terlambat</div></div>
    <div class="kpi"><div class="v">${totalI + totalS}</div><div class="l">Izin / Sakit</div></div>
    <div class="kpi"><div class="v">${totalA}</div><div class="l">Alpa</div></div>
  </div>
  <h2>Persentase per Kelas</h2>
  <div class="grid">${classCards}</div>
  <h2>Rekapitulasi per Siswa</h2>
  <table>
    <thead><tr><th>NIPD</th><th>NISN</th><th>Nama Siswa</th><th>Kelas</th><th>H</th><th>T</th><th>I</th><th>S</th><th>A</th><th>%</th></tr></thead>
    <tbody>${tableRows}</tbody>
  </table>
</div>
</body>
</html>`;
}
