import React, { useEffect, useState } from "https://esm.sh/react@18.3.1";
import {
  AttendanceRing,
  QrCanvas,
  SchoolLogo,
  StatusBadge,
  VerificationPills,
  html
} from "./components.js";
import { compressLogoFile, downloadPrintableQrCard, effectiveQr, getHolidayGreeting, initials, parseDepartments, safeLogoSrc, todayKey } from "./qr-csv.js";
import { LoginGreetingBanner, OnlinePresenceCard } from "./components-presence.js";
import { TodayScheduleBanner } from "./views-calendar.js";
import { InboxSummaryCard } from "./views-messages.js";
import { ExamCardContent } from "./views-exam.js";
import { StudentPklCard } from "./views-pkl.js";
import { isPklActiveForClass } from "./pkl-utils.js";

export function StudentPortal({
  tab,
  ws,
  student,
  studentStatus = "loading",
  studentError = "",
  userEmail,
  settings,
  schoolName,
  records,
  examSchedules = [],
  busy,
  onChangeTab,
  onSaveProfile,
  onLeaveSchool,
  onRetryJoin,
  onSignOut,
  onNotify,
  presences = [],
  currentUid = "",
  welcomeTitle = "",
  welcomeSubtitle = "",
  onDismissWelcome,
  onOpenPresence,
  messages = [],
  onOpenInbox,
  onOpenScanQr,
  onOpenPklCheckIn
}) {
  const cfg = settings || { schoolName: schoolName || "Sekolah" };
  const sName = cfg.schoolName || schoolName || "Sekolah";
  const safeLogo = safeLogoSrc(cfg.logoDataUrl);
  const safeFoundation = safeLogoSrc(cfg.foundationLogoDataUrl);
  const deptList = parseDepartments(cfg.departments);
  const deptText = deptList.join(" • ");
  const hasBoth = Boolean(safeFoundation && safeLogo);
  const bannerNote = (cfg.homeBannerNote || "").trim();
  if (!student) {
    const isLoading = studentStatus === "loading";
    const tabTitle =
      tab === "qr"
        ? "Kartu QR Saya"
        : tab === "exam"
        ? "Kartu Ujian Saya"
        : tab === "profile"
        ? "Profil Akun Siswa"
        : "Beranda Siswa";
    const statusBox = html`
      <div className="card">
        <h3>${isLoading ? "Memuat profil siswa..." : "Profil siswa belum bisa dimuat"}</h3>
        <p className="muted">
          ${isLoading
            ? "Mohon tunggu sebentar, sistem sedang mengambil data siswa dari sekolah."
            : (studentError || "Tautan akun mungkin direset oleh Admin, dipindahkan ke siswa lain, atau data siswa telah dihapus.")}
        </p>
        <div className="btn-row">
          ${onRetryJoin && html`<button className="btn sm" disabled=${busy} onClick=${onRetryJoin}>${isLoading ? "Muat Ulang" : "Coba Muat Ulang"}</button>`}
          <button className="btn outline sm" disabled=${busy} onClick=${onLeaveSchool}>Keluar dari Sekolah</button>
          ${onSignOut && tab === "profile" && html`<button className="btn danger sm" disabled=${busy} onClick=${onSignOut}>Keluar Akun</button>`}
        </div>
      </div>
    `;
    return html`
      <div>
        <div className="page-header">
          <div>
            <h2>${tabTitle}</h2>
            <p>${sName}${ws.assignedClass ? ` • ${ws.assignedClass}` : ""}</p>
          </div>
        </div>
        ${tab === "profile" && html`
          <div className="card soft-primary" style=${{ marginBottom: 14 }}>
            <strong style=${{ display: "block", fontSize: 16 }}>${ws.officerName || "Siswa"}</strong>
            <div className="muted" style=${{ fontSize: 13 }}>${userEmail || "-"}</div>
            <div className="mono muted" style=${{ fontSize: 12, marginTop: 4 }}>Kode Sekolah: ${ws.schoolCode || "-"}</div>
          </div>
        `}
        ${statusBox}
      </div>
    `;
  }

  const h = records.filter((r) => r.status === "HADIR").length;
  const t = records.filter((r) => r.status === "TERLAMBAT").length;
  const i = records.filter((r) => r.status === "IZIN").length;
  const s = records.filter((r) => r.status === "SAKIT").length;
  const a = records.filter((r) => r.status === "ALPA").length;
  const pct = records.length ? ((h + t) / records.length) * 100 : 0;

  if (tab === "qr") {
    const qrValue = effectiveQr(student.qrCode, student.nis);
    return html`
      <div>
        <div className="page-header">
          <div>
            <h2>Kartu QR Saya</h2>
            <p>Download ulang kartu QR PNG ini atau tunjukkan langsung saat presensi di sekolah.</p>
          </div>
          ${onOpenScanQr && html`
            <button className="btn sm" onClick=${onOpenScanQr}>Scan QR Petugas</button>
          `}
        </div>
        <div className="qr-card">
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
                    ${(safeLogo || safeFoundation) && html`<${SchoolLogo} logoDataUrl=${safeLogo || safeFoundation} schoolName=${sName} size=${48} rounded=${10} />`}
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
            <${QrCanvas} value=${qrValue} size=${220} />
          </div>
          <div className="qr-card-body">
            <h3 style=${{ margin: "6px 0 2px" }}>${student.name}</h3>
            <div style=${{ color: "var(--primary)", fontWeight: 700, marginBottom: 8 }}>${student.className}</div>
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
              onNotify("Kartu QR PNG berhasil diunduh.");
            }}
          >Download Kartu QR (PNG)</button>
          <button
            className="btn outline"
            onClick=${async () => {
              const txt = `Kartu Absensi HadirKu\nSekolah: ${sName}\nNama: ${student.name}\nKelas: ${student.className}\nNIPD: ${student.nis}\nNISN: ${student.nisn || "-"}\nKode QR: ${qrValue}`;
              try {
                await navigator.clipboard.writeText(txt);
                onNotify("Data kartu QR disalin.");
              } catch {
                onNotify("Gagal menyalin data.");
              }
            }}
          >Salin Data Kartu</button>
        </div>
      </div>
    `;
  }

  if (tab === "exam") {
    return html`
      <div>
        <div className="page-header">
          <div>
            <h2>Kartu Ujian Saya</h2>
            <p>Cetak atau unduh kartu peserta ujian lengkap dengan identitas, ruang ujian, dan jadwal kelasmu.</p>
          </div>
        </div>
        ${!cfg.examCardPublished
          ? html`
              <div className="card" style=${{ textAlign: "center", padding: "32px 20px" }}>
                <div style=${{ fontSize: 34, marginBottom: 8 }}>🔒</div>
                <h3 style=${{ marginBottom: 6 }}>Kartu Ujian Belum Dimunculkan</h3>
                <p className="muted" style=${{ maxWidth: 420, margin: "0 auto" }}>
                  Admin sekolah belum memunculkan Kartu Ujian untuk siswa. Kartu dan tombol unduh akan otomatis muncul setelah diterbitkan oleh Admin.
                </p>
              </div>
            `
          : html`
              <${ExamCardContent}
                student=${student}
                settings=${cfg}
                examSchedules=${examSchedules}
                onNotify=${onNotify}
              />
            `}
      </div>
    `;
  }

  if (tab === "profile") {
    return html`
      <${StudentProfileForm}
        student=${student}
        userEmail=${userEmail}
        schoolName=${schoolName}
        busy=${busy}
        onSaveProfile=${onSaveProfile}
        onLeaveSchool=${onLeaveSchool}
        onSignOut=${onSignOut}
      />
    `;
  }

  return html`
    <div>
      <div className="hero-card">
        <div className="hero-photo-wrap">
          <img
            src=${safeLogoSrc(cfg.homeBannerUrl) || "./img-smk-students.jpg"}
            alt=${`Siswa SMK ${sName}`}
            className="hero-photo"
          />
          <div className="hero-photo-scrim"></div>
          <span className="hero-photo-tag">${/smk/i.test(sName) ? sName : `SMK • ${sName}`}</span>
        </div>
        <div className="hero">
          <div className="hero-left">
            ${safeLogoSrc(student.photoUrl)
              ? html`<img src=${safeLogoSrc(student.photoUrl)} alt=${student.name} style=${{ width: 56, height: 56, borderRadius: "50%", objectFit: "cover", border: "2px solid rgba(255,255,255,0.85)", flexShrink: 0 }} />`
              : (safeFoundation || safeLogo)
              ? html`
                <div className="hero-logos">
                  ${safeLogo && html`<${SchoolLogo} logoDataUrl=${safeLogo} schoolName=${sName} size=${52} rounded=${13} />`}
                  ${safeFoundation && html`<${SchoolLogo} logoDataUrl=${safeFoundation} schoolName="Yayasan" size=${52} rounded=${13} />`}
                </div>
              `
              : html`<div className="avatar" style=${{ width: 56, height: 56, fontSize: 18, background: "rgba(255,255,255,0.22)", color: "#fff", border: "2px solid rgba(255,255,255,0.65)", flexShrink: 0 }}>${initials(student.name)}</div>`}
            <div style=${{ minWidth: 0 }}>
              <span className="hero-badge">AKUN SISWA • ${ws.schoolCode || "AKTIF"}</span>
              <h1>${student.name}</h1>
              <p>${student.className} • NIPD ${student.nis} • ${sName}</p>
              ${deptList.length > 0 && html`
                <div className="dept-row">
                  ${deptList.map((d) => html`<span key=${d} className="dept-chip">${d}</span>`)}
                </div>
              `}
            </div>
          </div>
          <${AttendanceRing} percent=${pct} label="Hadir" />
        </div>
      </div>

      ${welcomeTitle && html`
        <${LoginGreetingBanner}
          title=${welcomeTitle}
          subtitle=${welcomeSubtitle}
          holidayGreeting=${getHolidayGreeting(todayKey(), cfg)}
          onDismiss=${onDismissWelcome}
        />
      `}

      ${bannerNote && html`<div className="home-banner">📢 ${bannerNote}</div>`}

      ${onOpenPresence && html`
        <${OnlinePresenceCard}
          presences=${presences}
          currentUid=${currentUid}
          onOpen=${onOpenPresence}
        />
      `}

      ${onOpenInbox && html`
        <${InboxSummaryCard}
          messages=${messages}
          currentUid=${currentUid}
          onOpen=${onOpenInbox}
        />
      `}

      <${TodayScheduleBanner} settings=${cfg} />

      ${isPklActiveForClass(cfg, student.className) && html`
        <${StudentPklCard}
          settings=${cfg}
          className=${student.className}
          onOpenPklCheckIn=${onOpenPklCheckIn}
        />
      `}

      <div className="btn-row" style=${{ marginBottom: 14 }}>
        ${onOpenScanQr && html`<button className="btn" onClick=${onOpenScanQr}>Scan QR Petugas</button>`}
        <button className="btn soft" onClick=${() => onChangeTab("qr")}>Buka & Download Kartu QR</button>
        ${cfg.examCardPublished && html`<button className="btn soft" onClick=${() => onChangeTab("exam")}>Kartu & Jadwal Ujian</button>`}
        <button className="btn outline" onClick=${() => onChangeTab("profile")}>Ubah Profil Saya</button>
      </div>

      <div className="kpi-grid">
        <div className="kpi green"><div className="val">${h}</div><div className="lbl">Hadir</div></div>
        <div className="kpi amber"><div className="val">${t}</div><div className="lbl">Terlambat</div></div>
        <div className="kpi"><div className="val">${i}</div><div className="lbl">Izin</div></div>
        <div className="kpi"><div className="val">${s}</div><div className="lbl">Sakit</div></div>
        <div className="kpi red"><div className="val">${a}</div><div className="lbl">Alpa</div></div>
      </div>

      <div className="card">
        <h3>Riwayat Kehadiran Pribadi (${records.length})</h3>
        ${!records.length && html`<p className="muted">Belum ada catatan absensi. Tunjukkan Kartu QR kamu saat presensi di sekolah.</p>`}
        ${records.map((r) => html`
          <div key=${r.id} style=${{ padding: "12px 0", borderBottom: "1px solid var(--border)" }}>
            <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8 }}>
              <div>
                <strong className="mono">${r.dateKey}</strong>
                <span className="muted" style=${{ fontSize: 12 }}>
                  • ${r.timeText} • ${r.method}${r.pklShiftName ? ` • PKL ${r.pklShiftName}` : ""}
                </span>
              </div>
              <${StatusBadge} status=${r.status} />
            </div>
            <div style=${{ marginTop: 6 }}>
              <${VerificationPills} qr=${r.qrVerified} gps=${r.locationVerified} face=${r.faceVerified} />
            </div>
            ${r.notes && html`<p className="muted" style=${{ fontSize: 12, margin: "6px 0 0" }}>${r.notes}</p>`}
          </div>
        `)}
      </div>
    </div>
  `;
}

