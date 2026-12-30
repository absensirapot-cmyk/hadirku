import React, { useEffect, useMemo, useRef, useState } from "https://esm.sh/react@18.3.1";
import {
  AttendanceRing,
  CampusMap,
  StatusBadge,
  VerificationPills,
  html
} from "./components.js";
import { TodayScheduleBanner } from "./views-calendar.js";
import { OfficerPklShiftBar } from "./views-pkl.js";
import { computePklStatus, parsePklShifts } from "./pkl-utils.js";
import {
  calculateDistanceMeters,
  computeMethod,
  computeStatus,
  effectiveQr,
  formatDistance,
  initials,
  normalizeQr,
  todayKey
} from "./qr-csv.js";

export function CheckInView({
  settings,
  students,
  records = [],
  locationState,
  busy,
  onRequestLocation,
  onSaveAttendance,
  onOpenStudents,
  onOpenKiosk,
  onOpenShowQr,
  onNotify
}) {
  const [subTab, setSubTab] = useState("qr"); // qr | map | face
  const [selected, setSelected] = useState(null);
  const [qrOk, setQrOk] = useState(false);
  const [faceOk, setFaceOk] = useState(false);
  const [faceStatus, setFaceStatus] = useState("Kamera belum aktif.");
  const [manualInput, setManualInput] = useState("");
  const [pickerOpen, setPickerOpen] = useState(false);
  const [pickerQuery, setPickerQuery] = useState("");
  const [izinQuery, setIzinQuery] = useState("");
  const [izinOpen, setIzinOpen] = useState(false);
  const [izinStatus, setIzinStatus] = useState("IZIN");
  const [izinNotes, setIzinNotes] = useState("");
  const [scanActive, setScanActive] = useState(false);
  const [faceActive, setFaceActive] = useState(false);
  const [lastSaved, setLastSaved] = useState(null); // { name, className, nis, status, time }
  const [selectedPklShiftId, setSelectedPklShiftId] = useState("");

  const qrVideoRef = useRef(null);
  const faceVideoRef = useRef(null);
  const streamRef = useRef(null);
  const timerRef = useRef(null);
  const savedBannerTimerRef = useRef(null);
  const autoSaveCooldownRef = useRef(new Map());
  const autoSaveInFlightRef = useRef(false);

  const studentsRef = useRef(students);
  const recordsRef = useRef(records);
  const settingsRef = useRef(settings);
  const locationStateRef = useRef(locationState);
  const faceOkRef = useRef(faceOk);
  const busyRef = useRef(busy);
  const onSaveRef = useRef(onSaveAttendance);
  const onNotifyRef = useRef(onNotify);
  const selectedPklShiftRef = useRef(null);

  const availablePklShifts = useMemo(() => {
    if (!settings?.pklEnabled) return [];
    return parsePklShifts(settings.pklShiftsJson).filter((s) => s.enabled !== false);
  }, [settings?.pklEnabled, settings?.pklShiftsJson]);

  const selectedPklShift = useMemo(
    () => availablePklShifts.find((s) => s.id === selectedPklShiftId) || null,
    [availablePklShifts, selectedPklShiftId]
  );

  studentsRef.current = students;
  recordsRef.current = records;
  settingsRef.current = settings;
  locationStateRef.current = locationState;
  faceOkRef.current = faceOk;
  busyRef.current = busy;
  onSaveRef.current = onSaveAttendance;
  onNotifyRef.current = onNotify;
  selectedPklShiftRef.current = selectedPklShift;

  useEffect(() => {
    if (!busy) {
      autoSaveInFlightRef.current = false;
    }
  }, [busy]);

  const stopCamera = () => {
    clearInterval(timerRef.current);
    timerRef.current = null;
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    setScanActive(false);
    setFaceActive(false);
  };

  useEffect(() => () => {
    stopCamera();
    clearTimeout(savedBannerTimerRef.current);
  }, []);
  useEffect(() => { stopCamera(); }, [subTab]);

  useEffect(() => {
    if (subTab === "map" && locationState.lat == null && !locationState.locating) {
      onRequestLocation();
    }
  }, [subTab]);

  const locOk = !!locationState.withinRadius;
  const computedStatus = useMemo(
    () => (selectedPklShift ? computePklStatus(selectedPklShift) : computeStatus(settings)),
    [settings, selectedPklShift, selected, qrOk, faceOk]
  );

  const matchStudent = (raw) => {
    const norm = normalizeQr(raw).toLowerCase();
    return studentsRef.current.find(
      (s) =>
        effectiveQr(s.qrCode, s.nis).toLowerCase() === norm ||
        (s.nis || "").toLowerCase() === norm
    );
  };

  const findTodayRecord = (studentId) => {
    const tKey = todayKey();
    return (recordsRef.current || []).find((r) => r.studentId === studentId && r.dateKey === tKey) || null;
  };

  const handleQrFound = (raw, isAutoScan = true) => {
    const cleanRaw = normalizeQr(raw).trim();
    if (!cleanRaw) return;
    const stu = matchStudent(cleanRaw);
    if (!stu) {
      setLastSaved(null);
      onNotifyRef.current(`Kode QR "${cleanRaw}" tidak terdaftar.`);
      return;
    }

    const now = Date.now();
    const lastTs = autoSaveCooldownRef.current.get(stu.id) || 0;
    if (isAutoScan && (now - lastTs < 4000 || autoSaveInFlightRef.current || busyRef.current)) {
      return;
    }

    const existing = findTodayRecord(stu.id);
    if (existing) {
      autoSaveCooldownRef.current.set(stu.id, now);
      setQrOk(false);
      setFaceOk(false);
      setSelected(null);
      const exTime = existing.timeText || "-";
      setLastSaved({
        already: true,
        name: stu.name,
        className: stu.className,
        nis: stu.nis,
        status: existing.status || "HADIR",
        time: exTime
      });
      clearTimeout(savedBannerTimerRef.current);
      savedBannerTimerRef.current = setTimeout(() => setLastSaved(null), 4500);
      onNotifyRef.current(`${stu.name} sudah absen hari ini (${existing.status || "HADIR"} pukul ${exTime}).`);
      return;
    }

    autoSaveCooldownRef.current.set(stu.id, now);
    autoSaveInFlightRef.current = true;
    setSelected(stu);
    setQrOk(true);

    const curSettings = settingsRef.current;
    const curLoc = locationStateRef.current;
    const curLocOk = !!curLoc.withinRadius;
    const curFaceOk = !!faceOkRef.current;
    const activeShift = selectedPklShiftRef.current;
    const status = activeShift ? computePklStatus(activeShift) : computeStatus(curSettings);
    const method = computeMethod(true, curLocOk, curFaceOk);
    const nowTime = new Date().toLocaleTimeString("id-ID", { hour: "2-digit", minute: "2-digit" });

    onSaveRef.current(
      stu,
      {
        status,
        method,
        qrVerified: true,
        locationVerified: curLocOk,
        faceVerified: curFaceOk,
        latitude: curLoc.lat,
        longitude: curLoc.lon,
        distanceMeters: curLoc.distanceMeters,
        notes: activeShift ? `PKL ${activeShift.name} (${activeShift.startTime}–${activeShift.endTime})` : undefined,
        pklShiftId: activeShift?.id,
        pklShiftName: activeShift?.name,
        attendanceType: activeShift ? "PKL" : undefined
      },
      () => {
        autoSaveInFlightRef.current = false;
        setQrOk(false);
        setFaceOk(false);
        setSelected(null);
        setLastSaved({
          already: false,
          name: stu.name,
          className: stu.className,
          nis: stu.nis,
          status,
          time: nowTime
        });
        clearTimeout(savedBannerTimerRef.current);
        savedBannerTimerRef.current = setTimeout(() => setLastSaved(null), 4500);
      }
    );
  };

  const startQrCamera = async () => {
    stopCamera();
    if (!("BarcodeDetector" in window)) {
      return onNotify("Browser belum mendukung scan QR otomatis. Gunakan Chrome/Edge atau ketik NIPD.");
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } });
      streamRef.current = stream;
      setScanActive(true);
      setTimeout(async () => {
        const video = qrVideoRef.current;
        if (!video) return;
        video.srcObject = stream;
        await video.play();
        const detector = new window.BarcodeDetector({ formats: ["qr_code"] });
        let lastCode = "";
        let lastTs = 0;
        timerRef.current = setInterval(async () => {
          try {
            const codes = await detector.detect(video);
            if (codes.length) {
              const raw = codes[0].rawValue;
              if (raw && (raw !== lastCode || Date.now() - lastTs > 3500)) {
                lastCode = raw;
                lastTs = Date.now();
                handleQrFound(raw);
              }
            }
          } catch {}
        }, 350);
      }, 60);
    } catch (e) {
      onNotify(`Kamera gagal dibuka: ${e.message}`);
    }
  };

  const startFaceCamera = async () => {
    stopCamera();
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "user" } });
      streamRef.current = stream;
      setFaceActive(true);
      setFaceStatus("Posisikan wajah di tengah bingkai oval...");
      setTimeout(async () => {
        const video = faceVideoRef.current;
        if (!video) return;
        video.srcObject = stream;
        await video.play();
        if ("FaceDetector" in window) {
          const detector = new window.FaceDetector({ fastMode: true, maxDetectedFaces: 2 });
          timerRef.current = setInterval(async () => {
            try {
              const faces = await detector.detect(video);
              if (faces.length === 1) {
                setFaceStatus("1 wajah terdeteksi jelas. Siap verifikasi!");
              } else if (faces.length > 1) {
                setFaceStatus("Terdeteksi lebih dari 1 wajah. Pastikan hanya 1 siswa.");
              } else {
                setFaceStatus("Wajah belum terdeteksi di dalam oval...");
              }
            } catch {}
          }, 450);
        } else {
          setFaceStatus("Kamera aktif. Pastikan wajah terlihat jelas lalu tekan Verifikasi Wajah.");
        }
      }, 60);
    } catch (e) {
      onNotify(`Kamera depan gagal dibuka: ${e.message}`);
    }
  };

  const savePrimary = () => {
    if (!selected) return onNotify("Pilih siswa atau scan QR terlebih dahulu.");
    const existing = findTodayRecord(selected.id);
    if (existing) {
      return onNotify(`${selected.name} sudah absen hari ini (${existing.status || "HADIR"} pukul ${existing.timeText || "-"}).`);
    }
    const method = computeMethod(qrOk, locOk, faceOk);
    const activeShift = selectedPklShift;
    onSaveAttendance(
      selected,
      {
        status: computedStatus,
        method,
        qrVerified: qrOk,
        locationVerified: locOk,
        faceVerified: faceOk,
        latitude: locationState.lat,
        longitude: locationState.lon,
        distanceMeters: locationState.distanceMeters,
        notes: activeShift ? `PKL ${activeShift.name} (${activeShift.startTime}–${activeShift.endTime})` : undefined,
        pklShiftId: activeShift?.id,
        pklShiftName: activeShift?.name,
        attendanceType: activeShift ? "PKL" : undefined
      },
      () => {
        setQrOk(false);
        setFaceOk(false);
        setSelected(null);
      }
    );
  };

  const saveManualIzin = () => {
    if (!selected) return onNotify("Pilih siswa terlebih dahulu.");
    const existing = findTodayRecord(selected.id);
    if (existing) {
      return onNotify(`${selected.name} sudah absen hari ini (${existing.status || "HADIR"} pukul ${existing.timeText || "-"}). Ubah status lewat menu Riwayat jika diperlukan.`);
    }
    const activeShift = selectedPklShift;
    const rawNote = izinNotes.trim();
    const mergedNote = activeShift
      ? `PKL ${activeShift.name} (${activeShift.startTime}–${activeShift.endTime})${rawNote ? ` • ${rawNote}` : ""}`
      : rawNote;
    onSaveAttendance(
      selected,
      {
        status: izinStatus,
        method: "MANUAL",
        qrVerified: false,
        locationVerified: false,
        faceVerified: false,
        notes: mergedNote,
        pklShiftId: activeShift?.id,
        pklShiftName: activeShift?.name,
        attendanceType: activeShift ? "PKL" : undefined
      },
      () => {
        setIzinOpen(false);
        setIzinNotes("");
        setSelected(null);
      }
    );
  };

  const filteredPicker = useMemo(() => {
    const q = pickerQuery.trim().toLowerCase();
    return students.filter(
      (s) =>
        !q ||
        (s.name || "").toLowerCase().includes(q) ||
        (s.nis || "").toLowerCase().includes(q) ||
        (s.nisn || "").toLowerCase().includes(q) ||
        (s.className || "").toLowerCase().includes(q)
    );
  }, [students, pickerQuery]);

  const filteredIzinStudents = useMemo(() => {
    const q = izinQuery.trim().toLowerCase();
    return students.filter(
      (s) =>
        !q ||
        (s.name || "").toLowerCase().includes(q) ||
        (s.nis || "").toLowerCase().includes(q) ||
        (s.nisn || "").toLowerCase().includes(q) ||
        (s.className || "").toLowerCase().includes(q)
    );
  }, [students, izinQuery]);

  return html`
    <div>
      <div className="page-header">
        <div>
          <h2>Absensi Siswa</h2>
          <p>Verifikasi multi-faktor lewat QR Code NIPD, Peta GPS Geofence, dan Kamera Wajah.</p>
        </div>
        <div className="btn-row">
          ${onOpenShowQr && html`
            <button className="btn sm" onClick=${onOpenShowQr}>
              Tampilkan QR
            </button>
          `}
          ${onOpenKiosk && html`
            <button className="btn sm soft" disabled=${!students.length} onClick=${onOpenKiosk}>
              Mode Kios
            </button>
          `}
          <button className="btn outline sm" disabled=${!students.length} onClick=${() => setIzinOpen(true)}>
            Catat Izin / Sakit / Alpa
          </button>
        </div>
      </div>

      <${TodayScheduleBanner}
        settings=${settings}
        noteSuffix="Absensi tetap dapat dicatat bila ada kegiatan khusus"
      />

      ${availablePklShifts.length > 0 && html`
        <${OfficerPklShiftBar}
          shifts=${availablePklShifts}
          selectedShiftId=${selectedPklShiftId}
          onSelectShiftId=${setSelectedPklShiftId}
        />
      `}

      <div className="card" style=${{ cursor: "pointer" }} onClick=${() => (students.length ? setPickerOpen(true) : onOpenStudents())}>
        <div style=${{ display: "flex", alignItems: "center", gap: 12 }}>
          <div className="avatar">${selected ? initials(selected.name) : "?"}</div>
          <div style=${{ flex: 1, minWidth: 0 }}>
            <strong style=${{ display: "block" }}>
              ${selected ? selected.name : students.length ? "Pilih siswa atau scan QR NIPD" : "Belum ada data siswa"}
            </strong>
            <span className="muted" style=${{ fontSize: 13 }}>
              ${selected ? `${selected.className} • NIPD ${selected.nis}` : "Ketuk untuk memilih siswa secara manual"}
            </span>
          </div>
          <${VerificationPills} qr=${qrOk} gps=${locOk} face=${faceOk} />
        </div>
      </div>

      <div className="chip-row">
        <button className=${`chip ${subTab === "qr" ? "active" : ""}`} onClick=${() => setSubTab("qr")}>QR Code (NIPD)</button>
        <button className=${`chip ${subTab === "map" ? "active" : ""}`} onClick=${() => setSubTab("map")}>Peta GPS</button>
        <button className=${`chip ${subTab === "face" ? "active" : ""}`} onClick=${() => setSubTab("face")}>Deteksi Wajah</button>
      </div>

      ${subTab === "qr" && html`
        <div className="card">
          <h3>Scan QR Code Siswa</h3>
          <p className="muted" style=${{ fontSize: 12, marginTop: 0, marginBottom: 10 }}>
            Saat barcode/QR siswa terbaca benar, absensi langsung tersimpan otomatis tanpa klik tombol Simpan.
          </p>
          <div className="btn-row">
            <button className="btn sm" onClick=${startQrCamera}>Buka Kamera Scan</button>
            <button className="btn outline sm" onClick=${stopCamera}>Tutup Kamera</button>
          </div>
          ${scanActive && html`
            <div className="camera-stage">
              <video ref=${qrVideoRef} playsInline muted></video>
            </div>
          `}
          ${lastSaved && html`
            <div className="card soft-primary" style=${{ marginTop: 12, borderColor: lastSaved.already ? "#d97706" : "var(--success, #16a34a)", background: lastSaved.already ? "#fef3c7" : undefined }}>
              <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 10, flexWrap: "wrap" }}>
                <div>
                  <strong style=${{ display: "block", color: lastSaved.already ? "#92400e" : undefined }}>
                    ${lastSaved.already ? `Sudah Absen Hari Ini: ${lastSaved.name}` : `Tersimpan Otomatis: ${lastSaved.name}`}
                  </strong>
                  <span className="muted" style=${{ fontSize: 12, color: lastSaved.already ? "#92400e" : undefined }}>
                    ${lastSaved.className} • NIPD ${lastSaved.nis} • ${lastSaved.already ? `Tercatat pukul ${lastSaved.time}` : lastSaved.time}
                  </span>
                </div>
                <${StatusBadge} status=${lastSaved.status} />
              </div>
            </div>
          `}
          <p className="muted" style=${{ fontSize: 12, marginTop: 10 }}>Atau ketik / gunakan scanner USB NIPD siswa (otomatis simpan):</p>
          <div className="btn-row">
            <input
              style=${{ flex: 1, minWidth: 180, border: "1px solid var(--border)", borderRadius: 12, padding: "10px 12px", minHeight: 44 }}
              value=${manualInput}
              onInput=${(e) => setManualInput(e.target.value)}
              placeholder="Contoh: 24.25.10.001"
              onKeyDown=${(e) => { if (e.key === "Enter" && manualInput.trim()) { handleQrFound(manualInput, false); setManualInput(""); } }}
            />
            <button className="btn" disabled=${busy} onClick=${() => { if (manualInput.trim()) { handleQrFound(manualInput, false); setManualInput(""); } }}>Scan & Simpan</button>
          </div>
        </div>
      `}

      ${subTab === "map" && html`
        <div className="card">
          <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 8, marginBottom: 10 }}>
            <div>
              <h3 style=${{ margin: 0 }}>Peta Geofence Sekolah</h3>
              <span className="muted" style=${{ fontSize: 12 }}>Radius izin absen: ${settings.radiusMeters} m</span>
            </div>
            <button className="btn outline sm" disabled=${locationState.locating} onClick=${onRequestLocation}>
              ${locationState.locating ? "Mencari GPS..." : "Perbarui Lokasi GPS"}
            </button>
          </div>
          <${CampusMap}
            schoolLat=${settings.latitude}
            schoolLon=${settings.longitude}
            schoolName=${settings.schoolName}
            radiusMeters=${settings.radiusMeters}
            userLat=${locationState.lat}
            userLon=${locationState.lon}
          />
          <div className="btn-row" style=${{ marginTop: 12 }}>
            <span className=${`pill ${locOk ? "ok" : ""}`}>
              ${locationState.distanceMeters != null
                ? `Jarak ke sekolah: ${formatDistance(locationState.distanceMeters)} (${locOk ? "Di dalam radius" : "Di luar radius"})`
                : locationState.error || "Belum ada pembacaan GPS"}
            </span>
          </div>
        </div>
      `}

      ${subTab === "face" && html`
        <div className="card">
          <h3>Verifikasi Wajah</h3>
          <p className="muted" style=${{ fontSize: 13, marginTop: 0 }}>${faceStatus}</p>
          <div className="btn-row">
            <button className="btn sm" onClick=${startFaceCamera}>Buka Kamera Depan</button>
            <button className="btn outline sm" onClick=${stopCamera}>Tutup Kamera</button>
            ${faceActive && html`
              <button className="btn success sm" onClick=${() => { setFaceOk(true); setFaceStatus("Wajah terverifikasi!"); stopCamera(); }}>
                ✓ Konfirmasi Verifikasi Wajah
              </button>
            `}
          </div>
          ${faceActive && html`
            <div className="camera-stage mirror">
              <video ref=${faceVideoRef} playsInline muted></video>
              <div className=${`face-oval ${faceOk ? "ok" : ""}`}></div>
            </div>
          `}
        </div>
      `}

      <div className="card soft-primary">
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 10 }}>
          <div>
            <strong>Status Otomatis: <${StatusBadge} status=${computedStatus} /></strong>
            <div className="muted" style=${{ fontSize: 12, marginTop: 4 }}>
              ${selectedPklShift
                ? `Shift PKL ${selectedPklShift.name} (batas ${selectedPklShift.lateAfterTime})`
                : `Batas tepat waktu: ${String(settings.lateAfterHour).padStart(2, "0")}:${String(settings.lateAfterMinute).padStart(2, "0")}`} •
              Metode: ${computeMethod(qrOk, locOk, faceOk)}
            </div>
          </div>
          <button className="btn" disabled=${busy || !selected} onClick=${savePrimary}>
            ${busy ? "Menyimpan..." : "Simpan Absensi"}
          </button>
        </div>
      </div>

      ${pickerOpen && html`
        <div className="modal-backdrop" onClick=${() => setPickerOpen(false)}>
          <div className="modal" onClick=${(e) => e.stopPropagation()}>
            <h3>Pilih Siswa</h3>
            <div className="field">
              <div style=${{ display: "flex", gap: 6 }}>
                <input
                  style=${{ flex: 1 }}
                  value=${pickerQuery}
                  onInput=${(e) => setPickerQuery(e.target.value)}
                  placeholder="Cari nama, NIPD, NISN, atau kelas..."
                />
                ${pickerQuery && html`
                  <button type="button" className="btn outline sm" onClick=${() => setPickerQuery("")}>Hapus</button>
                `}
              </div>
            </div>
            <div style=${{ maxHeight: 340, overflowY: "auto" }}>
              ${filteredPicker.length === 0 && html`
                <p className="muted" style=${{ textAlign: "center", padding: "18px 0" }}>Siswa tidak ditemukan.</p>
              `}
              ${filteredPicker.map((s) => html`
                <div
                  key=${s.id}
                  onClick=${() => { setSelected(s); setPickerOpen(false); }}
                  style=${{ display: "flex", alignItems: "center", gap: 10, padding: "10px 8px", borderBottom: "1px solid var(--border)", cursor: "pointer" }}
                >
                  <div className="avatar">${initials(s.name)}</div>
                  <div>
                    <strong style=${{ display: "block", fontSize: 14 }}>${s.name}</strong>
                    <span className="mono muted">${s.className} • NIPD ${s.nis}</span>
                  </div>
                </div>
              `)}
            </div>
            <div className="btn-row" style=${{ justifyContent: "flex-end", marginTop: 12 }}>
              <button className="btn outline sm" onClick=${() => setPickerOpen(false)}>Tutup</button>
            </div>
          </div>
        </div>
      `}

      ${izinOpen && html`
        <div className="modal-backdrop" onClick=${() => setIzinOpen(false)}>
          <div className="modal" onClick=${(e) => e.stopPropagation()}>
            <h3>Catat Izin / Sakit / Alpa</h3>
            <div className="field">
              <label>Cari Siswa</label>
              <div style=${{ display: "flex", gap: 6 }}>
                <input
                  style=${{ flex: 1 }}
                  value=${izinQuery}
                  onInput=${(e) => setIzinQuery(e.target.value)}
                  placeholder="Cari nama, NIPD, NISN, atau kelas..."
                />
                ${izinQuery && html`
                  <button type="button" className="btn outline sm" onClick=${() => setIzinQuery("")}>Hapus</button>
                `}
              </div>
            </div>
            <div className="field">
              <label>Siswa (${filteredIzinStudents.length})</label>
              <select value=${selected?.id || ""} onChange=${(e) => setSelected(students.find((x) => x.id === e.target.value) || null)}>
                <option value="">-- Pilih Siswa --</option>
                ${filteredIzinStudents.map((s) => html`<option key=${s.id} value=${s.id}>${s.name} (${s.className} • ${s.nis})</option>`)}
              </select>
            </div>
            <div className="chip-row">
              ${["IZIN", "SAKIT", "ALPA", "HADIR", "TERLAMBAT"].map((st) => html`
                <button key=${st} className=${`chip ${izinStatus === st ? "active" : ""}`} onClick=${() => setIzinStatus(st)}>${st}</button>
              `)}
            </div>
            <div className="field">
              <label>Catatan (opsional)</label>
              <textarea rows="2" value=${izinNotes} onInput=${(e) => setIzinNotes(e.target.value)} placeholder="Mis. Surat keterangan dokter / izin keluarga"></textarea>
            </div>
            <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
              <button className="btn outline sm" onClick=${() => setIzinOpen(false)}>Batal</button>
              <button className="btn sm" disabled=${busy || !selected} onClick=${saveManualIzin}>Simpan</button>
            </div>
          </div>
        </div>
      `}
    </div>
  `;
}

