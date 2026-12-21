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
      const [nipd, nisn, name, className] = cols;
      if (nipd && name && name.length >= 2 && className) {
        return { nipd: nipd.slice(0, 30), nisn: (nisn || "").slice(0, 30), name: name.slice(0, 80), className: className.slice(0, 40) };
      }
    } else if (cols.length === 3) {
      const [nipd, name, className] = cols;
      if (nipd && name && name.length >= 2 && className) {
        return { nipd: nipd.slice(0, 30), nisn: "", name: name.slice(0, 80), className: className.slice(0, 40) };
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
        homeroomClass: (cols[3] || "").slice(0, 40),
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

export function exportReportCsv(rangeLabel, reportRows) {
  const rows = [`Periode: ${rangeLabel}`, "NIPD,NISN,Nama Siswa,Kelas,Hadir,Terlambat,Izin,Sakit,Alpa,Total,Persentase (%)"];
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

export function downloadPrintableQrCard(student, schoolName) {
  if (!window.qrcode) return false;
  const qrValue = effectiveQr(student.qrCode, student.nis);
  const card = document.createElement("canvas");
  card.width = 900;
  card.height = 1220;
  const ctx = card.getContext("2d");

  const roundRect = (x, y, w, h, r) => {
    ctx.beginPath();
    ctx.roundRect(x, y, w, h, r);
  };

  ctx.fillStyle = "#f5f9fa";
  ctx.fillRect(0, 0, card.width, card.height);

  ctx.fillStyle = "#ffffff";
  roundRect(36, 36, 828, 1148, 44);
  ctx.fill();

  ctx.fillStyle = "#0f5c6e";
  roundRect(36, 36, 828, 214, 44);
  ctx.fill();
  ctx.fillRect(36, 170, 828, 80);

  ctx.fillStyle = "#ffffff";
  ctx.textAlign = "center";
  ctx.font = "bold 40px system-ui, sans-serif";
  ctx.fillText(String(schoolName || "Sekolah").slice(0, 34), 450, 128);
  ctx.fillStyle = "#d9f1f6";
  ctx.font = "28px system-ui, sans-serif";
  ctx.fillText("KARTU ABSENSI SISWA • HADIRKU", 450, 188);

  const qrCanvas = document.createElement("canvas");
  drawQrOnCanvas(qrCanvas, qrValue, 520);
  ctx.strokeStyle = "#d7ecef";
  ctx.lineWidth = 6;
  roundRect(160, 300, 580, 580, 36);
  ctx.stroke();
  ctx.drawImage(qrCanvas, 190, 330);

  ctx.fillStyle = "#0f272e";
  ctx.font = "bold 44px system-ui, sans-serif";
  ctx.fillText(String(student.name || "").slice(0, 28), 450, 955);

  ctx.fillStyle = "#0f5c6e";
  ctx.font = "bold 32px system-ui, sans-serif";
  ctx.fillText(String(student.className || "").slice(0, 34), 450, 1008);

  ctx.fillStyle = "#4a6268";
  ctx.font = "29px ui-monospace, monospace";
  ctx.fillText(`NIPD: ${student.nis}`, 450, 1068);
  if (student.nisn) ctx.fillText(`NISN: ${student.nisn}`, 450, 1110);

  ctx.fillStyle = "#82969b";
  ctx.font = "22px system-ui, sans-serif";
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
