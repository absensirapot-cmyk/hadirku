import React, { useMemo, useState } from "https://esm.sh/react@18.3.1";
import { html } from "./components.js";
import {
  CALENDAR_CATEGORIES,
  WEEKDAY_ITEMS,
  countEffectiveAndHolidayDays,
  evaluateDayStatus,
  formatShortDateId,
  formatWeekendSummary,
  getHolidayGreeting,
  isValidDateKey,
  parseCalendarEntries,
  parseWeekendDaysOff,
  serializeCalendarEntries,
  serializeWeekendDaysOff,
  todayKey
} from "./qr-csv.js";

export function TodayScheduleBanner({ settings, noteSuffix = "", showNormal = false }) {
  const today = todayKey();
  const status = useMemo(
    () => evaluateDayStatus(today, settings),
    [today, settings?.weekendDaysOff, settings?.holidaysText]
  );
  const holidayGreeting = useMemo(
    () => getHolidayGreeting(today, settings),
    [today, settings?.weekendDaysOff, settings?.holidaysText]
  );

  if (!holidayGreeting && !status.isHoliday && !status.isEffectiveOverride && !showNormal) return null;

  const isHolidayState = Boolean(holidayGreeting || status.isHoliday);
  const style = isHolidayState
    ? { background: "linear-gradient(120deg, #fef3c7, #ffedd5)", color: "#78350f", border: "1px solid #fcd34d" }
    : status.isEffectiveOverride
    ? { background: "#ecfdf5", color: "#065f46", border: "1px solid #6ee7b7" }
    : { background: "var(--surface-soft, #f1f5f9)", color: "var(--text)", border: "1px solid var(--border)" };

  const icon = holidayGreeting?.isMajorHoliday ? "🎉" : isHolidayState ? "🏖️" : "📅";

  return html`
    <div
      style=${{
        ...style,
        borderRadius: 16,
        padding: "12px 16px",
        marginBottom: 14,
        display: "flex",
        alignItems: "center",
        gap: 12
      }}
    >
      <span
        style=${{
          width: 40,
          height: 40,
          borderRadius: "50%",
          background: "rgba(120, 53, 15, 0.1)",
          display: "grid",
          placeItems: "center",
          fontSize: 20,
          flexShrink: 0
        }}
      >${icon}</span>
      <div style=${{ minWidth: 0, flex: 1 }}>
        ${holidayGreeting ? html`
          <span className="holiday-badge">${holidayGreeting.badge}</span>
          <strong style=${{ display: "block", fontSize: 14.5, marginTop: 3 }}>${holidayGreeting.headline}</strong>
          <span style=${{ fontSize: 12.5, opacity: 0.92, display: "block", marginTop: 2 }}>
            ${holidayGreeting.message}${noteSuffix ? ` • ${noteSuffix}` : ""}
          </span>
          ${Array.isArray(holidayGreeting.items) && holidayGreeting.items.length > 1 && html`
            <div className="holiday-item-list">
              ${holidayGreeting.items.map((item, idx) => html`
                <div key=${idx} className="holiday-item-card">
                  <strong>${item.badge} • ${item.dateRange}</strong>
                  <span>${item.label}</span>
                </div>
              `)}
            </div>
          `}
        ` : html`
          <strong style=${{ display: "block", fontSize: 14 }}>${status.title}</strong>
          <span style=${{ fontSize: 12.5, opacity: 0.9 }}>
            ${status.subtitle}${noteSuffix ? ` • ${noteSuffix}` : ""}
          </span>
        `}
      </div>
    </div>
  `;
}

