import React, { useEffect, useMemo, useState } from "https://esm.sh/react@18.3.1";
import { StatusBadge, html } from "./components.js";
import {
  ALL_DAY_ENTRIES,
  DEFAULT_PKL_PRESETS,
  computePklStatus,
  formatShiftDays,
  getAvailableShiftsForClass,
  getShiftStatusLabel,
  isValidDateOrEmpty,
  isValidTime,
  normalizeClassTokens,
  parseActiveDays,
  parseClassTokens,
  parsePklShifts,
  sanitizeShiftId,
  serializeActiveDays,
  serializePklShifts,
  timeToMinutes,
  todayDateKey
} from "./pkl-utils.js";

export function PklSettingsManager({
  settings,
  availableClasses = [],
  busy,
  onSaveSettings,
  onNotify
}) {
  const [pklEnabled, setPklEnabled] = useState(Boolean(settings.pklEnabled));
  const [pklStartDate, setPklStartDate] = useState(settings.pklStartDate || "");
  const [pklEndDate, setPklEndDate] = useState(settings.pklEndDate || "");
  const [targetClasses, setTargetClasses] = useState(() => parseClassTokens(settings.pklTargetClasses));
  const [allowSelfCheckIn, setAllowSelfCheckIn] = useState(Boolean(settings.pklAllowStudentSelfCheckIn));
  const [shifts, setShifts] = useState(() => parsePklShifts(settings.pklShiftsJson));
  const [editingIdx, setEditingIdx] = useState(null);
  const [formOpen, setFormOpen] = useState(false);

  useEffect(() => {
    setPklEnabled(Boolean(settings.pklEnabled));
    setPklStartDate(settings.pklStartDate || "");
    setPklEndDate(settings.pklEndDate || "");
    setTargetClasses(parseClassTokens(settings.pklTargetClasses));
    setAllowSelfCheckIn(Boolean(settings.pklAllowStudentSelfCheckIn));
    setShifts(parsePklShifts(settings.pklShiftsJson));
  }, [
    settings.pklEnabled,
    settings.pklStartDate,
    settings.pklEndDate,
    settings.pklTargetClasses,
    settings.pklAllowStudentSelfCheckIn,
    settings.pklShiftsJson
  ]);

  const serializedClasses = useMemo(() => normalizeClassTokens(targetClasses), [targetClasses]);
  const serializedShifts = useMemo(() => serializePklShifts(shifts), [shifts]);

  const isDirty =
    pklEnabled !== Boolean(settings.pklEnabled) ||
    pklStartDate.trim() !== String(settings.pklStartDate || "").trim() ||
    pklEndDate.trim() !== String(settings.pklEndDate || "").trim() ||
    serializedClasses !== normalizeClassTokens(settings.pklTargetClasses || "") ||
    allowSelfCheckIn !== Boolean(settings.pklAllowStudentSelfCheckIn) ||
    serializedShifts !== serializePklShifts(parsePklShifts(settings.pklShiftsJson));

  const toggleClass = (cls) => {
    setTargetClasses((prev) => {
      const exists = prev.some((c) => c.toLowerCase() === cls.toLowerCase());
      return exists ? prev.filter((c) => c.toLowerCase() !== cls.toLowerCase()) : [...prev, cls];
    });
  };

  const handleSaveAll = () => {
    const startClean = pklStartDate.trim();
    const endClean = pklEndDate.trim();
    if (!isValidDateOrEmpty(startClean) || !isValidDateOrEmpty(endClean)) {
      return onNotify("Format tanggal harus YYYY-MM-DD (mis. 2027-01-10) atau dikosongkan.");
    }
    if (startClean && endClean && startClean > endClean) {
      return onNotify("Tanggal mulai tidak boleh lebih besar dari tanggal selesai.");
    }
    onSaveSettings({
      ...settings,
      pklEnabled,
      pklStartDate: startClean,
      pklEndDate: endClean,
      pklTargetClasses: serializedClasses,
      pklAllowStudentSelfCheckIn: allowSelfCheckIn,
      pklShiftsJson: serializedShifts
    });
  };

  return html`
    <div>
      <div className=${`card ${pklEnabled ? "soft-primary" : ""}`}>
        <div style=${{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 14 }}>
          <div>
            <h3 style=${{ margin: "0 0 4px" }}>Aktifkan Absensi & Shift PKL</h3>
            <p className="muted" style=${{ margin: 0, fontSize: 13 }}>
              ${pklEnabled
                ? "Aturan waktu dan shift PKL sedang aktif serta tersinkron ke semua akun."
                : "Siapkan jadwal shift dan kelas PKL terlebih dahulu, lalu aktifkan saat PKL dimulai."}
            </p>
          </div>
          <label style=${{ display: "flex", alignItems: "center", gap: 8, cursor: "pointer", fontWeight: 700, whiteSpace: "nowrap" }}>
            <input
              type="checkbox"
              checked=${pklEnabled}
              onChange=${(e) => setPklEnabled(e.target.checked)}
              style=${{ width: 20, height: 20 }}
            />
            <span>${pklEnabled ? "Aktif" : "Nonaktif"}</span>
          </label>
        </div>
      </div>

      <div className="card">
        <h3>Periode & Kelas Sasaran PKL</h3>
        <div className="btn-row" style=${{ alignItems: "flex-start" }}>
          <div className="field" style=${{ flex: 1, minWidth: 160 }}>
            <label>Tanggal Mulai (opsional)</label>
            <input
              type="date"
              value=${pklStartDate}
              onInput=${(e) => setPklStartDate(e.target.value)}
            />
          </div>
          <div className="field" style=${{ flex: 1, minWidth: 160 }}>
            <label>Tanggal Selesai (opsional)</label>
            <input
              type="date"
              value=${pklEndDate}
              onInput=${(e) => setPklEndDate(e.target.value)}
            />
          </div>
        </div>
        <div style=${{ marginTop: 6 }}>
          <strong style=${{ fontSize: 13, color: "var(--primary)" }}>
            ${targetClasses.length ? `Kelas PKL: ${targetClasses.join(", ")}` : "Kelas PKL: Semua Kelas"}
          </strong>
          ${availableClasses.length > 0 && html`
            <div className="chip-row" style=${{ marginTop: 8 }}>
              <button
                type="button"
                className=${`chip ${targetClasses.length === 0 ? "active" : ""}`}
                onClick=${() => setTargetClasses([])}
              >Semua Kelas</button>
              ${availableClasses.map((cls) => {
                const active = targetClasses.some((c) => c.toLowerCase() === cls.toLowerCase());
                return html`
                  <button
                    key=${cls}
                    type="button"
                    className=${`chip ${active ? "active" : ""}`}
                    onClick=${() => toggleClass(cls)}
                  >${cls}</button>
                `;
              })}
            </div>
          `}
        </div>
      </div>

      <div className="card">
        <div style=${{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 14 }}>
          <div>
            <h3 style=${{ margin: "0 0 4px" }}>Izinkan Siswa Absen Mandiri PKL</h3>
            <p className="muted" style=${{ margin: 0, fontSize: 13 }}>
              Jika aktif, siswa kelas PKL bisa memilih shift dan mencatat absensi mandiri (dengan GPS & nama tempat PKL).
            </p>
          </div>
          <label style=${{ display: "flex", alignItems: "center", gap: 8, cursor: "pointer", fontWeight: 700, whiteSpace: "nowrap" }}>
            <input
              type="checkbox"
              checked=${allowSelfCheckIn}
              onChange=${(e) => setAllowSelfCheckIn(e.target.checked)}
              style=${{ width: 20, height: 20 }}
            />
            <span>${allowSelfCheckIn ? "Ya" : "Tidak"}</span>
          </label>
        </div>
      </div>

      <div className="card">
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 10, marginBottom: 10 }}>
          <div>
            <h3 style=${{ margin: 0 }}>Daftar Shift & Waktu PKL (${shifts.length})</h3>
            <p className="muted" style=${{ margin: "2px 0 0", fontSize: 12 }}>
              Mendukung shift reguler maupun shift malam lintas hari (mis. 21:00–05:00).
            </p>
          </div>
          <div className="btn-row">
            <button
              type="button"
              className="btn sm"
              onClick=${() => {
                setEditingIdx(null);
                setFormOpen(true);
              }}
            >+ Tambah Shift</button>
            <button
              type="button"
              className="btn outline sm"
              onClick=${() => {
                setShifts(DEFAULT_PKL_PRESETS.map((p) => ({ ...p })));
                onNotify("Preset Shift Pagi, Siang & Malam dimuat. Jangan lupa Simpan.");
              }}
            >Muat Preset</button>
          </div>
        </div>

        ${shifts.length === 0 && html`
          <div style=${{ textAlign: "center", padding: "22px 12px", background: "var(--surface-2)", borderRadius: 12 }}>
            <strong>Belum ada shift PKL</strong>
            <p className="muted" style=${{ fontSize: 13, margin: "4px 0 0" }}>
              Klik "Muat Preset" untuk contoh Shift Pagi / Siang / Malam, atau tambah shift sesuai instansi PKL.
            </p>
          </div>
        `}

        ${shifts.map((shift, idx) => {
          const isOvernight = timeToMinutes(shift.endTime) <= timeToMinutes(shift.startTime);
          return html`
            <div
              key=${`${shift.id}_${idx}`}
              style=${{ padding: 12, border: "1px solid var(--border)", borderRadius: 12, marginBottom: 8, background: "var(--surface)" }}
            >
              <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: 10 }}>
                <div style=${{ minWidth: 0, flex: 1 }}>
                  <div style=${{ display: "flex", alignItems: "center", gap: 6, flexWrap: "wrap" }}>
                    <strong>${shift.name}</strong>
                    ${isOvernight && html`<span className="pill">Shift Malam</span>`}
                  </div>
                  <div className="mono" style=${{ fontSize: 12, color: "var(--primary)", marginTop: 3 }}>
                    Masuk ${shift.startTime} • Terlambat ${">"} ${shift.lateAfterTime} • Pulang ${shift.endTime}
                  </div>
                  <div className="muted" style=${{ fontSize: 12, marginTop: 2 }}>
                    ${formatShiftDays(shift.activeDays)} • ${shift.classes ? shift.classes : "Semua kelas PKL"}
                  </div>
                </div>
                <label style=${{ display: "flex", alignItems: "center", gap: 6, cursor: "pointer", fontSize: 12 }}>
                  <input
                    type="checkbox"
                    checked=${shift.enabled !== false}
                    onChange=${(e) => {
                      const next = shifts.slice();
                      next[idx] = { ...shift, enabled: e.target.checked };
                      setShifts(next);
                    }}
                  />
                  <span>${shift.enabled !== false ? "Aktif" : "Nonaktif"}</span>
                </label>
              </div>
              <div className="btn-row" style=${{ justifyContent: "flex-end", marginTop: 8 }}>
                <button
                  type="button"
                  className="btn outline sm"
                  onClick=${() => {
                    setEditingIdx(idx);
                    setFormOpen(true);
                  }}
                >Edit</button>
                <button
                  type="button"
                  className="btn danger sm"
                  onClick=${() => setShifts((prev) => prev.filter((_, i) => i !== idx))}
                >Hapus</button>
              </div>
            </div>
          `;
        })}
      </div>

      ${isDirty && html`
        <div className="home-banner" style=${{ marginBottom: 12 }}>
          Ada perubahan pengaturan PKL yang belum disimpan.
        </div>
      `}

      <button
        type="button"
        className="btn full"
        disabled=${busy}
        onClick=${handleSaveAll}
      >${busy ? "Menyimpan..." : "Simpan Pengaturan PKL"}</button>

      ${formOpen && html`
        <${PklShiftFormModal}
          initial=${editingIdx != null ? shifts[editingIdx] : null}
          availableClasses=${availableClasses}
          onSave=${(saved) => {
            setShifts((prev) => {
              if (editingIdx != null && editingIdx >= 0 && editingIdx < prev.length) {
                const next = prev.slice();
                next[editingIdx] = saved;
                return next;
              }
              return [...prev, saved];
            });
            setFormOpen(false);
            setEditingIdx(null);
          }}
          onClose=${() => {
            setFormOpen(false);
            setEditingIdx(null);
          }}
        />
      `}
    </div>
  `;
}

