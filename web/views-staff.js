import React, { useMemo, useState } from "https://esm.sh/react@18.3.1";
import { AttendanceRing, SchoolLetterhead, SchoolLogo, StatusBadge, VerificationPills, html } from "./components.js";
import { buildReportData } from "./views-checkin.js";
import { TITLE_LABELS } from "./firebase-service.js";
import { DISTINCT_CLASSES } from "./initial-students.js";
import {
  buildRangeLabel,
  downloadText,
  exportReportCsv,
  exportReportHtml,
  filterRecordsByRange,
  filterRecordsByStatus,
  formatDistance,
  initials,
  parseDepartments,
  safeLogoSrc,
  todayKey
} from "./qr-csv.js";

export function AttendanceTable({ records, canDelete, currentUid, isAdmin, isWalas, assignedClass, onEdit, onDelete }) {
  if (!records.length) return html`<p className="muted">Belum ada catatan absensi.</p>`;
  const canModify = (r) =>
    Boolean(isAdmin) ||
    (Boolean(isWalas) && Boolean(assignedClass) && r.className === assignedClass) ||
    (Boolean(currentUid) && r.recordedByUid === currentUid);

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
          ${records.map((r) => {
            const allowed = canModify(r);
            return html`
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
                    ${allowed
                      ? html`<div className="btn-row" style=${{ flexWrap: "nowrap" }}>
                          ${onEdit && html`<button className="btn sm outline" onClick=${() => onEdit(r)}>Ubah</button>`}
                          <button className="btn sm danger" onClick=${() => onDelete(r)}>Hapus</button>
                        </div>`
                      : "-"}
                  </td>
                `}
              </tr>
            `;
          })}
        </tbody>
      </table>
    </div>
  `;
}

export function HomeView({ ws, settings, students, records, locationState, onNavigate, onOpenJoin, onOpenKiosk, onOpenBulk }) {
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
      <div className="hero-card">
        <div className="hero-photo-wrap">
          <img
            src=${safeLogoSrc(settings.homeBannerUrl) || "./img-smk-students.jpg"}
            alt=${`Siswa SMK ${settings.schoolName || ""}`}
            className="hero-photo"
          />
          <div className="hero-photo-scrim"></div>
          <span className="hero-photo-tag">${/smk/i.test(settings.schoolName || "") ? settings.schoolName : `SMK • ${settings.schoolName || "HadirKu"}`}</span>
        </div>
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
          ${onOpenBulk && students.length > 0 && html`<button className="btn soft" onClick=${onOpenBulk}>Absen Manual Sekaligus</button>`}
          ${onOpenKiosk && html`<button className="btn soft" onClick=${onOpenKiosk}>Mode Kios (Absen Cepat)</button>`}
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

export function WalasView({ settings, students, teachers, records, selectedClass, onSelectClass, onQuickMark, onBulkMark, onShowQr, onShowExamCard, onNotify, busy }) {
  const today = todayKey();
  const [exportRange, setExportRange] = useState("MONTH");
  const [customStart, setCustomStart] = useState(today.slice(0, 7) + "-01");
  const [customEnd, setCustomEnd] = useState(today);
  const [statusFilter, setStatusFilter] = useState("Semua");
  const [showBulkModal, setShowBulkModal] = useState(false);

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
    const ranged = filterRecordsByRange(
      records.filter((r) => r.className === activeClass),
      exportRange,
      customStart,
      customEnd
    );
    const filtered = filterRecordsByStatus(ranged, statusFilter);
    const { rows, classSummaries } = buildReportData(classStudents, filtered);
    const rLabel = buildRangeLabel(exportRange, customStart, customEnd);
    const fSum = [
      `Kelas: ${activeClass}`,
      statusFilter !== "Semua" ? `Status: ${statusFilter}` : ""
    ].filter(Boolean).join(" • ");
    if (type === "csv") {
      downloadText(`rekap_${activeClass.replace(/\s+/g, "_")}.csv`, exportReportCsv(rLabel, rows, fSum));
      onNotify(`CSV kelas ${activeClass} (${rLabel}) diunduh.`);
    } else {
      downloadText(`laporan_${activeClass.replace(/\s+/g, "_")}.html`, exportReportHtml(settings, rLabel, classSummaries, rows, fSum), "text/html;charset=utf-8");
      onNotify(`Laporan HTML kelas ${activeClass} (${rLabel}) diunduh.`);
    }
  };

  return html`
    <div>
      <div className="page-header">
        <div>
          <h2>Panel Wali Kelas</h2>
          <p>${walas ? `Wali Kelas: ${walas.name}` : "Pilih kelas binaan untuk absen cepat & rekap"}</p>
        </div>
        <div className="btn-row no-print">
          ${onBulkMark && classStudents.length > 0 && html`
            <button className="btn sm" onClick=${() => setShowBulkModal(true)}>Absen Massal Kelas</button>
          `}
          <button className="btn sm soft" onClick=${() => exportClass("csv")}>CSV Kelas</button>
          <button className="btn sm outline" onClick=${() => exportClass("html")}>HTML Kelas</button>
        </div>
      </div>

      <div className="card no-print" style=${{ padding: "12px 14px" }}>
        <div className="filter-panel-title">Filter & Rentang Cetak Kelas</div>
        <div className="chip-row" style=${{ marginBottom: 8 }}>
          ${[["TODAY", "Hari Ini"], ["WEEK", "7 Hari"], ["MONTH", "Bulan Ini"], ["ALL", "Semua"], ["CUSTOM", "Rentang"]].map(([id, label]) => html`
            <button key=${id} className=${`chip ${exportRange === id ? "active" : ""}`} onClick=${() => setExportRange(id)}>${label}</button>
          `)}
        </div>
        <div className="filter-grid">
          ${exportRange === "CUSTOM" && html`
            <div className="field" style=${{ marginBottom: 0 }}>
              <label>Dari Tanggal</label>
              <input type="date" value=${customStart} onInput=${(e) => setCustomStart(e.target.value)} />
            </div>
            <div className="field" style=${{ marginBottom: 0 }}>
              <label>Sampai Tanggal</label>
              <input type="date" value=${customEnd} onInput=${(e) => setCustomEnd(e.target.value)} />
            </div>
          `}
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Filter Status</label>
            <select value=${statusFilter} onChange=${(e) => setStatusFilter(e.target.value)}>
              ${["Semua", "HADIR", "TERLAMBAT", "IZIN", "SAKIT", "ALPA"].map((st) => html`<option key=${st} value=${st}>${st === "Semua" ? "Semua Status" : st}</option>`)}
            </select>
          </div>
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

      ${showBulkModal && onBulkMark && html`
        <${BulkAttendanceModal}
          students=${classStudents}
          records=${records}
          isAdmin=${false}
          assignedClass=${activeClass}
          defaultClass=${activeClass}
          busy=${busy}
          onClose=${() => setShowBulkModal(false)}
          onSubmit=${(targets, opts) => onBulkMark(targets, opts, () => setShowBulkModal(false))}
        />
      `}
    </div>
  `;
}

export function ReportsView({ settings, students, records, onNotify }) {
  const today = todayKey();
  const [range, setRange] = useState("MONTH");
  const [customStart, setCustomStart] = useState(today.slice(0, 7) + "-01");
  const [customEnd, setCustomEnd] = useState(today);
  const [clsFilter, setClsFilter] = useState("Semua");
  const [statusFilter, setStatusFilter] = useState("Semua");
  const [search, setSearch] = useState("");
  const [sortBy, setSortBy] = useState("TOTAL_DESC");

  const classes = useMemo(() => ["Semua", ...Array.from(new Set(students.map((s) => s.className))).sort()], [students]);
  const scopedStudents = useMemo(() => {
    const q = search.trim().toLowerCase();
    return students.filter((s) => {
      const okC = clsFilter === "Semua" || s.className === clsFilter;
      const okQ =
        !q ||
        (s.name || "").toLowerCase().includes(q) ||
        (s.nis || "").toLowerCase().includes(q) ||
        (s.nisn || "").toLowerCase().includes(q);
      return okC && okQ;
    });
  }, [students, clsFilter, search]);

  const filteredRecs = useMemo(() => {
    const byClass = clsFilter === "Semua" ? records : records.filter((r) => r.className === clsFilter);
    const byRange = filterRecordsByRange(byClass, range, customStart, customEnd);
    return filterRecordsByStatus(byRange, statusFilter);
  }, [records, range, customStart, customEnd, clsFilter, statusFilter]);

  const { rows: rawRows, classSummaries } = useMemo(() => buildReportData(scopedStudents, filteredRecs), [scopedStudents, filteredRecs]);
  const rows = useMemo(() => {
    const arr = [...rawRows];
    if (sortBy === "PCT_DESC") arr.sort((a, b) => b.pct - a.pct || a.student.name.localeCompare(b.student.name));
    else if (sortBy === "PCT_ASC") arr.sort((a, b) => a.pct - b.pct || a.student.name.localeCompare(b.student.name));
    else if (sortBy === "ALPA_DESC") arr.sort((a, b) => b.alpa - a.alpa || a.student.name.localeCompare(b.student.name));
    else if (sortBy === "NAME_ASC") arr.sort((a, b) => a.student.name.localeCompare(b.student.name));
    else arr.sort((a, b) => b.total - a.total || a.student.name.localeCompare(b.student.name));
    return arr;
  }, [rawRows, sortBy]);

  const rangeLabel = buildRangeLabel(range, customStart, customEnd);
  const filterSummary = [
    clsFilter !== "Semua" ? `Kelas: ${clsFilter}` : "Semua Kelas",
    statusFilter !== "Semua" ? `Status: ${statusFilter}` : "",
    search.trim() ? `Cari: "${search.trim()}"` : ""
  ].filter(Boolean).join(" • ");

  const hasCustomFilter = clsFilter !== "Semua" || statusFilter !== "Semua" || search.trim() !== "" || range === "CUSTOM";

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
          <p>Rekap kehadiran real-time dengan filter & rentang tanggal cetak.</p>
        </div>
        <div className="btn-row no-print">
          <button className="btn sm soft" onClick=${() => { downloadText("laporan_absensi_hadirku.csv", exportReportCsv(rangeLabel, rows, filterSummary)); onNotify("CSV laporan diunduh."); }}>Ekspor CSV</button>
          <button className="btn sm outline" onClick=${() => { downloadText("laporan_hadirku.html", exportReportHtml(settings, rangeLabel, classSummaries, rows, filterSummary), "text/html;charset=utf-8"); onNotify("Laporan HTML mandiri diunduh."); }}>Web (HTML)</button>
          <button className="btn sm" onClick=${() => window.print()}>Cetak / PDF</button>
        </div>
      </div>

      <${SchoolLetterhead} settings=${settings} />

      <div className="print-only-meta">
        <strong>Laporan Absensi Siswa</strong> • Periode: ${rangeLabel} • ${filterSummary}
      </div>

      <div className="card no-print">
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, marginBottom: 10 }}>
          <div className="filter-panel-title" style=${{ margin: 0 }}>Filter & Rentang Cetak</div>
          ${hasCustomFilter && html`
            <button className="btn sm outline" style=${{ minHeight: 32, padding: "4px 10px", fontSize: 12 }} onClick=${() => {
              setRange("MONTH");
              setClsFilter("Semua");
              setStatusFilter("Semua");
              setSearch("");
              setSortBy("TOTAL_DESC");
            }}>Reset Filter</button>
          `}
        </div>

        <div className="chip-row" style=${{ marginBottom: 10 }}>
          ${[["TODAY", "Hari Ini"], ["WEEK", "7 Hari"], ["MONTH", "Bulan Ini"], ["ALL", "Semua"], ["CUSTOM", "Rentang Tanggal"]].map(([id, label]) => html`
            <button key=${id} className=${`chip ${range === id ? "active" : ""}`} onClick=${() => setRange(id)}>${label}</button>
          `)}
        </div>

        <div className="filter-grid">
          ${range === "CUSTOM" && html`
            <div className="field" style=${{ marginBottom: 0 }}>
              <label>Dari Tanggal</label>
              <input type="date" value=${customStart} onInput=${(e) => setCustomStart(e.target.value)} />
            </div>
            <div className="field" style=${{ marginBottom: 0 }}>
              <label>Sampai Tanggal</label>
              <input type="date" value=${customEnd} onInput=${(e) => setCustomEnd(e.target.value)} />
            </div>
          `}
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Filter Kelas</label>
            <select value=${clsFilter} onChange=${(e) => setClsFilter(e.target.value)}>
              ${classes.map((c) => html`<option key=${c} value=${c}>${c === "Semua" ? "Semua Kelas" : c}</option>`)}
            </select>
          </div>
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Filter Status</label>
            <select value=${statusFilter} onChange=${(e) => setStatusFilter(e.target.value)}>
              ${["Semua", "HADIR", "TERLAMBAT", "IZIN", "SAKIT", "ALPA"].map((st) => html`<option key=${st} value=${st}>${st === "Semua" ? "Semua Status" : st}</option>`)}
            </select>
          </div>
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Urutkan</label>
            <select value=${sortBy} onChange=${(e) => setSortBy(e.target.value)}>
              <option value="TOTAL_DESC">Catatan Terbanyak</option>
              <option value="PCT_DESC">Persentase Tertinggi</option>
              <option value="PCT_ASC">Persentase Terendah</option>
              <option value="ALPA_DESC">Alpa Terbanyak</option>
              <option value="NAME_ASC">Nama A–Z</option>
            </select>
          </div>
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Cari Siswa</label>
            <input value=${search} onInput=${(e) => setSearch(e.target.value)} placeholder="Nama, NIPD, atau NISN..." />
          </div>
        </div>
        <div className="muted" style=${{ fontSize: 12, marginTop: 10 }}>
          Menampilkan <strong>${rows.length}</strong> siswa • Periode: <strong>${rangeLabel}</strong> • ${filterSummary}
        </div>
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

export function HistoryView({
  records,
  students = [],
  currentUid,
  isAdmin,
  isWalas,
  assignedClass,
  busy,
  onEditRecord,
  onDeleteRecord,
  onDeleteAllRecords,
  onBulkRecordAttendance
}) {
  const [search, setSearch] = useState("");
  const [dateFilter, setDateFilter] = useState("Semua");
  const [statusFilter, setStatusFilter] = useState("Semua");
  const [classFilter, setClassFilter] = useState("Semua");
  const [editing, setEditing] = useState(null);
  const [showBulkModal, setShowBulkModal] = useState(false);

  const today = todayKey();
  const yesterday = useMemo(() => {
    const d = new Date();
    d.setDate(d.getDate() - 1);
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
  }, []);

  const classes = useMemo(() => {
    if (!isAdmin && assignedClass) return [assignedClass];
    return ["Semua", ...Array.from(new Set((records || []).map((r) => r.className).filter(Boolean))).sort()];
  }, [records, isAdmin, assignedClass]);

  const canModify = (r) =>
    Boolean(isAdmin) ||
    (Boolean(isWalas) && Boolean(assignedClass) && r.className === assignedClass) ||
    (Boolean(currentUid) && r.recordedByUid === currentUid);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return records.filter((r) => {
      const okD = dateFilter === "Semua" || (dateFilter === "Hari Ini" ? r.dateKey === today : r.dateKey === yesterday);
      const okS = statusFilter === "Semua" || r.status === statusFilter;
      const okC = classFilter === "Semua" || r.className === classFilter;
      const okQ = !q || (r.studentName || "").toLowerCase().includes(q) || (r.studentNis || "").toLowerCase().includes(q) || (r.className || "").toLowerCase().includes(q);
      return okD && okS && okC && okQ;
    });
  }, [records, search, dateFilter, statusFilter, classFilter, today, yesterday]);

  const deletableFiltered = useMemo(
    () => filtered.filter(canModify),
    [filtered, isAdmin, isWalas, assignedClass, currentUid]
  );

  return html`
    <div>
      <div className="page-header">
        <div>
          <h2>Riwayat Absensi</h2>
          <p>${filtered.length} catatan ditampilkan • ${deletableFiltered.length} dapat dihapus (1 per 1 atau semua).</p>
        </div>
        <div className="btn-row no-print">
          ${onBulkRecordAttendance && students.length > 0 && html`
            <button className="btn sm" onClick=${() => setShowBulkModal(true)}>+ Absen Manual / Massal</button>
          `}
          ${onDeleteAllRecords && html`
            <button
              className="btn sm danger"
              disabled=${busy || !deletableFiltered.length}
              onClick=${() => {
                if (confirm(`Hapus semua ${deletableFiltered.length} catatan absensi yang sedang ditampilkan? Tindakan ini tidak dapat dibatalkan.`)) {
                  onDeleteAllRecords(deletableFiltered);
                }
              }}
            >Hapus Semua (${deletableFiltered.length})</button>
          `}
        </div>
      </div>
      <div className="card">
        <div className="filter-grid" style=${{ marginBottom: 10 }}>
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Cari Siswa / Kelas</label>
            <input value=${search} onInput=${(e) => setSearch(e.target.value)} placeholder="Cari nama, NIPD, atau kelas..." />
          </div>
          ${classes.length > 1 && html`
            <div className="field" style=${{ marginBottom: 0 }}>
              <label>Filter Kelas</label>
              <select value=${classFilter} onChange=${(e) => setClassFilter(e.target.value)}>
                ${classes.map((c) => html`<option key=${c} value=${c}>${c === "Semua" ? "Semua Kelas" : c}</option>`)}
              </select>
            </div>
          `}
        </div>
        <div className="chip-row" style=${{ marginBottom: 6 }}>
          ${["Semua", "Hari Ini", "Kemarin"].map((d) => html`
            <button key=${d} className=${`chip ${dateFilter === d ? "active" : ""}`} onClick=${() => setDateFilter(d)}>${d}</button>
          `)}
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
          isWalas=${isWalas}
          assignedClass=${assignedClass}
          onEdit=${onEditRecord ? (r) => setEditing(r) : null}
          onDelete=${onDeleteRecord}
        />
      </div>

      ${editing && onEditRecord && html`
        <${EditAttendanceModal}
          record=${editing}
          busy=${busy}
          onClose=${() => setEditing(null)}
          onSave=${(fields) => onEditRecord(editing, fields, () => setEditing(null))}
        />
      `}

      ${showBulkModal && onBulkRecordAttendance && html`
        <${BulkAttendanceModal}
          students=${students}
          records=${records}
          isAdmin=${isAdmin}
          assignedClass=${assignedClass}
          defaultClass=${classFilter !== "Semua" ? classFilter : assignedClass}
          busy=${busy}
          onClose=${() => setShowBulkModal(false)}
          onSubmit=${(targets, opts) => onBulkRecordAttendance(targets, opts, () => setShowBulkModal(false))}
        />
      `}
    </div>
  `;
}