export function CalendarManager({ settings, busy, onSaveSettings, onNotify }) {
  const today = todayKey();
  const [weekendDays, setWeekendDays] = useState(() => parseWeekendDaysOff(settings?.weekendDaysOff));
  const [entries, setEntries] = useState(() => parseCalendarEntries(settings?.holidaysText));
  const [filterCat, setFilterCat] = useState("ALL");
  const [modalState, setModalState] = useState(null); // null | { existing, defaultCat }

  const previewSettings = useMemo(
    () => ({
      ...settings,
      weekendDaysOff: serializeWeekendDaysOff(weekendDays),
      holidaysText: serializeCalendarEntries(entries)
    }),
    [settings, weekendDays, entries]
  );

  const todayStatus = useMemo(() => evaluateDayStatus(today, previewSettings), [today, previewSettings]);
  const monthCounts = useMemo(
    () => countEffectiveAndHolidayDays(`${today.slice(0, 7)}-01`, today, previewSettings),
    [today, previewSettings]
  );

  const hasChanges =
    previewSettings.weekendDaysOff !== (settings?.weekendDaysOff ?? "6,7") ||
    previewSettings.holidaysText !== (settings?.holidaysText ?? "");

  const filtered = useMemo(
    () => (filterCat === "ALL" ? entries : entries.filter((e) => e.category === filterCat)),
    [entries, filterCat]
  );

  const persist = async (nextWeekend = weekendDays, nextEntries = entries) => {
    await onSaveSettings({
      ...settings,
      weekendDaysOff: serializeWeekendDaysOff(nextWeekend),
      holidaysText: serializeCalendarEntries(nextEntries)
    });
  };

  const toggleDay = (iso) => {
    setWeekendDays((prev) =>
      prev.includes(iso) ? prev.filter((d) => d !== iso) : [...prev, iso].sort((a, b) => a - b)
    );
  };

  const catBadgeStyle = (catId) => {
    if (catId === "HARI_EFEKTIF") return { background: "#dcfce7", color: "#166534" };
    if (catId === "LIBUR_SEMESTER") return { background: "#fef3c7", color: "#92400e" };
    if (catId === "LIBUR_BESAR") return { background: "#fee2e2", color: "#991b1b" };
    return { background: "#e0f2fe", color: "#075985" };
  };

  return html`
    <div>
      <div
        className="card"
        style=${{
          background: todayStatus.isHoliday ? "#fef3c7" : "#ecfdf5",
          borderColor: todayStatus.isHoliday ? "#fcd34d" : "#6ee7b7",
          color: todayStatus.isHoliday ? "#78350f" : "#065f46"
        }}
      >
        <div style=${{ display: "flex", alignItems: "center", gap: 12 }}>
          <span style=${{ fontSize: 28 }}>${todayStatus.isHoliday ? "🏖️" : "📅"}</span>
          <div>
            <div style=${{ fontSize: 12, opacity: 0.85 }}>Status Hari Ini (${today})</div>
            <h3 style=${{ margin: "2px 0", color: "inherit" }}>${todayStatus.title}</h3>
            <p style=${{ margin: 0, fontSize: 13 }}>
              ${todayStatus.subtitle} • Bulan ini s/d hari ini: <strong>${monthCounts.effective}</strong> hari efektif, <strong>${monthCounts.holidays}</strong> hari libur.
            </p>
          </div>
        </div>
      </div>

      <div className="card">
        <h3>Hari Libur Rutin Mingguan</h3>
        <p className="muted" style=${{ fontSize: 13, marginTop: 0 }}>
          Default <strong>Sabtu & Minggu libur</strong>. Klik hari untuk mengaktifkan/menonaktifkan status libur rutin.
        </p>
        <div className="chip-row" style=${{ marginBottom: 10 }}>
          ${WEEKDAY_ITEMS.map((d) => {
            const isOff = weekendDays.includes(d.iso);
            return html`
              <button
                key=${d.iso}
                className=${`chip ${isOff ? "active" : ""}`}
                onClick=${() => toggleDay(d.iso)}
              >${isOff ? `${d.short} • Libur` : d.short}</button>
            `;
          })}
        </div>
        <p style=${{ fontSize: 13, margin: "4px 0 12px", color: "var(--primary)", fontWeight: 600 }}>
          Libur rutin: ${formatWeekendSummary(serializeWeekendDaysOff(weekendDays))}
        </p>
        <div className="btn-row">
          <button className="btn sm outline" onClick=${() => setWeekendDays([6, 7])}>Sabtu & Minggu Libur</button>
          <button className="btn sm outline" onClick=${() => setWeekendDays([7])}>Minggu Saja</button>
          <button className="btn sm outline" onClick=${() => setWeekendDays([])}>Semua Aktif</button>
          <button
            className="btn sm"
            disabled=${busy || !hasChanges}
            onClick=${() => persist(weekendDays, entries)}
          >${busy ? "Menyimpan..." : "Simpan Libur Rutin"}</button>
        </div>
      </div>

      <div className="card">
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 10, marginBottom: 12 }}>
          <div>
            <h3 style=${{ margin: 0 }}>Daftar Hari Libur & Hari Efektif Khusus</h3>
            <p className="muted" style=${{ margin: "2px 0 0", fontSize: 12 }}>
              Tambahkan libur semester, hari besar nasional, libur khusus sekolah, atau override hari efektif (mis. masuk hari Sabtu).
            </p>
          </div>
          <div className="btn-row">
            <button className="btn sm" onClick=${() => setModalState({ existing: null, defaultCat: "LIBUR_SEMESTER" })}>
              + Tambah Jadwal
            </button>
          </div>
        </div>

        <div className="btn-row" style=${{ marginBottom: 12 }}>
          ${Object.values(CALENDAR_CATEGORIES).map((cat) => html`
            <button
              key=${cat.id}
              className="btn sm outline"
              onClick=${() => setModalState({ existing: null, defaultCat: cat.id })}
            >+ ${cat.short}</button>
          `)}
        </div>

        <div className="chip-row" style=${{ marginBottom: 12 }}>
          <button className=${`chip ${filterCat === "ALL" ? "active" : ""}`} onClick=${() => setFilterCat("ALL")}>
            Semua (${entries.length})
          </button>
          ${Object.values(CALENDAR_CATEGORIES).map((cat) => {
            const count = entries.filter((e) => e.category === cat.id).length;
            return html`
              <button
                key=${cat.id}
                className=${`chip ${filterCat === cat.id ? "active" : ""}`}
                onClick=${() => setFilterCat(cat.id)}
              >${cat.short} (${count})</button>
            `;
          })}
        </div>

        ${!filtered.length
          ? html`<p className="muted">Belum ada jadwal libur / hari efektif khusus.</p>`
          : html`
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Tanggal</th>
                    <th>Jenis</th>
                    <th>Keterangan</th>
                    <th>Aksi</th>
                  </tr>
                </thead>
                <tbody>
                  ${filtered.map((entry) => {
                    const cat = CALENDAR_CATEGORIES[entry.category] || CALENDAR_CATEGORIES.LIBUR_KHUSUS;
                    const rangeText =
                      entry.endDate > entry.startDate
                        ? `${formatShortDateId(entry.startDate)} – ${formatShortDateId(entry.endDate)}`
                        : formatShortDateId(entry.startDate);
                    return html`
                      <tr key=${entry.id}>
                        <td className="mono" style=${{ whiteSpace: "nowrap" }}>${rangeText}</td>
                        <td>
                          <span style=${{ ...catBadgeStyle(entry.category), padding: "4px 10px", borderRadius: 999, fontSize: 12, fontWeight: 600, whiteSpace: "nowrap" }}>
                            ${cat.label}
                          </span>
                        </td>
                        <td><strong>${entry.label}</strong></td>
                        <td>
                          <div className="btn-row" style=${{ flexWrap: "nowrap" }}>
                            <button
                              className="btn sm outline"
                              onClick=${() => setModalState({ existing: entry, defaultCat: entry.category })}
                            >Ubah</button>
                            <button
                              className="btn sm danger"
                              disabled=${busy}
                              onClick=${() => {
                                if (confirm(`Hapus jadwal "${entry.label}" (${rangeText})?`)) {
                                  const nextList = entries.filter((x) => x.id !== entry.id);
                                  setEntries(nextList);
                                  persist(weekendDays, nextList);
                                }
                              }}
                            >Hapus</button>
                          </div>
                        </td>
                      </tr>
                    `;
                  })}
                </tbody>
              </table>
            </div>
          `}
      </div>

      ${modalState && html`
        <${CalendarFormModal}
          existing=${modalState.existing}
          defaultCategory=${modalState.defaultCat}
          onClose=${() => setModalState(null)}
          onSave=${(saved) => {
            const nextList = modalState.existing
              ? entries.map((x) => (x.id === modalState.existing.id ? saved : x))
              : [...entries, saved];
            nextList.sort((a, b) => a.startDate.localeCompare(b.startDate) || a.endDate.localeCompare(b.endDate));
            setEntries(nextList);
            setModalState(null);
            persist(weekendDays, nextList);
            onNotify?.(`Jadwal "${saved.label}" disimpan.`);
          }}
        />
      `}
    </div>
  `;
}