function PklShiftFormModal({ initial, availableClasses = [], onSave, onClose }) {
  const [name, setName] = useState(initial?.name || "");
  const [startTime, setStartTime] = useState(initial?.startTime || "07:00");
  const [lateAfterTime, setLateAfterTime] = useState(initial?.lateAfterTime || "07:15");
  const [endTime, setEndTime] = useState(initial?.endTime || "15:00");
  const [days, setDays] = useState(() => parseActiveDays(initial?.activeDays || "1,2,3,4,5,6"));
  const [classes, setClasses] = useState(() => parseClassTokens(initial?.classes || ""));
  const [err, setErr] = useState("");

  const toggleDay = (d) => {
    setDays((prev) => {
      if (prev.includes(d)) {
        return prev.length > 1 ? prev.filter((x) => x !== d) : prev;
      }
      return [...prev, d].sort((a, b) => a - b);
    });
  };

  const toggleClass = (cls) => {
    setClasses((prev) => {
      const exists = prev.some((c) => c.toLowerCase() === cls.toLowerCase());
      return exists ? prev.filter((c) => c.toLowerCase() !== cls.toLowerCase()) : [...prev, cls];
    });
  };

  const submit = () => {
    const cleanName = name.trim();
    if (!cleanName) return setErr("Nama shift wajib diisi.");
    if (!isValidTime(startTime) || !isValidTime(lateAfterTime) || !isValidTime(endTime)) {
      return setErr("Format jam harus HH:mm (contoh 07:00, 14:15, 21:00).");
    }
    onSave({
      id: initial?.id || sanitizeShiftId(cleanName),
      name: cleanName.slice(0, 60),
      startTime: startTime.trim(),
      lateAfterTime: lateAfterTime.trim(),
      endTime: endTime.trim(),
      activeDays: serializeActiveDays(days),
      classes: normalizeClassTokens(classes),
      enabled: initial?.enabled !== false
    });
  };

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>${initial ? "Edit Shift PKL" : "Tambah Shift PKL"}</h3>
        <div className="field">
          <label>Nama Shift</label>
          <input value=${name} onInput=${(e) => { setName(e.target.value); setErr(""); }} placeholder="Mis. Shift Pagi / RS / Apotek" />
        </div>
        <div className="btn-row">
          <div className="field" style=${{ flex: 1, minWidth: 90 }}>
            <label>Mulai</label>
            <input type="time" value=${startTime} onInput=${(e) => { setStartTime(e.target.value); setErr(""); }} />
          </div>
          <div className="field" style=${{ flex: 1, minWidth: 90 }}>
            <label>Terlambat</label>
            <input type="time" value=${lateAfterTime} onInput=${(e) => { setLateAfterTime(e.target.value); setErr(""); }} />
          </div>
          <div className="field" style=${{ flex: 1, minWidth: 90 }}>
            <label>Pulang</label>
            <input type="time" value=${endTime} onInput=${(e) => { setEndTime(e.target.value); setErr(""); }} />
          </div>
        </div>
        <p className="muted" style=${{ fontSize: 12, marginTop: 0 }}>
          Jika jam pulang lebih awal/sama dengan jam mulai, otomatis dihitung sebagai shift malam lintas hari.
        </p>
        <div className="field">
          <label>Hari Aktif</label>
          <div className="chip-row">
            ${ALL_DAY_ENTRIES.map(([num, label]) => html`
              <button
                key=${num}
                type="button"
                className=${`chip ${days.includes(num) ? "active" : ""}`}
                onClick=${() => toggleDay(num)}
              >${label}</button>
            `)}
          </div>
        </div>
        ${availableClasses.length > 0 && html`
          <div className="field">
            <label>${classes.length ? `Khusus Kelas: ${classes.join(", ")}` : "Khusus Kelas (kosong = semua kelas PKL)"}</label>
            <div className="chip-row">
              <button type="button" className=${`chip ${classes.length === 0 ? "active" : ""}`} onClick=${() => setClasses([])}>Semua</button>
              ${availableClasses.map((cls) => {
                const active = classes.some((c) => c.toLowerCase() === cls.toLowerCase());
                return html`
                  <button
                    key=${cls}
                    type="button"
                    className=${`chip ${active ? "active" : ""}`}
                    onClick=${() => toggleClass(cls)}
                  >${cls}</button>
                `;
              })}
            </div>
          </div>
        `}
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <div className="btn-row" style=${{ justifyContent: "flex-end", marginTop: 12 }}>
          <button type="button" className="btn outline sm" onClick=${onClose}>Batal</button>
          <button type="button" className="btn sm" onClick=${submit}>Simpan Shift</button>
        </div>
      </div>
    </div>
  `;
}

export function StudentPklCard({ settings, className, onOpenPklCheckIn }) {
  const shifts = useMemo(
    () => getAvailableShiftsForClass(settings, className, todayDateKey()),
    [settings, className]
  );

  const rangeText = [settings.pklStartDate, settings.pklEndDate].filter(Boolean).join(" s.d. ");

  return html`
    <div className="card soft-primary" style=${{ marginBottom: 14 }}>
      <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, marginBottom: 6 }}>
        <div>
          <strong style=${{ fontSize: 15 }}>Jadwal PKL Aktif</strong>
          ${rangeText && html`<div className="muted" style=${{ fontSize: 12 }}>Periode: ${rangeText}</div>`}
        </div>
        <span className="pill ok">PKL</span>
      </div>
      ${shifts.length === 0 && html`
        <p className="muted" style=${{ fontSize: 13, margin: 0 }}>Tidak ada shift PKL aktif untuk hari ini.</p>
      `}
      ${shifts.map((shift) => html`
        <div
          key=${shift.id}
          style=${{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            gap: 8,
            background: "rgba(255,255,255,0.65)",
            padding: "8px 10px",
            borderRadius: 10,
            marginBottom: 6
          }}
        >
          <div>
            <strong style=${{ fontSize: 13, display: "block" }}>${shift.name}</strong>
            <span className="mono muted" style=${{ fontSize: 12 }}>
              ${shift.startTime}–${shift.endTime} • Batas ${shift.lateAfterTime}
            </span>
          </div>
          <span style=${{ fontSize: 12, fontWeight: 700, color: "var(--primary)" }}>${getShiftStatusLabel(shift)}</span>
        </div>
      `)}
      ${settings.pklAllowStudentSelfCheckIn && shifts.length > 0 && onOpenPklCheckIn && html`
        <button type="button" className="btn full" style=${{ marginTop: 6 }} onClick=${onOpenPklCheckIn}>
          Absen PKL (Pilih Shift)
        </button>
      `}
    </div>
  `;
}

export function StudentPklCheckInModal({
  settings,
  className,
  locationState,
  busy,
  onRequestLocation,
  onSubmit,
  onClose
}) {
  const shifts = useMemo(
    () => getAvailableShiftsForClass(settings, className, todayDateKey()),
    [settings, className]
  );
  const [selectedId, setSelectedId] = useState(shifts[0]?.id || "");
  const [notes, setNotes] = useState("");
  const selectedShift = shifts.find((s) => s.id === selectedId) || shifts[0] || null;
  const computedStatus = selectedShift ? computePklStatus(selectedShift) : "HADIR";

  return html`
    <div className="modal-backdrop" onClick=${() => !busy && onClose()}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>Absensi Mandiri PKL</h3>
        ${shifts.length === 0
          ? html`<p className="muted">Tidak ada shift PKL aktif untuk kelas ${className} hari ini.</p>`
          : html`
              <div>
                <div className="field">
                  <label>Pilih Shift PKL</label>
                  <div className="chip-row">
                    ${shifts.map((shift) => html`
                      <button
                        key=${shift.id}
                        type="button"
                        className=${`chip ${selectedShift?.id === shift.id ? "active" : ""}`}
                        onClick=${() => setSelectedId(shift.id)}
                      >${shift.name} (${shift.startTime})</button>
                    `)}
                  </div>
                </div>
                ${selectedShift && html`
                  <div className="card soft-primary" style=${{ padding: 12, marginBottom: 10 }}>
                    <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8 }}>
                      <div>
                        <strong style=${{ display: "block" }}>${selectedShift.name}</strong>
                        <span className="mono muted" style=${{ fontSize: 12 }}>
                          ${selectedShift.startTime}–${selectedShift.endTime} • Batas ${selectedShift.lateAfterTime}
                        </span>
                      </div>
                      <${StatusBadge} status=${computedStatus} />
                    </div>
                  </div>
                `}
                <div className="card" style=${{ padding: 10, marginBottom: 10 }}>
                  <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8 }}>
                    <span style=${{ fontSize: 12 }}>
                      ${locationState?.locating
                        ? "Mengambil lokasi GPS..."
                        : locationState?.lat != null
                        ? `GPS siap (${Number(locationState.lat).toFixed(4)}, ${Number(locationState.lon).toFixed(4)})`
                        : locationState?.error || "Lokasi GPS belum tersedia (opsional)."}
                    </span>
                    <button type="button" className="btn outline sm" onClick=${onRequestLocation}>Perbarui GPS</button>
                  </div>
                </div>
                <div className="field">
                  <label>Tempat PKL / Catatan (opsional)</label>
                  <textarea
                    rows="2"
                    value=${notes}
                    onInput=${(e) => setNotes(e.target.value)}
                    placeholder="Mis. Apotek Sehat / Klinik Harapan"
                  ></textarea>
                </div>
              </div>
            `}
        <div className="btn-row" style=${{ justifyContent: "flex-end", marginTop: 12 }}>
          <button type="button" className="btn outline sm" disabled=${busy} onClick=${onClose}>Batal</button>
          <button
            type="button"
            className="btn sm"
            disabled=${busy || !selectedShift}
            onClick=${() => selectedShift && onSubmit(selectedShift, notes.trim())}
          >${busy ? "Menyimpan..." : "Simpan Absen PKL"}</button>
        </div>
      </div>
    </div>
  `;
}

export function OfficerPklShiftBar({ shifts, selectedShiftId, onSelectShiftId }) {
  if (!shifts || shifts.length === 0) return null;
  return html`
    <div className="card" style=${{ padding: 12, marginBottom: 12 }}>
      <strong style=${{ fontSize: 13, display: "block", marginBottom: 6 }}>Mode / Shift PKL</strong>
      <div className="chip-row" style=${{ margin: 0 }}>
        <button
          type="button"
          className=${`chip ${!selectedShiftId ? "active" : ""}`}
          onClick=${() => onSelectShiftId("")}
        >Reguler</button>
        ${shifts.map((shift) => html`
          <button
            key=${shift.id}
            type="button"
            className=${`chip ${selectedShiftId === shift.id ? "active" : ""}`}
            onClick=${() => onSelectShiftId(shift.id)}
          >${shift.name} (${shift.startTime}–${shift.endTime})</button>
        `)}
      </div>
    </div>
  `;
}
