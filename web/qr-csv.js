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

export function filterRecordsByRange(records, range) {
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
  return records;
}

export function exportReportHtml(settings, rangeLabel, classSummaries, rows) {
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

  return `<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Laporan Absensi — ${esc(settings.schoolName)}</title>
<style>
  body{font-family:system-ui,-apple-system,sans-serif;background:#f6f9fa;color:#102227;margin:0;padding:24px;}
  .wrap{max-width:1120px;margin:0 auto;}
  header{background:#0f5c6e;color:#fff;padding:24px 28px;border-radius:18px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;}
  header h1{margin:0;font-size:24px;}
  header p{margin:4px 0 0;opacity:.85;font-size:14px;}
  .badge{background:#fef3c7;color:#522d00;padding:8px 14px;border-radius:999px;font-weight:700;font-size:15px;}
  .kpis{display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:12px;margin:18px 0;}
  .kpi{background:#fff;border-radius:14px;padding:16px;box-shadow:0 1px 3px rgba(0,0,0,.06);}
  .kpi .v{font-size:28px;font-weight:700;color:#0f5c6e;}
  .kpi .l{font-size:13px;color:#41585f;}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;margin-bottom:20px;}
  .cls-card{background:#fff;border-radius:14px;padding:14px;box-shadow:0 1px 3px rgba(0,0,0,.06);}
  .cls-head{display:flex;justify-content:space-between;margin-bottom:8px;font-size:14px;}
  .bar{height:8px;background:#e2ecef;border-radius:99px;overflow:hidden;margin-bottom:8px;}
  .fill{height:100%;background:#15803d;border-radius:99px;}
  .cls-meta{font-size:12px;color:#41585f;}
  table{width:100%;border-collapse:collapse;background:#fff;border-radius:14px;overflow:hidden;box-shadow:0 1px 3px rgba(0,0,0,.06);}
  th,td{padding:10px 12px;text-align:left;border-bottom:1px solid #e7eff2;font-size:13px;}
  th{background:#cdeff4;color:#062c35;font-weight:600;}
  .mono{font-family:ui-monospace,monospace;font-size:12px;}
  .num{text-align:center;}
  .pct{font-weight:700;color:#0f5c6e;}
  @media print{body{background:#fff;padding:0;}}
</style>
</head>
<body>
<div class="wrap">
  <header>
    <div>
      <h1>${esc(settings.schoolName)} — Laporan HadirKu</h1>
      <p>Periode: ${esc(rangeLabel)} • Dicetak: ${esc(generated)}</p>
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
