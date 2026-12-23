import React, { useMemo, useState } from "https://esm.sh/react@18.3.1";
import { AttendanceRing, SchoolLetterhead, SchoolLogo, StatusBadge, VerificationPills, html } from "./components.js";
import { buildReportData } from "./views-checkin.js";
import { TITLE_LABELS } from "./firebase-service.js";
import { DISTINCT_CLASSES } from "./initial-students.js";
import {
  downloadText,
  exportReportCsv,
  exportReportHtml,
  filterRecordsByRange,
  formatDistance,
  initials,
  parseDepartments,
  todayKey
} from "./qr-csv.js";

export function AttendanceTable({ records, canDelete, currentUid, isAdmin, onDelete }) {
  if (!records.length) return html`<p className="muted">Belum ada catatan absensi.</p>`;
  return html`
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Tanggal</th>
            <th>Siswa</th>
            <th>Kelas</th>
            <th>Status</th>
            <th>Verifikasi</th>
            <th>Petugas</th>
            ${canDelete && html`<th>Aksi</th>`}
          </tr>
        </thead>
        <tbody>
          ${records.map((r) => html`
            <tr key=${r.id}>
              <td className="mono">${r.dateKey}<br /><span className="muted">${r.timeText}</span></td>
              <td>
                <strong>${r.studentName}</strong><br />
                <span className="mono muted">NIPD ${r.studentNis}</span>
                ${r.notes && html`<div className="muted" style=${{ fontSize: 11 }}>${r.notes}</div>`}
              </td>
              <td>${r.className}</td>
              <td><${StatusBadge} status=${r.status} /></td>
              <td>
                <${VerificationPills} qr=${r.qrVerified} gps=${r.locationVerified} face=${r.faceVerified} />
                ${r.distanceMeters != null && html`<span className="muted" style=${{ fontSize: 11 }}>${formatDistance(r.distanceMeters)}</span>`}
              </td>
              <td>
                ${r.recordedByName || "-"}
                ${r.recordedByRole && html`<div className="muted" style=${{ fontSize: 11 }}>${r.recordedByRole}</div>`}
              </td>
              ${canDelete && html`
                <td>
                  ${(isAdmin || r.recordedByUid === currentUid)
                    ? html`<button className="btn sm danger" onClick=${() => onDelete(r)}>Hapus</button>`
                    : "-"}
                </td>
              `}
            </tr>
          `)}
        </tbody>
      </table>
    </div>
  `;
}

