import React, { useEffect, useMemo, useRef, useState } from "https://esm.sh/react@18.3.1";
import { QrCanvas, html } from "./components.js";
import {
  compressLogoFile,
  initials,
  parseClassList,
  safeLogoSrc,
  todayKey
} from "./qr-csv.js";

const DURATION_OPTIONS = [
  [30, "30 mnt"],
  [60, "1 jam"],
  [120, "2 jam"],
  [240, "4 jam"]
];

export function ShowQrSessionModal({
  ws,
  students = [],
  qrSessions = [],
  records = [],
  currentUid = "",
  busy = false,
  onCreateSession,
  onRotateSession,
  onUpdateOptions,
  onCloseSession,
  onClose
}) {
  const today = todayKey();
  const [nowMs, setNowMs] = useState(Date.now());
  useEffect(() => {
    const t = setInterval(() => setNowMs(Date.now()), 15000);
    return () => clearInterval(t);
  }, []);

  const scopedClasses = useMemo(
    () => (ws.isClassScoped ? parseClassList(ws.assignedClass) : []),
    [ws.isClassScoped, ws.assignedClass]
  );
  const classOptions = useMemo(() => {
    if (ws.isClassScoped && scopedClasses.length) return scopedClasses;
    const set = new Set();
    students.forEach((s) => {
      const c = String(s.className || "").trim();
      if (c) set.add(c);
    });
    return ["ALL", ...Array.from(set).sort()];
  }, [ws.isClassScoped, scopedClasses, students]);

  const activeSession = useMemo(() => {
    const live = qrSessions.filter(
      (s) => s.active && s.dateKey === today && (!s.expiresAtMs || Number(s.expiresAtMs) > nowMs)
    );
    return live.find((s) => s.createdByUid === currentUid) || live[0] || null;
  }, [qrSessions, currentUid, today, nowMs]);

  const [targetClass, setTargetClass] = useState(classOptions[0] || "ALL");
  const [requireGps, setRequireGps] = useState(false);
  const [durationMinutes, setDurationMinutes] = useState(120);

  useEffect(() => {
    if (activeSession) {
      if (activeSession.targetClass) setTargetClass(activeSession.targetClass);
      setRequireGps(Boolean(activeSession.requireGps));
    }
  }, [activeSession?.sessionId || activeSession?.id, activeSession?.targetClass, activeSession?.requireGps]);

  const sessionId = activeSession ? (activeSession.sessionId || activeSession.id) : "";
  const qrPayload = activeSession
    ? `HADIRKU_CHECKIN:${activeSession.ownerId}:${sessionId}:${activeSession.token}`
    : "";

  const checkedInCount = useMemo(() => {
    if (!sessionId) return 0;
    return records.filter((r) => r.dateKey === today && r.qrSessionId === sessionId).length;
  }, [records, sessionId, today]);

  const expiryText = useMemo(() => {
    const exp = Number(activeSession?.expiresAtMs || 0);
    if (!exp) return "-";
    const d = new Date(exp);
    const hh = String(d.getHours()).padStart(2, "0");
    const mm = String(d.getMinutes()).padStart(2, "0");
    const remain = Math.max(0, Math.floor((exp - nowMs) / 60000));
    return `${hh}:${mm} WIB (${remain} mnt lagi)`;
  }, [activeSession?.expiresAtMs, nowMs]);

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" style=${{ maxWidth: 480 }} onClick=${(e) => e.stopPropagation()}>
        <div className="sheet-handle"></div>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: 10, marginBottom: 12 }}>
          <div>
            <h3 style=${{ marginBottom: 2 }}>Tampilkan QR Absensi</h3>
            <p className="muted" style=${{ fontSize: 13 }}>Siswa scan kode QR ini langsung dari akun mereka.</p>
          </div>
          <button type="button" className="btn outline sm" onClick=${onClose}>Tutup</button>
        </div>

        <div className="field">
          <label>Sasaran Kelas</label>
          <div className="chip-row">
            ${classOptions.map((cls) => html`
              <button
                key=${cls}
                type="button"
                className=${`chip ${targetClass.toLowerCase() === cls.toLowerCase() ? "active" : ""}`}
                onClick=${() => {
                  setTargetClass(cls);
                  if (activeSession) onUpdateOptions(activeSession, { targetClass: cls, requireGps, durationMinutes });
                }}
              >${cls === "ALL" ? "Semua Kelas" : cls}</button>
            `)}
          </div>
        </div>

        <div className="field">
          <label>Masa Berlaku Sesi</label>
          <div className="chip-row">
            ${DURATION_OPTIONS.map(([mins, label]) => html`
              <button
                key=${mins}
                type="button"
                className=${`chip ${durationMinutes === mins ? "active" : ""}`}
                onClick=${() => setDurationMinutes(mins)}
              >${label}</button>
            `)}
          </div>
        </div>

        <label style=${{ display: "flex", alignItems: "center", gap: 10, padding: "10px 12px", borderRadius: 12, background: "var(--surface-2, #f1f5f9)", marginBottom: 14, cursor: "pointer" }}>
          <input
            type="checkbox"
            checked=${requireGps}
            onChange=${(e) => {
              const checked = e.target.checked;
              setRequireGps(checked);
              if (activeSession) onUpdateOptions(activeSession, { targetClass, requireGps: checked, durationMinutes });
            }}
          />
          <div>
            <strong style=${{ display: "block", fontSize: 13 }}>Wajib GPS dalam radius sekolah</strong>
            <span className="muted" style=${{ fontSize: 12 }}>
              ${requireGps ? "Siswa harus berada di area sekolah" : "Siswa bisa absen selama memiliki QR ini"}
            </span>
          </div>
        </label>

        ${!activeSession
          ? html`
              <div className="card" style=${{ textAlign: "center", padding: "24px 16px" }}>
                <p className="muted" style=${{ marginBottom: 12 }}>Belum ada sesi QR aktif hari ini. Buat sesi baru agar siswa bisa langsung memindai layar ini.</p>
                <button
                  type="button"
                  className="btn full"
                  disabled=${busy}
                  onClick=${() => onCreateSession({ targetClass, requireGps, durationMinutes })}
                >${busy ? "Membuat QR..." : "Tampilkan QR Sekarang"}</button>
              </div>
            `
          : html`
              <div style=${{ textAlign: "center", background: "#fff", border: "1px solid var(--border)", borderRadius: 18, padding: 16, marginBottom: 12 }}>
                <${QrCanvas} value=${qrPayload} size=${240} />
                <div style=${{ marginTop: 10, fontWeight: 700, color: "#0f172a" }}>
                  ${String(activeSession.targetClass || "ALL").toUpperCase() === "ALL" ? "Semua Kelas" : `Kelas ${activeSession.targetClass}`} • ${activeSession.dateKey}
                </div>
                <div className="mono" style=${{ fontSize: 11, color: "#475569", marginTop: 2 }}>Token: ${activeSession.token}</div>
              </div>

              <div className="kpi-grid" style=${{ gridTemplateColumns: "1fr 1fr", marginBottom: 12 }}>
                <div className="kpi green">
                  <div className="val">${checkedInCount}</div>
                  <div className="lbl">Siswa sudah scan</div>
                </div>
                <div className="kpi">
                  <div className="val" style=${{ fontSize: 14 }}>${expiryText}</div>
                  <div className="lbl">Berlaku s/d</div>
                </div>
              </div>

              <div className="btn-row">
                <button
                  type="button"
                  className="btn"
                  style=${{ flex: 1 }}
                  disabled=${busy}
                  onClick=${() => onRotateSession(activeSession, durationMinutes)}
                >Perbarui QR</button>
                <button
                  type="button"
                  className="btn danger"
                  style=${{ flex: 1 }}
                  disabled=${busy}
                  onClick=${() => onCloseSession(activeSession)}
                >Tutup Sesi</button>
              </div>
            `}
      </div>
    </div>
  `;
}

export function StudentScanQrModal({
  locationState,
  busy = false,
  onRequestLocation,
  onScanQr,
  onClose
}) {
  const [manualCode, setManualCode] = useState("");
  const [scanActive, setScanActive] = useState(false);
  const [cameraError, setCameraError] = useState("");
  const [resultMsg, setResultMsg] = useState(null); // { ok, text }
  const videoRef = useRef(null);
  const streamRef = useRef(null);
  const timerRef = useRef(null);
  const lastCodeRef = useRef({ code: "", ts: 0 });
  const busyRef = useRef(busy);
  busyRef.current = busy;

  const stopCamera = () => {
    clearInterval(timerRef.current);
    timerRef.current = null;
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    setScanActive(false);
  };

  useEffect(() => () => stopCamera(), []);

  const submitPayload = async (raw) => {
    const trimmed = String(raw || "").trim();
    if (!trimmed || busyRef.current) return;
    setResultMsg(null);
    try {
      const rec = await onScanQr(trimmed);
      if (rec) {
        setResultMsg({ ok: true, text: `Berhasil absen! Status ${rec.status} pukul ${rec.timeText}.` });
        setManualCode("");
      }
    } catch (e) {
      setResultMsg({ ok: false, text: e?.message || "Gagal mencatat absensi dari QR." });
    }
  };

  const startCamera = async () => {
    stopCamera();
    setCameraError("");
    if (!("BarcodeDetector" in window)) {
      setCameraError("Browser ini belum mendukung scan QR otomatis. Gunakan Chrome/Edge atau tempel kode QR di bawah.");
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } });
      streamRef.current = stream;
      setScanActive(true);
      setTimeout(async () => {
        const video = videoRef.current;
        if (!video) return;
        video.srcObject = stream;
        await video.play();
        const detector = new window.BarcodeDetector({ formats: ["qr_code"] });
        timerRef.current = setInterval(async () => {
          try {
            const codes = await detector.detect(video);
            if (codes.length && codes[0].rawValue) {
              const raw = codes[0].rawValue;
              const now = Date.now();
              if (raw !== lastCodeRef.current.code || now - lastCodeRef.current.ts > 4000) {
                lastCodeRef.current = { code: raw, ts: now };
                submitPayload(raw);
              }
            }
          } catch {}
        }, 350);
      }, 60);
    } catch (e) {
      setCameraError(`Kamera gagal dibuka: ${e.message}`);
    }
  };

  return html`
    <div className="modal-backdrop" onClick=${() => { stopCamera(); onClose(); }}>
      <div className="modal" style=${{ maxWidth: 480 }} onClick=${(e) => e.stopPropagation()}>
        <div className="sheet-handle"></div>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: 10, marginBottom: 12 }}>
          <div>
            <h3 style=${{ marginBottom: 2 }}>Scan QR Petugas</h3>
            <p className="muted" style=${{ fontSize: 13 }}>Arahkan kamera ke QR absensi di layar petugas.</p>
          </div>
          <button type="button" className="btn outline sm" onClick=${() => { stopCamera(); onClose(); }}>Tutup</button>
        </div>

        <div className="card" style=${{ padding: "10px 12px", marginBottom: 12, display: "flex", alignItems: "center", justifyContent: "space-between", gap: 8 }}>
          <span style=${{ fontSize: 13 }}>
            ${locationState?.locating
              ? "Mencari lokasi GPS..."
              : locationState?.lat != null && locationState?.withinRadius
              ? `Dalam radius sekolah (${Math.round(locationState.distanceMeters || 0)} m)`
              : locationState?.lat != null
              ? `Di luar radius sekolah (${Math.round(locationState.distanceMeters || 0)} m)`
              : "GPS belum aktif (opsional kecuali diwajibkan)"}
          </span>
          <button type="button" className="btn outline sm" onClick=${onRequestLocation}>Perbarui</button>
        </div>

        <div style=${{ marginBottom: 12 }}>
          ${scanActive
            ? html`
                <div style=${{ position: "relative", borderRadius: 14, overflow: "hidden", background: "#000", marginBottom: 8 }}>
                  <video ref=${videoRef} playsInline muted style=${{ width: "100%", maxHeight: 260, objectFit: "cover", display: "block" }}></video>
                </div>
                <button type="button" className="btn outline full" onClick=${stopCamera}>Hentikan Kamera</button>
              `
            : html`
                <button type="button" className="btn full" onClick=${startCamera}>Aktifkan Kamera Scanner</button>
              `}
          ${cameraError && html`<p style=${{ color: "var(--danger)", fontSize: 12, marginTop: 6 }}>${cameraError}</p>`}
        </div>

        ${resultMsg && html`
          <div
            className="card"
            style=${{
              padding: "10px 12px",
              marginBottom: 12,
              background: resultMsg.ok ? "#dcfce7" : "#fee2e2",
              color: resultMsg.ok ? "#166534" : "#991b1b",
              fontSize: 13,
              fontWeight: 600
            }}
          >${resultMsg.text}</div>
        `}

        <div className="field">
          <label>Atau tempel kode QR secara manual</label>
          <input
            value=${manualCode}
            onInput=${(e) => setManualCode(e.target.value)}
            placeholder="HADIRKU_CHECKIN:..."
          />
        </div>
        <button
          type="button"
          className="btn full"
          disabled=${!manualCode.trim() || busy}
          onClick=${() => submitPayload(manualCode)}
        >${busy ? "Memverifikasi..." : "Kirim Absensi"}</button>
      </div>
    </div>
  `;
}

export function StaffProfilePhotoModal({
  userName = "",
  userEmail = "",
  roleLabel = "",
  photoUrl = "",
  busy = false,
  onSave,
  onNotify,
  onClose
}) {
  const [draft, setDraft] = useState(photoUrl || "");
  const [urlInput, setUrlInput] = useState(
    String(photoUrl || "").startsWith("https://") ? photoUrl : ""
  );
  const safeDraft = safeLogoSrc(draft);

  const handleFile = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const dataUrl = await compressLogoFile(file, 200);
      setDraft(dataUrl);
      setUrlInput("");
    } catch (err) {
      if (onNotify) onNotify(err?.message || "Gagal memproses foto profil.");
    }
    e.target.value = "";
  };

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" style=${{ maxWidth: 440 }} onClick=${(e) => e.stopPropagation()}>
        <div className="sheet-handle"></div>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: 10, marginBottom: 14 }}>
          <div>
            <h3 style=${{ marginBottom: 2 }}>Foto Profil Petugas</h3>
            <p className="muted" style=${{ fontSize: 13 }}>${roleLabel}${userEmail ? ` • ${userEmail}` : ""}</p>
          </div>
          <button type="button" className="btn outline sm" onClick=${onClose}>Tutup</button>
        </div>

        <div style=${{ display: "flex", alignItems: "center", gap: 14, marginBottom: 16 }}>
          ${safeDraft
            ? html`<img src=${safeDraft} alt=${userName} style=${{ width: 72, height: 72, borderRadius: "50%", objectFit: "cover", border: "2px solid var(--border)", flexShrink: 0 }} />`
            : html`<div className="avatar" style=${{ width: 72, height: 72, fontSize: 24, flexShrink: 0 }}>${initials(userName || "P")}</div>`}
          <div style=${{ minWidth: 0 }}>
            <strong style=${{ display: "block", fontSize: 16 }}>${userName || "Pengguna"}</strong>
            <div className="muted" style=${{ fontSize: 13 }}>Foto akan tampil di Beranda dan daftar Pengguna Sedang Login (Web & Android).</div>
          </div>
        </div>

        <div className="btn-row" style=${{ marginBottom: 12 }}>
          <label className="btn outline sm" style=${{ cursor: "pointer", flex: 1, textAlign: "center" }}>
            Pilih Foto
            <input type="file" accept="image/png,image/jpeg,image/webp" onChange=${handleFile} style=${{ display: "none" }} />
          </label>
          <button
            type="button"
            className="btn outline sm"
            disabled=${!draft}
            onClick=${() => {
              setDraft("");
              setUrlInput("");
            }}
          >Hapus Foto</button>
        </div>

        <div className="field">
          <label>Atau tempel URL foto (https://...)</label>
          <input
            value=${urlInput}
            onInput=${(e) => {
              const raw = e.target.value;
              setUrlInput(raw);
              const clean = safeLogoSrc(raw);
              if (clean.startsWith("https://")) setDraft(clean);
            }}
            placeholder="https://example.com/foto.jpg"
          />
        </div>

        <button
          type="button"
          className="btn full"
          disabled=${busy}
          onClick=${() => {
            const finalUrl = urlInput.trim() ? safeLogoSrc(urlInput.trim()) : draft;
            onSave(finalUrl);
          }}
        >${busy ? "Menyimpan..." : "Simpan Foto Profil"}</button>
      </div>
    </div>
  `;
}
