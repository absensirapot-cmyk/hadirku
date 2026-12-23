import { drawQrOnCanvas, effectiveQr, esc, parseDepartments, resolveFontStack, safeLogoSrc } from "./qr-csv.js";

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

export function deriveStudentExamRoom(student, studentSchedules) {
  const explicit = String(student?.examRoom || "").trim();
  if (explicit) return explicit;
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

function buildSingleCardHtml(student, settings, studentSchedules, examTitle) {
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

  const room = deriveStudentExamRoom(student, studentSchedules);
  const examNo = deriveStudentExamNumber(student);
  const titleText = examTitle || studentSchedules[0]?.examTitle || "UJIAN SEKOLAH";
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
          (sc, idx) => `<tr>
            <td class="num">${idx + 1}</td>
            <td>${esc(formatExamDateId(sc.dateKey))}</td>
            <td class="mono">${esc(sc.startTime)}–${esc(sc.endTime)}</td>
            <td><strong>${esc(sc.subjectName)}</strong>${sc.subjectCode ? ` <span class="muted">(${esc(sc.subjectCode)})</span>` : ""}</td>
            <td>${esc(sc.room || "-")}</td>
            <td>${esc(sc.proctorName || "-")}</td>
          </tr>`
        )
        .join("\n")
    : `<tr><td colspan="6" class="empty">Belum ada jadwal ujian untuk kelas ${esc(student.className)}.</td></tr>`;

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

    <div class="card-title">
      <strong>KARTU PESERTA UJIAN</strong>
      <span>${esc(titleText)}</span>
    </div>

    <div class="identity-grid">
      <div class="id-table">
        <div><span>Nama Peserta</span><strong>: ${esc(student.name)}</strong></div>
        <div><span>No. Peserta</span><strong class="mono">: ${esc(examNo)}</strong></div>
        <div><span>NIPD / NISN</span><span class="mono">: ${esc(student.nis)}${student.nisn ? ` / ${esc(student.nisn)}` : ""}</span></div>
        <div><span>Kelas</span><span>: ${esc(student.className)}</span></div>
        <div><span>Ruang Ujian</span><strong class="room-pill">: ${esc(room)}</strong></div>
      </div>
      <div class="qr-wrap">
        ${qrUrl ? `<img src="${qrUrl}" alt="QR ${esc(student.name)}">` : ""}
        <div class="mono qr-lbl">${esc(qrValue)}</div>
      </div>
    </div>

    <table class="sched">
      <thead>
        <tr>
          <th class="num">No</th>
          <th>Hari / Tanggal</th>
          <th>Waktu</th>
          <th>Mata Pelajaran</th>
          <th>Ruang</th>
          <th>Pengawas</th>
        </tr>
      </thead>
      <tbody>${rowsHtml}</tbody>
    </table>

    <div class="footer-row">
      <div class="rules">
        <strong>Tata Tertib Singkat:</strong>
        <ol>
          <li>Kartu ujian wajib dibawa setiap mengikuti ujian.</li>
          <li>Hadir di ruang ujian 15 menit sebelum ujian dimulai.</li>
          <li>Tunjukkan kode QR kartu ini untuk presensi peserta ujian.</li>
        </ol>
      </div>
      <div class="sign">
        <div>${esc(printedDate)}</div>
        <div>Panitia Ujian / Kepala Sekolah,</div>
        <div class="sign-space"></div>
        <div class="sign-line">( _______________________ )</div>
      </div>
    </div>
  </section>`;
}

export function exportExamCardsHtml(studentsList, schedules, settings, examTitleFilter = "", opts = {}) {
  const fontStack = resolveFontStack(settings?.fontFamily);
  const fontPct = Math.min(125, Math.max(85, Number(settings?.fontScalePercent) || 100));
  const titleLabel =
    studentsList.length === 1
      ? `Kartu Ujian — ${studentsList[0].name}`
      : `Kartu Ujian (${studentsList.length} Siswa) — ${settings?.schoolName || "Sekolah"}`;
  const filterParts = [];
  if (examTitleFilter && examTitleFilter !== "Semua") filterParts.push(`Ujian: ${examTitleFilter}`);
  if (opts?.dateFrom || opts?.dateTo) filterParts.push(`Tanggal: ${opts.dateFrom || "Awal"} s.d. ${opts.dateTo || "Akhir"}`);
  if (opts?.roomFilter && opts.roomFilter !== "Semua") filterParts.push(`Ruang: ${opts.roomFilter}`);
  const filterLine = filterParts.join(" • ");

  const cardsHtml = studentsList
    .map((stu) => {
      const stuScheds = getSchedulesForStudent(schedules, stu, examTitleFilter, opts);
      const effectiveTitle = examTitleFilter && examTitleFilter !== "Semua" ? examTitleFilter : "";
      return buildSingleCardHtml(stu, settings, stuScheds, effectiveTitle);
    })
    .join("\n");

  return `<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>${esc(titleLabel)}</title>
<style>
  body{font-family:${fontStack};font-size:${fontPct}%;background:#eef3f5;color:#102227;margin:0;padding:20px;}
  .toolbar{max-width:860px;margin:0 auto 14px;display:flex;justify-content:flex-end;gap:8px;}
  .toolbar button{background:#0f5c6e;color:#fff;border:0;border-radius:10px;padding:10px 18px;font-weight:700;cursor:pointer;}
  .exam-card{max-width:860px;margin:0 auto 22px;background:#fff;border:2px solid #0f5c6e;border-radius:16px;padding:20px 24px;page-break-after:always;box-shadow:0 3px 12px rgba(0,0,0,.06);}
  .exam-card:last-child{page-break-after:auto;}
  .kop{display:flex;align-items:center;gap:16px;border-bottom:4px double #102227;padding-bottom:12px;margin-bottom:12px;}
  .kop img{width:68px;height:68px;object-fit:contain;flex-shrink:0;}
  .kop-spacer{width:68px;flex-shrink:0;}
  .kop-body{flex:1;text-align:center;}
  .kop-header{font-size:0.78em;font-weight:700;color:#0f5c6e;letter-spacing:.5px;text-transform:uppercase;}
  .kop-name{font-size:1.35em;font-weight:800;margin:2px 0;}
  .kop-dept{font-size:0.76em;font-weight:700;color:#b45309;}
  .kop-meta{font-size:0.72em;color:#41585f;margin:2px 0 0;}
  .card-title{text-align:center;background:#0f5c6e;color:#fff;border-radius:10px;padding:8px 12px;margin-bottom:14px;}
  .card-title strong{display:block;font-size:1.05em;letter-spacing:.8px;}
  .card-title span{font-size:0.8em;color:#fef3c7;font-weight:600;}
  .identity-grid{display:flex;justify-content:space-between;align-items:center;gap:16px;margin-bottom:14px;}
  .id-table{flex:1;display:grid;gap:6px;font-size:0.88em;}
  .id-table div{display:grid;grid-template-columns:130px 1fr;gap:6px;}
  .room-pill{color:#0f5c6e;}
  .qr-wrap{text-align:center;border:1px solid #cdeff4;padding:8px;border-radius:12px;background:#fff;flex-shrink:0;}
  .qr-wrap img{width:96px;height:96px;display:block;}
  .qr-lbl{font-size:0.68em;color:#526a71;margin-top:3px;}
  .sched{width:100%;border-collapse:collapse;margin-bottom:14px;font-size:0.8em;}
  .sched th,.sched td{border:1px solid #b8cdd3;padding:7px 9px;text-align:left;vertical-align:top;}
  .sched th{background:#cdeff4;color:#062c35;}
  .num{text-align:center;width:32px;}
  .empty{text-align:center;color:#526a71;padding:12px;}
  .mono{font-family:ui-monospace,SFMono-Regular,Consolas,monospace;}
  .muted{color:#526a71;font-size:0.9em;}
  .footer-row{display:flex;justify-content:space-between;gap:20px;font-size:0.76em;margin-top:8px;}
  .rules{flex:1;color:#334c52;}
  .rules ol{margin:4px 0 0;padding-left:18px;}
  .sign{width:220px;text-align:center;}
  .sign-space{height:48px;}
  .sign-line{font-weight:700;}
  @media print{
    body{background:#fff;padding:0;}
    .toolbar{display:none;}
    .exam-card{box-shadow:none;border-radius:0;margin:0 0 10px;}
  }
</style>
</head>
<body>
  <div class="toolbar" style="justify-content:space-between;align-items:center;flex-wrap:wrap;">
    <div style="font-size:0.84em;color:#41585f;"><strong>${esc(titleLabel)}</strong>${filterLine ? ` • ${esc(filterLine)}` : ""}</div>
    <button onclick="window.print()">Cetak / Simpan PDF</button>
  </div>
  ${cardsHtml}
</body>
</html>`;
}