export function HomeView({ ws, settings, students, records, locationState, onNavigate, onOpenJoin }) {
  const today = todayKey();
  const todayRecs = useMemo(() => records.filter((r) => r.dateKey === today), [records, today]);
  const hadir = todayRecs.filter((r) => r.status === "HADIR").length;
  const terlambat = todayRecs.filter((r) => r.status === "TERLAMBAT").length;
  const izinSakit = todayRecs.filter((r) => r.status === "IZIN" || r.status === "SAKIT").length;
  const alpa = todayRecs.filter((r) => r.status === "ALPA").length;
  const pct = students.length ? ((hadir + terlambat) / students.length) * 100 : 0;

  const deptList = useMemo(() => parseDepartments(settings.departments), [settings.departments]);
  const headline = (settings.homeHeadline || "").trim() || settings.schoolName;
  const subtitleText = (settings.homeSubtitle || "").trim();
  const bannerNote = (settings.homeBannerNote || "").trim();

  return html`
    <div>
      <div className="hero">
        <div className="hero-left">
          ${(settings.foundationLogoDataUrl || settings.logoDataUrl) && html`
            <div className="hero-logos">
              ${settings.logoDataUrl && html`<${SchoolLogo} logoDataUrl=${settings.logoDataUrl} schoolName=${settings.schoolName} size=${54} rounded=${14} />`}
              ${settings.foundationLogoDataUrl && html`<${SchoolLogo} logoDataUrl=${settings.foundationLogoDataUrl} schoolName="Yayasan" size=${54} rounded=${14} />`}
            </div>
          `}
          <div style=${{ minWidth: 0 }}>
            <span className="hero-badge">
              ${TITLE_LABELS[ws.title] || ws.title}
              ${ws.assignedClass ? ` • ${ws.assignedClass}` : ""}
              ${ws.schoolCode ? ` • KODE: ${ws.schoolCode}` : ""}
            </span>
            ${settings.letterheadHeader && html`<div style=${{ fontSize: "0.72em", opacity: 0.88, fontWeight: 700, letterSpacing: "0.4px" }}>${settings.letterheadHeader}</div>`}
            <h1>${headline}</h1>
            <p>
              ${subtitleText ? `${subtitleText} • ` : settings.letterheadAddress ? `${settings.letterheadAddress} • ` : ""}${today} • ${todayRecs.length} tercatat dari ${students.length} siswa
            </p>
            ${deptList.length > 0 && html`
              <div className="dept-row">
                ${deptList.map((d) => html`<span key=${d} className="dept-chip">${d}</span>`)}
              </div>
            `}
          </div>
        </div>
        <${AttendanceRing} percent=${pct} label="Hadir" />
      </div>

      ${bannerNote && html`<div className="home-banner">📢 ${bannerNote}</div>`}

      <div className="kpi-grid">
        <div className="kpi"><div className="val">${students.length}</div><div className="lbl">Total Siswa</div><div className="sub">Terdaftar</div></div>
        <div className="kpi green"><div className="val">${hadir}</div><div className="lbl">Hadir</div><div className="sub">Hari ini</div></div>
        <div className="kpi amber"><div className="val">${terlambat}</div><div className="lbl">Terlambat</div><div className="sub">Hari ini</div></div>
        <div className="kpi red"><div className="val">${alpa}</div><div className="lbl">Alpa</div><div className="sub">${izinSakit} izin/sakit</div></div>
      </div>

      <div className="card">
        <div className="btn-row">
          <button className="btn" onClick=${() => onNavigate("checkin")}>Mulai Absensi (QR / Peta / Wajah)</button>
          ${ws.isOwner && html`<button className="btn outline" onClick=${onOpenJoin}>Gabung Sekolah (Petugas / Siswa)</button>`}
          ${ws.canViewReports && html`<button className="btn soft" onClick=${() => onNavigate("reports")}>Lihat Laporan & Persentase</button>`}
          <span className=${`pill ${locationState.withinRadius ? "ok" : ""}`}>
            ${locationState.distanceMeters != null ? `GPS: ${formatDistance(locationState.distanceMeters)}` : "GPS siap"}
          </span>
        </div>
      </div>

      <div className="card">
        <h3>Aktivitas Absensi Hari Ini</h3>
        <${AttendanceTable} records=${todayRecs.slice(0, 12)} canDelete=${false} />
      </div>
    </div>
  `;
}

