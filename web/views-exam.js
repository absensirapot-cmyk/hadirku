import React, { useMemo, useState } from "https://esm.sh/react@18.3.1";
import { QrCanvas, SchoolLetterhead, html } from "./components.js";
import {
  CARD_COUNT_PRESETS,
  DEFAULT_EXAM_ROOMS,
  EXAM_TYPE_PRESETS,
  ROOM_DISTRIBUTION_MODES,
  buildRoomOptions,
  deriveStudentExamNumber,
  deriveStudentExamRoom,
  distributeStudentsToRooms,
  exportExamCardsHtml,
  formatExamDateId,
  getSchedulesForStudent
} from "./exam-card.js";
import { ExamBeritaAcaraModal } from "./exam-berita-acara.js";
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
  onBulkDistributeExamRooms,
  onNotify
}) {
  const [titleFilter, setTitleFilter] = useState("Semua");
  const [clsFilter, setClsFilter] = useState("Semua");
  const [roomFilter, setRoomFilter] = useState("Semua");
  const [printScope, setPrintScope] = useState("Semua Kelas"); // "Satuan" | "Per Kelas" | "Semua Kelas"
  const [singleStudentId, setSingleStudentId] = useState("");
  const [cardsPerPageText, setCardsPerPageText] = useState("1");
  const [cardWidthMmText, setCardWidthMmText] = useState("0");
  const [paperOrientation, setPaperOrientation] = useState("portrait");
  const [showSchedule, setShowSchedule] = useState(true);
  const [showExamConfig, setShowExamConfig] = useState(true);
  const [cfgExamTitle, setCfgExamTitle] = useState(settings?.defaultExamTitle || EXAM_TYPE_PRESETS[0]);
  const [cfgAcademicYear, setCfgAcademicYear] = useState(settings?.academicYear || "2026/2027");
  const [cfgDefaultRoom, setCfgDefaultRoom] = useState(settings?.defaultExamRoom || "Ruang 1");
  const [autoCapText, setAutoCapText] = useState("30");
  const [autoStartRoomText, setAutoStartRoomText] = useState("1");
  const [autoMode, setAutoMode] = useState("MIX_CLASSES");
  const [autoShuffleWithin, setAutoShuffleWithin] = useState(true);
  const [autoSeed, setAutoSeed] = useState(1);
  const [autoRatios, setAutoRatios] = useState({});
  const [dateFrom, setDateFrom] = useState("");
  const [dateTo, setDateTo] = useState("");
  const [studentQuery, setStudentQuery] = useState("");
  const [modal, setModal] = useState(null);
  const [beritaModal, setBeritaModal] = useState(null); // null | { schedule }

  const cardsPerPage = Math.min(16, Math.max(1, Number(cardsPerPageText) || 1));
  const rawWidth = Number(cardWidthMmText) || 0;
  const cardWidthMm = rawWidth >= 50 && rawWidth <= 285 ? rawWidth : 0;

  const examTitles = useMemo(
    () => Array.from(new Set(["Semua", ...EXAM_TYPE_PRESETS, ...(examSchedules || []).map((e) => e.examTitle).filter(Boolean)])),
    [examSchedules]
  );
  const roomChoices = useMemo(
    () => buildRoomOptions([...(examSchedules || []).map((e) => e.room), ...(students || []).map((s) => s.examRoom), cfgDefaultRoom], false),
    [examSchedules, students, cfgDefaultRoom]
  );
  const rooms = useMemo(() => ["Semua", ...roomChoices], [roomChoices]);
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
      const okR = roomFilter === "Semua" || String(s.examRoom || "").trim().toLowerCase() === roomFilter.toLowerCase();
      const okQ =
        !q ||
        (s.name || "").toLowerCase().includes(q) ||
        (s.nis || "").toLowerCase().includes(q) ||
        (s.examNumber || "").toLowerCase().includes(q);
      return okC && okR && okQ;
    });
  }, [students, printScope, clsFilter, roomFilter, studentQuery]);

  const studentsInFilter = useMemo(() => {
    if (printScope === "Satuan") {
      const picked = studentsBase.find((s) => s.id === singleStudentId) || studentsBase[0];
      return picked ? [picked] : [];
    }
    return studentsBase;
  }, [printScope, studentsBase, singleStudentId]);

  const classesInDistribute = useMemo(
    () => Array.from(new Set(studentsInFilter.map((s) => String(s.className || "").trim() || "Tanpa Kelas"))).sort((a, b) => a.localeCompare(b, "id")),
    [studentsInFilter]
  );

  const parsedRatios = useMemo(() => {
    const out = {};
    classesInDistribute.forEach((cls) => {
      const raw = autoRatios[cls];
      out[cls] = raw === undefined || raw === "" ? 1 : Math.min(50, Math.max(0, Number(raw) || 0));
    });
    return out;
  }, [classesInDistribute, autoRatios]);

  const autoPreview = useMemo(
    () => distributeStudentsToRooms(studentsInFilter, autoCapText, autoStartRoomText, {
      mode: autoMode,
      ratioByClass: parsedRatios,
      shuffleWithinClass: autoShuffleWithin,
      seed: autoSeed
    }),
    [studentsInFilter, autoCapText, autoStartRoomText, autoMode, parsedRatios, autoShuffleWithin, autoSeed]
  );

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
      cardWidthMm,
      paperOrientation,
      showSchedule,
      examTitleOverride: titleFilter === "Semua" ? cfgExamTitle : ""
    });
    const label =
      printScope === "Satuan"
        ? (studentsInFilter[0].nis || "satuan").replace(/[^A-Za-z0-9_-]/g, "_")
        : printScope === "Semua Kelas" || clsFilter === "Semua"
        ? "semua_kelas"
        : clsFilter.replace(/\s+/g, "_");
    downloadText(`kartu_ujian_${label}_${cardsPerPage}perhal.html`, htmlStr, "text/html;charset=utf-8");
    onNotify(`Kartu ujian HTML untuk ${studentsInFilter.length} siswa (${totalSheets} lembar A4) diunduh. Ukuran/lebar bisa disesuaikan lagi di halaman cetak.`);
  };

  return html`
    <div>
      ${onSaveSettings && html`
        <div className="card" style=${{
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          gap: 12,
          flexWrap: "wrap",
          background: settings?.examCardPublished ? "#ecfdf5" : "var(--surface)",
          borderColor: settings?.examCardPublished ? "#86efac" : "var(--border)"
        }}>
          <div style=${{ flex: 1, minWidth: 200 }}>
            <strong style=${{ display: "block", fontSize: 14 }}>
              Munculkan Kartu Ujian ke Siswa: ${settings?.examCardPublished ? "AKTIF" : "TERSEMBUNYI"}
            </strong>
            <span className="muted" style=${{ fontSize: 12 }}>
              ${settings?.examCardPublished
                ? "Siswa saat ini dapat melihat dan mengunduh Kartu Ujian dari akunnya."
                : "Kartu Ujian dan tombol unduh belum muncul di akun siswa sampai Anda aktifkan."}
            </span>
          </div>
          <button
            type="button"
            className=${`btn sm ${settings?.examCardPublished ? "outline" : ""}`}
            disabled=${busy}
            onClick=${() => onSaveSettings({ ...settings, examCardPublished: !settings?.examCardPublished })}
          >${settings?.examCardPublished ? "Sembunyikan dari Siswa" : "Munculkan ke Siswa"}</button>
        </div>
      `}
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
            <button className="btn sm soft" disabled=${!students.length} onClick=${() => setBeritaModal({ schedule: null })}>
              Daftar Hadir / Berita Acara
            </button>
            ${studentsInFilter[0] && html`
              <button className="btn sm outline" onClick=${() => onShowExamCard(studentsInFilter[0], titleFilter)}>Pratinjau</button>
            `}
          </div>
        </div>

        ${showExamConfig && html`
          <div style=${{ marginTop: 12, paddingTop: 12, borderTop: "1px dashed var(--border)" }}>
            <div className="muted" style=${{ fontSize: 11, fontWeight: 700, marginBottom: 4 }}>PILIH JENIS UJIAN (ASTS / ASAS / ASAT)</div>
            <div className="chip-row" style=${{ marginBottom: 10 }}>
              ${EXAM_TYPE_PRESETS.map((preset) => html`
                <button
                  key=${preset}
                  className=${`chip ${cfgExamTitle.toLowerCase() === preset.toLowerCase() ? "active" : ""}`}
                  onClick=${() => setCfgExamTitle(preset)}
                >${preset}</button>
              `)}
            </div>
            <div className="filter-grid">
              <div className="field" style=${{ marginBottom: 0 }}>
                <label>Jenis Ujian (Default / Custom)</label>
                <input value=${cfgExamTitle} onInput=${(e) => setCfgExamTitle(e.target.value)} placeholder="Asesmen Tengah Semester (ASTS)" />
              </div>
              <div className="field" style=${{ marginBottom: 0 }}>
                <label>Tahun Pelajaran</label>
                <input value=${cfgAcademicYear} onInput=${(e) => setCfgAcademicYear(e.target.value)} placeholder="2026/2027" />
              </div>
              <div className="field" style=${{ marginBottom: 0 }}>
                <label>Ruang Ujian (Pilih Ruang 1–20 atau Ketik)</label>
                <input list="exam-room-choices" value=${cfgDefaultRoom} onInput=${(e) => setCfgDefaultRoom(e.target.value)} placeholder="Ruang 1" />
                <datalist id="exam-room-choices">
                  ${roomChoices.map((rm) => html`<option key=${rm} value=${rm} />`)}
                </datalist>
              </div>
            </div>
            <div className="chip-row" style=${{ marginTop: 8, marginBottom: 6 }}>
              ${roomChoices.slice(0, 12).map((rm) => html`
                <button
                  key=${rm}
                  className=${`chip ${cfgDefaultRoom.toLowerCase() === rm.toLowerCase() ? "active" : ""}`}
                  onClick=${() => setCfgDefaultRoom(rm)}
                >${rm}</button>
              `)}
            </div>
            <div className="btn-row" style=${{ marginTop: 8 }}>
              ${onSaveSettings && html`
                <button
                  className="btn sm"
                  disabled=${busy}
                  onClick=${() => onSaveSettings({
                    ...settings,
                    defaultExamTitle: cfgExamTitle.trim(),
                    academicYear: cfgAcademicYear.trim(),
                    defaultExamRoom: cfgDefaultRoom.trim(),
                    examCardPublished: Boolean(settings?.examCardPublished)
                  })}
                >Simpan Pengaturan Ujian</button>
              `}
              ${onBulkAssignExamRoom && html`
                <button
                  className="btn sm outline"
                  disabled=${busy || !studentsInFilter.length || !cfgDefaultRoom.trim()}
                  onClick=${() => {
                    if (confirm(`Terapkan "${cfgDefaultRoom.trim()}" ke ${studentsInFilter.length} siswa yang sedang dipilih?`)) {
                      onBulkAssignExamRoom(studentsInFilter, cfgDefaultRoom.trim());
                    }
                  }}
                >Set ${cfgDefaultRoom || "Ruang"} ke ${studentsInFilter.length} Siswa</button>
              `}
            </div>

            ${onBulkDistributeExamRooms && html`
              <div style=${{ marginTop: 12, padding: 12, borderRadius: 12, background: "rgba(255,255,255,0.78)", border: "1px solid var(--border)" }}>
                <strong style=${{ fontSize: 13 }}>Bagi Otomatis ke Ruang 1, 2, 3, dst.</strong>
                <div className="muted" style=${{ fontSize: 11, fontWeight: 700, marginTop: 8, marginBottom: 4 }}>MODE PEMBAGIAN</div>
                <div className="chip-row" style=${{ marginBottom: 8 }}>
                  ${ROOM_DISTRIBUTION_MODES.map((m) => html`
                    <button key=${m.id} className=${`chip ${autoMode === m.id ? "active" : ""}`} onClick=${() => setAutoMode(m.id)}>${m.label}</button>
                  `)}
                </div>
                <div className="chip-row" style=${{ marginBottom: 8 }}>
                  ${["20", "25", "30", "32", "36"].map((cap) => html`
                    <button key=${cap} className=${`chip ${autoCapText === cap ? "active" : ""}`} onClick=${() => setAutoCapText(cap)}>${cap} siswa/ruang</button>
                  `)}
                </div>
                <div className="filter-grid" style=${{ alignItems: "end" }}>
                  <div className="field" style=${{ marginBottom: 0 }}>
                    <label>Kapasitas Siswa / Ruang</label>
                    <input type="number" min="1" max="500" value=${autoCapText} onInput=${(e) => setAutoCapText(e.target.value)} />
                  </div>
                  <div className="field" style=${{ marginBottom: 0 }}>
                    <label>Mulai dari Ruang Ke-</label>
                    <input type="number" min="1" max="200" value=${autoStartRoomText} onInput=${(e) => setAutoStartRoomText(e.target.value)} />
                  </div>
                </div>

                ${autoMode === "MIX_CLASSES" && classesInDistribute.length > 0 && html`
                  <div style=${{ marginTop: 10, padding: 10, borderRadius: 10, background: "var(--surface-alt)", border: "1px solid var(--border)" }}>
                    <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, flexWrap: "wrap", marginBottom: 6 }}>
                      <strong style=${{ fontSize: 12 }}>Rasio / Jatah Tiap Kelas per Putaran</strong>
                      <div className="btn-row">
                        <button className="btn sm outline" onClick=${() => {
                          const eq = {};
                          classesInDistribute.forEach((c) => { eq[c] = "1"; });
                          setAutoRatios(eq);
                        }}>Rasio 1:1</button>
                        <button className=${`chip ${autoShuffleWithin ? "active" : ""}`} onClick=${() => setAutoShuffleWithin((v) => !v)}>
                          ${autoShuffleWithin ? "Acak dlm Kelas: Ya" : "Urut Abjad dlm Kelas"}
                        </button>
                      </div>
                    </div>
                    <div className="muted" style=${{ fontSize: 11, marginBottom: 8 }}>
                      Isi bobot per kelas (mis. X=2, XI=1 berarti tiap 2 siswa X masuk 1 siswa XI; isi 0 untuk mengisi sisa ruang).
                    </div>
                    <div style=${{ display: "grid", gridTemplateColumns: "repeat(auto-fill, minmax(150px, 1fr))", gap: 8 }}>
                      ${classesInDistribute.map((cls) => html`
                        <label key=${cls} style=${{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 6, background: "#fff", border: "1px solid var(--border)", borderRadius: 8, padding: "5px 8px", fontSize: 12 }}>
                          <span style=${{ fontWeight: 600, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>${cls}</span>
                          <input
                            type="number"
                            min="0"
                            max="50"
                            value=${autoRatios[cls] ?? "1"}
                            onInput=${(e) => setAutoRatios((prev) => ({ ...prev, [cls]: e.target.value }))}
                            style=${{ width: 52, padding: "3px 5px", borderRadius: 6, border: "1px solid var(--border)", textAlign: "center" }}
                          />
                        </label>
                      `)}
                    </div>
                  </div>
                `}

                ${autoPreview.summary && html`
                  <div style=${{ fontSize: 12, fontWeight: 600, color: "var(--primary)", marginTop: 10 }}>${autoPreview.summary}</div>
                `}
                ${autoPreview.breakdown?.length > 0 && html`
                  <div style=${{ marginTop: 6, padding: "8px 10px", borderRadius: 8, background: "var(--surface-alt)", fontSize: 11, color: "var(--muted)", lineHeight: 1.5 }}>
                    ${autoPreview.breakdown.slice(0, 8).map((line) => html`<div key=${line}>• ${line}</div>`)}
                    ${autoPreview.breakdown.length > 8 && html`<div>... +${autoPreview.breakdown.length - 8} ruang lainnya</div>`}
                  </div>
                `}

                <div className="btn-row" style=${{ marginTop: 10 }}>
                  ${autoMode !== "ORDERED" && html`
                    <button
                      className="btn sm outline"
                      disabled=${busy || !studentsInFilter.length}
                      onClick=${() => setAutoSeed((s) => s + 1)}
                    >Acak Ulang</button>
                  `}
                  <button
                    className="btn sm"
                    disabled=${busy || !studentsInFilter.length}
                    onClick=${() => {
                      if (confirm(`${autoPreview.summary}\n\n${autoPreview.breakdown.slice(0, 6).join("\n")}\n\nLanjutkan pembagian ruang ini?`)) {
                        onBulkDistributeExamRooms(autoPreview.map, autoPreview.summary);
                      }
                    }}
                  >Terapkan (${studentsInFilter.length} Siswa)</button>
                </div>
              </div>
            `}
          </div>
        `}

        <div style=${{ marginTop: 12, display: "flex", flexWrap: "wrap", gap: 12, alignItems: "flex-start" }}>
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
            <div className="muted" style=${{ fontSize: 11, fontWeight: 700, marginBottom: 4 }}>JUMLAH KARTU / KERTAS A4 (BISA DISESUAIKAN)</div>
            <div className="chip-row" style=${{ marginBottom: 6 }}>
              ${CARD_COUNT_PRESETS.map((n) => html`
                <button
                  key=${n}
                  className=${`chip ${cardsPerPage === n ? "active" : ""}`}
                  onClick=${() => setCardsPerPageText(String(n))}
                >${n} / Kertas</button>
              `)}
            </div>
            <div style=${{ display: "flex", flexWrap: "wrap", gap: 8, alignItems: "center" }}>
              <label style=${{ fontSize: 12, display: "inline-flex", alignItems: "center", gap: 4 }}>
                Custom/Hal:
                <input type="number" min="1" max="16" value=${cardsPerPageText} onInput=${(e) => setCardsPerPageText(e.target.value)} style=${{ width: 62, padding: "4px 6px", borderRadius: 8, border: "1px solid var(--border)" }} />
              </label>
              <label style=${{ fontSize: 12, display: "inline-flex", alignItems: "center", gap: 4 }}>
                Lebar (mm, 0=Auto):
                <input type="number" min="0" max="285" step="5" value=${cardWidthMmText} onInput=${(e) => setCardWidthMmText(e.target.value)} style=${{ width: 70, padding: "4px 6px", borderRadius: 8, border: "1px solid var(--border)" }} />
              </label>
              <button className=${`chip ${cardWidthMm === 190 ? "active" : ""}`} onClick=${() => setCardWidthMmText("190")}>190mm</button>
              <button className=${`chip ${cardWidthMm === 93 ? "active" : ""}`} onClick=${() => setCardWidthMmText("93")}>93mm</button>
              <button className=${`chip ${cardWidthMm === 61 ? "active" : ""}`} onClick=${() => setCardWidthMmText("61")}>61mm</button>
              <button className=${`chip ${paperOrientation === "portrait" ? "active" : ""}`} onClick=${() => setPaperOrientation("portrait")}>Potret</button>
              <button className=${`chip ${paperOrientation === "landscape" ? "active" : ""}`} onClick=${() => setPaperOrientation("landscape")}>Lanskap</button>
              <button className=${`chip ${showSchedule ? "active" : ""}`} onClick=${() => setShowSchedule((v) => !v)}>${showSchedule ? "Jadwal: Tampil" : "Jadwal: Ringkas"}</button>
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
                      <button className="btn sm soft" onClick=${() => setBeritaModal({ schedule: sc })}>Berita Acara</button>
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

      ${beritaModal && html`
        <${ExamBeritaAcaraModal}
          settings=${settings}
          students=${students}
          teachers=${teachers}
          subjects=${subjects}
          examSchedules=${examSchedules}
          initialSchedule=${beritaModal.schedule}
          onClose=${() => setBeritaModal(null)}
          onNotify=${onNotify}
        />
      `}
    </div>
  `;
}

