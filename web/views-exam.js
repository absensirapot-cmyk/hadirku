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
  onNotify
}) {
  const [titleFilter, setTitleFilter] = useState("Semua");
  const [clsFilter, setClsFilter] = useState("Semua");
  const [modal, setModal] = useState(null);

  const examTitles = useMemo(
    () => ["Semua", ...Array.from(new Set((examSchedules || []).map((e) => e.examTitle).filter(Boolean))).sort()],
    [examSchedules]
  );
  const filtered = useMemo(() => {
    return (examSchedules || []).filter((e) => {
      const okT = titleFilter === "Semua" || e.examTitle === titleFilter;
      const okC = clsFilter === "Semua" || e.className === clsFilter || e.className === "Semua Kelas";
      return okT && okC;
    });
  }, [examSchedules, titleFilter, clsFilter]);

  const studentsInFilter = useMemo(
    () => (clsFilter === "Semua" ? students : students.filter((s) => s.className === clsFilter)),
    [students, clsFilter]
  );

  const exportBatch = () => {
    if (!studentsInFilter.length) return onNotify("Tidak ada siswa untuk dicetak.");
    const htmlStr = exportExamCardsHtml(studentsInFilter, examSchedules, settings, titleFilter);
    const label = clsFilter === "Semua" ? "semua_kelas" : clsFilter.replace(/\s+/g, "_");
    downloadText(`kartu_ujian_${label}.html`, htmlStr, "text/html;charset=utf-8");
    onNotify(`Kartu ujian HTML untuk ${studentsInFilter.length} siswa diunduh.`);
  };

  return html`
    <div>
      <div className="card soft-primary">
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 10 }}>
          <div>
            <strong>Cetak Kartu Ujian Massal (${studentsInFilter.length} Siswa)</strong>
            <div className="muted" style=${{ fontSize: 12 }}>Berisi Kop (Logo Sekolah kiri, Yayasan kanan), Identitas Siswa, Ruang, QR & Jadwal Ujian sesuai kelas.</div>
          </div>
          <div className="btn-row">
            <button className="btn sm" disabled=${!studentsInFilter.length} onClick=${exportBatch}>Unduh Kartu Ujian (HTML/PDF)</button>
            ${studentsInFilter[0] && html`
              <button className="btn sm outline" onClick=${() => onShowExamCard(studentsInFilter[0], titleFilter)}>Pratinjau 1 Kartu</button>
            `}
          </div>
        </div>
      </div>

      <div className="card">
        <div className="btn-row" style=${{ marginBottom: 12 }}>
          <button className="btn sm" onClick=${() => setModal({ existing: null })}>+ Tambah Jadwal Ujian</button>
          <select value=${titleFilter} onChange=${(e) => setTitleFilter(e.target.value)} style=${{ minHeight: 36, borderRadius: 10, border: "1px solid var(--border)", padding: "6px 10px" }}>
            ${examTitles.map((t) => html`<option key=${t} value=${t}>${t === "Semua" ? "Semua Jenis Ujian" : t}</option>`)}
          </select>
          <select value=${clsFilter} onChange=${(e) => setClsFilter(e.target.value)} style=${{ minHeight: 36, borderRadius: 10, border: "1px solid var(--border)", padding: "6px 10px" }}>
            <option value="Semua">Semua Kelas</option>
            ${classes.map((c) => html`<option key=${c} value=${c}>${c}</option>`)}
          </select>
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
  const titles = useMemo(
    () => ["Semua", ...Array.from(new Set((examSchedules || []).map((e) => e.examTitle).filter(Boolean))).sort()],
    [examSchedules]
  );
  const stuSchedules = useMemo(
    () => getSchedulesForStudent(examSchedules, student, selectedTitle),
    [examSchedules, student, selectedTitle]
  );
  const room = deriveStudentExamRoom(student, stuSchedules);
  const examNo = deriveStudentExamNumber(student);
  const qrValue = effectiveQr(student.qrCode, student.nis);
  const headerTitle = selectedTitle !== "Semua" ? selectedTitle : stuSchedules[0]?.examTitle || "UJIAN SEKOLAH";

  return html`
    <div>
      ${titles.length > 1 && html`
        <div className="chip-row no-print">
          ${titles.map((t) => html`
            <button key=${t} className=${`chip ${selectedTitle === t ? "active" : ""}`} onClick=${() => setSelectedTitle(t)}>
              ${t === "Semua" ? "Semua Jadwal" : t}
            </button>
          `)}
        </div>
      `}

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
              ${!stuSchedules.length && html`<tr><td colSpan="5" className="muted">Belum ada jadwal ujian untuk kelas ${student.className}.</td></tr>`}
            </tbody>
          </table>
        </div>
      </div>

      <div className="btn-row no-print" style=${{ justifyContent: "center", marginTop: 14 }}>
        <button
          className="btn"
          onClick=${() => {
            const htmlStr = exportExamCardsHtml([student], examSchedules, settings, selectedTitle);
            const safeName = String(student.nis || "siswa").replace(/[^A-Za-z0-9_-]/g, "_");
            downloadText(`kartu_ujian_${safeName}.html`, htmlStr, "text/html;charset=utf-8");
            if (onNotify) onNotify("Kartu Ujian HTML diunduh. Buka file lalu pilih Cetak / Simpan PDF.");
          }}
        >Unduh / Cetak Kartu Ujian (HTML/PDF)</button>
        <button
          className="btn outline"
          onClick=${async () => {
            const lines = stuSchedules.map((sc) => `- ${sc.dateKey} ${sc.startTime}-${sc.endTime} | ${sc.subjectName} | ${sc.room}`).join("\n");
            const txt = `KARTU PESERTA UJIAN - ${settings?.schoolName || ""}\nNama: ${student.name}\nNo. Peserta: ${examNo}\nNIPD: ${student.nis}\nKelas: ${student.className}\nRuang: ${room}\n\nJadwal:\n${lines || "(Belum ada jadwal)"}`;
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