export function buildReportData(students, records) {
  const rows = students.map((student) => {
    const recs = records.filter((r) => r.studentId === student.id);
    const hadir = recs.filter((r) => r.status === "HADIR").length;
    const terlambat = recs.filter((r) => r.status === "TERLAMBAT").length;
    const izin = recs.filter((r) => r.status === "IZIN").length;
    const sakit = recs.filter((r) => r.status === "SAKIT").length;
    const alpa = recs.filter((r) => r.status === "ALPA").length;
    const total = recs.length;
    return {
      student,
      hadir,
      terlambat,
      izin,
      sakit,
      alpa,
      total,
      pct: total ? ((hadir + terlambat) / total) * 100 : 0
    };
  });
  const classNames = Array.from(new Set([...students.map((s) => s.className), ...records.map((r) => r.className)])).sort();
  const classSummaries = classNames.map((className) => {
    const clsRecs = records.filter((r) => r.className === className);
    const hadir = clsRecs.filter((r) => r.status === "HADIR").length;
    const terlambat = clsRecs.filter((r) => r.status === "TERLAMBAT").length;
    const izin = clsRecs.filter((r) => r.status === "IZIN").length;
    const sakit = clsRecs.filter((r) => r.status === "SAKIT").length;
    const alpa = clsRecs.filter((r) => r.status === "ALPA").length;
    const tot = clsRecs.length;
    return {
      className,
      studentCount: students.filter((s) => s.className === className).length,
      hadir,
      terlambat,
      izin,
      sakit,
      alpa,
      pct: tot ? ((hadir + terlambat) / tot) * 100 : 0
    };
  });
  return { rows, classSummaries };
}