function ExamScheduleFormModal({ existing, subjects, teachers, classes, busy, onClose, onSave }) {
  const [examTitle, setExamTitle] = useState(existing?.examTitle || EXAM_TYPE_PRESETS[0]);
  const [subjectId, setSubjectId] = useState("");
  const [subjectCode, setSubjectCode] = useState(existing?.subjectCode || "");
  const [subjectName, setSubjectName] = useState(existing?.subjectName || "");
  const [className, setClassName] = useState(existing?.className || "Semua Kelas");
  const [dateKey, setDateKey] = useState(existing?.dateKey || todayKey());
  const [startTime, setStartTime] = useState(existing?.startTime || "07:30");
  const [endTime, setEndTime] = useState(existing?.endTime || "09:30");
  const [room, setRoom] = useState(existing?.room || "Ruang 1");
  const [proctorName, setProctorName] = useState(existing?.proctorName || "");
  const [notes, setNotes] = useState(existing?.notes || "");
  const [err, setErr] = useState("");

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>${existing ? "Ubah Jadwal Ujian" : "Tambah Jadwal Ujian"}</h3>
        <div className="chip-row" style=${{ marginBottom: 8 }}>
          ${EXAM_TYPE_PRESETS.map((preset) => html`
            <button key=${preset} className=${`chip ${examTitle.toLowerCase() === preset.toLowerCase() ? "active" : ""}`} onClick=${() => setExamTitle(preset)}>${preset}</button>
          `)}
        </div>
        <div className="field"><label>Nama / Jenis Ujian</label><input value=${examTitle} onInput=${(e) => setExamTitle(e.target.value)} placeholder="Asesmen Tengah Semester (ASTS)" /></div>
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
          <div className="field">
            <label>Ruang Ujian</label>
            <input list="modal-room-options" value=${room} onInput=${(e) => setRoom(e.target.value)} placeholder="Ruang 1" />
            <datalist id="modal-room-options">
              ${DEFAULT_EXAM_ROOMS.map((rm) => html`<option key=${rm} value=${rm} />`)}
            </datalist>
          </div>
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
    () => Array.from(new Set(["Semua", ...EXAM_TYPE_PRESETS, ...(examSchedules || []).map((e) => e.examTitle).filter(Boolean)])),
    [examSchedules]
  );
  const rooms = useMemo(
    () => buildRoomOptions([...(examSchedules || []).map((e) => e.room), student?.examRoom, settings?.defaultExamRoom], true),
    [examSchedules, student, settings]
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
        ${CARD_COUNT_PRESETS.map((n) => html`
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
