import React, { useMemo, useState } from "https://esm.sh/react@18.3.1";
import { QrCanvas, SchoolLetterhead, html } from "./components.js";
import {
  deriveStudentExamNumber,
  deriveStudentExamRoom,
  exportExamCardsHtml,
  formatExamDateId,
  getSchedulesForStudent
} from "./exam-card.js";
import { downloadText, effectiveQr, todayKey } from "./qr-csv.js";

export function SubjectsManager({ subjects, teachers, classes, busy, onSaveSubject, onDeleteSubject }) {
  const [search, setSearch] = useState("");
  const [modal, setModal] = useState(null);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return (subjects || []).filter(
      (m) =>
        !q ||
        (m.name || "").toLowerCase().includes(q) ||
        (m.code || "").toLowerCase().includes(q) ||
        (m.teacherName || "").toLowerCase().includes(q) ||
        (m.className || "").toLowerCase().includes(q)
    );
  }, [subjects, search]);

  return html`
    <div className="card">
      <div className="btn-row" style=${{ marginBottom: 12 }}>
        <button className="btn sm" onClick=${() => setModal({ existing: null })}>+ Tambah Mata Pelajaran</button>
        <input
          style=${{ flex: 1, minWidth: 180, border: "1px solid var(--border)", borderRadius: 10, padding: "8px 12px" }}
          value=${search}
          onInput=${(e) => setSearch(e.target.value)}
          placeholder="Cari kode, nama mapel, kelas, atau guru..."
        />
      </div>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Kode</th><th>Mata Pelajaran</th><th>Kelas / Jurusan</th><th>Guru Pengampu</th><th>KKM</th><th>Aksi</th></tr></thead>
          <tbody>
            ${filtered.map((m) => html`
              <tr key=${m.id}>
                <td className="mono"><strong>${m.code}</strong></td>
                <td>
                  <strong>${m.name}</strong>
                  ${m.notes && html`<div className="muted" style=${{ fontSize: 11 }}>${m.notes}</div>`}
                </td>
                <td>${m.className || "Semua Kelas"}</td>
                <td>${m.teacherName || "-"}</td>
                <td className="mono">${m.kkm ?? 75}</td>
                <td>
                  <div className="btn-row">
                    <button className="btn sm outline" onClick=${() => setModal({ existing: m })}>Ubah</button>
                    <button className="btn sm danger" onClick=${() => onDeleteSubject(m)}>Hapus</button>
                  </div>
                </td>
              </tr>
            `)}
            ${!filtered.length && html`<tr><td colSpan="6" className="muted">Belum ada data mata pelajaran.</td></tr>`}
          </tbody>
        </table>
      </div>

      ${modal && html`
        <${SubjectFormModal}
          existing=${modal.existing}
          teachers=${teachers}
          classes=${classes}
          busy=${busy}
          onClose=${() => setModal(null)}
          onSave=${(data) => onSaveSubject(modal.existing, data, () => setModal(null))}
        />
      `}
    </div>
  `;
}

