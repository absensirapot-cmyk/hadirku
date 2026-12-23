import React, { useEffect, useRef, useState } from "https://esm.sh/react@18.3.1";
import htm from "https://esm.sh/htm@3.1.1";
import { downloadPrintableQrCard, drawQrOnCanvas, effectiveQr } from "./qr-csv.js";

export const html = htm.bind(React.createElement);

export function AttendanceRing({ percent, label = "Hadir" }) {
  const clamped = Math.min(100, Math.max(0, Math.round(percent || 0)));
  return html`
    <div
      className="ring-wrap"
      style=${{ background: `conic-gradient(#fef3c7 ${clamped}%, rgba(255,255,255,0.22) 0%)` }}
    >
      <div className="ring-inner">
        <strong>${clamped}%</strong>
        <span>${label}</span>
      </div>
    </div>
  `;
}

export function StatusBadge({ status }) {
  return html`<span className=${`badge ${status}`}>${status}</span>`;
}

export function VerificationPills({ qr, gps, face }) {
  return html`
    <div className="pills">
      <span className=${`pill ${qr ? "ok" : ""}`}>${qr ? "✓ QR" : "QR"}</span>
      <span className=${`pill ${gps ? "ok" : ""}`}>${gps ? "✓ GPS" : "GPS"}</span>
      <span className=${`pill ${face ? "ok" : ""}`}>${face ? "✓ Wajah" : "Wajah"}</span>
    </div>
  `;
}

export function QrCanvas({ value, size = 210 }) {
  const ref = useRef(null);
  useEffect(() => {
    if (ref.current) drawQrOnCanvas(ref.current, value, size);
  }, [value, size]);
  return html`<canvas ref=${ref} width=${size} height=${size}></canvas>`;
}

export function CampusMap({
  schoolLat,
  schoolLon,
  schoolName,
  radiusMeters,
  userLat,
  userLon,
  allowPick = false,
  onPickSchool
}) {
  const boxRef = useRef(null);
  const mapRef = useRef(null);
  const layersRef = useRef({});
  const pickCbRef = useRef(onPickSchool);
  pickCbRef.current = onPickSchool;

  useEffect(() => {
    if (!boxRef.current || !window.L || mapRef.current) return;
    const L = window.L;
    const map = L.map(boxRef.current).setView([schoolLat, schoolLon], 16);
    L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
      attribution: "&copy; OpenStreetMap"
    }).addTo(map);
    if (allowPick) {
      map.on("click", (e) => {
        if (pickCbRef.current) pickCbRef.current(e.latlng.lat, e.latlng.lng);
      });
    }
    mapRef.current = map;
    return () => {
      map.remove();
      mapRef.current = null;
    };
  }, [allowPick]);

  useEffect(() => {
    const map = mapRef.current;
    const L = window.L;
    if (!map || !L) return;
    Object.values(layersRef.current).forEach((lyr) => { try { map.removeLayer(lyr); } catch {} });
    layersRef.current = {};

    layersRef.current.school = L.marker([schoolLat, schoolLon]).addTo(map).bindPopup(schoolName || "Sekolah");
    layersRef.current.circle = L.circle([schoolLat, schoolLon], {
      radius: Math.max(20, Number(radiusMeters) || 150),
      color: "#0f5c6e",
      fillColor: "#cdeff4",
      fillOpacity: 0.32
    }).addTo(map);

    if (Number.isFinite(userLat) && Number.isFinite(userLon)) {
      layersRef.current.user = L.circleMarker([userLat, userLon], {
        radius: 8,
        color: "#ffffff",
        weight: 2,
        fillColor: "#15803d",
        fillOpacity: 0.95
      }).addTo(map).bindPopup("Lokasi Saya");
    }
    map.setView([schoolLat, schoolLon], map.getZoom());
  }, [schoolLat, schoolLon, schoolName, radiusMeters, userLat, userLon]);

  return html`<div className="map-box" ref=${boxRef}></div>`;
}

export function QrCardModal({ student, schoolName, onClose, onNotify }) {
  const qrValue = effectiveQr(student.qrCode, student.nis);
  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <div className="qr-card" style=${{ marginBottom: 14 }}>
          <div className="qr-card-head">
            <strong>${schoolName}</strong>
            <span>KARTU ABSENSI SISWA • HADIRKU</span>
          </div>
          <div className="qr-box">
            <${QrCanvas} value=${qrValue} size=${200} />
          </div>
          <div className="qr-card-body">
            <h3 style=${{ margin: "4px 0" }}>${student.name}</h3>
            <div style=${{ color: "var(--primary)", fontWeight: 700, marginBottom: 6 }}>${student.className}</div>
            <div className="mono muted">
              NIPD: ${student.nis}${student.nisn ? html`<br />NISN: ${student.nisn}` : null}
            </div>
          </div>
        </div>
        <div className="btn-row" style=${{ justifyContent: "center" }}>
          <button
            className="btn"
            onClick=${() => {
              downloadPrintableQrCard(student, schoolName);
              onNotify("Kartu QR PNG diunduh.");
            }}
          >Download Kartu QR (PNG)</button>
          <button
            className="btn outline"
            onClick=${async () => {
              const text = `Kartu Absensi HadirKu\nNama: ${student.name}\nKelas: ${student.className}\nNIPD: ${student.nis}\nNISN: ${student.nisn || "-"}\nKode QR: ${qrValue}`;
              try {
                await navigator.clipboard.writeText(text);
                onNotify("Data kartu QR disalin.");
              } catch {
                onNotify("Gagal menyalin.");
              }
            }}
          >Salin Data</button>
          <button className="btn soft" onClick=${onClose}>Tutup</button>
        </div>
      </div>
    </div>
  `;
}

export function JoinSchoolModal({ userEmail, busy, onClose, onJoinOfficer, onJoinStudent }) {
  const [mode, setMode] = useState("officer");
  const [code, setCode] = useState("");
  const [nipd, setNipd] = useState("");
  const [nisn, setNisn] = useState("");
  const [err, setErr] = useState("");

  const submit = () => {
    const cleanCode = code.trim().toUpperCase();
    if (cleanCode.length < 4) return setErr("Kode Sekolah minimal 4 karakter.");
    if (mode === "student") {
      if (nipd.trim().length < 3 || nisn.trim().length < 4) {
        return setErr("NIPD dan NISN wajib diisi lengkap.");
      }
      setErr("");
      onJoinStudent(cleanCode, nipd.trim(), nisn.trim());
    } else {
      setErr("");
      onJoinOfficer(cleanCode);
    }
  };

  return html`
    <div className="modal-backdrop" onClick=${() => !busy && onClose()}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>Gabung Sekolah</h3>
        <div className="chip-row">
          <button className=${`chip ${mode === "officer" ? "active" : ""}`} onClick=${() => { setMode("officer"); setErr(""); }}>Petugas</button>
          <button className=${`chip ${mode === "student" ? "active" : ""}`} onClick=${() => { setMode("student"); setErr(""); }}>Siswa</button>
        </div>
        <p className="muted" style=${{ fontSize: 13, marginTop: 0 }}>
          ${mode === "student"
            ? `Masukkan Kode Sekolah, NIPD, dan NISN untuk menautkan akun Google (${userEmail}) ke profil siswa.`
            : `Masukkan Kode Sekolah dari Admin. Email Google (${userEmail}) harus sudah didaftarkan sebagai petugas.`}
        </p>
        <div className="field">
          <label>Kode Sekolah</label>
          <input value=${code} onInput=${(e) => setCode(e.target.value.toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 12))} placeholder="Mis. HK7M2P" />
        </div>
        ${mode === "student" && html`
          <div className="field">
            <label>NIPD</label>
            <input value=${nipd} onInput=${(e) => setNipd(e.target.value)} placeholder="Mis. 24.25.10.001" />
          </div>
          <div className="field">
            <label>NISN</label>
            <input value=${nisn} onInput=${(e) => setNisn(e.target.value)} placeholder="Mis. 0094701443" />
          </div>
        `}
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button className="btn outline sm" disabled=${busy} onClick=${onClose}>Batal</button>
          <button className="btn sm" disabled=${busy} onClick=${submit}>${busy ? "Menghubungkan..." : "Gabung"}</button>
        </div>
      </div>
    </div>
  `;
}