function CalendarFormModal({ existing, defaultCategory, onClose, onSave }) {
  const today = todayKey();
  const [category, setCategory] = useState(existing?.category || defaultCategory || "LIBUR_SEMESTER");
  const [label, setLabel] = useState(existing?.label || "");
  const [startDate, setStartDate] = useState(existing?.startDate || today);
  const [endDate, setEndDate] = useState(existing?.endDate || today);
  const [err, setErr] = useState("");

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>${existing ? "Ubah Kalender Sekolah" : "Tambah Hari Libur / Hari Efektif"}</h3>
        <div className="field">
          <label>Jenis Hari</label>
          <select value=${category} onChange=${(e) => setCategory(e.target.value)}>
            ${Object.values(CALENDAR_CATEGORIES).map((c) => html`<option key=${c.id} value=${c.id}>${c.label}</option>`)}
          </select>
        </div>
        <div className="field">
          <label>Keterangan (${label.length}/500 karakter)</label>
          <textarea
            rows=${3}
            maxLength=${500}
            value=${label}
            onInput=${(e) => { setLabel(e.target.value.slice(0, 500)); setErr(""); }}
            placeholder=${category === "HARI_EFEKTIF" ? "Mis. Masuk Khusus / Classmeeting beserta jadwal" : category === "LIBUR_SEMESTER" ? "Mis. Libur Semester Ganjil, masuk kembali tanggal..." : "Mis. Hari Raya / Libur Sekolah beserta info lengkap"}
          ></textarea>
        </div>
        <div className="two-col">
          <div className="field">
            <label>Tanggal Mulai</label>
            <input
              type="date"
              value=${startDate}
              onInput=${(e) => {
                const v = e.target.value;
                setStartDate(v);
                if (endDate < v) setEndDate(v);
                setErr("");
              }}
            />
          </div>
          <div className="field">
            <label>Tanggal Selesai</label>
            <input
              type="date"
              value=${endDate}
              onInput=${(e) => { setEndDate(e.target.value); setErr(""); }}
            />
          </div>
        </div>
        <p className="muted" style=${{ fontSize: 12, marginTop: 0 }}>
          ${category === "HARI_EFEKTIF"
            ? "Override Hari Efektif menandai tanggal ini sebagai hari masuk sekolah meskipun jatuh di hari libur rutin (Sabtu/Minggu)."
            : "Untuk libur 1 hari, samakan tanggal Mulai dan Selesai."}
        </p>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button className="btn outline sm" onClick=${onClose}>Batal</button>
          <button
            className="btn sm"
            onClick=${() => {
              const clean = label.trim();
              if (clean.length < 2) return setErr("Keterangan minimal 2 karakter.");
              if (!isValidDateKey(startDate) || !isValidDateKey(endDate)) return setErr("Format tanggal tidak valid.");
              if (endDate < startDate) return setErr("Tanggal selesai tidak boleh sebelum tanggal mulai.");
              onSave({
                id: existing?.id || `cal_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
                startDate,
                endDate,
                category,
                label: clean
              });
            }}
          >Simpan</button>
        </div>
      </div>
    </div>
  `;
}
