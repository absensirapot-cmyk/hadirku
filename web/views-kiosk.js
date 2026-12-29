import React, { useEffect, useMemo, useRef, useState } from "https://esm.sh/react@18.3.1";
import { SchoolLogo, html } from "./components.js";
import { TodayScheduleBanner } from "./views-calendar.js";
import { computeStatus, effectiveQr, normalizeQr, nowTimeText, todayKey } from "./qr-csv.js";

function playBeep(kind) {
  try {
    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.connect(gain);
    gain.connect(ctx.destination);
    const freqMap = {
      HADIR: 880,
      TERLAMBAT: 660,
      ALREADY: 440,
      ERROR: 240
    };
    osc.type = kind === "ERROR" ? "sawtooth" : "sine";
    osc.frequency.value = freqMap[kind] || 600;
    gain.gain.setValueAtTime(0.08, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + (kind === "ERROR" ? 0.25 : 0.14));
    osc.start();
    osc.stop(ctx.currentTime + (kind === "ERROR" ? 0.26 : 0.15));
    setTimeout(() => ctx.close().catch(() => {}), 350);
  } catch {}
}

export function KioskView({ settings, students, records, locationState, onRecordKiosk, onExit }) {
  const [clockText, setClockText] = useState(() => nowTimeText());
  const [facing, setFacing] = useState("environment");
  const [manualCode, setManualCode] = useState("");
  const [cameraError, setCameraError] = useState("");
  const [cameraActive, setCameraActive] = useState(false);
  const [flash, setFlash] = useState(null); // { kind, title, name, className, time }
  const [recentScans, setRecentScans] = useState([]);

  const videoRef = useRef(null);
  const streamRef = useRef(null);
  const timerRef = useRef(null);
  const flashTimerRef = useRef(null);
  const cooldownRef = useRef(new Map());
  const busyScanRef = useRef(false);
  const manualInputRef = useRef(null);
  const studentsRef = useRef(students);
  const recordsRef = useRef(records);
  const settingsRef = useRef(settings);

  studentsRef.current = students;
  recordsRef.current = records;
  settingsRef.current = settings;

  const today = todayKey();
  const todayCheckedIn = useMemo(() => {
    const ids = new Set(records.filter((r) => r.dateKey === today).map((r) => r.studentId));
    return ids.size;
  }, [records, today]);

  useEffect(() => {
    const id = setInterval(() => setClockText(nowTimeText()), 15000);
    return () => clearInterval(id);
  }, []);

  const showFlash = (payload) => {
    setFlash(payload);
    clearTimeout(flashTimerRef.current);
    flashTimerRef.current = setTimeout(() => setFlash(null), 2600);
  };

  const processCode = async (rawValue) => {
    const norm = normalizeQr(rawValue).trim();
    if (!norm) return;
    const normLower = norm.toLowerCase();
    const stu = studentsRef.current.find(
      (s) =>
        effectiveQr(s.qrCode, s.nis).toLowerCase() === normLower ||
        String(s.nis || "").toLowerCase() === normLower
    );

    if (!stu) {
      playBeep("ERROR");
      showFlash({
        kind: "ERROR",
        title: "QR Tidak Terdaftar",
        name: `Kode: ${norm.slice(0, 32)}`,
        className: "Pastikan siswa terdaftar di sekolah ini",
        time: nowTimeText()
      });
      return;
    }

    const now = Date.now();
    const lastTs = cooldownRef.current.get(stu.id) || 0;
    if (now - lastTs < 3000 || busyScanRef.current) return;
    cooldownRef.current.set(stu.id, now);

    const tKey = todayKey();
    const existing = recordsRef.current.find((r) => r.studentId === stu.id && r.dateKey === tKey);
    if (existing) {
      playBeep("ALREADY");
      const entry = {
        id: `${stu.id}_${now}`,
        name: stu.name,
        className: stu.className,
        status: existing.status,
        note: "Sudah absen",
        time: existing.timeText || nowTimeText()
      };
      setRecentScans((prev) => [entry, ...prev].slice(0, 8));
      showFlash({
        kind: "ALREADY",
        title: "Sudah Absen Hari Ini",
        name: stu.name,
        className: `${stu.className} • Tercatat ${existing.status} (${existing.timeText || ""})`,
        time: nowTimeText()
      });
      return;
    }

    const status = computeStatus(settingsRef.current);
    const timeNow = nowTimeText();
    busyScanRef.current = true;
    try {
      await onRecordKiosk(stu, status, locationState);
      playBeep(status);
      const entry = {
        id: `${stu.id}_${now}`,
        name: stu.name,
        className: stu.className,
        status,
        note: "Baru tercatat",
        time: timeNow
      };
      setRecentScans((prev) => [entry, ...prev].slice(0, 8));
      showFlash({
        kind: status,
        title: status === "TERLAMBAT" ? "TERLAMBAT" : "HADIR",
        name: stu.name,
        className: `${stu.className} • NIPD ${stu.nis}`,
        time: timeNow
      });
    } catch (e) {
      playBeep("ERROR");
      showFlash({
        kind: "ERROR",
        title: "Gagal Menyimpan",
        name: stu.name,
        className: e?.message || "Periksa koneksi internet",
        time: timeNow
      });
    } finally {
      busyScanRef.current = false;
    }
  };

  const stopCamera = () => {
    clearInterval(timerRef.current);
    timerRef.current = null;
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    setCameraActive(false);
  };

  useEffect(() => {
    let cancelled = false;
    const startCamera = async () => {
      stopCamera();
      setCameraError("");
      if (!navigator.mediaDevices?.getUserMedia) {
        setCameraError("Browser tidak mengizinkan akses kamera. Gunakan input NIPD / scanner USB di bawah.");
        return;
      }
      if (!("BarcodeDetector" in window)) {
        setCameraError("Scan kamera otomatis memerlukan Chrome/Edge terbaru. Gunakan input NIPD atau scanner USB (Enter otomatis).");
        return;
      }
      try {
        const stream = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: facing }
        });
        if (cancelled) {
          stream.getTracks().forEach((t) => t.stop());
          return;
        }
        streamRef.current = stream;
        setCameraActive(true);
        const video = videoRef.current;
        if (video) {
          video.srcObject = stream;
          await video.play();
          const detector = new window.BarcodeDetector({ formats: ["qr_code"] });
          timerRef.current = setInterval(async () => {
            if (!videoRef.current || videoRef.current.readyState < 2) return;
            try {
              const codes = await detector.detect(videoRef.current);
              if (codes.length && codes[0].rawValue) {
                processCode(codes[0].rawValue);
              }
            } catch {}
          }, 300);
        }
      } catch {
        setCameraError("Izin kamera ditolak atau kamera sedang dipakai aplikasi lain.");
      }
    };
    startCamera();
    return () => {
      cancelled = true;
      stopCamera();
      clearTimeout(flashTimerRef.current);
    };
  }, [facing]);

  const submitManual = (e) => {
    e?.preventDefault();
    if (!manualCode.trim()) return;
    processCode(manualCode.trim());
    setManualCode("");
    manualInputRef.current?.focus();
  };

  return html`
    <div className="kiosk-shell">
      <header className="kiosk-header">
        <div className="kiosk-brand">
          <${SchoolLogo} logoDataUrl=${settings.logoDataUrl} schoolName=${settings.schoolName} size=${40} rounded=${10} />
          <div>
            <strong>Mode Kios Absen Cepat</strong>
            <span>${settings.schoolName || "HadirKu"} • ${today}</span>
          </div>
        </div>
        <div className="kiosk-stats">
          <div className="kiosk-pill">
            <span>Jam</span>
            <strong className="mono">${clockText}</strong>
          </div>
          <div className="kiosk-pill">
            <span>Hari Ini</span>
            <strong className="mono">${todayCheckedIn}/${students.length}</strong>
          </div>
          <button
            className="btn sm outline kiosk-btn-light"
            onClick=${() => setFacing((f) => (f === "environment" ? "user" : "environment"))}
          >Balik Kamera</button>
          <button className="btn sm danger" onClick=${onExit}>Keluar</button>
        </div>
      </header>

      <div style=${{ padding: "0 16px" }}>
        <${TodayScheduleBanner}
          settings=${settings}
          noteSuffix="Kios tetap aktif bila ada kegiatan khusus"
        />
      </div>

      <main className="kiosk-body">
        <section className="kiosk-stage">
          <video
            ref=${videoRef}
            className=${`kiosk-video ${facing === "user" ? "mirror" : ""}`}
            playsInline
            muted
            autoPlay
          ></video>
          <div className="kiosk-reticle">
            <span className="kiosk-reticle-label">
              ${cameraActive ? "Arahkan Kartu QR Siswa ke Kotak" : cameraError || "Menyiapkan kamera..."}
            </span>
          </div>
          ${flash && html`
            <div className=${`kiosk-flash ${flash.kind}`}>
              <div className="kiosk-flash-badge">${flash.title}</div>
              <strong>${flash.name}</strong>
              <span>${flash.className}</span>
              <small className="mono">${flash.time} WIB</small>
            </div>
          `}
        </section>

        <aside className="kiosk-side">
          <form className="kiosk-manual" onSubmit=${submitManual}>
            <label htmlFor="kiosk-nipd-input">Input Manual NIPD / Scanner USB</label>
            <div className="kiosk-manual-row">
              <input
                id="kiosk-nipd-input"
                ref=${manualInputRef}
                value=${manualCode}
                onInput=${(e) => setManualCode(e.target.value)}
                placeholder="Scan atau ketik NIPD lalu Enter..."
                autoComplete="off"
                autoFocus
              />
              <button type="submit" className="btn sm">Catat</button>
            </div>
          </form>

          <div className="kiosk-recent">
            <h3>Scan Terakhir (${recentScans.length})</h3>
            ${!recentScans.length && html`
              <p className="kiosk-empty">Belum ada siswa yang dipindai di sesi ini.</p>
            `}
            <div className="kiosk-recent-list">
              ${recentScans.map((item) => html`
                <div key=${item.id} className="kiosk-recent-item">
                  <div>
                    <strong>${item.name}</strong>
                    <span>${item.className} • ${item.note}</span>
                  </div>
                  <div className="kiosk-recent-meta">
                    <span className=${`badge ${item.status}`}>${item.status}</span>
                    <small className="mono">${item.time}</small>
                  </div>
                </div>
              `)}
            </div>
          </div>
        </aside>
      </main>
    </div>
  `;
}
