import React, { useMemo, useState } from "https://esm.sh/react@18.3.1";
import { html } from "./components.js";
import { EXAM_TYPE_PRESETS, buildRoomOptions, deriveStudentExamNumber } from "./exam-card.js";
import { downloadText, resolveFontStack, safeLogoSrc, todayKey } from "./qr-csv.js";

export const DEFAULT_CONDITION_PRESETS = [
  "Ujian berlangsung dengan tertib, aman, dan lancar.",
  "Ujian berjalan lancar dengan beberapa peserta datang terlambat.",
  "Terdapat kendala teknis ringan dan telah ditangani pengawas."
];

function escHtml(v) {
  return String(v ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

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

export function formatDayNameId(dateKey) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dateKey || "")) return "-";
  const [y, m, d] = dateKey.split("-").map(Number);
  try {
    return new Date(y, m - 1, d).toLocaleDateString("id-ID", { weekday: "long" });
  } catch {
    return "-";
  }
}

export function formatFullDateId(dateKey) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dateKey || "")) return dateKey || "-";
  const [y, m, d] = dateKey.split("-").map(Number);
  try {
    return new Date(y, m - 1, d).toLocaleDateString("id-ID", { day: "numeric", month: "long", year: "numeric" });
  } catch {
    return dateKey;
  }
}

function groupStudentsByRoom(students, selectedRoom, defaultRoom, shuffleOrder, seed) {
  const cleanSel = String(selectedRoom || "Semua").trim().toLowerCase();
  const pairs = (students || [])
    .map((s) => ({
      room: String(s.examRoom || "").trim() || String(defaultRoom || "").trim() || "Ruang 1",
      stu: s
    }))
    .filter(({ room }) => !cleanSel || cleanSel === "semua" || room.toLowerCase() === cleanSel);

  const roomKeys = Array.from(new Set(pairs.map((p) => p.room))).sort((a, b) => {
    const aR = /^ruang\s+/i.test(a);
    const bR = /^ruang\s+/i.test(b);
    if (aR !== bR) return aR ? -1 : 1;
    const na = (a.match(/\d+/) || [])[0];
    const nb = (b.match(/\d+/) || [])[0];
    if (na && nb && Number(na) !== Number(nb)) return Number(na) - Number(nb);
    return a.localeCompare(b, "id");
  });

  const out = new Map();
  roomKeys.forEach((rm, rIdx) => {
    const base = pairs
      .filter((p) => p.room.toLowerCase() === rm.toLowerCase())
      .map((p) => p.stu)
      .sort((a, b) => {
        const cc = String(a.className || "").localeCompare(String(b.className || ""), "id");
        if (cc !== 0) return cc;
        return String(a.name || "").localeCompare(String(b.name || ""), "id");
      });
    const list = shuffleOrder ? seededShuffle(base, mulberry32(seed * 97 + rIdx * 17 + base.length)) : base;
    out.set(rm, list);
  });
  return out;
}

