import React, { useState } from "https://esm.sh/react@18.3.1";
import { html } from "./components.js";
import { downloadText } from "./qr-csv.js";
import {
  buildBackupFileName,
  buildBackupJson,
  loadLastBackupLabel,
  parseBackupJson,
  saveLastBackupTimestamp
} from "./backup-utils.js";

export function BackupManagerCard({
  ownerId,
  settings,
  students = [],
  teachers = [],
  subjects = [],
  examSchedules = [],
  officers = [],
  attendance = [],
  busy,
  onRestoreBackup,
  onRefreshData,
  onNotify
}) {
  const [lastBackupLabel, setLastBackupLabel] = useState(() => loadLastBackupLabel(ownerId));
  const [pendingBackup, setPendingBackup] = useState(null);
  const [includeSettings, setIncludeSettings] = useState(true);
  const [includeAttendance, setIncludeAttendance] = useState(true);

  const handleBackup = () => {
    try {
      const json = buildBackupJson({
        settings,
        students,
        teachers,
        subjects,
        examSchedules,
        officers,
        attendance
      });
      const fileName = buildBackupFileName(settings.schoolName);
      downloadText(fileName, json, "application/json;charset=utf-8");
      saveLastBackupTimestamp(ownerId);
      setLastBackupLabel(loadLastBackupLabel(ownerId));
      const total = students.length + teachers.length + subjects.length + examSchedules.length + officers.length + attendance.length;
      onNotify(`Backup diunduh: ${fileName} (${total} data + pengaturan).`);
    } catch (err) {
      onNotify(err?.message || "Gagal membuat file backup.");
    }
  };

  const handlePickBackup = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    try {
      const text = await file.text();
      const parsed = parseBackupJson(text);
      setIncludeSettings(Boolean(parsed.settings));
      setIncludeAttendance(parsed.attendance.length > 0);
      setPendingBackup(parsed);
    } catch (err) {
      onNotify(err?.message || "File backup JSON tidak valid.");
    }
  };

  return html`
    <div className="card">
      <h3>Backup & Update Data</h3>
      <p className="muted" style=${{ fontSize: 12, marginTop: 0 }}>
        Cadangkan seluruh data sekolah ke file JSON atau perbarui/pulihkan dari file backup (kompatibel Android & Web).
      </p>
      <div
        style=${{
          background: "var(--surface-low, #f3f7f8)",
          borderRadius: 12,
          padding: "10px 12px",
          fontSize: 12,
          marginBottom: 12,
          display: "flex",
          flexDirection: "column",
          gap: 3
        }}
      >
        <span>
          <strong>Data saat ini:</strong> ${students.length} siswa • ${teachers.length} guru • ${subjects.length} mapel • ${examSchedules.length} ujian • ${officers.length} petugas • ${attendance.length} absensi
        </span>
        <span className="muted">Backup terakhir: ${lastBackupLabel || "Belum pernah"}</span>
      </div>
      <div className="btn-row" style=${{ marginBottom: 8 }}>
        <button className="btn" style=${{ flex: 1 }} disabled=${busy} onClick=${handleBackup}>
          Backup Data
        </button>
        <label className="btn outline" style=${{ flex: 1, cursor: busy ? "not-allowed" : "pointer", textAlign: "center" }}>
          Update dari Backup
          <input
            type="file"
            accept=".json,application/json,text/plain"
            hidden
            disabled=${busy}
            onChange=${handlePickBackup}
          />
        </label>
      </div>
      <button
        className="btn soft full"
        disabled=${busy}
        onClick=${() => {
          if (onRefreshData) onRefreshData();
        }}
      >
        Update / Segarkan Data dari Server
      </button>

      ${pendingBackup && html`
        <div className="modal-backdrop" onClick=${() => !busy && setPendingBackup(null)}>
          <div className="modal" onClick=${(e) => e.stopPropagation()}>
            <h3>Konfirmasi Update dari Backup</h3>
            <p className="muted" style=${{ fontSize: 13, marginTop: 0 }}>
              <strong>Sekolah:</strong> ${pendingBackup.schoolName || "-"}${pendingBackup.exportedAt ? html`<br /><strong>Tanggal backup:</strong> ${pendingBackup.exportedAt.slice(0, 16).replace("T", " ")}` : null}
            </p>
            <div style=${{ background: "var(--surface-low, #f3f7f8)", borderRadius: 10, padding: "10px 12px", fontSize: 13, marginBottom: 12, lineHeight: 1.6 }}>
              <div>• ${pendingBackup.students.length} siswa</div>
              <div>• ${pendingBackup.teachers.length} guru</div>
              <div>• ${pendingBackup.subjects.length} mata pelajaran</div>
              <div>• ${pendingBackup.examSchedules.length} jadwal ujian</div>
              <div>• ${pendingBackup.officers.length} petugas</div>
              <div>• ${pendingBackup.attendance.length} riwayat absensi</div>
              <div>• Pengaturan sekolah: ${pendingBackup.settings ? "Tersedia" : "Tidak ada"}</div>
            </div>
            ${pendingBackup.settings && html`
              <label style=${{ display: "flex", alignItems: "center", gap: 8, fontSize: 13, marginBottom: 8, cursor: "pointer" }}>
                <input
                  type="checkbox"
                  checked=${includeSettings}
                  onChange=${(e) => setIncludeSettings(e.target.checked)}
                />
                <span>Perbarui pengaturan sekolah (logo, kop, libur, dll.)</span>
              </label>
            `}
            ${pendingBackup.attendance.length > 0 && html`
              <label style=${{ display: "flex", alignItems: "center", gap: 8, fontSize: 13, marginBottom: 10, cursor: "pointer" }}>
                <input
                  type="checkbox"
                  checked=${includeAttendance}
                  onChange=${(e) => setIncludeAttendance(e.target.checked)}
                />
                <span>Perbarui riwayat absensi (${pendingBackup.attendance.length})</span>
              </label>
            `}
            <p style=${{ fontSize: 12, color: "var(--primary)", marginTop: 0 }}>
              Mode aman: data yang sudah ada diperbarui & data baru ditambahkan tanpa menghapus data lain.
            </p>
            <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
              <button className="btn outline" disabled=${busy} onClick=${() => setPendingBackup(null)}>Batal</button>
              <button
                className="btn"
                disabled=${busy}
                onClick=${() => {
                  const target = pendingBackup;
                  onRestoreBackup(
                    target,
                    {
                      includeSettings: includeSettings && Boolean(target.settings),
                      includeAttendance: includeAttendance && target.attendance.length > 0
                    },
                    () => setPendingBackup(null)
                  );
                }}
              >
                Update Sekarang
              </button>
            </div>
          </div>
        </div>
      `}
    </div>
  `;
}
