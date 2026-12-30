import React, { useState } from "https://esm.sh/react@18.3.1";
import { html } from "./components.js";

export function UnregisteredAccountScreen({
  user,
  busy,
  onRetryCheck,
  onOpenJoin,
  onCreateSchool,
  onSignOut
}) {
  const [showCreate, setShowCreate] = useState(false);
  const [schoolName, setSchoolName] = useState("");
  const [err, setErr] = useState("");

  return html`
    <div className="center-screen">
      <div className="auth-card" style=${{ maxWidth: 460, textAlign: "center" }}>
        <div
          style=${{
            width: 60,
            height: 60,
            borderRadius: "50%",
            background: "var(--danger-soft, #fde8e8)",
            color: "var(--danger, #b42318)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            fontSize: 28,
            fontWeight: 800,
            margin: "0 auto 12px"
          }}
        >!</div>
        <h1 style=${{ fontSize: 21, marginBottom: 6 }}>Akun Belum Terdaftar di Sekolah</h1>
        <p style=${{ fontWeight: 700, color: "var(--primary)", margin: "0 0 8px" }}>
          Halo, ${user?.displayName || user?.email?.split("@")[0] || "Pengguna"}!
        </p>
        <div
          style=${{
            background: "var(--surface-low, #f3f7f8)",
            borderRadius: 10,
            padding: "8px 12px",
            fontSize: 13,
            fontWeight: 600,
            marginBottom: 12,
            wordBreak: "break-word"
          }}
        >
          ${user?.email || "Email tidak tersedia"}
        </div>
        <p className="muted" style=${{ fontSize: 13, lineHeight: 1.5, marginTop: 0, marginBottom: 16 }}>
          Email Google ini belum ditambahkan oleh Admin sekolah mana pun, sehingga belum memiliki akses (tidak masuk sebagai Admin).
          Minta Admin sekolah menambahkan email Anda di Data Siswa, Data Guru, atau Petugas Kelas, lalu tekan <strong>Cek Ulang Akses</strong>.
        </p>
        <div style=${{ display: "flex", flexDirection: "column", gap: 8 }}>
          <button className="btn full" disabled=${busy} onClick=${onRetryCheck}>
            Cek Ulang Akses
          </button>
          <button className="btn outline full" disabled=${busy} onClick=${onOpenJoin}>
            Gabung dengan Kode Sekolah
          </button>
          <button
            className="btn soft full"
            disabled=${busy}
            onClick=${() => { setErr(""); setShowCreate(true); }}
          >
            Buat Sekolah Baru (Khusus Admin)
          </button>
          <button className="btn danger full" disabled=${busy} onClick=${onSignOut}>
            Keluar / Ganti Akun Google
          </button>
        </div>
      </div>

      ${showCreate && html`
        <div className="modal-backdrop" onClick=${() => !busy && setShowCreate(false)}>
          <div className="modal" onClick=${(e) => e.stopPropagation()} style=${{ textAlign: "left" }}>
            <h3>Buat Sekolah Baru</h3>
            <p className="muted" style=${{ fontSize: 13, marginTop: 0 }}>
              Hanya lanjutkan jika Anda adalah Admin sekolah yang ingin membuat sistem absensi baru sendiri.
              Jika Anda siswa, guru, atau petugas, pilih <strong>Batal</strong> lalu minta Admin menambahkan email Anda.
            </p>
            <div className="field">
              <label>Nama Sekolah Resmi</label>
              <input
                value=${schoolName}
                maxLength=${100}
                onInput=${(e) => { setSchoolName(e.target.value); setErr(""); }}
                placeholder="Mis. SMK Negeri 1 Contoh"
              />
            </div>
            ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13, marginTop: -4 }}>${err}</p>`}
            <div className="btn-row" style=${{ justifyContent: "flex-end", marginTop: 12 }}>
              <button className="btn outline" disabled=${busy} onClick=${() => setShowCreate(false)}>Batal</button>
              <button
                className="btn"
                disabled=${busy}
                onClick=${() => {
                  const clean = schoolName.trim();
                  if (clean.length < 3) return setErr("Nama sekolah minimal 3 karakter.");
                  onCreateSchool(clean, () => setShowCreate(false));
                }}
              >
                Buat & Masuk Admin
              </button>
            </div>
          </div>
        </div>
      `}
    </div>
  `;
}