export function exportBeritaAcaraHtml(students, settings, cfg) {
  const sName = settings?.schoolName || "SMK Kesehatan Nusantara";
  const logoSrc = safeLogoSrc(settings?.logoDataUrl);
  const foundationSrc = safeLogoSrc(settings?.foundationLogoDataUrl);
  const leftLogo = logoSrc || foundationSrc;
  const leftAlt = logoSrc ? sName : "Yayasan";
  const rightLogo = logoSrc && foundationSrc ? foundationSrc : "";
  const needSpacer = Boolean(leftLogo && !rightLogo);
  const deptText = String(settings?.departments || "").split(/[,;\n]+/).map((x) => x.trim()).filter(Boolean).join(" • ");
  const fontStack = resolveFontStack(settings?.fontFamily);

  const kopHtml = `<div class="kop">
    ${leftLogo ? `<img src="${escHtml(leftLogo)}" alt="Logo ${escHtml(leftAlt)}">` : ""}
    <div class="kop-body">
      ${settings?.letterheadHeader ? `<div class="kop-header">${escHtml(settings.letterheadHeader)}</div>` : ""}
      <div class="kop-name">${escHtml(sName)}</div>
      ${deptText ? `<div class="kop-dept">${escHtml(deptText)}</div>` : ""}
      ${settings?.letterheadAddress ? `<p class="kop-meta">${escHtml(settings.letterheadAddress)}</p>` : ""}
      ${settings?.letterheadContact ? `<p class="kop-meta">${escHtml(settings.letterheadContact)}</p>` : ""}
    </div>
    ${rightLogo ? `<img src="${escHtml(rightLogo)}" alt="Logo Yayasan">` : needSpacer ? `<div class="kop-spacer"></div>` : ""}
  </div>`;

  const grouped = groupStudentsByRoom(
    students,
    cfg.selectedRoom,
    settings?.defaultExamRoom || "Ruang 1",
    cfg.shuffleOrder !== false,
    Number(cfg.seed) || 1
  );

  const dayName = cfg.dateKey ? formatDayNameId(cfg.dateKey) : "………………";
  const fullDate = cfg.dateKey ? formatFullDateId(cfg.dateKey) : "………………………………";
  const yearOnly = /^\d{4}/.test(cfg.dateKey || "") ? cfg.dateKey.slice(0, 4) : "";
  const yearText = yearOnly && cfg.academicYear ? `${yearOnly} (TP ${cfg.academicYear})` : (cfg.academicYear || yearOnly || "………………");
  const timeText = (cfg.startTime && cfg.endTime) ? `${cfg.startTime} – ${cfg.endTime} WIB` : "……… s.d. ……… WIB";
  const mapelText = cfg.subjectName ? `${cfg.subjectName}${cfg.subjectCode ? ` (${cfg.subjectCode})` : ""}` : "……………………………………";
  const examTitle = cfg.examTitle || EXAM_TYPE_PRESETS[0];
  const isMultiRoom = grouped.size > 1;
  const totalStudents = Array.from(grouped.values()).reduce((acc, l) => acc + l.length, 0);

  const pagesHtml = Array.from(grouped.entries()).map(([roomName, list]) => {
    const distinctClasses = Array.from(new Set(list.map((s) => String(s.className || "").trim()).filter(Boolean))).sort();
    const classText = (cfg.classLabel && cfg.classLabel !== "Semua") ? cfg.classLabel : (distinctClasses.join(", ") || "………………………");
    const presentDisp = !isMultiRoom && String(cfg.presentCount || "").trim() ? String(cfg.presentCount).trim() : "_____";
    const absentDisp = !isMultiRoom && String(cfg.absentCount || "").trim() ? String(cfg.absentCount).trim() : "_____";
    const condText = String(cfg.conditionNotes || "").trim();

    const rowsHtml = list.length
      ? list.map((stu, idx) => {
          const no = idx + 1;
          const sigCls = no % 2 === 1 ? "sig-left" : "sig-right";
          return `<tr>
            <td class="center">${no}</td>
            <td class="mono">${escHtml(deriveStudentExamNumber(stu))}</td>
            <td class="mono">${escHtml(stu.nis)}</td>
            <td><strong>${escHtml(stu.name)}</strong></td>
            <td class="center">${escHtml(stu.className)}</td>
            <td class="${sigCls}">${no}. …………………</td>
            <td></td>
          </tr>`;
        }).join("\n")
      : `<tr><td colspan="7" class="center muted" style="padding:12px;">Belum ada siswa terdaftar di ruang ini.</td></tr>`;

    return `<section class="sheet">
      ${kopHtml}
      <div class="doc-title">
        <h1>DAFTAR HADIR &amp; BERITA ACARA UJIAN</h1>
        <div class="sub">${escHtml(examTitle)}${cfg.academicYear ? ` • Tahun Pelajaran ${escHtml(cfg.academicYear)}` : ""}</div>
      </div>

      <table class="meta-grid">
        <tr>
          <td class="lbl">Hari Ujian</td><td>: ${escHtml(dayName)}</td>
          <td class="lbl">Ruang Ujian</td><td>: <strong>${escHtml(roomName)}</strong></td>
        </tr>
        <tr>
          <td class="lbl">Tanggal</td><td>: ${escHtml(fullDate)}</td>
          <td class="lbl">Kelas</td><td>: ${escHtml(classText)}</td>
        </tr>
        <tr>
          <td class="lbl">Tahun</td><td>: ${escHtml(yearText)}</td>
          <td class="lbl">Mata Pelajaran</td><td>: <strong>${escHtml(mapelText)}</strong></td>
        </tr>
        <tr>
          <td class="lbl">Jenis Ujian</td><td>: ${escHtml(examTitle)}</td>
          <td class="lbl">Waktu Ujian</td><td>: <span class="mono">${escHtml(timeText)}</span></td>
        </tr>
      </table>

      <div class="ba-box">
        <div class="ba-head">BERITA ACARA PELAKSANAAN UJIAN</div>
        <p class="ba-prose">
          Pada hari ini <strong>${escHtml(dayName)}</strong>, tanggal <strong>${escHtml(fullDate)}</strong>,
          bertempat di <strong>${escHtml(sName)}</strong> (<strong>${escHtml(roomName)}</strong>),
          telah dilaksanakan <strong>${escHtml(examTitle)}</strong> mata pelajaran <strong>${escHtml(mapelText)}</strong>
          pukul <strong>${escHtml(timeText)}</strong> dengan rincian kehadiran sebagai berikut:
        </p>
        <div class="stat-row">
          <div>Jumlah Peserta Terdaftar : <strong>${list.length}</strong> siswa</div>
          <div>Jumlah Hadir : <strong>${escHtml(presentDisp)}</strong> siswa</div>
          <div>Jumlah Tidak Hadir : <strong>${escHtml(absentDisp)}</strong> siswa</div>
        </div>
        <div class="ba-field"><strong>Nomor / Nama Siswa Tidak Hadir :</strong> ${!isMultiRoom && String(cfg.absentNotes || "").trim() ? escHtml(cfg.absentNotes) : `<span class="dots"></span>`}</div>
        <div class="ba-field"><strong>Keterangan / Kondisi Ujian :</strong>${condText ? ` ${escHtml(condText)}` : `<span class="dots" style="width:68%;"></span>`}</div>
        <div class="ba-lines"><div></div><div></div><div></div></div>
      </div>

      <div class="tbl-title">DAFTAR HADIR PESERTA UJIAN (${cfg.shuffleOrder !== false ? "URUTAN ACAK" : "URUT ABJAD"} — ${escHtml(roomName)})</div>
      <table class="att-table">
        <thead>
          <tr>
            <th style="width:30px;">No</th>
            <th style="width:94px;">No. Peserta</th>
            <th style="width:68px;">NIPD</th>
            <th>Nama Lengkap Siswa</th>
            <th style="width:82px;">Kelas</th>
            <th style="width:136px;">Tanda Tangan</th>
            <th style="width:52px;">Ket.</th>
          </tr>
        </thead>
        <tbody>${rowsHtml}</tbody>
      </table>

      <div class="sign-date">${escHtml(fullDate)}</div>
      <table class="sign-grid">
        <tr>
          <td>
            <div class="sign-role">Guru Mata Pelajaran,</div>
            <div class="sign-space"></div>
            <div class="sign-name">${cfg.teacherName ? escHtml(cfg.teacherName) : "( ____________________________ )"}</div>
            <div class="sign-nip">NIP/NUPTK. ……………………………</div>
          </td>
          <td>
            <div class="sign-role">Pengawas Ruang,</div>
            <div class="sign-space"></div>
            <div class="sign-name">${cfg.proctorName ? escHtml(cfg.proctorName) : "( ____________________________ )"}</div>
            <div class="sign-nip">NIP/NUPTK. ……………………………</div>
          </td>
        </tr>
      </table>
    </section>`;
  }).join("\n");

  return `<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Daftar Hadir & Berita Acara — ${escHtml(examTitle)}</title>
<style>
  @page{size:A4 portrait;margin:10mm 12mm;}
  *{box-sizing:border-box;}
  body{font-family:${fontStack};font-size:12px;background:#eef3f5;color:#111827;margin:0;padding:14px;}
  .toolbar{max-width:794px;margin:0 auto 12px;background:#fff;border:1px solid #cbd5e1;border-radius:10px;padding:10px 14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;}
  .toolbar button{background:#0f5c6e;color:#fff;border:0;border-radius:8px;padding:9px 16px;font-weight:700;cursor:pointer;}
  .sheet{max-width:794px;margin:0 auto 18px;background:#fff;padding:16px 20px;box-shadow:0 2px 10px rgba(0,0,0,.06);page-break-after:always;break-after:page;}
  .sheet:last-of-type{page-break-after:auto;break-after:auto;}
  .kop{display:flex;align-items:center;gap:12px;border-bottom:3px double #111827;padding-bottom:8px;margin-bottom:10px;}
  .kop img{width:56px;height:56px;object-fit:contain;flex-shrink:0;}
  .kop-spacer{width:56px;flex-shrink:0;}
  .kop-body{flex:1;text-align:center;}
  .kop-header{font-size:10.5px;font-weight:700;color:#0f5c6e;text-transform:uppercase;letter-spacing:.4px;}
  .kop-name{font-size:16px;font-weight:800;margin:1px 0;}
  .kop-dept{font-size:10px;font-weight:700;color:#b45309;}
  .kop-meta{font-size:9.5px;color:#334155;margin:1px 0 0;}
  .doc-title{text-align:center;margin-bottom:10px;}
  .doc-title h1{font-size:14px;letter-spacing:.6px;margin:0;text-decoration:underline;}
  .doc-title .sub{font-size:11px;color:#334155;margin-top:2px;font-weight:600;}
  .meta-grid{width:100%;border-collapse:collapse;font-size:11px;margin-bottom:10px;}
  .meta-grid td{padding:2.5px 4px;vertical-align:top;}
  .meta-grid .lbl{width:105px;font-weight:700;color:#334155;}
  .ba-box{border:1.2px solid #0f5c6e;border-radius:6px;padding:8px 10px;margin-bottom:10px;background:#f8fafc;}
  .ba-head{font-size:10.5px;font-weight:800;color:#0f5c6e;letter-spacing:.4px;margin-bottom:4px;}
  .ba-prose{margin:0 0 6px;font-size:10.8px;line-height:1.45;text-align:justify;}
  .stat-row{display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;background:#fff;border:1px solid #cbd5e1;border-radius:5px;padding:5px 8px;font-size:10.8px;margin-bottom:6px;}
  .ba-field{font-size:10.8px;margin-top:4px;}
  .dots{display:inline-block;border-bottom:1px dotted #475569;width:62%;height:11px;}
  .ba-lines div{border-bottom:1px dotted #94a3b8;height:14px;}
  .tbl-title{font-size:10.5px;font-weight:800;color:#0f5c6e;margin:6px 0 4px;letter-spacing:.3px;}
  .att-table{width:100%;border-collapse:collapse;font-size:10.2px;}
  .att-table th,.att-table td{border:1px solid #334155;padding:4px 5px;vertical-align:middle;}
  .att-table th{background:#e2f2f5;color:#062c35;text-align:center;font-weight:700;}
  .att-table tr{page-break-inside:avoid;break-inside:avoid;}
  .center{text-align:center;}
  .muted{color:#526a71;}
  .mono{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;}
  .sig-left{text-align:left;padding-left:6px !important;font-size:9.5px;color:#475569;height:22px;}
  .sig-right{text-align:right;padding-right:6px !important;font-size:9.5px;color:#475569;height:22px;}
  .sign-date{text-align:right;font-size:10.8px;margin-top:12px;padding-right:18px;}
  .sign-grid{width:100%;border-collapse:collapse;margin-top:4px;font-size:10.8px;page-break-inside:avoid;}
  .sign-grid td{width:50%;text-align:center;vertical-align:top;padding:0 10px;}
  .sign-role{font-weight:700;}
  .sign-space{height:50px;}
  .sign-name{font-weight:700;text-decoration:underline;}
  .sign-nip{font-size:9.8px;color:#334155;margin-top:2px;}
  @media print{
    body{background:#fff;padding:0;}
    .toolbar{display:none;}
    .sheet{max-width:none;margin:0;padding:0;box-shadow:none;}
  }
</style>
</head>
<body>
  <div class="toolbar">
    <div>
      <strong>Daftar Hadir &amp; Berita Acara Ujian (${grouped.size} Ruang • ${totalStudents} Siswa)</strong>
      <div style="font-size:11px;color:#526a71;">${escHtml(examTitle)} • ${cfg.shuffleOrder !== false ? "Acak Tiap Ruang" : "Urut Abjad"} • ${escHtml(fullDate)}</div>
    </div>
    <button onclick="window.print()">Cetak / Simpan PDF</button>
  </div>
  ${pagesHtml}
</body>
</html>`;
}

