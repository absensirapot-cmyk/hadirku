import { drawQrOnCanvas, effectiveQr, esc, parseDepartments, resolveFontStack, safeLogoSrc } from "./qr-csv.js";

export const EXAM_TYPE_PRESETS = [
  "Asesmen Tengah Semester (ASTS)",
  "Asesmen Akhir Semester (ASAS)",
  "Asesmen Akhir Tahun (ASAT)"
];

export const DEFAULT_EXAM_ROOMS = Array.from({ length: 20 }, (_, i) => `Ruang ${i + 1}`);

export const CARD_COUNT_PRESETS = [1, 2, 3, 4, 6, 8];

export function buildRoomOptions(extraRooms = [], includeAll = false) {
  const set = new Set(DEFAULT_EXAM_ROOMS);
  (extraRooms || []).forEach((r) => {
    const clean = String(r || "").trim();
    if (clean && clean.toLowerCase() !== "semua") set.add(clean);
  });
  const sorted = Array.from(set).sort((a, b) => {
    const aIsRuang = /^ruang\s+/i.test(a);
    const bIsRuang = /^ruang\s+/i.test(b);
    if (aIsRuang !== bIsRuang) return aIsRuang ? -1 : 1;
    const na = (a.match(/\d+/) || [])[0];
    const nb = (b.match(/\d+/) || [])[0];
    if (na && nb && Number(na) !== Number(nb)) return Number(na) - Number(nb);
    return a.localeCompare(b, "id");
  });
  return includeAll ? ["Semua", ...sorted] : sorted;
}

export const ROOM_DISTRIBUTION_MODES = [
  { id: "ORDERED", label: "Urut Kelas" },
  { id: "SHUFFLE", label: "Acak Penuh" },
  { id: "MIX_CLASSES", label: "Campur Lintas Kelas" }
];