function SubjectFormModal({ existing, teachers, classes, busy, onClose, onSave }) {
  const [code, setCode] = useState(existing?.code || "");
  const [name, setName] = useState(existing?.name || "");
  const [className, setClassName] = useState(existing?.className || "");
  const [teacherName, setTeacherName] = useState(existing?.teacherName || "");
  const [kkm, setKkm] = useState(String(existing?.kkm ?? 75));
  const [notes, setNotes] = useState(existing?.notes || "");
  const [err, setErr] = useState("");

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>${existing ? "Ubah Mata Pelajaran" : "Tambah Mata Pelajaran"}</h3>
        <div className="two-col">
          <div className="field"><label>Kode Mapel</label><input value=${code} onInput=${(e) => setCode(e.target.value.toUpperCase())} placeholder="Mis. FAR-101" /></div>
          <div className="field"><label>KKM (0–100)</label><input type="number" min="0" max="100" value=${kkm} onInput=${(e) => setKkm(e.target.value)} /></div>
        </div>
        <div className="field"><label>Nama Mata Pelajaran</label><input value=${name} onInput=${(e) => setName(e.target.value)} placeholder="Mis. Farmakologi Dasar" /></div>
        <div className="field">
          <label>Kelas / Jurusan (kosong = Semua Kelas)</label>
          <input list="subj-classes" value=${className} onInput=${(e) => setClassName(e.target.value)} placeholder="Semua Kelas" />
          <datalist id="subj-classes">
            ${classes.map((c) => html`<option key=${c} value=${c} />`)}
          </datalist>
        </div>
        <div className="field">
          <label>Guru Pengampu</label>
          <input list="subj-teachers" value=${teacherName} onInput=${(e) => setTeacherName(e.target.value)} placeholder="Nama guru pengampu" />
          <datalist id="subj-teachers">
            ${teachers.map((t) => html`<option key=${t.id} value=${t.name} />`)}
          </datalist>
        </div>
        <div className="field"><label>Catatan (opsional)</label><input value=${notes} onInput=${(e) => setNotes(e.target.value)} /></div>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button className="btn outline sm" onClick=${onClose}>Batal</button>
          <button className="btn sm" disabled=${busy} onClick=${() => {
            if (!code.trim() || name.trim().length < 2) return setErr("Kode dan nama mata pelajaran wajib diisi.");
            onSave({ code, name, className, teacherName, kkm, notes });
          }}>Simpan</button>
        </div>
      </div>
    </div>
  `;
}

export function ExamSchedulesManager({
  settings,
  students,
  teachers,
  subjects,
  examSchedules,
  classes,
  busy,
  onSaveExamSchedule,
  onDeleteExamSchedule,
  onShowExamCard,
  onSaveSettings,
  onBulkAssignExamRoom,
  onNotify
}) {
  const [titleFilter, setTitleFilter] = useState("Semua");
  const [clsFilter, setClsFilter] = useState("Semua");
  const [roomFilter, setRoomFilter] = useState("Semua");
  const [printScope, setPrintScope] = useState("Semua Kelas"); // "Satuan" | "Per Kelas" | "Semua Kelas"
  const [singleStudentId, setSingleStudentId] = useState("");
  const [cardsPerPage, setCardsPerPage] = useState(1);
  const [showExamConfig, setShowExamConfig] = useState(false);
  const [cfgExamTitle, setCfgExamTitle] = useState(settings?.defaultExamTitle || "PAS Ganjil");
  const [cfgAcademicYear, setCfgAcademicYear] = useState(settings?.academicYear || "2026/2027");
  const [cfgDefaultRoom, setCfgDefaultRoom] = useState(settings?.defaultExamRoom || "");
  const [dateFrom, setDateFrom] = useState("");
  const [dateTo, setDateTo] = useState("");
  const [studentQuery, setStudentQuery] = useState("");
  const [modal, setModal] = useState(null);

  const examTitles = useMemo(
    () => ["Semua", ...Array.from(new Set((examSchedules || []).map((e) => e.examTitle).filter(Boolean))).sort()],
    [examSchedules]
  );
  const rooms = useMemo(
    () => [
      "Semua",
      ...Array.from(
        new Set([
          ...(examSchedules || []).map((e) => e.room),
          ...(students || []).map((s) => s.examRoom),
          cfgDefaultRoom.trim()
        ].filter(Boolean))
      ).sort()
    ],
    [examSchedules, students, cfgDefaultRoom]
  );
  const filtered = useMemo(() => {
    return (examSchedules || []).filter((e) => {
      const okT = titleFilter === "Semua" || e.examTitle === titleFilter;
      const okC = clsFilter === "Semua" || e.className === clsFilter || e.className === "Semua Kelas";
      const okR = roomFilter === "Semua" || e.room === roomFilter;
      const okD = (!dateFrom || (e.dateKey || "") >= dateFrom) && (!dateTo || (e.dateKey || "") <= dateTo);
      return okT && okC && okR && okD;
    });
  }, [examSchedules, titleFilter, clsFilter, roomFilter, dateFrom, dateTo]);

  const studentsBase = useMemo(() => {
    const q = studentQuery.trim().toLowerCase();
    return (students || []).filter((s) => {
      const okC = printScope === "Semua Kelas" ? true : (clsFilter === "Semua" || s.className === clsFilter);
      const okR =
        roomFilter === "Semua" ||
        (s.examRoom || "").trim().toLowerCase() === roomFilter.toLowerCase() ||
        (!s.examRoom && filtered.some((sc) => sc.className === "Semua Kelas" || sc.className === s.className));
      const okQ =
        !q ||
        (s.name || "").toLowerCase().includes(q) ||
        (s.nis || "").toLowerCase().includes(q) ||
        (s.examNumber || "").toLowerCase().includes(q);
      return okC && okR && okQ;
    });
  }, [students, printScope, clsFilter, roomFilter, studentQuery, filtered]);

  const studentsInFilter = useMemo(() => {
    if (printScope === "Satuan") {
      const picked = studentsBase.find((s) => s.id === singleStudentId) || studentsBase[0];
      return picked ? [picked] : [];
    }
    return studentsBase;
  }, [printScope, studentsBase, singleStudentId]);

  const totalSheets = studentsInFilter.length ? Math.ceil(studentsInFilter.length / cardsPerPage) : 0;
  const hasFilter = titleFilter !== "Semua" || clsFilter !== "Semua" || roomFilter !== "Semua" || Boolean(dateFrom) || Boolean(dateTo) || Boolean(studentQuery.trim());

  const exportBatch = () => {
    if (!studentsInFilter.length) return onNotify("Tidak ada siswa untuk dicetak.");
    const htmlStr = exportExamCardsHtml(studentsInFilter, examSchedules, settings, titleFilter, {
      dateFrom,
      dateTo,
      roomFilter,
      academicYear: cfgAcademicYear,
      defaultRoom: cfgDefaultRoom,
      cardsPerPage,
      examTitleOverride: titleFilter === "Semua" ? cfgExamTitle : ""
    });
    const label =
      printScope === "Satuan"
        ? (studentsInFilter[0].nis || "satuan").replace(/[^A-Za-z0-9_-]/g, "_")
        : printScope === "Semua Kelas" || clsFilter === "Semua"
        ? "semua_kelas"
        : clsFilter.replace(/\s+/g, "_");
    downloadText(`kartu_ujian_${label}_${cardsPerPage}perhal.html`, htmlStr, "text/html;charset=utf-8");
    onNotify(`Kartu ujian HTML untuk ${studentsInFilter.length} siswa (${totalSheets} lembar A4) diunduh.`);
  };

  return html`
    <div>
      <div className="card soft-primary">
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", flexWrap: "wrap", gap: 10 }}>
          <div>
            <strong>Cetak Kartu Ujian (${studentsInFilter.length} Siswa • ${totalSheets} Lembar A4)</strong>
            <div className="muted" style=${{ fontSize: 12 }}>
              ${cfgExamTitle || "Ujian Sekolah"} • TP ${cfgAcademicYear || "-"}${cfgDefaultRoom ? ` • ${cfgDefaultRoom}` : ""} • ${cardsPerPage} kartu / kertas
            </div>
          </div>
          <div className="btn-row">
            <button className="btn sm outline" onClick=${() => setShowExamConfig((v) => !v)}>
              ${showExamConfig ? "Tutup Pengaturan" : "Atur Ruang, Ujian & TP"}
            </button>
            <button className="btn sm" disabled=${!studentsInFilter.length} onClick=${exportBatch}>
              Unduh Kartu (${cardsPerPage}/Kertas)
            </button>
            ${studentsInFilter[0] && html`
              <button className="btn sm soft" onClick=${() => onShowExamCard(studentsInFilter[0], titleFilter)}>Pratinjau</button>
            `}
          </div>
        </div>

        ${showExamConfig && html`
          <div style=${{ marginTop: 12, paddingTop: 12, borderTop: "1px dashed var(--border)" }}>
            <div className="filter-grid">
              <div className="field" style=${{ marginBottom: 0 }}>
                <label>Jenis Ujian (Default)</label>
                <input value=${cfgExamTitle} onInput=${(e) => setCfgExamTitle(e.target.value)} placeholder="Mis. PAS Ganjil / PTS / US" />
              </div>
              <div className="field" style=${{ marginBottom: 0 }}>
                <label>Tahun Pelajaran</label>
                <input value=${cfgAcademicYear} onInput=${(e) => setCfgAcademicYear(e.target.value)} placeholder="2026/2027" />
              </div>
              <div className="field" style=${{ marginBottom: 0 }}>
                <label>Ruang Ujian (Default / Massal)</label>
                <input value=${cfgDefaultRoom} onInput=${(e) => setCfgDefaultRoom(e.target.value)} placeholder="Mis. Ruang 01" />
              </div>
            </div>
            <div className="btn-row" style=${{ marginTop: 10 }}>
              ${onSaveSettings && html`
                <button
                  className="btn sm"
                  disabled=${busy}
                  onClick=${() => onSaveSettings({
                    ...settings,
                    defaultExamTitle: cfgExamTitle.trim(),
                    academicYear: cfgAcademicYear.trim(),
                    defaultExamRoom: cfgDefaultRoom.trim()
                  })}
                >Simpan Pengaturan Ujian</button>
              `}
              ${onBulkAssignExamRoom && html`
                <button
                  className="btn sm outline"
                  disabled=${busy || !studentsInFilter.length || !cfgDefaultRoom.trim()}
                  onClick=${() => {
                    if (confirm(`Terapkan ruang "${cfgDefaultRoom.trim()}" ke ${studentsInFilter.length} siswa yang sedang dipilih?`)) {
                      onBulkAssignExamRoom(studentsInFilter, cfgDefaultRoom.trim());
                    }
                  }}
                >Terapkan Ruang ke ${studentsInFilter.length} Siswa</button>
              `}
            </div>
          </div>
        `}

        <div style=${{ marginTop: 12, display: "flex", flexWrap: "wrap", gap: 12, alignItems: "center" }}>
          <div>
            <div className="muted" style=${{ fontSize: 11, fontWeight: 700, marginBottom: 4 }}>CAKUPAN CETAK</div>
            <div className="chip-row" style=${{ marginBottom: 0 }}>
              ${["Satuan", "Per Kelas", "Semua Kelas"].map((sc) => html`
                <button
                  key=${sc}
                  className=${`chip ${printScope === sc ? "active" : ""}`}
                  onClick=${() => {
                    setPrintScope(sc);
                    if (sc === "Per Kelas" && clsFilter === "Semua" && classes.length) setClsFilter(classes[0]);
                  }}
                >${sc}</button>
              `)}
            </div>
          </div>
          <div>
            <div className="muted" style=${{ fontSize: 11, fontWeight: 700, marginBottom: 4 }}>KARTU PER KERTAS A4</div>
            <div className="chip-row" style=${{ marginBottom: 0 }}>
              ${[1, 2, 3].map((n) => html`
                <button
                  key=${n}
                  className=${`chip ${cardsPerPage === n ? "active" : ""}`}
                  onClick=${() => setCardsPerPage(n)}
                >${n} Orang / Kertas</button>
              `)}
            </div>
          </div>
        </div>

        ${printScope === "Satuan" && studentsBase.length > 0 && html`
          <div className="field" style=${{ marginTop: 10, marginBottom: 0, maxWidth: 360 }}>
            <label>Pilih Siswa (Cetak Satuan)</label>
            <select value=${singleStudentId || studentsBase[0]?.id || ""} onChange=${(e) => setSingleStudentId(e.target.value)}>
              ${studentsBase.map((s) => html`<option key=${s.id} value=${s.id}>${s.name} — ${s.className} (NIPD ${s.nis})</option>`)}
            </select>
          </div>
        `}
      </div>

      <div className="card">
        <div className="btn-row" style=${{ justifyContent: "space-between", marginBottom: 10 }}>
          <button className="btn sm" onClick=${() => setModal({ existing: null })}>+ Tambah Jadwal Ujian</button>
          ${hasFilter && html`
            <button className="btn sm outline" onClick=${() => {
              setTitleFilter("Semua");
              setClsFilter("Semua");
              setRoomFilter("Semua");
              setDateFrom("");
              setDateTo("");
              setStudentQuery("");
            }}>Reset Filter</button>
          `}
        </div>

        <div className="filter-panel-title">Filter & Rentang Cetak Ujian</div>
        <div className="filter-grid" style=${{ marginBottom: 14 }}>
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Jenis Ujian</label>
            <select value=${titleFilter} onChange=${(e) => setTitleFilter(e.target.value)}>
              ${examTitles.map((t) => html`<option key=${t} value=${t}>${t === "Semua" ? "Semua Jenis Ujian" : t}</option>`)}
            </select>
          </div>
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Kelas</label>
            <select value=${clsFilter} onChange=${(e) => setClsFilter(e.target.value)}>
              <option value="Semua">Semua Kelas</option>
              ${classes.map((c) => html`<option key=${c} value=${c}>${c}</option>`)}
            </select>
          </div>
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Ruang Ujian</label>
            <select value=${roomFilter} onChange=${(e) => setRoomFilter(e.target.value)}>
              ${rooms.map((rm) => html`<option key=${rm} value=${rm}>${rm === "Semua" ? "Semua Ruang" : rm}</option>`)}
            </select>
          </div>
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Dari Tanggal</label>
            <input type="date" value=${dateFrom} onInput=${(e) => setDateFrom(e.target.value)} />
          </div>
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Sampai Tanggal</label>
            <input type="date" value=${dateTo} onInput=${(e) => setDateTo(e.target.value)} />
          </div>
          <div className="field" style=${{ marginBottom: 0 }}>
            <label>Cari Siswa (Cetak)</label>
            <input value=${studentQuery} onInput=${(e) => setStudentQuery(e.target.value)} placeholder="Nama, NIPD, No. Peserta..." />
          </div>
        </div>

        <div className="table-wrap">
          <table>
            <thead><tr><th>Ujian</th><th>Tanggal & Waktu</th><th>Mata Pelajaran</th><th>Kelas</th><th>Ruang</th><th>Pengawas</th><th>Aksi</th></tr></thead>
            <tbody>
              ${filtered.map((sc) => html`
                <tr key=${sc.id}>
                  <td><strong>${sc.examTitle}</strong></td>
                  <td className="mono">${formatExamDateId(sc.dateKey)}<br /><span className="muted">${sc.startTime}–${sc.endTime}</span></td>
                  <td>
                    <strong>${sc.subjectName}</strong>
                    ${sc.subjectCode && html` <span className="muted mono">(${sc.subjectCode})</span>`}
                    ${sc.notes && html`<div className="muted" style=${{ fontSize: 11 }}>${sc.notes}</div>`}
                  </td>
                  <td>${sc.className}</td>
                  <td><span className="pill ok">${sc.room}</span></td>
                  <td>${sc.proctorName || "-"}</td>
                  <td>
                    <div className="btn-row">
                      <button className="btn sm outline" onClick=${() => setModal({ existing: sc })}>Ubah</button>
                      <button className="btn sm danger" onClick=${() => onDeleteExamSchedule(sc)}>Hapus</button>
                    </div>
                  </td>
                </tr>
              `)}
              ${!filtered.length && html`<tr><td colSpan="7" className="muted">Belum ada jadwal ujian.</td></tr>`}
            </tbody>
          </table>
        </div>
      </div>

      ${modal && html`
        <${ExamScheduleFormModal}
          existing=${modal.existing}
          subjects=${subjects}
          teachers=${teachers}
          classes=${classes}
          busy=${busy}
          onClose=${() => setModal(null)}
          onSave=${(data) => onSaveExamSchedule(modal.existing, data, () => setModal(null))}
        />
      `}
    </div>
  `;
}

function ExamScheduleFormModal({ existing, subjects, teachers, classes, busy, onClose, onSave }) {
  const [examTitle, setExamTitle] = useState(existing?.examTitle || "PAS Ganjil 2026");
  const [subjectId, setSubjectId] = useState("");
  const [subjectCode, setSubjectCode] = useState(existing?.subjectCode || "");
  const [subjectName, setSubjectName] = useState(existing?.subjectName || "");
  const [className, setClassName] = useState(existing?.className || "Semua Kelas");
  const [dateKey, setDateKey] = useState(existing?.dateKey || todayKey());
  const [startTime, setStartTime] = useState(existing?.startTime || "07:30");
  const [endTime, setEndTime] = useState(existing?.endTime || "09:30");
  const [room, setRoom] = useState(existing?.room || "Ruang 01");
  const [proctorName, setProctorName] = useState(existing?.proctorName || "");
  const [notes, setNotes] = useState(existing?.notes || "");
  const [err, setErr] = useState("");

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>${existing ? "Ubah Jadwal Ujian" : "Tambah Jadwal Ujian"}</h3>
        <div className="field"><label>Nama / Jenis Ujian</label><input value=${examTitle} onInput=${(e) => setExamTitle(e.target.value)} placeholder="Mis. PAS Ganjil 2026 / PTS / US" /></div>
        ${subjects.length > 0 && html`
          <div className="field">
            <label>Pilih dari Daftar Mata Pelajaran (opsional)</label>
            <select value=${subjectId} onChange=${(e) => {
              const found = subjects.find((x) => x.id === e.target.value);
              setSubjectId(e.target.value);
              if (found) {
                setSubjectCode(found.code || "");
                setSubjectName(found.name || "");
                if (found.className) setClassName(found.className);
                if (found.teacherName && !proctorName) setProctorName(found.teacherName);
              }
            }}>
              <option value="">-- Isi manual atau pilih mapel --</option>
              ${subjects.map((m) => html`<option key=${m.id} value=${m.id}>${m.code} — ${m.name}</option>`)}
            </select>
          </div>
        `}
        <div className="two-col">
          <div className="field"><label>Kode Mapel</label><input value=${subjectCode} onInput=${(e) => setSubjectCode(e.target.value.toUpperCase())} placeholder="FAR-101" /></div>
          <div className="field"><label>Mata Pelajaran</label><input value=${subjectName} onInput=${(e) => setSubjectName(e.target.value)} placeholder="Nama mapel" /></div>
        </div>
        <div className="two-col">
          <div className="field">
            <label>Kelas</label>
            <select value=${className} onChange=${(e) => setClassName(e.target.value)}>
              <option value="Semua Kelas">Semua Kelas</option>
              ${classes.map((c) => html`<option key=${c} value=${c}>${c}</option>`)}
            </select>
          </div>
          <div className="field"><label>Ruang Ujian</label><input value=${room} onInput=${(e) => setRoom(e.target.value)} placeholder="Mis. Ruang 01" /></div>
        </div>
        <div className="two-col">
          <div className="field"><label>Tanggal</label><input type="date" value=${dateKey} onInput=${(e) => setDateKey(e.target.value)} /></div>
          <div className="two-col" style=${{ gap: 8 }}>
            <div className="field"><label>Mulai</label><input type="time" value=${startTime} onInput=${(e) => setStartTime(e.target.value)} /></div>
            <div className="field"><label>Selesai</label><input type="time" value=${endTime} onInput=${(e) => setEndTime(e.target.value)} /></div>
          </div>
        </div>
        <div className="field">
          <label>Pengawas / Guru (opsional)</label>
          <input list="exam-proctors" value=${proctorName} onInput=${(e) => setProctorName(e.target.value)} />
          <datalist id="exam-proctors">
            ${teachers.map((t) => html`<option key=${t.id} value=${t.name} />`)}
          </datalist>
        </div>
        <div className="field"><label>Catatan (opsional)</label><input value=${notes} onInput=${(e) => setNotes(e.target.value)} placeholder="Mis. Bawa kalkulator / seragam lengkap" /></div>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button className="btn outline sm" onClick=${onClose}>Batal</button>
          <button className="btn sm" disabled=${busy} onClick=${() => {
            if (examTitle.trim().length < 2 || subjectName.trim().length < 2 || !room.trim() || !dateKey) {
              return setErr("Nama ujian, mapel, tanggal, dan ruang wajib diisi.");
            }
            onSave({ examTitle, subjectCode, subjectName, className, dateKey, startTime, endTime, room, proctorName, notes });
          }}>Simpan</button>
        </div>
      </div>
    </div>
  `;
}