export function ExamBeritaAcaraModal({
  settings,
  students,
  teachers,
  subjects,
  examSchedules,
  initialSchedule = null,
  onClose,
  onNotify
}) {
  const allRoomsMap = useMemo(
    () => groupStudentsByRoom(students, "Semua", settings?.defaultExamRoom || "Ruang 1", true, 1),
    [students, settings]
  );
  const firstAssignedRoom = useMemo(() => Array.from(allRoomsMap.keys())[0] || "Ruang 1", [allRoomsMap]);

  const [selectedScheduleId, setSelectedScheduleId] = useState(initialSchedule?.id || "");
  const [examTitle, setExamTitle] = useState(initialSchedule?.examTitle || settings?.defaultExamTitle || EXAM_TYPE_PRESETS[0]);
  const [academicYear, setAcademicYear] = useState(settings?.academicYear || "2026/2027");
  const [dateKey, setDateKey] = useState(initialSchedule?.dateKey || "");
  const [startTime, setStartTime] = useState(initialSchedule?.startTime || "");
  const [endTime, setEndTime] = useState(initialSchedule?.endTime || "");
  const [subjectName, setSubjectName] = useState(initialSchedule?.subjectName || "");
  const [subjectCode, setSubjectCode] = useState(initialSchedule?.subjectCode || "");
  const [classLabel, setClassLabel] = useState(initialSchedule?.className || "");
  const [selectedRoom, setSelectedRoom] = useState(
    initialSchedule?.room && initialSchedule.room !== "Semua" ? initialSchedule.room : firstAssignedRoom
  );
  const [proctorName, setProctorName] = useState(initialSchedule?.proctorName || "");
  const [teacherName, setTeacherName] = useState("");
  const [presentCount, setPresentCount] = useState("");
  const [absentCount, setAbsentCount] = useState("");
  const [absentNotes, setAbsentNotes] = useState("");
  const [conditionNotes, setConditionNotes] = useState("");
  const [shuffleOrder, setShuffleOrder] = useState(true);
  const [seed, setSeed] = useState(1);

  const rooms = useMemo(
    () => buildRoomOptions([...(examSchedules || []).map((e) => e.room), ...(students || []).map((s) => s.examRoom), settings?.defaultExamRoom], true),
    [examSchedules, students, settings]
  );

  const groupedPreview = useMemo(
    () => groupStudentsByRoom(students, selectedRoom, settings?.defaultExamRoom || "Ruang 1", shuffleOrder, seed),
    [students, selectedRoom, settings, shuffleOrder, seed]
  );
  const totalInScope = useMemo(
    () => Array.from(groupedPreview.values()).reduce((a, l) => a + l.length, 0),
    [groupedPreview]
  );

  const applySchedule = (scId) => {
    setSelectedScheduleId(scId);
    const sc = (examSchedules || []).find((x) => x.id === scId);
    if (!sc) return;
    setExamTitle(sc.examTitle || examTitle);
    setDateKey(sc.dateKey || dateKey);
    setStartTime(sc.startTime || startTime);
    setEndTime(sc.endTime || endTime);
    setSubjectName(sc.subjectName || "");
    setSubjectCode(sc.subjectCode || "");
    setClassLabel(sc.className && sc.className !== "Semua Kelas" ? sc.className : "");
    setSelectedRoom(sc.room && sc.room !== "Semua" ? sc.room : firstAssignedRoom);
    setProctorName(sc.proctorName || "");
    const subjMatch = (subjects || []).find((m) => m.name === sc.subjectName || (sc.subjectCode && m.code === sc.subjectCode));
    if (subjMatch?.teacherName) setTeacherName(subjMatch.teacherName);
  };

  const handleDownload = (roomOverride) => {
    const targetRoom = typeof roomOverride === "string" && roomOverride ? roomOverride : selectedRoom;
    const targetMap = groupStudentsByRoom(students, targetRoom, settings?.defaultExamRoom || "Ruang 1", shuffleOrder, seed);
    const targetCount = Array.from(targetMap.values()).reduce((a, l) => a + l.length, 0);
    const htmlStr = exportBeritaAcaraHtml(students, settings, {
      examTitle,
      academicYear,
      dateKey,
      startTime,
      endTime,
      subjectName,
      subjectCode,
      classLabel,
      selectedRoom: targetRoom,
      proctorName,
      teacherName,
      presentCount,
      absentCount,
      absentNotes,
      conditionNotes,
      shuffleOrder,
      seed
    });
    const rmLabel = targetRoom === "Semua" ? "semua_ruang" : targetRoom.replace(/\s+/g, "_");
    downloadText(`berita_acara_${rmLabel}_${dateKey || "manual"}.html`, htmlStr, "text/html;charset=utf-8");
    const label = targetRoom === "Semua" ? `${targetMap.size} ruang` : targetRoom;
    if (onNotify) onNotify(`Daftar Hadir & Berita Acara (${label} • ${targetCount} siswa) diunduh.`);
  };

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" style=${{ maxWidth: 680 }} onClick=${(e) => e.stopPropagation()}>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 10 }}>
          <h3 style=${{ margin: 0 }}>Cetak Daftar Hadir & Berita Acara Ujian</h3>
          <button className="btn soft sm" onClick=${onClose}>Tutup</button>
        </div>

        <div className="card soft-primary" style=${{ padding: "10px 12px", marginBottom: 10 }}>
          <strong>${selectedRoom === "Semua" ? `Semua Ruang (${groupedPreview.size} Ruang • ${totalInScope} Siswa)` : `${selectedRoom} • ${totalInScope} Siswa • 1 Lembar A4`}</strong>
          <div className="muted" style=${{ fontSize: 12 }}>
            ${dateKey ? `Hari: ${formatDayNameId(dateKey)} • ${formatFullDateId(dateKey)}` : "Mode tulis manual (titik-titik)"} • Urutan: ${shuffleOrder ? "Acak tiap ruang" : "Urut abjad"}
          </div>
        </div>
        <div className="muted" style=${{ fontSize: 12, marginBottom: 10 }}>
          Biarkan kolom kosong agar tercetak garis titik-titik untuk diisi manual.
        </div>

        ${allRoomsMap.size > 0 && html`
          <div style=${{ marginBottom: 12 }}>
            <div style=${{ fontSize: 12, fontWeight: 700, marginBottom: 6, color: "var(--primary)" }}>Cetak Cepat Per Ruang:</div>
            <div className="chip-row" style=${{ flexWrap: "wrap" }}>
              ${Array.from(allRoomsMap.entries()).map(([rmKey, list]) => html`
                <button key=${rmKey} className="btn sm outline" onClick=${() => handleDownload(rmKey)}>
                  Cetak ${rmKey} (${list.length} siswa)
                </button>
              `)}
            </div>
          </div>
        `}

        ${examSchedules.length > 0 && html`
          <div className="field">
            <label>Isi Otomatis dari Jadwal Ujian (opsional)</label>
            <select value=${selectedScheduleId} onChange=${(e) => applySchedule(e.target.value)}>
              <option value="">-- Isi manual atau pilih jadwal --</option>
              ${examSchedules.map((sc) => html`<option key=${sc.id} value=${sc.id}>${sc.dateKey} • ${sc.subjectName} • ${sc.room} (${sc.className})</option>`)}
            </select>
          </div>
        `}

        <div className="chip-row" style=${{ marginBottom: 8 }}>
          ${EXAM_TYPE_PRESETS.map((p) => html`
            <button key=${p} className=${`chip ${examTitle.toLowerCase() === p.toLowerCase() ? "active" : ""}`} onClick=${() => setExamTitle(p)}>${p}</button>
          `)}
        </div>

        <div className="two-col">
          <div className="field"><label>Jenis Ujian</label><input value=${examTitle} onInput=${(e) => setExamTitle(e.target.value)} /></div>
          <div className="field"><label>Tahun Pelajaran</label><input value=${academicYear} onInput=${(e) => setAcademicYear(e.target.value)} placeholder="2026/2027" /></div>
        </div>

        <div className="two-col">
          <div className="field"><label>Tanggal Ujian</label><input type="date" value=${dateKey} onInput=${(e) => setDateKey(e.target.value)} /></div>
          <div className="two-col" style=${{ gap: 8 }}>
            <div className="field"><label>Mulai</label><input type="time" value=${startTime} onInput=${(e) => setStartTime(e.target.value)} /></div>
            <div className="field"><label>Selesai</label><input type="time" value=${endTime} onInput=${(e) => setEndTime(e.target.value)} /></div>
          </div>
        </div>

        <div className="two-col">
          <div className="field"><label>Mata Pelajaran</label><input value=${subjectName} onInput=${(e) => setSubjectName(e.target.value)} placeholder="Mis. Matematika" /></div>
          <div className="field"><label>Kode Mapel (opsional)</label><input value=${subjectCode} onInput=${(e) => setSubjectCode(e.target.value.toUpperCase())} placeholder="MTK-10" /></div>
        </div>

        <div className="two-col">
          <div className="field">
            <label>Ruang Ujian yang Dicetak</label>
            <select value=${selectedRoom} onChange=${(e) => setSelectedRoom(e.target.value)}>
              ${rooms.map((rm) => html`<option key=${rm} value=${rm}>${rm === "Semua" ? "Semua Ruang (1 lembar/ruang)" : rm}</option>`)}
            </select>
          </div>
          <div className="field"><label>Label Kelas (kosong = otomatis)</label><input value=${classLabel} onInput=${(e) => setClassLabel(e.target.value)} placeholder="Otomatis dari siswa di ruang" /></div>
        </div>

        <div className="two-col">
          <div className="field">
            <label>Guru Mata Pelajaran (TTD Kiri)</label>
            <input list="ba-teachers" value=${teacherName} onInput=${(e) => setTeacherName(e.target.value)} placeholder="Kosongkan untuk garis TTD" />
          </div>
          <div className="field">
            <label>Pengawas Ruang (TTD Kanan)</label>
            <input list="ba-teachers" value=${proctorName} onInput=${(e) => setProctorName(e.target.value)} placeholder="Kosongkan untuk garis TTD" />
          </div>
          <datalist id="ba-teachers">
            ${(teachers || []).map((t) => html`<option key=${t.id} value=${t.name} />`)}
          </datalist>
        </div>

        <div className="two-col">
          <div className="field"><label>Jumlah Hadir (kosong = titik-titik)</label><input type="number" min="0" value=${presentCount} onInput=${(e) => setPresentCount(e.target.value)} /></div>
          <div className="field"><label>Jumlah Tidak Hadir (kosong = titik-titik)</label><input type="number" min="0" value=${absentCount} onInput=${(e) => setAbsentCount(e.target.value)} /></div>
        </div>
        <div className="field"><label>No. / Nama Siswa Tidak Hadir (opsional)</label><input value=${absentNotes} onInput=${(e) => setAbsentNotes(e.target.value)} placeholder="Kosongkan jika ingin diisi tulis tangan" /></div>

        <div className="field">
          <label>Keterangan / Keadaan Ujian (kosong = 3 garis tulis manual)</label>
          <div className="chip-row" style=${{ marginBottom: 6 }}>
            ${DEFAULT_CONDITION_PRESETS.map((c) => html`
              <button key=${c} className=${`chip ${conditionNotes === c ? "active" : ""}`} onClick=${() => setConditionNotes(conditionNotes === c ? "" : c)}>${c.slice(0, 28)}…</button>
            `)}
          </div>
          <textarea rows="2" value=${conditionNotes} placeholder="Kosongkan agar tercetak garis tulis tangan" onInput=${(e) => setConditionNotes(e.target.value)} />
        </div>

        <div className="btn-row" style=${{ justifyContent: "space-between", marginTop: 12 }}>
          <div className="btn-row">
            <button className=${`chip ${shuffleOrder ? "active" : ""}`} onClick=${() => setShuffleOrder((v) => !v)}>
              ${shuffleOrder ? "Urutan: Acak" : "Urutan: Abjad"}
            </button>
            ${shuffleOrder && html`<button className="btn sm outline" onClick=${() => setSeed((s) => s + 1)}>Acak Ulang</button>`}
          </div>
          <div className="btn-row">
            <button className="btn outline sm" onClick=${onClose}>Tutup</button>
            <button className="btn sm" disabled=${!totalInScope} onClick=${() => handleDownload()}>${selectedRoom === "Semua" ? "Cetak Semua Ruang" : `Cetak ${selectedRoom}`}</button>
          </div>
        </div>
      </div>
    </div>
  `;
}