function mulberry32(seed) {
  let a = seed >>> 0;
  return function () {
    a |= 0;
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function seededShuffle(arr, rng) {
  const out = [...arr];
  for (let i = out.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    [out[i], out[j]] = [out[j], out[i]];
  }
  return out;
}

export function distributeStudentsToRooms(students, capacityPerRoom, startRoomNumber = 1, opts = {}) {
  const safeCap = Math.min(500, Math.max(1, Number(capacityPerRoom) || 30));
  const safeStart = Math.min(200, Math.max(1, Number(startRoomNumber) || 1));
  const mode = ["ORDERED", "SHUFFLE", "MIX_CLASSES"].includes(opts?.mode) ? opts.mode : "ORDERED";
  const ratioByClass = opts?.ratioByClass || {};
  const shuffleWithinClass = opts?.shuffleWithinClass !== false;
  const seed = Number(opts?.seed) || 1;
  const rng = mulberry32(seed * 31 + (students?.length || 0) + safeCap);

  const map = {};
  const roomMembers = new Map();
  const placeIntoRoom = (roomNo, stu) => {
    const label = `Ruang ${roomNo}`;
    map[stu.id] = label;
    if (!roomMembers.has(label)) roomMembers.set(label, []);
    roomMembers.get(label).push(stu);
  };

  const baseSorted = [...(students || [])].sort((a, b) => {
    const clsCmp = String(a.className || "").localeCompare(String(b.className || ""), "id");
    if (clsCmp !== 0) return clsCmp;
    const nameCmp = String(a.name || "").localeCompare(String(b.name || ""), "id");
    if (nameCmp !== 0) return nameCmp;
    return String(a.nis || "").localeCompare(String(b.nis || ""), "id");
  });

  if (mode === "ORDERED") {
    baseSorted.forEach((stu, idx) => placeIntoRoom(safeStart + Math.floor(idx / safeCap), stu));
  } else if (mode === "SHUFFLE") {
    seededShuffle(baseSorted, rng).forEach((stu, idx) => placeIntoRoom(safeStart + Math.floor(idx / safeCap), stu));
  } else {
    const grouped = new Map();
    baseSorted.forEach((stu) => {
      const cls = String(stu.className || "").trim() || "Tanpa Kelas";
      if (!grouped.has(cls)) grouped.set(cls, []);
      grouped.get(cls).push(stu);
    });
    const classNames = Array.from(grouped.keys()).sort((a, b) => a.localeCompare(b, "id"));
    classNames.forEach((cls) => {
      if (shuffleWithinClass) grouped.set(cls, seededShuffle(grouped.get(cls), rng));
    });

    const hasRemaining = () => classNames.some((c) => grouped.get(c).length > 0);
    let roomNo = safeStart;
    while (hasRemaining()) {
      let roomCount = 0;
      let progress = true;
      while (roomCount < safeCap && hasRemaining() && progress) {
        progress = false;
        const withPosWeight = classNames.filter((c) => grouped.get(c).length > 0 && (Number(ratioByClass[c] ?? 1) > 0));
        const cycle = withPosWeight.length ? withPosWeight : classNames.filter((c) => grouped.get(c).length > 0);
        for (const cls of cycle) {
          if (roomCount >= safeCap) break;
          const queue = grouped.get(cls);
          if (!queue.length) continue;
          const rawW = Number(ratioByClass[cls] ?? 1);
          const takeCount = rawW > 0 ? rawW : 1;
          let taken = 0;
          while (taken < takeCount && roomCount < safeCap && queue.length > 0) {
            placeIntoRoom(roomNo, queue.shift());
            taken++;
            roomCount++;
            progress = true;
          }
        }
      }
      roomNo++;
    }
  }

  const breakdown = Array.from(roomMembers.entries()).map(([roomLabel, list]) => {
    const counts = {};
    list.forEach((s) => {
      const c = String(s.className || "").trim() || "-";
      counts[c] = (counts[c] || 0) + 1;
    });
    const detail = Object.keys(counts)
      .sort((a, b) => a.localeCompare(b, "id"))
      .map((c) => `${c}: ${counts[c]}`)
      .join(", ");
    return `${roomLabel} (${list.length}): ${detail}`;
  });

  const roomLabels = Array.from(roomMembers.keys());
  const modeLabel = mode === "SHUFFLE" ? "acak penuh" : mode === "MIX_CLASSES" ? "campur lintas kelas" : "urut kelas";
  const summary = roomLabels.length
    ? `${Object.keys(map).length} siswa dibagi (${modeLabel}) ke ${roomLabels.length === 1 ? roomLabels[0] : `${roomLabels[0]} s.d. ${roomLabels[roomLabels.length - 1]}`} (${safeCap} siswa/ruang).`
    : "";
  return { map, summary, breakdown };
}

export function formatExamDateId(dateKey) {
  if (!dateKey || !/^\d{4}-\d{2}-\d{2}$/.test(dateKey)) return dateKey || "-";
  const [y, m, d] = dateKey.split("-").map(Number);
  const dt = new Date(y, m - 1, d);
  try {
    return dt.toLocaleDateString("id-ID", {
      weekday: "short",
      day: "numeric",
      month: "short",
      year: "numeric"
    });
  } catch {
    return dateKey;
  }
}

export function getSchedulesForStudent(schedules, student, examTitleFilter = "", opts = {}) {
  const stuClass = String(student?.className || "").trim().toLowerCase();
  const titleFilter = String(examTitleFilter || "").trim().toLowerCase();
  const dateFrom = String(opts?.dateFrom || "").trim();
  const dateTo = String(opts?.dateTo || "").trim();
  const roomFilter = String(opts?.roomFilter || "").trim().toLowerCase();
  return (schedules || [])
    .filter((sc) => {
      const scClass = String(sc.className || "").trim().toLowerCase();
      const classMatch = !scClass || scClass === "semua kelas" || scClass === "semua" || scClass === stuClass;
      const titleMatch = !titleFilter || titleFilter === "semua" || String(sc.examTitle || "").trim().toLowerCase() === titleFilter;
      const dateMatch = (!dateFrom || (sc.dateKey || "") >= dateFrom) && (!dateTo || (sc.dateKey || "") <= dateTo);
      const roomMatch = !roomFilter || roomFilter === "semua" || String(sc.room || "").trim().toLowerCase() === roomFilter;
      return classMatch && titleMatch && dateMatch && roomMatch;
    })
    .sort((a, b) => `${a.dateKey} ${a.startTime}`.localeCompare(`${b.dateKey} ${b.startTime}`));
}

export function deriveStudentExamRoom(student, studentSchedules, defaultRoom = "") {
  const explicit = String(student?.examRoom || "").trim();
  if (explicit) return explicit;
  const fallback = String(defaultRoom || "").trim();
  if (fallback) return fallback;
  const rooms = Array.from(new Set((studentSchedules || []).map((s) => String(s.room || "").trim()).filter(Boolean)));
  return rooms.length ? rooms.join(", ") : "-";
}

export function deriveStudentExamNumber(student) {
  const explicit = String(student?.examNumber || "").trim();
  if (explicit) return explicit;
  const clean = String(student?.nis || "").trim();
  return clean ? `PES-${clean}` : "-";
}

export function buildQrDataUrl(text, sizePx = 180) {
  if (!window.qrcode) return "";
  try {
    const c = document.createElement("canvas");
    return drawQrOnCanvas(c, text, sizePx) ? c.toDataURL("image/png") : "";
  } catch {
    return "";
  }
}

function buildSingleCardHtml(student, settings, studentSchedules, examTitle, opts = {}) {
  const sName = settings?.schoolName || "SMK Kesehatan Nusantara";
  const logoSrc = safeLogoSrc(settings?.logoDataUrl);
  const foundationSrc = safeLogoSrc(settings?.foundationLogoDataUrl);
  const leftLogo = logoSrc || foundationSrc;
  const leftAlt = logoSrc ? sName : "Yayasan";
  const rightLogo = logoSrc && foundationSrc ? foundationSrc : "";
  const needSpacer = Boolean(leftLogo && !rightLogo);
  const deptText = parseDepartments(settings?.departments).join(" • ");
  const header = settings?.letterheadHeader || "";
  const address = settings?.letterheadAddress || "";
  const contact = settings?.letterheadContact || "";
  const defaultRoom = String(opts?.defaultRoom ?? settings?.defaultExamRoom ?? "").trim();
  const academicYear = String(opts?.academicYear ?? settings?.academicYear ?? "").trim();

  const room = deriveStudentExamRoom(student, studentSchedules, defaultRoom);
  const examNo = deriveStudentExamNumber(student);
  const rawTitle =
    examTitle ||
    opts?.examTitleOverride ||
    studentSchedules[0]?.examTitle ||
    settings?.defaultExamTitle ||
    EXAM_TYPE_PRESETS[0];
  const titleText = academicYear ? `${rawTitle} • Tahun Pelajaran ${academicYear}` : rawTitle;
  const qrValue = effectiveQr(student.qrCode, student.nis);
  const qrUrl = buildQrDataUrl(qrValue, 160);
  const printedDate = new Date().toLocaleDateString("id-ID", {
    day: "numeric",
    month: "long",
    year: "numeric"
  });

  const rowsHtml = studentSchedules.length
    ? studentSchedules
        .map(
          (sc) => `<tr>
            <td class="mono">${esc(formatExamDateId(sc.dateKey))}</td>
            <td class="mono">${esc(sc.startTime)}–${esc(sc.endTime)}</td>
            <td><strong>${esc(sc.subjectName)}</strong>${sc.subjectCode ? ` (${esc(sc.subjectCode)})` : ""}</td>
            <td>${esc(sc.room || "-")}</td>
            <td>${esc(sc.proctorName || "-")}</td>
          </tr>`
        )
        .join("\n")
    : `<tr><td colspan="5" class="empty">Belum ada jadwal ujian untuk kelas ${esc(student.className)}.</td></tr>`;

  return `<section class="exam-card">
    <div class="kop">
      ${leftLogo ? `<img src="${esc(leftLogo)}" alt="Logo ${esc(leftAlt)}">` : ""}
      <div class="kop-body">
        ${header ? `<div class="kop-header">${esc(header)}</div>` : ""}
        <div class="kop-name">${esc(sName)}</div>
        ${deptText ? `<div class="kop-dept">${esc(deptText)}</div>` : ""}
        ${address ? `<p class="kop-meta">${esc(address)}</p>` : ""}
        ${contact ? `<p class="kop-meta">${esc(contact)}</p>` : ""}
      </div>
      ${rightLogo ? `<img src="${esc(rightLogo)}" alt="Logo Yayasan">` : needSpacer ? `<div class="kop-spacer"></div>` : ""}
    </div>

    <div class="exam-banner">
      <div class="t1">KARTU PESERTA UJIAN</div>
      <div class="t2">${esc(titleText)}</div>
    </div>

    <div class="id-grid">
      <div class="id-info">
        <div class="id-line"><span>Nama Lengkap</span><strong>${esc(student.name)}</strong></div>
        <div class="id-line"><span>No. Peserta</span><strong class="mono">${esc(examNo)}</strong></div>
        <div class="id-line"><span>NIPD / NISN</span><span class="mono">${esc(student.nis)}${student.nisn ? ` / ${esc(student.nisn)}` : ""}</span></div>
        <div class="id-line"><span>Kelas</span><span>${esc(student.className)}</span></div>
        <div class="id-line"><span>Ruang Ujian</span><span class="room-pill">${esc(room)}</span></div>
      </div>
      <div class="qr-wrap">
        ${qrUrl ? `<img src="${qrUrl}" alt="QR ${esc(student.name)}">` : ""}
        <div class="mono qr-lbl">${esc(qrValue)}</div>
      </div>
    </div>

    <div class="sched-wrap">
      <h4 class="sec-title">JADWAL UJIAN</h4>
      <table class="sch-table">
        <thead><tr><th>Tanggal</th><th>Waktu</th><th>Mata Pelajaran</th><th>Ruang</th><th>Pengawas</th></tr></thead>
        <tbody>${rowsHtml}</tbody>
      </table>
    </div>

    <div class="card-foot">
      <div class="rules">
        <strong>Tata Tertib Singkat:</strong>
        <ol>
          <li>Kartu ujian wajib dibawa setiap mengikuti ujian.</li>
          <li>Hadir di ruang ujian 15 menit sebelum ujian dimulai.</li>
          <li>Dilarang membawa alat komunikasi atau catatan terlarang.</li>
        </ol>
      </div>
      <div class="sign">
        <div>${esc(printedDate)}</div>
        <div>Ketua Panitia Ujian,</div>
        <div class="sign-line"></div>
        <div class="muted">${esc(sName)}</div>
      </div>
    </div>
  </section>`;
}

export function exportExamCardsHtml(studentsList, schedules, settings, examTitleFilter = "", opts = {}) {
  const fontStack = resolveFontStack(settings?.fontFamily);
  const fontPct = Math.min(125, Math.max(85, Number(settings?.fontScalePercent) || 100));
  const safePerPage = Math.min(16, Math.max(1, Number(opts?.cardsPerPage) || 1));
  const rawWidth = Number(opts?.cardWidthMm) || 0;
  const safeWidthMm = rawWidth >= 50 && rawWidth <= 285 ? rawWidth : 0;
  const safeOrient = String(opts?.paperOrientation || "portrait").toLowerCase() === "landscape" ? "landscape" : "portrait";
  const showSchedule = opts?.showSchedule !== false;
  const initialSchedMode = !showSchedule ? "hide" : safePerPage >= 4 ? "compact" : "full";
  const academicYear = String(opts?.academicYear ?? settings?.academicYear ?? "").trim();
  const defaultRoom = String(opts?.defaultRoom ?? settings?.defaultExamRoom ?? "").trim();

  const filterParts = [];
  if (opts?.examTitleOverride) filterParts.push(`Ujian: ${opts.examTitleOverride}`);
  else if (examTitleFilter && examTitleFilter !== "Semua") filterParts.push(`Ujian: ${examTitleFilter}`);
  if (academicYear) filterParts.push(`TP: ${academicYear}`);
  if (opts?.roomFilter && opts.roomFilter !== "Semua") filterParts.push(`Ruang: ${opts.roomFilter}`);
  else if (defaultRoom) filterParts.push(`Ruang: ${defaultRoom}`);
  const filterLine = filterParts.join(" • ");

  const allCardsHtml = studentsList
    .map((stu) => {
      const stuScheds = getSchedulesForStudent(schedules, stu, examTitleFilter, opts);
      const effectiveTitle = examTitleFilter && examTitleFilter !== "Semua" ? examTitleFilter : "";
      return buildSingleCardHtml(stu, settings, stuScheds, effectiveTitle, {
        ...opts,
        academicYear,
        defaultRoom
      });
    })
    .join("\n");

  return `<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Kartu Ujian — ${esc(settings?.schoolName || "Sekolah")}</title>
<style id="page-style">@page{size:A4 ${safeOrient};margin:6mm;}</style>
<style>
  *{box-sizing:border-box;}
  body{font-family:${fontStack};font-size:${fontPct}%;background:#e9f0f3;color:#102227;margin:0;padding:12px;}
  .toolbar{max-width:1120px;margin:0 auto 12px;background:#fff;border:1px solid #cbd5e1;border-radius:12px;padding:10px 14px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;box-shadow:0 2px 8px rgba(0,0,0,.04);}
  .tb-info strong{display:block;font-size:0.95em;}
  .tb-sub{font-size:0.78em;color:#526a71;}
  .tb-controls{display:flex;align-items:center;gap:8px;flex-wrap:wrap;font-size:0.8em;}
  .tb-controls label{display:inline-flex;align-items:center;gap:4px;background:#f1f5f9;padding:4px 8px;border-radius:8px;font-weight:600;color:#1e293b;}
  .tb-controls input[type="number"],.tb-controls select{border:1px solid #cbd5e1;border-radius:6px;padding:3px 6px;font-size:1em;background:#fff;}
  .tb-controls input[type="number"]{width:62px;}
  .btn-print{background:#0f5c6e;color:#fff;border:0;padding:9px 16px;border-radius:9px;font-weight:700;cursor:pointer;}
  #pages-root{display:flex;flex-direction:column;align-items:center;gap:14px;}
  .print-page{background:#fff;box-shadow:0 2px 12px rgba(0,0,0,.08);padding:6mm;display:grid;align-content:start;justify-content:center;gap:3mm;page-break-after:always;break-after:page;}
  .print-page:last-of-type{page-break-after:auto;break-after:auto;}
  .exam-card{background:#fff;border:1.5px solid #0f5c6e;border-radius:8px;padding:10px 13px;page-break-inside:avoid;break-inside:avoid;overflow:hidden;min-width:0;}
  .cut-dashed .exam-card{border:1.2px dashed #64748b;}
  .kop{display:flex;align-items:center;gap:8px;border-bottom:2px double #102227;padding-bottom:6px;margin-bottom:7px;}
  .kop img{width:46px;height:46px;object-fit:contain;flex-shrink:0;}
  .kop-spacer{width:46px;flex-shrink:0;}
  .kop-body{flex:1;text-align:center;min-width:0;}
  .kop-header{font-size:0.68em;font-weight:700;color:#0f5c6e;text-transform:uppercase;letter-spacing:.35px;}
  .kop-name{font-size:1.08em;font-weight:800;color:#102227;margin:1px 0;}
  .kop-dept{font-size:0.66em;font-weight:700;color:#b45309;}
  .kop-meta{font-size:0.62em;color:#41585f;margin:1px 0 0;}
  .exam-banner{background:#0f5c6e;color:#fff;text-align:center;border-radius:6px;padding:5px 8px;margin-bottom:7px;}
  .exam-banner .t1{font-weight:800;font-size:0.9em;letter-spacing:.5px;}
  .exam-banner .t2{font-size:0.7em;opacity:.95;}
  .id-grid{display:flex;gap:8px;align-items:center;justify-content:space-between;margin-bottom:7px;}
  .id-info{flex:1;display:flex;flex-direction:column;gap:2px;font-size:0.76em;min-width:0;}
  .id-line{display:flex;gap:5px;align-items:center;border-bottom:1px dashed #d5e2e6;padding-bottom:1px;}
  .id-line span:first-child{width:84px;color:#526a71;font-weight:600;flex-shrink:0;}
  .room-pill{background:#dcfce7;color:#15803d;padding:0 7px;border-radius:999px;font-weight:700;}
  .qr-wrap{border:1px solid #cdeff4;border-radius:6px;padding:3px;text-align:center;flex-shrink:0;background:#fff;}
  .qr-wrap img{width:68px;height:68px;display:block;margin:0 auto;}
  .qr-lbl{font-size:8px;color:#526a71;margin-top:1px;}
  .sec-title{font-size:0.68em;letter-spacing:.35px;color:#0f5c6e;margin:3px 0 2px;}
  .sch-table{width:100%;border-collapse:collapse;font-size:0.67em;}
  .sch-table th,.sch-table td{border:1px solid #cbd5e1;padding:2px 4px;text-align:left;}
  .sch-table th{background:#e6f6f8;color:#062c35;}
  .empty{text-align:center;color:#526a71;padding:8px;}
  .mono{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;}
  .card-foot{display:flex;justify-content:space-between;gap:10px;margin-top:7px;font-size:0.64em;align-items:flex-end;}
  .rules{flex:1;color:#41585f;}
  .rules ol{margin:2px 0 0;padding-left:14px;}
  .sign{width:150px;text-align:center;flex-shrink:0;}
  .sign-line{height:24px;border-bottom:1px solid #102227;margin:2px 6px;}
  .muted{color:#526a71;}

  .density-md .exam-card{padding:7px 9px;border-radius:6px;}
  .density-md .kop{gap:6px;padding-bottom:4px;margin-bottom:5px;}
  .density-md .kop img,.density-md .kop-spacer{width:32px;height:32px;}
  .density-md .kop-name{font-size:0.86em;}
  .density-md .kop-header,.density-md .kop-dept{font-size:0.56em;}
  .density-md .kop-meta{font-size:0.52em;}
  .density-md .exam-banner{padding:3px 5px;margin-bottom:5px;}
  .density-md .exam-banner .t1{font-size:0.74em;}
  .density-md .exam-banner .t2{font-size:0.58em;}
  .density-md .id-info{font-size:0.64em;gap:1px;}
  .density-md .id-line span:first-child{width:68px;}
  .density-md .qr-wrap img{width:48px;height:48px;}
  .density-md .sch-table{font-size:0.55em;}
  .density-md .card-foot{font-size:0.53em;margin-top:4px;}
  .density-md .sign{width:120px;}
  .density-md .sign-line{height:15px;}

  .density-sm .exam-card{padding:5px 7px;border-radius:5px;}
  .density-sm .kop{gap:4px;padding-bottom:3px;margin-bottom:3px;border-bottom-width:1px;}
  .density-sm .kop img,.density-sm .kop-spacer{width:24px;height:24px;}
  .density-sm .kop-name{font-size:0.72em;}
  .density-sm .kop-header,.density-sm .kop-dept,.density-sm .kop-meta{font-size:0.48em;}
  .density-sm .exam-banner{padding:2px 4px;margin-bottom:3px;border-radius:4px;}
  .density-sm .exam-banner .t1{font-size:0.66em;}
  .density-sm .exam-banner .t2{font-size:0.52em;}
  .density-sm .id-grid{gap:5px;margin-bottom:3px;}
  .density-sm .id-info{font-size:0.56em;gap:1px;}
  .density-sm .id-line span:first-child{width:56px;}
  .density-sm .qr-wrap{padding:2px;}
  .density-sm .qr-wrap img{width:38px;height:38px;}
  .density-sm .qr-lbl{display:none;}
  .density-sm .sec-title{display:none;}
  .density-sm .sch-table{font-size:0.49em;}
  .density-sm .sch-table th,.density-sm .sch-table td{padding:1px 3px;}
  .density-sm .rules{display:none;}
  .density-sm .card-foot{justify-content:flex-end;margin-top:3px;font-size:0.5em;}
  .density-sm .sign{width:110px;}
  .density-sm .sign-line{height:12px;}

  .sched-hide .sched-wrap{display:none;}
  .sched-compact .sec-title{display:none;}
  .sched-compact .sch-table tbody tr:nth-child(n+5){display:none;}

  @media print{
    body{background:#fff;padding:0;}
    .toolbar{display:none;}
    #pages-root{gap:0;}
    .print-page{box-shadow:none;padding:0;margin:0;}
  }
</style>
</head>
<body>
  <div class="toolbar">
    <div class="tb-info">
      <strong id="tb-summary">Kartu Peserta Ujian (${studentsList.length} Siswa)</strong>
      <div class="tb-sub">${esc(filterLine || settings?.schoolName || "")}</div>
    </div>
    <div class="tb-controls">
      <label>Orientasi
        <select id="ctrl-orient">
          <option value="portrait"${safeOrient === "portrait" ? " selected" : ""}>Potret (A4)</option>
          <option value="landscape"${safeOrient === "landscape" ? " selected" : ""}>Lanskap (A4)</option>
        </select>
      </label>
      <label>Kartu/Kertas
        <input id="ctrl-per-page" type="number" min="1" max="16" value="${safePerPage}">
      </label>
      <label>Lebar Kartu (mm, 0=Auto)
        <input id="ctrl-width" type="number" min="0" max="285" step="5" value="${safeWidthMm}">
      </label>
      <label>Jadwal
        <select id="ctrl-sched">
          <option value="full"${initialSchedMode === "full" ? " selected" : ""}>Penuh</option>
          <option value="compact"${initialSchedMode === "compact" ? " selected" : ""}>Ringkas</option>
          <option value="hide"${initialSchedMode === "hide" ? " selected" : ""}>Sembunyi</option>
        </select>
      </label>
      <label><input id="ctrl-dashed" type="checkbox" checked> Garis Potong</label>
      <button class="btn-print" onclick="window.print()">Cetak / Simpan PDF</button>
    </div>
  </div>
  <div id="pages-root"></div>
  <div id="cards-pool" style="display:none;">${allCardsHtml}</div>
  <script>
    (function(){
      var pool = Array.from(document.querySelectorAll('#cards-pool > .exam-card'));
      var root = document.getElementById('pages-root');
      var summary = document.getElementById('tb-summary');
      var pageStyle = document.getElementById('page-style');
      var cOrient = document.getElementById('ctrl-orient');
      var cPer = document.getElementById('ctrl-per-page');
      var cWidth = document.getElementById('ctrl-width');
      var cSched = document.getElementById('ctrl-sched');
      var cDash = document.getElementById('ctrl-dashed');

      function render(){
        var orient = cOrient.value === 'landscape' ? 'landscape' : 'portrait';
        var pageW = orient === 'landscape' ? 285 : 198;
        var gapMm = 3;
        var reqWidth = parseInt(cWidth.value, 10) || 0;
        var perPage = Math.max(1, Math.min(16, parseInt(cPer.value, 10) || 1));
        var cols = 1;
        if (reqWidth >= 50) {
          cols = Math.max(1, Math.floor((pageW + gapMm) / (reqWidth + gapMm)));
        } else {
          if (perPage === 1) cols = 1;
          else if (perPage === 2) cols = orient === 'landscape' ? 2 : 1;
          else if (perPage === 3) cols = orient === 'landscape' ? 3 : 1;
          else if (perPage === 4) cols = 2;
          else if (perPage <= 6) cols = orient === 'landscape' ? 3 : 2;
          else cols = orient === 'landscape' ? 4 : 2;
        }
        var colTrack = reqWidth >= 50 ? (reqWidth + 'mm') : '1fr';
        var densityClass = (perPage >= 6 || (reqWidth >= 50 && reqWidth <= 75)) ? 'density-sm' : (perPage >= 3 || (reqWidth >= 50 && reqWidth <= 115)) ? 'density-md' : '';
        var schedClass = cSched.value === 'hide' ? 'sched-hide' : (cSched.value === 'compact' ? 'sched-compact' : '');
        var dashClass = cDash.checked ? 'cut-dashed' : '';

        pageStyle.textContent = '@page{size:A4 ' + orient + ';margin:6mm;}';
        root.className = [densityClass, schedClass, dashClass].filter(Boolean).join(' ');
        root.innerHTML = '';

        var totalPages = pool.length ? Math.ceil(pool.length / perPage) : 0;
        for (var i = 0; i < pool.length; i += perPage) {
          var page = document.createElement('div');
          page.className = 'print-page';
          page.style.width = pageW + 'mm';
          page.style.gridTemplateColumns = 'repeat(' + cols + ', ' + colTrack + ')';
          page.style.gap = gapMm + 'mm';
          var slice = pool.slice(i, i + perPage);
          slice.forEach(function(node){
            page.appendChild(node.cloneNode(true));
          });
          root.appendChild(page);
        }
        summary.textContent = 'Kartu Peserta Ujian (' + pool.length + ' Siswa • ' + totalPages + ' Lembar A4 • ' + cols + ' Kolom)';
      }

      [cOrient, cPer, cWidth, cSched, cDash].forEach(function(el){
        el.addEventListener('change', render);
        el.addEventListener('input', render);
      });
      render();
    })();
  </script>
</body>
</html>`;
}