function StudentProfileForm({ student, userEmail, schoolName, busy, onSaveProfile, onLeaveSchool, onSignOut }) {
  const [name, setName] = useState(student.name || "");
  const [phone, setPhone] = useState(student.phone || "");
  const [parentPhone, setParentPhone] = useState(student.parentPhone || "");
  const [address, setAddress] = useState(student.address || "");
  const [bio, setBio] = useState(student.bio || "");
  const [photoUrl, setPhotoUrl] = useState(student.photoUrl || "");
  const [err, setErr] = useState("");
  const safePhoto = safeLogoSrc(photoUrl);

  useEffect(() => {
    setName(student.name || "");
    setPhone(student.phone || "");
    setParentPhone(student.parentPhone || "");
    setAddress(student.address || "");
    setBio(student.bio || "");
    setPhotoUrl(student.photoUrl || "");
  }, [student.id, student.name, student.phone, student.parentPhone, student.address, student.bio, student.photoUrl]);

  return html`
    <div>
      <div className="page-header">
        <div>
          <h2>Profil Siswa</h2>
          <p>Perbarui foto profil, kontak & biodata kamu. NIPD, NISN, dan kelas dikelola Admin.</p>
        </div>
      </div>

      <div className="card soft-primary" style=${{ maxWidth: 620 }}>
        <div style=${{ display: "flex", alignItems: "center", gap: 14, flexWrap: "wrap" }}>
          ${safePhoto
            ? html`<img src=${safePhoto} alt=${student.name} style=${{ width: 68, height: 68, borderRadius: "50%", objectFit: "cover", border: "2px solid var(--primary)", flexShrink: 0 }} />`
            : html`<div className="avatar" style=${{ width: 68, height: 68, fontSize: 22, background: "var(--primary)", color: "#fff", flexShrink: 0 }}>${initials(student.name)}</div>`}
          <div style=${{ flex: 1, minWidth: 180 }}>
            <strong style=${{ fontSize: 16 }}>${student.name}</strong>
            <div className="muted" style=${{ fontSize: 13 }}>${student.className} • ${schoolName}</div>
            <div className="mono" style=${{ fontSize: 12 }}>NIPD ${student.nis}${student.nisn ? ` • NISN ${student.nisn}` : ""}</div>
            <div className="mono muted" style=${{ fontSize: 11 }}>Google: ${userEmail || student.linkedEmail || ""}</div>
            <div className="btn-row" style=${{ marginTop: 8 }}>
              <label className="btn sm" style=${{ cursor: "pointer" }}>
                ${photoUrl ? "Ganti Foto" : "Pilih Foto"}
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/webp"
                  hidden
                  onChange=${async (e) => {
                    const file = e.target.files?.[0];
                    e.target.value = "";
                    if (!file) return;
                    try {
                      const dataUrl = await compressLogoFile(file, 224);
                      setPhotoUrl(dataUrl);
                      setErr("");
                    } catch (ex) {
                      setErr(ex?.message || "Gagal memproses foto profil.");
                    }
                  }}
                />
              </label>
              ${photoUrl && html`<button type="button" className="btn sm outline" onClick=${() => setPhotoUrl("")}>Hapus Foto</button>`}
            </div>
          </div>
        </div>
      </div>

      <div className="card" style=${{ maxWidth: 620 }}>
        <div className="field">
          <label>Atau URL Foto Profil (https://, opsional)</label>
          <input
            value=${photoUrl.startsWith("data:") ? "" : photoUrl}
            onInput=${(e) => { setPhotoUrl(e.target.value.trim()); setErr(""); }}
            placeholder=${photoUrl.startsWith("data:") ? "Foto tersimpan dari galeri/file" : "https://sekolah.sch.id/foto-kamu.jpg"}
          />
        </div>
        <div className="field"><label>Nama Lengkap</label><input value=${name} onInput=${(e) => setName(e.target.value)} /></div>
        <div className="field"><label>No. HP / WhatsApp Siswa</label><input value=${phone} onInput=${(e) => setPhone(e.target.value)} /></div>
        <div className="field"><label>No. HP Orang Tua / Wali</label><input value=${parentPhone} onInput=${(e) => setParentPhone(e.target.value)} /></div>
        <div className="field"><label>Alamat Rumah</label><textarea rows="2" value=${address} onInput=${(e) => setAddress(e.target.value)}></textarea></div>
        <div className="field"><label>Bio / Catatan Pribadi</label><textarea rows="2" value=${bio} onInput=${(e) => setBio(e.target.value)}></textarea></div>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <button
          className="btn full"
          disabled=${busy}
          onClick=${() => {
            if (name.trim().length < 2) return setErr("Nama lengkap minimal 2 karakter.");
            if (photoUrl && !photoUrl.startsWith("data:") && !/^https:\/\/[^\s"'<>]+$/.test(photoUrl)) {
              return setErr("URL foto profil harus diawali https://");
            }
            setErr("");
            onSaveProfile({ name, phone, parentPhone, address, bio, photoUrl });
          }}
        >${busy ? "Menyimpan..." : "Simpan Profil"}</button>

        <div className="btn-row" style=${{ marginTop: 14 }}>
          <button className="btn outline" onClick=${onLeaveSchool}>Keluar dari Sekolah</button>
          <button className="btn danger" onClick=${onSignOut}>Keluar Akun Google</button>
        </div>
      </div>
    </div>
  `;
}