function EditAttendanceModal({ record, busy, onClose, onSave }) {
  const [dateKey, setDateKey] = useState(record.dateKey || todayKey());
  const [timeText, setTimeText] = useState(record.timeText || "07:00");
  const [status, setStatus] = useState(record.status || "HADIR");
  const [notes, setNotes] = useState(record.notes || "");
  const [err, setErr] = useState("");

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>Ubah Catatan Absensi</h3>
        <div className="card soft-primary" style=${{ padding: "10px 12px", marginBottom: 12 }}>
          <strong>${record.studentName}</strong>
          <div className="muted" style=${{ fontSize: 12 }}>${record.className} • NIPD ${record.studentNis}</div>
        </div>
        <div className="two-col">
          <div className="field">
            <label>Tanggal</label>
            <input type="date" value=${dateKey} onInput=${(e) => { setDateKey(e.target.value); setErr(""); }} />
          </div>
          <div className="field">
            <label>Waktu / Jam</label>
            <input type="time" value=${timeText} onInput=${(e) => { setTimeText(e.target.value); setErr(""); }} />
          </div>
        </div>
        <div className="field">
          <label>Status</label>
          <div className="chip-row" style=${{ marginBottom: 0 }}>
            ${["HADIR", "TERLAMBAT", "IZIN", "SAKIT", "ALPA"].map((st) => html`
              <button key=${st} type="button" className=${`chip ${status === st ? "active" : ""}`} onClick=${() => setStatus(st)}>${st}</button>
            `)}
          </div>
        </div>
        <div className="field">
          <label>Keterangan (opsional)</label>
          <input value=${notes} onInput=${(e) => setNotes(e.target.value)} placeholder="Mis. Surat dokter, koreksi jam masuk..." />
        </div>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button className="btn outline sm" onClick=${onClose}>Batal</button>
          <button className="btn sm" disabled=${busy} onClick=${() => {
            if (!/^\d{4}-\d{2}-\d{2}$/.test(dateKey)) return setErr("Tanggal wajib diisi (YYYY-MM-DD).");
            if (!/^\d{2}:\d{2}$/.test(timeText)) return setErr("Jam wajib diisi (HH:MM).");
            onSave({ dateKey, timeText, status, notes });
          }}>Simpan Perubahan</button>
        </div>
      </div>
    </div>
  `;
}

export function BulkAttendanceModal({ students, records = [], isAdmin, assignedClass, defaultClass, busy, onClose, onSubmit }) {
  const scopedStudents = useMemo(
    () => (!isAdmin && assignedClass ? (students || []).filter((s) => s.className === assignedClass) : (students || [])),
    [students, isAdmin, assignedClass]
  );
  const availableClasses = useMemo(
    () => (!isAdmin && assignedClass ? [assignedClass] : Array.from(new Set(scopedStudents.map((s) => s.className).filter(Boolean))).sort()),
    [scopedStudents, isAdmin, assignedClass]
  );
  const nowHm = () => {
    const d = new Date();
    return `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
  };

  const [scope, setScope] = useState(defaultClass ? "CLASS" : isAdmin ? "ALL" : "CLASS"); // ALL | CLASS | PICK
  const [selectedClass, setSelectedClass] = useState(
    !isAdmin && assignedClass
      ? assignedClass
      : defaultClass && availableClasses.includes(defaultClass)
      ? defaultClass
      : availableClasses[0] || ""
  );
  const [dateKey, setDateKey] = useState(todayKey());
  const [timeText, setTimeText] = useState(nowHm());
  const [status, setStatus] = useState("HADIR");
  const [notes, setNotes] = useState("");
  const [search, setSearch] = useState("");
  const [pickedIds, setPickedIds] = useState([]);
  const [onlyUnchecked, setOnlyUnchecked] = useState(true);

  const recordedByStudent = useMemo(() => {
    const map = new Map();
    (records || []).forEach((r) => {
      if (r.dateKey === dateKey && r.studentId) map.set(r.studentId, r);
    });
    return map;
  }, [records, dateKey]);

  const pickerList = useMemo(() => {
    const q = search.trim().toLowerCase();
    return scopedStudents.filter((s) => {
      const okQ = !q || (s.name || "").toLowerCase().includes(q) || (s.nis || "").toLowerCase().includes(q) || (s.className || "").toLowerCase().includes(q);
      const okUnchecked = !onlyUnchecked || !recordedByStudent.has(s.id);
      return okQ && okUnchecked;
    });
  }, [scopedStudents, search, onlyUnchecked, recordedByStudent]);

  const scopeBaseTargets = useMemo(() => {
    if (scope === "ALL" && isAdmin) return scopedStudents;
    if (scope === "CLASS") return scopedStudents.filter((s) => s.className === selectedClass);
    const idSet = new Set(pickedIds);
    return scopedStudents.filter((s) => idSet.has(s.id));
  }, [scope, isAdmin, scopedStudents, selectedClass, pickedIds]);

  const uncheckedInScope = useMemo(
    () => scopeBaseTargets.filter((s) => !recordedByStudent.has(s.id)),
    [scopeBaseTargets, recordedByStudent]
  );

  const targets = onlyUnchecked ? uncheckedInScope : scopeBaseTargets;

  const togglePick = (id) => {
    setPickedIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" style=${{ maxWidth: 640 }} onClick=${(e) => e.stopPropagation()}>
        <h3>Absen Manual Sekaligus</h3>
        <p className="muted" style=${{ fontSize: 12, marginTop: -6 }}>
          ${isAdmin
            ? "Admin dapat mengabsen siswa yang belum absen di semua kelas, per kelas, atau memilih siswa tertentu."
            : `Terkunci untuk kelas ${assignedClass || selectedClass} (hanya siswa di kelas Anda).`}
        </p>

        <div className="chip-row" style=${{ marginBottom: 6 }}>
          <button
            type="button"
            className=${`chip ${onlyUnchecked ? "active" : ""}`}
            onClick=${() => setOnlyUnchecked(true)}
          >
            Hanya Belum Absen (${scopedStudents.filter((s) => !recordedByStudent.has(s.id)).length})
          </button>
          ${isAdmin && html`
            <button
              type="button"
              className=${`chip ${!onlyUnchecked ? "active" : ""}`}
              onClick=${() => setOnlyUnchecked(false)}
            >
              Semua Termasuk Sudah Absen
            </button>
          `}
        </div>

        <div className="chip-row">
          ${isAdmin && html`<button type="button" className=${`chip ${scope === "ALL" ? "active" : ""}`} onClick=${() => setScope("ALL")}>Semua Kelas (${scopedStudents.length})</button>`}
          <button type="button" className=${`chip ${scope === "CLASS" ? "active" : ""}`} onClick=${() => setScope("CLASS")}>${isAdmin ? "Per Kelas" : `Sekelas (${assignedClass || selectedClass})`}</button>
          <button type="button" className=${`chip ${scope === "PICK" ? "active" : ""}`} onClick=${() => setScope("PICK")}>${isAdmin ? "Pilih Siswa" : "Pilih Per Orang"}</button>
        </div>

        ${scope === "CLASS" && availableClasses.length > 0 && html`
          <div className="field">
            <label>Pilih Kelas</label>
            <select value=${selectedClass} disabled=${!isAdmin && Boolean(assignedClass)} onChange=${(e) => setSelectedClass(e.target.value)}>
              ${availableClasses.map((c) => html`<option key=${c} value=${c}>${c}</option>`)}
            </select>
          </div>
        `}

        ${scope === "PICK" && html`
          <div>
            <div className="field" style=${{ marginBottom: 8 }}>
              <input value=${search} onInput=${(e) => setSearch(e.target.value)} placeholder="Cari nama, NIPD, atau kelas..." />
            </div>
            <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", fontSize: 12, marginBottom: 6, flexWrap: "wrap", gap: 6 }}>
              <span className="muted">Dipilih: <strong>${pickedIds.length}</strong> siswa</span>
              <div className="btn-row">
                <button type="button" className="btn sm outline" onClick=${() => setPickedIds(pickerList.filter((s) => !recordedByStudent.has(s.id)).map((s) => s.id))}>Pilih Belum Absen</button>
                ${pickedIds.length > 0 && html`<button type="button" className="btn sm soft" onClick=${() => setPickedIds([])}>Bersihkan</button>`}
              </div>
            </div>
            <div style=${{ maxHeight: 190, overflowY: "auto", border: "1px solid var(--border)", borderRadius: 10, padding: 6 }}>
              ${pickerList.map((s) => {
                const checked = pickedIds.includes(s.id);
                const exRec = recordedByStudent.get(s.id);
                return html`
                  <label key=${s.id} style=${{ display: "flex", alignItems: "center", gap: 8, padding: "6px 8px", borderRadius: 8, cursor: "pointer", background: checked ? "var(--primary-soft)" : "transparent" }}>
                    <input type="checkbox" checked=${checked} onChange=${() => togglePick(s.id)} style=${{ width: 16, height: 16 }} />
                    <span style=${{ flex: 1 }}>
                      <strong style=${{ fontSize: 13 }}>${s.name}</strong>
                      <span className="muted mono" style=${{ fontSize: 11, marginLeft: 6 }}>${s.className} • ${s.nis}</span>
                    </span>
                    ${exRec
                      ? html`<span className=${`badge ${exRec.status}`} style=${{ fontSize: 10 }}>${exRec.status}</span>`
                      : html`<span className="pill" style=${{ fontSize: 10 }}>Belum</span>`}
                  </label>
                `;
              })}
              ${!pickerList.length && html`<div className="muted" style=${{ padding: 8, fontSize: 12 }}>${onlyUnchecked ? "Semua siswa di daftar ini sudah absen." : "Tidak ada siswa cocok."}</div>`}
            </div>
          </div>
        `}

        <div className="two-col" style=${{ marginTop: 10 }}>
          <div className="field"><label>Tanggal</label><input type="date" value=${dateKey} onInput=${(e) => setDateKey(e.target.value)} /></div>
          <div className="field"><label>Waktu / Jam</label><input type="time" value=${timeText} onInput=${(e) => setTimeText(e.target.value)} /></div>
        </div>
        <div className="field">
          <label>Status</label>
          <div className="chip-row" style=${{ marginBottom: 0 }}>
            ${["HADIR", "TERLAMBAT", "IZIN", "SAKIT", "ALPA"].map((st) => html`
              <button key=${st} type="button" className=${`chip ${status === st ? "active" : ""}`} onClick=${() => setStatus(st)}>${st}</button>
            `)}
          </div>
        </div>
        <div className="field">
          <label>Keterangan (opsional)</label>
          <input value=${notes} onInput=${(e) => setNotes(e.target.value)} placeholder="Mis. Upacara / Absen massal pagi" />
        </div>
        <p className="muted" style=${{ fontSize: 11, marginTop: -4 }}>
          ${onlyUnchecked
            ? `${scopeBaseTargets.length - uncheckedInScope.length} siswa yang sudah absen pada ${dateKey} dilewati otomatis agar tidak ganda.`
            : `Siswa yang sudah memiliki catatan di tanggal ${dateKey} akan diperbarui otomatis agar tidak ganda.`}
        </p>
        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button className="btn outline sm" onClick=${onClose}>Batal</button>
          <button
            className="btn sm"
            disabled=${busy || !targets.length}
            onClick=${() => onSubmit(targets, { dateKey, timeText, status, notes, onlyUnchecked })}
          >Simpan Absen (${targets.length} Siswa)</button>
        </div>
      </div>
    </div>
  `;
}