export function ExamCardContent({ student, settings, examSchedules, examTitleFilter = "Semua", onNotify }) {
  const [selectedTitle, setSelectedTitle] = useState(examTitleFilter || "Semua");
  const [roomFilter, setRoomFilter] = useState("Semua");
  const [dateFrom, setDateFrom] = useState("");
  const [dateTo, setDateTo] = useState("");
  const [cardsPerPage, setCardsPerPage] = useState(1);
  const [showFilters, setShowFilters] = useState(false);

  const titles = useMemo(
    () => ["Semua", ...Array.from(new Set((examSchedules || []).map((e) => e.examTitle).filter(Boolean))).sort()],
    [examSchedules]
  );
  const rooms = useMemo(
    () => ["Semua", ...Array.from(new Set((examSchedules || []).map((e) => e.room).filter(Boolean))).sort()],
    [examSchedules]
  );
  const stuSchedules = useMemo(
    () => getSchedulesForStudent(examSchedules, student, selectedTitle, { dateFrom, dateTo, roomFilter }),
    [examSchedules, student, selectedTitle, dateFrom, dateTo, roomFilter]
  );
  const room = deriveStudentExamRoom(student, stuSchedules, settings?.defaultExamRoom || "");
  const examNo = deriveStudentExamNumber(student);
  const qrValue = effectiveQr(student.qrCode, student.nis);
  const rawTitle = selectedTitle !== "Semua" ? selectedTitle : stuSchedules[0]?.examTitle || settings?.defaultExamTitle || "UJIAN SEKOLAH";
  const headerTitle = settings?.academicYear ? `${rawTitle} • TP ${settings.academicYear}` : rawTitle;

  return html`
    <div>
      <div className="no-print" style=${{ marginBottom: 10 }}>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, flexWrap: "wrap", marginBottom: 8 }}>
          ${titles.length > 1
            ? html`<div className="chip-row" style=${{ marginBottom: 0 }}>
                ${titles.map((t) => html`
                  <button key=${t} className=${`chip ${selectedTitle === t ? "active" : ""}`} onClick=${() => setSelectedTitle(t)}>
                    ${t === "Semua" ? "Semua Jadwal" : t}
                  </button>
                `)}
              </div>`
            : html`<span className="muted" style=${{ fontSize: 12 }}>Filter jadwal cetak</span>`}
          <button className="btn sm outline" onClick=${() => setShowFilters((v) => !v)}>
            ${showFilters ? "Tutup Filter" : "Filter Tanggal & Ruang"}
          </button>
        </div>

        ${showFilters && html`
          <div className="filter-grid" style=${{ background: "var(--surface-alt)", padding: 12, borderRadius: 12 }}>
            <div className="field" style=${{ marginBottom: 0 }}>
              <label>Dari Tanggal</label>
              <input type="date" value=${dateFrom} onInput=${(e) => setDateFrom(e.target.value)} />
            </div>
            <div className="field" style=${{ marginBottom: 0 }}>
              <label>Sampai Tanggal</label>
              <input type="date" value=${dateTo} onInput=${(e) => setDateTo(e.target.value)} />
            </div>
            <div className="field" style=${{ marginBottom: 0 }}>
              <label>Ruang Ujian</label>
              <select value=${roomFilter} onChange=${(e) => setRoomFilter(e.target.value)}>
                ${rooms.map((rm) => html`<option key=${rm} value=${rm}>${rm === "Semua" ? "Semua Ruang" : rm}</option>`)}
              </select>
            </div>
          </div>
        `}
      </div>

      <div className="exam-preview">
        <${SchoolLetterhead} settings=${settings} />
        <div className="exam-banner">
          <strong>KARTU PESERTA UJIAN</strong>
          <span>${headerTitle}</span>
        </div>

        <div className="exam-id-row">
          <div className="exam-id-meta">
            <div><span>Nama</span><strong>${student.name}</strong></div>
            <div><span>No. Peserta</span><strong className="mono">${examNo}</strong></div>
            <div><span>NIPD / NISN</span><span className="mono">${student.nis}${student.nisn ? ` / ${student.nisn}` : ""}</span></div>
            <div><span>Kelas</span><span>${student.className}</span></div>
            <div><span>Ruang Ujian</span><span className="pill ok">${room}</span></div>
          </div>
          <div className="exam-qr-mini">
            <${QrCanvas} value=${qrValue} size=${108} />
            <div className="mono muted" style=${{ fontSize: 10 }}>${qrValue}</div>
          </div>
        </div>

        <div className="table-wrap" style=${{ marginTop: 12 }}>
          <table style=${{ minWidth: 460 }}>
            <thead><tr><th>Tanggal</th><th>Waktu</th><th>Mata Pelajaran</th><th>Ruang</th><th>Pengawas</th></tr></thead>
            <tbody>
              ${stuSchedules.map((sc) => html`
                <tr key=${sc.id}>
                  <td className="mono">${formatExamDateId(sc.dateKey)}</td>
                  <td className="mono">${sc.startTime}–${sc.endTime}</td>
                  <td><strong>${sc.subjectName}</strong>${sc.subjectCode ? html` <span className="muted">(${sc.subjectCode})</span>` : null}</td>
                  <td>${sc.room}</td>
                  <td>${sc.proctorName || "-"}</td>
                </tr>
              `)}
              ${!stuSchedules.length && html`<tr><td colSpan="5" className="muted">Belum ada jadwal ujian yang cocok untuk kelas ${student.className}.</td></tr>`}
            </tbody>
          </table>
        </div>
      </div>

      <div className="btn-row no-print" style=${{ justifyContent: "center", marginTop: 12, alignItems: "center" }}>
        ${[1, 2, 3].map((n) => html`
          <button
            key=${n}
            className=${`chip ${cardsPerPage === n ? "active" : ""}`}
            onClick=${() => setCardsPerPage(n)}
          >${n} / Kertas</button>
        `)}
      </div>
      <div className="btn-row no-print" style=${{ justifyContent: "center", marginTop: 10 }}>
        <button
          className="btn"
          onClick=${() => {
            const htmlStr = exportExamCardsHtml([student], examSchedules, settings, selectedTitle, {
              dateFrom,
              dateTo,
              roomFilter,
              academicYear: settings?.academicYear || "",
              defaultRoom: settings?.defaultExamRoom || "",
              cardsPerPage,
              examTitleOverride: selectedTitle === "Semua" ? (settings?.defaultExamTitle || "") : ""
            });
            const safeName = String(student.nis || "siswa").replace(/[^A-Za-z0-9_-]/g, "_");
            downloadText(`kartu_ujian_${safeName}.html`, htmlStr, "text/html;charset=utf-8");
            if (onNotify) onNotify("Kartu Ujian HTML diunduh. Buka file lalu pilih Cetak / Simpan PDF.");
          }}
        >Unduh / Cetak Kartu Ujian (${cardsPerPage}/Kertas)</button>
        <button
          className="btn outline"
          onClick=${async () => {
            const lines = stuSchedules.map((sc) => `- ${sc.dateKey} ${sc.startTime}-${sc.endTime} | ${sc.subjectName} | ${sc.room}`).join("\n");
            const txt = `KARTU PESERTA UJIAN - ${settings?.schoolName || ""}\nUjian: ${headerTitle}\nNama: ${student.name}\nNo. Peserta: ${examNo}\nNIPD: ${student.nis}\nKelas: ${student.className}\nRuang: ${room}\n\nJadwal:\n${lines || "(Belum ada jadwal)"}`;
            try { await navigator.clipboard.writeText(txt); if (onNotify) onNotify("Data Kartu Ujian disalin."); } catch {}
          }}
        >Salin Ringkasan</button>
      </div>
    </div>
  `;
}

export function ExamCardModal({ student, settings, examSchedules, examTitleFilter = "Semua", onClose, onNotify }) {
  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" style=${{ maxWidth: 760 }} onClick=${(e) => e.stopPropagation()}>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 10 }}>
          <h3 style=${{ margin: 0 }}>Kartu Ujian Siswa</h3>
          <button className="btn soft sm" onClick=${onClose}>Tutup</button>
        </div>
        <${ExamCardContent}
          student=${student}
          settings=${settings}
          examSchedules=${examSchedules}
          examTitleFilter=${examTitleFilter}
          onNotify=${onNotify}
        />
      </div>
    </div>
  `;
}
