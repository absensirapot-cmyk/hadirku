import React, { useEffect, useRef, useState } from "https://esm.sh/react@18.3.1";
import htm from "https://esm.sh/htm@3.1.1";
import { downloadPrintableQrCard, drawQrOnCanvas, effectiveQr, parseDepartments, safeLogoSrc } from "./qr-csv.js";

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

export function NavIcon({ name, active = false, size = 22 }) {
  const stroke = active ? "currentColor" : "currentColor";
  const sw = active ? 2.2 : 1.85;
  const props = {
    width: size,
    height: size,
    viewBox: "0 0 24 24",
    fill: "none",
    stroke,
    strokeWidth: sw,
    strokeLinecap: "round",
    strokeLinejoin: "round",
    "aria-hidden": "true"
  };
  switch (name) {
    case "home":
      return html`<svg ...${props}><path d="M3 10.5 12 3l9 7.5" /><path d="M5 9.5V20a1 1 0 0 0 1 1h4.5v-6h3v6H18a1 1 0 0 0 1-1V9.5" /></svg>`;
    case "checkin":
      return html`<svg ...${props}><path d="M4 8V6a2 2 0 0 1 2-2h2" /><path d="M20 8V6a2 2 0 0 0-2-2h-2" /><path d="M4 16v2a2 2 0 0 0 2 2h2" /><path d="M20 16v2a2 2 0 0 1-2 2h-2" /><path d="M7 12h10" /><rect x="8.5" y="8.5" width="7" height="7" rx="1" strokeDasharray="2 2" /></svg>`;
    case "panel":
      return html`<svg ...${props}><path d="M12 3l7 3v5c0 4.8-3 8.2-7 10-4-1.8-7-5.2-7-10V6l7-3Z" /><path d="m9 12 2 2 4-4" /></svg>`;
    case "reports":
      return html`<svg ...${props}><path d="M4 20V10" /><path d="M10 20V4" /><path d="M16 20v-7" /><path d="M22 20H2" /></svg>`;
    case "history":
      return html`<svg ...${props}><path d="M3 12a9 9 0 1 0 3-6.7L3 8" /><path d="M3 3v5h5" /><path d="M12 7v5l3 2" /></svg>`;
    case "qr":
      return html`<svg ...${props}><rect x="3" y="3" width="7" height="7" rx="1.2" /><rect x="14" y="3" width="7" height="7" rx="1.2" /><rect x="3" y="14" width="7" height="7" rx="1.2" /><path d="M14 14h3v3h-3z" /><path d="M20 14v1" /><path d="M14 20h1" /><path d="M18 18h3v3h-3z" /></svg>`;
    case "exam":
      return html`<svg ...${props}><rect x="3" y="4" width="18" height="17" rx="2.2" /><path d="M8 2v4M16 2v4M3 9h18" /><path d="M8 13h8M8 17h5" /></svg>`;
    case "profile":
      return html`<svg ...${props}><circle cx="12" cy="8" r="4" /><path d="M4 20c1.6-3.8 4.4-6 8-6s6.4 2.2 8 6" /></svg>`;
    case "logout":
      return html`<svg ...${props}><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" /><path d="m16 17 5-5-5-5" /><path d="M21 12H9" /></svg>`;
    case "printer":
      return html`<svg ...${props}><path d="M6 9V3h12v6" /><rect x="3" y="9" width="18" height="9" rx="2" /><path d="M6 15h12v6H6z" /></svg>`;
    case "filter":
      return html`<svg ...${props}><path d="M3 5h18l-7 8v6l-4-2v-4L3 5Z" /></svg>`;
    case "menu":
      return html`<svg ...${props}><circle cx="12" cy="5" r="1.5" /><circle cx="12" cy="12" r="1.5" /><circle cx="12" cy="19" r="1.5" /></svg>`;
    case "mail":
      return html`<svg ...${props}><rect x="3" y="5" width="18" height="14" rx="2" /><path d="m3 7 9 6 9-6" /></svg>`;
    case "send":
      return html`<svg ...${props}><path d="M22 2 11 13" /><path d="M22 2 15 22l-4-9-9-4Z" /></svg>`;
    case "reply":
      return html`<svg ...${props}><polyline points="9 17 4 12 9 7" /><path d="M20 18v-2a4 4 0 0 0-4-4H4" /></svg>`;
    default:
      return html`<svg ...${props}><circle cx="12" cy="12" r="9" /></svg>`;
  }
}

export function SchoolLogo({ logoDataUrl, schoolName = "HadirKu", size = 38, rounded = 11, fallbackText = "H" }) {
  const safe = safeLogoSrc(logoDataUrl);
  if (safe) {
    return html`
      <img
        src=${safe}
        alt=${`Logo ${schoolName}`}
        className="school-logo-img"
        style=${{ width: size, height: size, borderRadius: rounded }}
      />
    `;
  }
  return html`
    <div
      className="sidebar-logo"
      style=${{ width: size, height: size, borderRadius: rounded, fontSize: Math.round(size * 0.42) }}
    >${fallbackText}</div>
  `;
}