export function WalasView({ settings, students, teachers, records, selectedClass, onSelectClass, onQuickMark, onShowQr, onShowExamCard, onNotify }) {
  const today = todayKey();
  const classes = useMemo(
    () => Array.from(new Set([...DISTINCT_CLASSES, ...students.map((s) => s.className)])).sort(),
    [students]
  );
  const activeClass = classes.includes(selectedClass) ? selectedClass : classes[0];
  const classStudents = useMemo(() => students.filter((s) => s.className === activeClass), [students, activeClass]);
  const todayClassRecs = useMemo(() => records.filter((r) => r.className === activeClass && r.dateKey === today), [records, activeClass, today]);
  const byStudent = useMemo(() => Object.fromEntries(todayClassRecs.map((r) => [r.studentId, r])), [todayClassRecs]);
  const walas = useMemo(
    () => teachers.find((t) => t.role === "WALAS" && (t.homeroomClass || "").toLowerCase() === (activeClass || "").toLowerCase()),
    [teachers, activeClass]
  );

  const hadir = todayClassRecs.filter((r) => r.status === "HADIR").length;
  const terlambat = todayClassRecs.filter((r) => r.status === "TERLAMBAT").length;
  const pct = classStudents.length ? ((hadir + terlambat) / classStudents.length) * 100 : 0;

  const exportClass = (type) => {
    const monthRecs = filterRecordsByRange(records.filter((r) => r.className === activeClass), "MONTH");
    const { rows, classSummaries } = buildReportData(classStudents, monthRecs);
    if (type === "csv") {
      downloadText(`rekap_${activeClass.replace(/\s+/g, "_")}.csv`, exportReportCsv("Bulan Ini", rows));
      onNotify(`CSV kelas ${activeClass} diunduh.`);
    } else {
      downloadText(`laporan_${activeClass.replace(/\s+/g, "_")}.html`, exportReportHtml(settings, `Bulan Ini — ${activeClass}`, classSummaries, rows), "text/html;charset=utf-8");
      onNotify(`Laporan HTML kelas ${activeClass} diunduh.`);
    }
  };

  return html`
    <div>
      <div className="page-header">
        <div>
          <h2>Panel Wali Kelas</h2>
          <p>${walas ? `Wali Kelas: ${walas.name}` : "Pilih kelas binaan untuk absen cepat & rekap"}</p>
        </div>
        <div className="btn-row">
          <button className="btn sm soft" onClick=${() => exportClass("csv")}>CSV Kelas</button>
          <button className="btn sm outline" onClick=${() => exportClass("html")}>HTML Kelas</button>
        </div>
      </div>

      <div className="chip-row">
        ${classes.map((cls) => html`
          <button key=${cls} className=${`chip ${cls === activeClass ? "active" : ""}`} onClick=${() => onSelectClass(cls)}>${cls}</button>
        `)}
      </div>

      <div className="hero">
        <div>
          <span className="hero-badge">KELAS BINAAN</span>
          <h1>${activeClass}</h1>
          <p>${classStudents.length} siswa • Hadir: ${hadir} • Terlambat: ${terlambat}</p>
        </div>
        <${AttendanceRing} percent=${pct} label="Hadir" />
      </div>

      <div className="card">
        <h3>Presensi Cepat Hari Ini (${today})</h3>
        ${!classStudents.length && html`<p className="muted">Belum ada siswa di kelas ini.</p>`}
        ${classStudents.map((s) => {
          const rec = byStudent[s.id];
          return html`
            <div key=${s.id} style=${{ display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: 8, padding: "10px 0", borderBottom: "1px solid var(--border)" }}>
              <div style=${{ display: "flex", alignItems: "center", gap: 10, minWidth: 200 }}>
                <div className="avatar">${initials(s.name)}</div>
                <div>
                  <strong style=${{ display: "block", fontSize: 14 }}>${s.name}</strong>
                  <span className="mono muted">NIPD ${s.nis}</span>
                </div>
              </div>
              <div className="btn-row">
                ${rec && html`<${StatusBadge} status=${rec.status} />`}
                <button className="btn sm soft" onClick=${() => onShowQr(s)}>QR</button>
                ${onShowExamCard && html`<button className="btn sm outline" onClick=${() => onShowExamCard(s, "Semua")}>Kartu Ujian</button>`}
                <button className="btn sm success" onClick=${() => onQuickMark(s, "HADIR")}>H</button>
                <button className="btn sm outline" onClick=${() => onQuickMark(s, "TERLAMBAT")}>T</button>
                <button className="btn sm outline" onClick=${() => onQuickMark(s, "IZIN")}>I</button>
                <button className="btn sm outline" onClick=${() => onQuickMark(s, "SAKIT")}>S</button>
                <button className="btn sm danger" onClick=${() => onQuickMark(s, "ALPA")}>A</button>
              </div>
            </div>
          `;
        })}
      </div>
    </div>
  `;
}

