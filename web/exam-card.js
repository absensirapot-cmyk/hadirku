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
  const perPage = Math.min(3, Math.max(1, Number(opts?.cardsPerPage) || 1));

  const room = deriveStudentExamRoom(student, studentSchedules, defaultRoom);
  const examNo = deriveStudentExamNumber(student);
  const rawTitle =
    examTitle ||
    opts?.examTitleOverride ||
    studentSchedules[0]?.examTitle ||
    settings?.defaultExamTitle ||
    "UJIAN SEKOLAH";
  const titleText = academicYear ? `${rawTitle} • Tahun Pelajaran ${academicYear}` : rawTitle;
  const qrValue = effectiveQr(student.qrCode, student.nis);
  const qrUrl = buildQrDataUrl(qrValue, 160);
  const printedDate = new Date().toLocaleDateString("id-ID", {
    day: "numeric",
    month: "long",
    year: "numeric"
  });

  const visibleScheds = perPage === 3 && studentSchedules.length > 6 ? studentSchedules.slice(0, 6) : studentSchedules;
  const rowsHtml = visibleScheds.length
    ? visibleScheds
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
  const perPage = Math.min(3, Math.max(1, Number(opts?.cardsPerPage) || 1));
  const academicYear = String(opts?.academicYear ?? settings?.academicYear ?? "").trim();
  const defaultRoom = String(opts?.defaultRoom ?? settings?.defaultExamRoom ?? "").trim();
  const totalPages = studentsList.length ? Math.ceil(studentsList.length / perPage) : 0;

  const titleLabel =
    studentsList.length === 1
      ? `Kartu Ujian — ${studentsList[0].name}`
      : `Kartu Ujian (${studentsList.length} Siswa • ${totalPages} Lembar A4) — ${settings?.schoolName || "Sekolah"}`;
  const filterParts = [];
  if (opts?.examTitleOverride) filterParts.push(`Ujian: ${opts.examTitleOverride}`);
  else if (examTitleFilter && examTitleFilter !== "Semua") filterParts.push(`Ujian: ${examTitleFilter}`);
  if (academicYear) filterParts.push(`TP: ${academicYear}`);
  if (opts?.dateFrom || opts?.dateTo) filterParts.push(`Tanggal: ${opts.dateFrom || "Awal"} s.d. ${opts.dateTo || "Akhir"}`);
  if (opts?.roomFilter && opts.roomFilter !== "Semua") filterParts.push(`Ruang: ${opts.roomFilter}`);
  else if (defaultRoom) filterParts.push(`Ruang: ${defaultRoom}`);
  filterParts.push(`Tata Letak: ${perPage} Kartu / Lembar A4`);
  const filterLine = filterParts.join(" • ");

  const singleCards = studentsList.map((stu) => {
    const stuScheds = getSchedulesForStudent(schedules, stu, examTitleFilter, opts);
    const effectiveTitle = examTitleFilter && examTitleFilter !== "Semua" ? examTitleFilter : "";
    return buildSingleCardHtml(stu, settings, stuScheds, effectiveTitle, {
      ...opts,
      academicYear,
      defaultRoom,
      cardsPerPage: perPage
    });
  });

  const pages = [];
  for (let i = 0; i < singleCards.length; i += perPage) {
    pages.push(`<div class="print-page per-page-${perPage}">${singleCards.slice(i, i + perPage).join("\n")}</div>`);
  }

  return `<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>${esc(titleLabel)}</title>
<style>
  @page{size:A4 portrait;margin:6mm;}
  *{box-sizing:border-box;}
  body{font-family:${fontStack};font-size:${fontPct}%;background:#eef3f5;color:#102227;margin:0;padding:16px;}
  .toolbar{max-width:860px;margin:0 auto 14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;}
  .toolbar button{background:#0f5c6e;color:#fff;border:0;border-radius:10px;padding:10px 18px;font-weight:700;cursor:pointer;}
  .print-page{max-width:860px;margin:0 auto 20px;display:flex;flex-direction:column;gap:10px;page-break-after:always;break-after:page;}
  .print-page:last-of-type{page-break-after:auto;break-after:auto;}
  .exam-card{background:#fff;border:2px solid #0f5c6e;border-radius:14px;padding:16px 20px;box-shadow:0 3px 12px rgba(0,0,0,.06);page-break-inside:avoid;break-inside:avoid;position:relative;}
  .kop{display:flex;align-items:center;gap:14px;border-bottom:3px double #102227;padding-bottom:10px;margin-bottom:10px;}
  .kop img{width:62px;height:62px;object-fit:contain;flex-shrink:0;}
  .kop-spacer{width:62px;flex-shrink:0;}
  .kop-body{flex:1;text-align:center;}
  .kop-header{font-size:0.75em;font-weight:700;color:#0f5c6e;letter-spacing:.5px;text-transform:uppercase;}
  .kop-name{font-size:1.3em;font-weight:800;margin:2px 0;}
  .kop-dept{font-size:0.74em;font-weight:700;color:#b45309;}
  .kop-meta{font-size:0.7em;color:#41585f;margin:1px 0 0;}
  .card-title{text-align:center;background:#0f5c6e;color:#fff;border-radius:9px;padding:7px 12px;margin-bottom:12px;}
  .card-title strong{display:block;font-size:1.02em;letter-spacing:.8px;}
  .card-title span{font-size:0.78em;color:#fef3c7;font-weight:600;}
  .identity-grid{display:flex;justify-content:space-between;align-items:center;gap:14px;margin-bottom:12px;}
  .id-table{flex:1;display:grid;gap:5px;font-size:0.86em;}
  .id-table div{display:grid;grid-template-columns:120px 1fr;gap:6px;}
  .room-pill{color:#0f5c6e;}
  .qr-wrap{text-align:center;border:1px solid #cdeff4;padding:6px;border-radius:10px;background:#fff;flex-shrink:0;}
  .qr-wrap img{width:92px;height:92px;display:block;margin:0 auto;}
  .qr-lbl{font-size:0.65em;color:#526a71;margin-top:2px;}
  .sched{width:100%;border-collapse:collapse;margin-bottom:12px;font-size:0.78em;}
  .sched th,.sched td{border:1px solid #b8cdd3;padding:5px 7px;text-align:left;vertical-align:top;}
  .sched th{background:#cdeff4;color:#062c35;}
  .num{text-align:center;width:30px;}
  .empty{text-align:center;color:#526a71;padding:10px;}
  .mono{font-family:ui-monospace,SFMono-Regular,Consolas,monospace;}
  .muted{color:#526a71;font-size:0.9em;}
  .footer-row{display:flex;justify-content:space-between;gap:18px;font-size:0.74em;margin-top:6px;}
  .rules{flex:1;color:#334c52;}
  .rules ol{margin:3px 0 0;padding-left:16px;}
  .sign{width:200px;text-align:center;flex-shrink:0;}
  .sign-space{height:40px;}
  .sign-line{font-weight:700;}

  /* 2 kartu dalam 1 lembar A4 */
  .per-page-2 .exam-card{padding:10px 14px;border-radius:8px;box-shadow:none;}
  .per-page-2 .exam-card:not(:last-child)::after{content:"";display:block;border-bottom:1px dashed #94a3b8;position:absolute;left:0;right:0;bottom:-6px;}
  .per-page-2 .kop{gap:10px;padding-bottom:5px;margin-bottom:6px;border-bottom-width:2px;}
  .per-page-2 .kop img,.per-page-2 .kop-spacer{width:40px;height:40px;}
  .per-page-2 .kop-name{font-size:1.02em;}
  .per-page-2 .kop-header,.per-page-2 .kop-dept{font-size:0.65em;}
  .per-page-2 .kop-meta{font-size:0.6em;}
  .per-page-2 .card-title{padding:4px 8px;margin-bottom:6px;border-radius:6px;}
  .per-page-2 .card-title strong{font-size:0.86em;}
  .per-page-2 .card-title span{font-size:0.68em;}
  .per-page-2 .identity-grid{gap:10px;margin-bottom:6px;}
  .per-page-2 .id-table{gap:2px;font-size:0.73em;}
  .per-page-2 .id-table div{grid-template-columns:92px 1fr;}
  .per-page-2 .qr-wrap{padding:4px;}
  .per-page-2 .qr-wrap img{width:62px;height:62px;}
  .per-page-2 .sched{font-size:0.64em;margin-bottom:6px;}
  .per-page-2 .sched th,.per-page-2 .sched td{padding:3px 5px;}
  .per-page-2 .footer-row{font-size:0.62em;margin-top:4px;}
  .per-page-2 .sign{width:170px;}
  .per-page-2 .sign-space{height:24px;}

  /* 3 kartu dalam 1 lembar A4 */
  .per-page-3{gap:7px;}
  .per-page-3 .exam-card{padding:7px 11px;border-radius:6px;border-width:1px;box-shadow:none;}
  .per-page-3 .exam-card:not(:last-child)::after{content:"";display:block;border-bottom:1px dashed #94a3b8;position:absolute;left:0;right:0;bottom:-4px;}
  .per-page-3 .kop{gap:7px;padding-bottom:3px;margin-bottom:4px;border-bottom:1.5px solid #102227;}
  .per-page-3 .kop img,.per-page-3 .kop-spacer{width:30px;height:30px;}
  .per-page-3 .kop-name{font-size:0.86em;margin:0;}
  .per-page-3 .kop-header,.per-page-3 .kop-dept{font-size:0.58em;}
  .per-page-3 .kop-meta{font-size:0.54em;margin:0;}
  .per-page-3 .card-title{padding:3px 6px;margin-bottom:4px;border-radius:5px;}
  .per-page-3 .card-title strong{font-size:0.75em;letter-spacing:.4px;}
  .per-page-3 .card-title span{font-size:0.6em;}
  .per-page-3 .identity-grid{gap:8px;margin-bottom:4px;}
  .per-page-3 .id-table{gap:1px;font-size:0.64em;}
  .per-page-3 .id-table div{grid-template-columns:82px 1fr;}
  .per-page-3 .qr-wrap{padding:3px;}
  .per-page-3 .qr-wrap img{width:46px;height:46px;}
  .per-page-3 .qr-lbl{font-size:7px;}
  .per-page-3 .sched{font-size:0.56em;margin-bottom:4px;}
  .per-page-3 .sched th,.per-page-3 .sched td{padding:2px 4px;}
  .per-page-3 .footer-row{font-size:0.54em;margin-top:2px;}
  .per-page-3 .rules ol{margin:1px 0 0;padding-left:12px;}
  .per-page-3 .sign{width:140px;}
  .per-page-3 .sign-space{height:15px;}

  @media print{
    body{background:#fff;padding:0;}
    .toolbar{display:none;}
    .print-page{max-width:none;margin:0;}
  }
</style>
</head>
<body>
  <div class="toolbar">
    <div style="font-size:0.84em;color:#41585f;"><strong>${esc(titleLabel)}</strong>${filterLine ? ` • ${esc(filterLine)}` : ""}</div>
    <button onclick="window.print()">Cetak / Simpan PDF</button>
  </div>
  ${pages.join("\n")}
</body>
</html>`;
}