export function SchoolLetterhead({ settings }) {
  const schoolLogo = safeLogoSrc(settings?.logoDataUrl);
  const foundationLogo = safeLogoSrc(settings?.foundationLogoDataUrl);
  const schoolName = settings?.schoolName || "SMK Kesehatan Nusantara";
  const header = settings?.letterheadHeader || "";
  const deptText = parseDepartments(settings?.departments).join(" • ");
  const address = settings?.letterheadAddress || "";
  const contact = settings?.letterheadContact || "";
  const leftLogo = schoolLogo || (!schoolLogo && foundationLogo ? foundationLogo : "");
  const leftAlt = schoolLogo ? schoolName : "Yayasan";
  const rightLogo = schoolLogo && foundationLogo ? foundationLogo : "";
  const needSpacer = Boolean(leftLogo && !rightLogo);

  return html`
    <div className="kop-box">
      ${leftLogo && html`<${SchoolLogo} logoDataUrl=${leftLogo} schoolName=${leftAlt} size=${68} rounded=${14} />`}
      <div className="kop-body">
        ${header && html`<div className="kop-header">${header}</div>`}
        <div className="kop-name">${schoolName}</div>
        ${deptText && html`<div className="kop-dept">${deptText}</div>`}
        ${address && html`<p className="kop-meta">${address}</p>`}
        ${contact && html`<p className="kop-meta">${contact}</p>`}
      </div>
      ${rightLogo
        ? html`<${SchoolLogo} logoDataUrl=${rightLogo} schoolName="Yayasan" size=${68} rounded=${14} />`
        : needSpacer
        ? html`<div className="kop-spacer"></div>`
        : null}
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

export function QrCardModal({ student, settings, schoolName, onClose, onNotify }) {
  const cfg = settings || { schoolName: schoolName || "Sekolah" };
  const sName = cfg.schoolName || schoolName || "Sekolah";
  const safeLogo = safeLogoSrc(cfg.logoDataUrl);
  const safeFoundation = safeLogoSrc(cfg.foundationLogoDataUrl);
  const deptText = parseDepartments(cfg.departments).join(" • ");
  const hasBoth = Boolean(safeFoundation && safeLogo);
  const qrValue = effectiveQr(student.qrCode, student.nis);
  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <div className="qr-card" style=${{ marginBottom: 14 }}>
          <div className="qr-card-head">
            <div className=${`qr-head-row ${!hasBoth && (safeLogo || safeFoundation) ? "" : "centered"}`}>
              ${hasBoth
                ? html`
                    <div className="qr-head-row" style=${{ width: "100%", justifyContent: "space-between", textAlign: "center" }}>
                      <${SchoolLogo} logoDataUrl=${safeLogo} schoolName=${sName} size=${42} rounded=${10} />
                      <div style=${{ flex: 1, minWidth: 0 }}>
                        ${cfg.letterheadHeader && html`<div style=${{ fontSize: 9, opacity: 0.9, letterSpacing: "0.4px" }}>${cfg.letterheadHeader}</div>`}
                        <strong style=${{ fontSize: 14 }}>${sName}</strong>
                        ${deptText && html`<div style=${{ fontSize: 9, color: "#fef3c7", fontWeight: 700 }}>${deptText}</div>`}
                        ${cfg.letterheadAddress && html`<div style=${{ fontSize: 9, opacity: 0.85 }}>${cfg.letterheadAddress}</div>`}
                        <span>KARTU ABSENSI SISWA • HADIRKU</span>
                      </div>
                      <${SchoolLogo} logoDataUrl=${safeFoundation} schoolName="Yayasan" size=${42} rounded=${10} />
                    </div>
                  `
                : html`
                    ${(safeLogo || safeFoundation) && html`<${SchoolLogo} logoDataUrl=${safeLogo || safeFoundation} schoolName=${sName} size=${46} rounded=${10} />`}
                    <div>
                      ${cfg.letterheadHeader && html`<div style=${{ fontSize: 10, opacity: 0.9, letterSpacing: "0.4px" }}>${cfg.letterheadHeader}</div>`}
                      <strong>${sName}</strong>
                      ${deptText && html`<div style=${{ fontSize: 10, color: "#fef3c7", fontWeight: 700 }}>${deptText}</div>`}
                      ${cfg.letterheadAddress && html`<div style=${{ fontSize: 10, opacity: 0.85 }}>${cfg.letterheadAddress}</div>`}
                      <span>KARTU ABSENSI SISWA • HADIRKU</span>
                    </div>
                  `}
            </div>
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
            onClick=${async () => {
              await downloadPrintableQrCard(student, cfg);
              onNotify("Kartu QR PNG diunduh.");
            }}
          >Download Kartu QR (PNG)</button>
          <button
            className="btn outline"
            onClick=${async () => {
              const text = `Kartu Absensi HadirKu\nSekolah: ${sName}\nNama: ${student.name}\nKelas: ${student.className}\nNIPD: ${student.nis}\nNISN: ${student.nisn || "-"}\nKode QR: ${qrValue}`;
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

export function JoinSchoolModal({ userEmail, busy, onClose, onJoinOfficer, onJoinStudent, onCheckAutoJoin }) {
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
        ${onCheckAutoJoin && html`
          <div className="card soft-primary" style=${{ padding: 12, marginBottom: 12 }}>
            <p style=${{ margin: "0 0 8px", fontSize: 12, color: "var(--primary-dark)" }}>
              Jika email Google <strong>${userEmail}</strong> sudah didaftarkan oleh Admin sekolah, Anda dapat masuk otomatis tanpa mengetik Kode Sekolah.
            </p>
            <button className="btn sm full" disabled=${busy} onClick=${onCheckAutoJoin}>
              ${busy ? "Memeriksa..." : "Cek Undangan Email Otomatis"}
            </button>
          </div>
        `}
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