export function ReportsView({ settings, students, records, onNotify }) {
  const [range, setRange] = useState("MONTH");
  const [clsFilter, setClsFilter] = useState("Semua");

  const classes = useMemo(() => ["Semua", ...Array.from(new Set(students.map((s) => s.className))).sort()], [students]);
  const scopedStudents = useMemo(() => (clsFilter === "Semua" ? students : students.filter((s) => s.className === clsFilter)), [students, clsFilter]);
  const filteredRecs = useMemo(
    () => filterRecordsByRange(clsFilter === "Semua" ? records : records.filter((r) => r.className === clsFilter), range),
    [records, range, clsFilter]
  );
  const { rows, classSummaries } = useMemo(() => buildReportData(scopedStudents, filteredRecs), [scopedStudents, filteredRecs]);
  const rangeLabel = { TODAY: "Hari Ini", WEEK: "7 Hari Terakhir", MONTH: "Bulan Ini", ALL: "Semua Periode" }[range];

  const totalH = rows.reduce((a, r) => a + r.hadir, 0);
  const totalT = rows.reduce((a, r) => a + r.terlambat, 0);
  const totalIS = rows.reduce((a, r) => a + r.izin + r.sakit, 0);
  const totalA = rows.reduce((a, r) => a + r.alpa, 0);
  const totalAll = totalH + totalT + totalIS + totalA;
  const overallPct = totalAll ? ((totalH + totalT) / totalAll) * 100 : 0;

  return html`
    <div>
      <div className="page-header">
        <div>
          <h2>Laporan & Persentase</h2>
          <p>Rekap kehadiran real-time per kelas dan per siswa.</p>
        </div>
        <div className="btn-row no-print">
          <button className="btn sm soft" onClick=${() => { downloadText("laporan_absensi_hadirku.csv", exportReportCsv(rangeLabel, rows)); onNotify("CSV laporan diunduh."); }}>Ekspor CSV</button>
          <button className="btn sm outline" onClick=${() => { downloadText("laporan_hadirku.html", exportReportHtml(settings, rangeLabel, classSummaries, rows), "text/html;charset=utf-8"); onNotify("Laporan HTML mandiri diunduh."); }}>Web (HTML)</button>
          <button className="btn sm" onClick=${() => window.print()}>Cetak / PDF</button>
        </div>
      </div>

      <${SchoolLetterhead} settings=${settings} />

      <div className="chip-row no-print">
        ${[["TODAY", "Hari Ini"], ["WEEK", "7 Hari"], ["MONTH", "Bulan Ini"], ["ALL", "Semua"]].map(([id, label]) => html`
          <button key=${id} className=${`chip ${range === id ? "active" : ""}`} onClick=${() => setRange(id)}>${label}</button>
        `)}
      </div>
      <div className="chip-row no-print">
        ${classes.map((c) => html`
          <button key=${c} className=${`chip ${clsFilter === c ? "active" : ""}`} onClick=${() => setClsFilter(c)}>${c}</button>
        `)}
      </div>

      <div className="kpi-grid">
        <div className="kpi"><div className="val">${overallPct.toFixed(1)}%</div><div className="lbl">Kehadiran</div><div className="sub">${rangeLabel}</div></div>
        <div className="kpi green"><div className="val">${totalH}</div><div className="lbl">Hadir</div></div>
        <div className="kpi amber"><div className="val">${totalT}</div><div className="lbl">Terlambat</div></div>
        <div className="kpi"><div className="val">${totalIS}</div><div className="lbl">Izin / Sakit</div></div>
        <div className="kpi red"><div className="val">${totalA}</div><div className="lbl">Alpa</div></div>
      </div>

      <div className="two-col" style=${{ marginBottom: 14 }}>
        ${classSummaries.map((c) => html`
          <div key=${c.className} className="card" style=${{ margin: 0 }}>
            <div style=${{ display: "flex", justifyContent: "space-between" }}>
              <strong>${c.className}</strong>
              <strong style=${{ color: "var(--primary)" }}>${c.pct.toFixed(1)}%</strong>
            </div>
            <div className="bar"><div style=${{ width: `${Math.min(100, c.pct)}%` }}></div></div>
            <span className="muted" style=${{ fontSize: 12 }}>${c.studentCount} siswa • H:${c.hadir} T:${c.terlambat} I:${c.izin} S:${c.sakit} A:${c.alpa}</span>
          </div>
        `)}
      </div>

      <div className="table-wrap">
        <table>
          <thead><tr><th>NIPD</th><th>NISN</th><th>Nama Siswa</th><th>Kelas</th><th>H</th><th>T</th><th>I</th><th>S</th><th>A</th><th>%</th></tr></thead>
          <tbody>
            ${rows.map((r) => html`
              <tr key=${r.student.id}>
                <td className="mono">${r.student.nis}</td>
                <td className="mono">${r.student.nisn || "-"}</td>
                <td><strong>${r.student.name}</strong></td>
                <td>${r.student.className}</td>
                <td>${r.hadir}</td><td>${r.terlambat}</td><td>${r.izin}</td><td>${r.sakit}</td><td>${r.alpa}</td>
                <td><strong style=${{ color: "var(--primary)" }}>${r.pct.toFixed(1)}%</strong></td>
              </tr>
            `)}
          </tbody>
        </table>
      </div>
    </div>
  `;
}

export function HistoryView({ records, currentUid, isAdmin, onDeleteRecord }) {
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState("Semua");

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return records.filter((r) => {
      const okS = statusFilter === "Semua" || r.status === statusFilter;
      const okQ = !q || (r.studentName || "").toLowerCase().includes(q) || (r.studentNis || "").toLowerCase().includes(q) || (r.className || "").toLowerCase().includes(q);
      return okS && okQ;
    });
  }, [records, search, statusFilter]);

  return html`
    <div>
      <div className="page-header">
        <div>
          <h2>Riwayat Absensi</h2>
          <p>${filtered.length} catatan tersinkron real-time dengan audit petugas.</p>
        </div>
      </div>
      <div className="card">
        <div className="field">
          <input value=${search} onInput=${(e) => setSearch(e.target.value)} placeholder="Cari nama, NIPD, atau kelas..." />
        </div>
        <div className="chip-row">
          ${["Semua", "HADIR", "TERLAMBAT", "IZIN", "SAKIT", "ALPA"].map((st) => html`
            <button key=${st} className=${`chip ${statusFilter === st ? "active" : ""}`} onClick=${() => setStatusFilter(st)}>${st}</button>
          `)}
        </div>
        <${AttendanceTable}
          records=${filtered}
          canDelete=${true}
          currentUid=${currentUid}
          isAdmin=${isAdmin}
          onDelete=${onDeleteRecord}
        />
      </div>
    </div>
  `;
}
