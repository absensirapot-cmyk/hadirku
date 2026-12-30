import React, { useEffect, useMemo, useState } from "https://esm.sh/react@18.3.1";
import { CampusMap, SchoolLetterhead, html } from "./components.js";
import { TITLE_LABELS } from "./firebase-service.js";
import { DISTINCT_CLASSES, INITIAL_STUDENTS } from "./initial-students.js";
import {
  compressBannerFile,
  compressLogoFile,
  downloadText,
  exportStudentsCsv,
  exportTeachersCsv,
  formatClassList,
  initials,
  normalizeClassList,
  parseClassList,
  parseDepartments,
  parseOfficersCsv,
  parseStudentEmailsCsv,
  parseStudentsCsv,
  parseTeachersCsv,
  resolveFontStack,
  safeLogoSrc
} from "./qr-csv.js";
import { ExamSchedulesManager, SubjectsManager } from "./views-exam.js";
import { CalendarManager } from "./views-calendar.js";
import { MessagesManager } from "./views-messages.js";
import { BackupManagerCard } from "./views-backup.js";
import { PklSettingsManager } from "./views-pkl.js";

export function AdminView({
  ws,
  userEmail,
  settings,
  students,
  teachers,
  officers,
  subjects = [],
  examSchedules = [],
  locationState,
  busy,
  onSaveSettings,
  onSeedStudents,
  onImportStudents,
  onSaveStudent,
  onDeleteStudent,
  onResetStudentLink,
  onSetStudentAccountEmail,
  onShowQr,
  onShowExamCard,
  onSaveTeacher,
  onDeleteTeacher,
  onImportTeachers,
  onSyncTeacherEmailInvites,
  onSaveSubject,
  onDeleteSubject,
  onSaveExamSchedule,
  onDeleteExamSchedule,
  onRegenerateCode,
  onSaveOfficer,
  onBulkSaveOfficers,
  onBulkPrelinkStudents,
  onSyncStudentEmailInvites,
  onToggleOfficer,
  onDeleteOfficer,
  onBulkAssignExamRoom,
  onBulkDistributeExamRooms,
  onRequestLocation,
  onSignOut,
  onNotify,
  presences = [],
  messages = [],
  currentUid = "",
  onSendMessage,
  onReplyMessage,
  onMarkReadMessage,
  onDeleteMessage,
  attendance = [],
  onRestoreBackup,
  onRefreshData
}) {
  const [tab, setTab] = useState("school");
  const [search, setSearch] = useState("");
  const [clsFilter, setClsFilter] = useState("Semua");
  const [accountFilter, setAccountFilter] = useState("ALL"); // ALL | LINKED | READY | NONE
  const [stuModal, setStuModal] = useState(null); // null | { existing }
  const [accountModal, setAccountModal] = useState(null); // null | student
  const [tchModal, setTchModal] = useState(null); // null | { existing }
  const [offModal, setOffModal] = useState(false);

  const [schoolName, setSchoolName] = useState(settings.schoolName || "");
  const [lat, setLat] = useState(settings.latitude ?? -6.2088);
  const [lon, setLon] = useState(settings.longitude ?? 106.8456);
  const [radius, setRadius] = useState(settings.radiusMeters ?? 150);
  const [cutoff, setCutoff] = useState(
    `${String(settings.lateAfterHour ?? 7).padStart(2, "0")}:${String(settings.lateAfterMinute ?? 15).padStart(2, "0")}`
  );
  const [logoDataUrl, setLogoDataUrl] = useState(settings.logoDataUrl || "");
  const [foundationLogoDataUrl, setFoundationLogoDataUrl] = useState(settings.foundationLogoDataUrl || "");
  const [letterheadHeader, setLetterheadHeader] = useState(settings.letterheadHeader || "");
  const [letterheadAddress, setLetterheadAddress] = useState(settings.letterheadAddress || "");
  const [letterheadContact, setLetterheadContact] = useState(settings.letterheadContact || "");
  const [departments, setDepartments] = useState(settings.departments || "");
  const [fontFamily, setFontFamily] = useState(settings.fontFamily || "SANS");
  const [fontScalePercent, setFontScalePercent] = useState(Number(settings.fontScalePercent) || 100);
  const [homeHeadline, setHomeHeadline] = useState(settings.homeHeadline || "");
  const [homeSubtitle, setHomeSubtitle] = useState(settings.homeSubtitle || "");
  const [homeBannerNote, setHomeBannerNote] = useState(settings.homeBannerNote || "");
  const [homeBannerUrl, setHomeBannerUrl] = useState(settings.homeBannerUrl || "");
  const [loginBannerUrl, setLoginBannerUrl] = useState(settings.loginBannerUrl || "");

  useEffect(() => {
    setSchoolName(settings.schoolName || "");
    setLat(settings.latitude ?? -6.2088);
    setLon(settings.longitude ?? 106.8456);
    setRadius(settings.radiusMeters ?? 150);
    setCutoff(
      `${String(settings.lateAfterHour ?? 7).padStart(2, "0")}:${String(settings.lateAfterMinute ?? 15).padStart(2, "0")}`
    );
    setLogoDataUrl(settings.logoDataUrl || "");
    setFoundationLogoDataUrl(settings.foundationLogoDataUrl || "");
    setLetterheadHeader(settings.letterheadHeader || "");
    setLetterheadAddress(settings.letterheadAddress || "");
    setLetterheadContact(settings.letterheadContact || "");
    setDepartments(settings.departments || "");
    setFontFamily(settings.fontFamily || "SANS");
    setFontScalePercent(Number(settings.fontScalePercent) || 100);
    setHomeHeadline(settings.homeHeadline || "");
    setHomeSubtitle(settings.homeSubtitle || "");
    setHomeBannerNote(settings.homeBannerNote || "");
    setHomeBannerUrl(settings.homeBannerUrl || "");
    setLoginBannerUrl(settings.loginBannerUrl || "");
  }, [
    settings.schoolName,
    settings.latitude,
    settings.longitude,
    settings.radiusMeters,
    settings.lateAfterHour,
    settings.lateAfterMinute,
    settings.logoDataUrl,
    settings.foundationLogoDataUrl,
    settings.letterheadHeader,
    settings.letterheadAddress,
    settings.letterheadContact,
    settings.departments,
    settings.fontFamily,
    settings.fontScalePercent,
    settings.homeHeadline,
    settings.homeSubtitle,
    settings.homeBannerNote,
    settings.homeBannerUrl,
    settings.loginBannerUrl
  ]);

  const buildSettingsPayload = () => {
    const [hh, mm] = (cutoff || "07:15").split(":").map(Number);
    return {
      schoolName,
      latitude: lat,
      longitude: lon,
      radiusMeters: radius,
      lateAfterHour: hh,
      lateAfterMinute: mm,
      logoDataUrl,
      foundationLogoDataUrl,
      letterheadHeader,
      letterheadAddress,
      letterheadContact,
      departments,
      fontFamily,
      fontScalePercent,
      homeHeadline,
      homeSubtitle,
      homeBannerNote,
      homeBannerUrl,
      loginBannerUrl,
      academicYear: settings.academicYear ?? "2026/2027",
      defaultExamTitle: settings.defaultExamTitle ?? "PAS Ganjil",
      defaultExamRoom: settings.defaultExamRoom ?? "",
      examCardPublished: Boolean(settings.examCardPublished),
      weekendDaysOff: settings.weekendDaysOff ?? "6,7",
      holidaysText: settings.holidaysText ?? "",
      pklEnabled: Boolean(settings.pklEnabled),
      pklTargetClasses: settings.pklTargetClasses ?? "",
      pklStartDate: settings.pklStartDate ?? "",
      pklEndDate: settings.pklEndDate ?? "",
      pklAllowStudentSelfCheckIn: Boolean(settings.pklAllowStudentSelfCheckIn),
      pklShiftsJson: settings.pklShiftsJson ?? ""
    };
  };

  const classes = useMemo(
    () => ["Semua", ...Array.from(new Set([...DISTINCT_CLASSES, ...students.map((s) => s.className)])).sort()],
    [students]
  );
  const accountCounts = useMemo(() => {
    let linked = 0;
    let ready = 0;
    let none = 0;
    for (const s of students) {
      if (s.linkedUid) linked++;
      else if (s.linkedEmail) ready++;
      else none++;
    }
    return { linked, ready, none };
  }, [students]);

  const filteredStudents = useMemo(() => {
    const q = search.trim().toLowerCase();
    return students.filter((s) => {
      const okC = clsFilter === "Semua" || s.className === clsFilter;
      const okA =
        accountFilter === "ALL" ||
        (accountFilter === "LINKED" && Boolean(s.linkedUid)) ||
        (accountFilter === "READY" && !s.linkedUid && Boolean(s.linkedEmail)) ||
        (accountFilter === "NONE" && !s.linkedUid && !s.linkedEmail);
      const okQ =
        !q ||
        (s.name || "").toLowerCase().includes(q) ||
        (s.nis || "").toLowerCase().includes(q) ||
        (s.nisn || "").toLowerCase().includes(q) ||
        (s.className || "").toLowerCase().includes(q) ||
        (s.linkedEmail || "").toLowerCase().includes(q) ||
        (s.examNumber || "").toLowerCase().includes(q) ||
        (s.examRoom || "").toLowerCase().includes(q);
      return okC && okA && okQ;
    });
  }, [students, search, clsFilter, accountFilter]);

  return html`
    <div>
      <div className="page-header">
        <div>
          <h2>Panel Admin</h2>
          <p>Kelola sekolah, siswa, guru, mata pelajaran, jadwal ujian, kartu ujian, dan petugas real-time.</p>
        </div>
      </div>

      <div className="chip-row">
        <button className=${`chip ${tab === "school" ? "active" : ""}`} onClick=${() => setTab("school")}>Sekolah</button>
        <button className=${`chip ${tab === "students" ? "active" : ""}`} onClick=${() => setTab("students")}>Siswa (${students.length})</button>
        <button className=${`chip ${tab === "teachers" ? "active" : ""}`} onClick=${() => setTab("teachers")}>Guru (${teachers.length})</button>
        <button className=${`chip ${tab === "subjects" ? "active" : ""}`} onClick=${() => setTab("subjects")}>Mapel (${subjects.length})</button>
        <button className=${`chip ${tab === "exams" ? "active" : ""}`} onClick=${() => setTab("exams")}>Ujian (${examSchedules.length})</button>
        <button className=${`chip ${tab === "officers" ? "active" : ""}`} onClick=${() => setTab("officers")}>Petugas Kelas (${officers.length})</button>
        <button className=${`chip ${tab === "calendar" ? "active" : ""}`} onClick=${() => setTab("calendar")}>Kalender & Libur</button>
        <button className=${`chip ${tab === "pkl" ? "active" : ""}`} onClick=${() => setTab("pkl")}>PKL & Shift</button>
        <button className=${`chip ${tab === "messages" ? "active" : ""}`} onClick=${() => setTab("messages")}>Pesan (${messages.length})</button>
      </div>

      ${tab === "school" && html`
        <div className="card">
          <h3>Pengaturan Sekolah & Titik Geofence</h3>
          <div className="field">
            <label>Nama Sekolah</label>
            <input value=${schoolName} onInput=${(e) => setSchoolName(e.target.value)} />
          </div>
          <p className="muted" style=${{ fontSize: 12, marginTop: 0 }}>Klik peta untuk memindahkan lokasi titik sekolah:</p>
          <${CampusMap}
            schoolLat=${Number(lat)}
            schoolLon=${Number(lon)}
            schoolName=${schoolName || "Sekolah"}
            radiusMeters=${Number(radius)}
            userLat=${locationState.lat}
            userLon=${locationState.lon}
            allowPick=${true}
            onPickSchool=${(pLat, pLon) => { setLat(Number(pLat.toFixed(6))); setLon(Number(pLon.toFixed(6))); }}
          />
          <div className="btn-row" style=${{ justifyContent: "space-between", margin: "10px 0" }}>
            <span className="mono muted">${Number(lat).toFixed(5)}, ${Number(lon).toFixed(5)}</span>
            <button className="btn outline sm" onClick=${() => {
              onRequestLocation((newLat, newLon) => { setLat(Number(newLat.toFixed(6))); setLon(Number(newLon.toFixed(6))); });
            }}>Gunakan Lokasi Saya</button>
          </div>
          <div className="two-col">
            <div className="field">
              <label>Radius Geofence: ${radius} m</label>
              <input type="range" min="20" max="1000" step="10" value=${radius} onInput=${(e) => setRadius(Number(e.target.value))} />
            </div>
            <div className="field">
              <label>Jam Batas Terlambat</label>
              <input type="time" value=${cutoff} onInput=${(e) => setCutoff(e.target.value)} />
            </div>
          </div>
          <button
            className="btn full"
            disabled=${busy}
            onClick=${() => onSaveSettings(buildSettingsPayload())}
          >Simpan Pengaturan Sekolah</button>
        </div>
        <div className="card">
          <h3>Logo Sekolah, Logo Yayasan, Kop & Jurusan</h3>
          <p className="muted" style=${{ fontSize: 12, marginTop: 0 }}>
            Logo Sekolah tampil di kiri dan Logo Yayasan di kanan pada Kop Surat, Kartu QR Siswa, beranda, serta laporan HTML/cetak PDF.
          </p>
          <${SchoolLetterhead}
            settings=${{
              schoolName: schoolName || "HadirKu",
              logoDataUrl,
              foundationLogoDataUrl,
              letterheadHeader,
              letterheadAddress,
              letterheadContact,
              departments
            }}
          />
          <div className="two-col" style=${{ marginBottom: 10 }}>
            <div>
              <strong style=${{ display: "block", fontSize: 13, marginBottom: 6 }}>Logo Sekolah (Kiri)</strong>
              <div className="btn-row" style=${{ marginBottom: 8 }}>
                <label className="btn sm" style=${{ cursor: "pointer" }}>
                  Upload Logo Sekolah
                  <input
                    type="file"
                    accept="image/png,image/jpeg,image/webp"
                    hidden
                    onChange=${async (e) => {
                      const file = e.target.files?.[0];
                      e.target.value = "";
                      if (!file) return;
                      try {
                        const dataUrl = await compressLogoFile(file, 192);
                        setLogoDataUrl(dataUrl);
                        onNotify("Logo sekolah siap disimpan.");
                      } catch (err) {
                        onNotify(err?.message || "Gagal memuat logo sekolah.");
                      }
                    }}
                  />
                </label>
                ${logoDataUrl && html`
                  <button className="btn sm danger" onClick=${() => setLogoDataUrl("")}>Hapus</button>
                `}
              </div>
              <div className="field">
                <label>URL Logo Sekolah (opsional, https://)</label>
                <input
                  value=${logoDataUrl.startsWith("data:") ? "" : logoDataUrl}
                  onInput=${(e) => setLogoDataUrl(e.target.value.trim())}
                  placeholder=${logoDataUrl.startsWith("data:") ? "Logo terunggah dari file" : "https://sekolah.sch.id/logo.png"}
                />
              </div>
            </div>
            <div>
              <strong style=${{ display: "block", fontSize: 13, marginBottom: 6 }}>Logo Yayasan (Kanan)</strong>
              <div className="btn-row" style=${{ marginBottom: 8 }}>
                <label className="btn sm" style=${{ cursor: "pointer" }}>
                  Upload Logo Yayasan
                  <input
                    type="file"
                    accept="image/png,image/jpeg,image/webp"
                    hidden
                    onChange=${async (e) => {
                      const file = e.target.files?.[0];
                      e.target.value = "";
                      if (!file) return;
                      try {
                        const dataUrl = await compressLogoFile(file, 192);
                        setFoundationLogoDataUrl(dataUrl);
                        onNotify("Logo yayasan siap disimpan.");
                      } catch (err) {
                        onNotify(err?.message || "Gagal memuat logo yayasan.");
                      }
                    }}
                  />
                </label>
                ${foundationLogoDataUrl && html`
                  <button className="btn sm danger" onClick=${() => setFoundationLogoDataUrl("")}>Hapus</button>
                `}
              </div>
              <div className="field">
                <label>URL Logo Yayasan (opsional, https://)</label>
                <input
                  value=${foundationLogoDataUrl.startsWith("data:") ? "" : foundationLogoDataUrl}
                  onInput=${(e) => setFoundationLogoDataUrl(e.target.value.trim())}
                  placeholder=${foundationLogoDataUrl.startsWith("data:") ? "Logo terunggah dari file" : "https://yayasan.sch.id/logo.png"}
                />
              </div>
            </div>
          </div>
          <div className="field">
            <label>Baris Atas Kop / Yayasan / Instansi</label>
            <input
              value=${letterheadHeader}
              maxLength=${120}
              onInput=${(e) => setLetterheadHeader(e.target.value)}
              placeholder="Mis. YAYASAN PENDIDIKAN KESEHATAN NUSANTARA"
            />
          </div>
          <div className="field">
            <label>Daftar Jurusan (pisahkan dengan koma)</label>
            <input
              value=${departments}
              maxLength=${200}
              onInput=${(e) => setDepartments(e.target.value)}
              placeholder="Mis. Asisten Keperawatan, Asisten Farmasi"
            />
            ${parseDepartments(departments).length > 0 && html`
              <div className="dept-row" style=${{ marginTop: 6 }}>
                ${parseDepartments(departments).map((d) => html`<span key=${d} className="dept-chip light">${d}</span>`)}
              </div>
            `}
          </div>
          <div className="field">
            <label>Alamat Sekolah</label>
            <input
              value=${letterheadAddress}
              maxLength=${200}
              onInput=${(e) => setLetterheadAddress(e.target.value)}
              placeholder="Mis. Jl. Raya Pendidikan No. 12, Kota..."
            />
          </div>
          <div className="field">
            <label>Kontak / Email / Website / NPSN</label>
            <input
              value=${letterheadContact}
              maxLength=${150}
              onInput=${(e) => setLetterheadContact(e.target.value)}
              placeholder="Mis. Telp. (021) 123456 • Email: info@sekolah.sch.id"
            />
          </div>
          <button
            className="btn full"
            disabled=${busy}
            onClick=${() => onSaveSettings(buildSettingsPayload())}
          >Simpan Logo, Kop & Jurusan</button>
        </div>

        <div className="card">
          <h3>Pengaturan Huruf</h3>
          <p className="muted" style=${{ fontSize: 12, marginTop: 0 }}>
            Pilih gaya huruf dan ukuran teks aplikasi. Berlaku langsung di Web, laporan HTML/PDF, serta Android.
          </p>
          <div className="chip-row">
            ${[
              ["SANS", "Sans (Modern)"],
              ["SERIF", "Serif (Resmi)"],
              ["MONO", "Mono (Teknis)"],
              ["ROUNDED", "Rounded (Ramah)"]
            ].map(([key, label]) => html`
              <button
                key=${key}
                className=${`chip ${fontFamily === key ? "active" : ""}`}
                onClick=${() => setFontFamily(key)}
              >${label}</button>
            `)}
          </div>
          <div className="field">
            <label>Ukuran Huruf: ${fontScalePercent}%</label>
            <input
              type="range"
              min="85"
              max="125"
              step="5"
              value=${fontScalePercent}
              onInput=${(e) => setFontScalePercent(Number(e.target.value))}
            />
          </div>
          <div
            className="font-preview"
            style=${{ fontFamily: resolveFontStack(fontFamily), fontSize: `${fontScalePercent}%` }}
          >
            <strong>${schoolName || "HadirKu"}</strong>
            <span>Contoh tampilan teks absensi siswa — Hadir 98% • ${parseDepartments(departments).join(", ") || "Asisten Keperawatan & Farmasi"}</span>
          </div>
          <button
            className="btn full"
            disabled=${busy}
            onClick=${() => onSaveSettings(buildSettingsPayload())}
          >Simpan Pengaturan Huruf</button>
        </div>

        <div className="card">
          <h3>Pengaturan Halaman Utama</h3>
          <p className="muted" style=${{ fontSize: 12, marginTop: 0 }}>
            Sesuaikan judul sambutan, subjudul, dan pengumuman yang tampil di Beranda staf dan portal Siswa.
          </p>
          <div className="field">
            <label>Judul Utama Beranda (kosongkan = nama sekolah)</label>
            <input
              value=${homeHeadline}
              maxLength=${100}
              onInput=${(e) => setHomeHeadline(e.target.value)}
              placeholder=${schoolName || "Mis. Selamat Datang di Absensi Digital"}
            />
          </div>
          <div className="field">
            <label>Subjudul Beranda (opsional)</label>
            <input
              value=${homeSubtitle}
              maxLength=${200}
              onInput=${(e) => setHomeSubtitle(e.target.value)}
              placeholder="Mis. Disiplin Hari Ini, Sukses di Masa Depan"
            />
          </div>
          <div className="field">
            <label>Pengumuman / Catatan Banner Beranda (opsional)</label>
            <textarea
              rows="2"
              maxLength=${220}
              value=${homeBannerNote}
              onInput=${(e) => setHomeBannerNote(e.target.value)}
              placeholder="Mis. Absensi pagi dibuka pukul 06.30–07.15 WIB. Harap siapkan Kartu QR."
            ></textarea>
          </div>
          <div className="two-col" style=${{ marginBottom: 12 }}>
            <div>
              <strong style=${{ display: "block", fontSize: 13, marginBottom: 6 }}>Foto Banner Beranda</strong>
              <div className="banner-preview">
                <img src=${safeLogoSrc(homeBannerUrl) || "./img-smk-students.jpg"} alt="Pratinjau foto beranda" />
              </div>
              <div className="btn-row" style=${{ marginBottom: 8 }}>
                <label className="btn sm" style=${{ cursor: "pointer" }}>
                  Upload Foto Beranda
                  <input
                    type="file"
                    accept="image/png,image/jpeg,image/webp"
                    hidden
                    onChange=${async (e) => {
                      const file = e.target.files?.[0];
                      e.target.value = "";
                      if (!file) return;
                      try {
                        const dataUrl = await compressBannerFile(file, 760);
                        setHomeBannerUrl(dataUrl);
                        onNotify("Foto banner beranda siap disimpan.");
                      } catch (err) {
                        onNotify(err?.message || "Gagal memuat foto beranda.");
                      }
                    }}
                  />
                </label>
                ${homeBannerUrl && html`
                  <button className="btn sm outline" onClick=${() => setHomeBannerUrl("")}>Pakai Default</button>
                `}
              </div>
              <div className="field">
                <label>URL Foto Beranda (opsional, https://)</label>
                <input
                  value=${homeBannerUrl.startsWith("data:") ? "" : homeBannerUrl}
                  onInput=${(e) => setHomeBannerUrl(e.target.value.trim())}
                  placeholder=${homeBannerUrl.startsWith("data:") ? "Foto beranda terunggah" : "https://sekolah.sch.id/banner-beranda.jpg"}
                />
              </div>
            </div>
            <div>
              <strong style=${{ display: "block", fontSize: 13, marginBottom: 6 }}>Foto Halaman Login</strong>
              <div className="banner-preview">
                <img src=${safeLogoSrc(loginBannerUrl) || "./img-smk-login.jpg"} alt="Pratinjau foto halaman login" />
              </div>
              <div className="btn-row" style=${{ marginBottom: 8 }}>
                <label className="btn sm" style=${{ cursor: "pointer" }}>
                  Upload Foto Login
                  <input
                    type="file"
                    accept="image/png,image/jpeg,image/webp"
                    hidden
                    onChange=${async (e) => {
                      const file = e.target.files?.[0];
                      e.target.value = "";
                      if (!file) return;
                      try {
                        const dataUrl = await compressBannerFile(file, 760);
                        setLoginBannerUrl(dataUrl);
                        onNotify("Foto halaman login siap disimpan.");
                      } catch (err) {
                        onNotify(err?.message || "Gagal memuat foto login.");
                      }
                    }}
                  />
                </label>
                ${loginBannerUrl && html`
                  <button className="btn sm outline" onClick=${() => setLoginBannerUrl("")}>Pakai Default</button>
                `}
              </div>
              <div className="field">
                <label>URL Foto Login (opsional, https://)</label>
                <input
                  value=${loginBannerUrl.startsWith("data:") ? "" : loginBannerUrl}
                  onInput=${(e) => setLoginBannerUrl(e.target.value.trim())}
                  placeholder=${loginBannerUrl.startsWith("data:") ? "Foto login terunggah" : "https://sekolah.sch.id/banner-login.jpg"}
                />
              </div>
              <p className="muted" style=${{ fontSize: 11, margin: "4px 0 0" }}>
                Foto disimpan otomatis di perangkat agar tetap tampil di halaman login sebelum masuk akun Google.
              </p>
            </div>
          </div>
          <button
            className="btn full"
            disabled=${busy}
            onClick=${() => onSaveSettings(buildSettingsPayload())}
          >Simpan Halaman Utama</button>
        </div>
        <${BackupManagerCard}
          ownerId=${ws.ownerId}
          settings=${settings}
          students=${students}
          teachers=${teachers}
          subjects=${subjects}
          examSchedules=${examSchedules}
          officers=${officers}
          attendance=${attendance}
          busy=${busy}
          onRestoreBackup=${onRestoreBackup}
          onRefreshData=${onRefreshData}
          onNotify=${onNotify}
        />
        <div className="card">
          <h3>Akun Google Terhubung</h3>
          <p className="muted" style=${{ fontSize: 13 }}>${userEmail}</p>
          <button className="btn danger" onClick=${onSignOut}>Keluar Akun Google</button>
        </div>
      `}

      ${tab === "students" && html`
        <div>
          <div className="card soft-amber">
            <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 10 }}>
              <div>
                <strong>Data Bawaan (${INITIAL_STUDENTS.length} Siswa)</strong>
                <div className="muted" style=${{ fontSize: 12 }}>Kelas X Kesehatan, XI & XII Asisten Farmasi/Keperawatan + registrasi NIPD/NISN</div>
              </div>
              <button className="btn sm" disabled=${busy} onClick=${onSeedStudents}>Muat 78 Siswa</button>
            </div>
          </div>

          <div className="card">
            <div className="btn-row" style=${{ marginBottom: 12 }}>
              <button className="btn sm" onClick=${() => setStuModal({ existing: null })}>+ Tambah Siswa</button>
              <label className="btn sm outline" style=${{ cursor: "pointer" }}>
                Impor CSV
                <input type="file" accept=".csv,text/csv,text/plain" hidden onChange=${async (e) => {
                  const f = e.target.files?.[0];
                  e.target.value = "";
                  if (f) onImportStudents(parseStudentsCsv(await f.text()));
                }} />
              </label>
              ${onBulkPrelinkStudents && html`
                <label className="btn sm soft" style=${{ cursor: "pointer" }} title="Format CSV: NIPD, Email Google">
                  Gabungkan Email (CSV)
                  <input type="file" accept=".csv,text/csv,text/plain" hidden onChange=${async (e) => {
                    const f = e.target.files?.[0];
                    e.target.value = "";
                    if (f) onBulkPrelinkStudents(parseStudentEmailsCsv(await f.text()));
                  }} />
                </label>
                <button className="btn sm outline" onClick=${() => {
                  const samples = students.slice(0, 3).map((s, i) => `${s.nis},siswa${i + 1}@gmail.com`);
                  const csv = ["NIPD,Email", ...(samples.length ? samples : ["24.25.10.001,siswa1@gmail.com"])].join("\n");
                  downloadText("contoh_email_siswa.csv", csv);
                  onNotify("Contoh CSV email siswa diunduh.");
                }}>Contoh CSV Email</button>
              `}
              ${onSyncStudentEmailInvites && html`
                <button className="btn sm outline" disabled=${busy || !students.some((s) => s.linkedEmail)} onClick=${onSyncStudentEmailInvites}>
                  Sinkron Akun Email
                </button>
              `}
              <button className="btn sm soft" disabled=${!students.length} onClick=${() => { downloadText("data_siswa_hadirku.csv", exportStudentsCsv(students)); onNotify("CSV siswa diunduh."); }}>Ekspor CSV</button>
              <input
                style=${{ flex: 1, minWidth: 180, border: "1px solid var(--border)", borderRadius: 10, padding: "8px 12px" }}
                value=${search}
                onInput=${(e) => setSearch(e.target.value)}
                placeholder="Cari nama, NIPD, NISN, kelas, atau email..."
              />
            </div>

            <div className="chip-row" style=${{ marginBottom: 8 }}>
              <button className=${`chip ${accountFilter === "ALL" ? "active" : ""}`} onClick=${() => setAccountFilter("ALL")}>Semua Akun (${students.length})</button>
              <button className=${`chip ${accountFilter === "LINKED" ? "active" : ""}`} onClick=${() => setAccountFilter("LINKED")}>Tertaut (${accountCounts.linked})</button>
              <button className=${`chip ${accountFilter === "READY" ? "active" : ""}`} onClick=${() => setAccountFilter("READY")}>Siap Auto-Login (${accountCounts.ready})</button>
              <button className=${`chip ${accountFilter === "NONE" ? "active" : ""}`} onClick=${() => setAccountFilter("NONE")}>Belum Diatur (${accountCounts.none})</button>
            </div>

            <div className="chip-row">
              ${classes.map((c) => html`
                <button key=${c} className=${`chip ${clsFilter === c ? "active" : ""}`} onClick=${() => setClsFilter(c)}>${c}</button>
              `)}
            </div>

            <div className="table-wrap">
              <table>
                <thead><tr><th>Siswa & Akun</th><th>Kelas</th><th>NIPD / NISN</th><th>Aksi</th></tr></thead>
                <tbody>
                  ${filteredStudents.map((s) => html`
                    <tr key=${s.id}>
                      <td>
                        <div style=${{ display: "flex", alignItems: "flex-start", gap: 10, minWidth: 210 }}>
                          ${safeLogoSrc(s.photoUrl)
                            ? html`<img src=${safeLogoSrc(s.photoUrl)} alt=${s.name} style=${{ width: 38, height: 38, borderRadius: "50%", objectFit: "cover", border: "1px solid var(--border)", flexShrink: 0, marginTop: 2 }} />`
                            : html`<div className="avatar" style=${{ width: 38, height: 38, fontSize: 12, flexShrink: 0, marginTop: 2 }}>${initials(s.name)}</div>`}
                          <div style=${{ minWidth: 0, flex: 1 }}>
                            <strong>${s.name}</strong>
                            ${s.faceEnrolled && html` <span className="pill ok">Wajah</span>`}
                            ${(s.examNumber || s.examRoom) && html`
                              <div className="muted mono" style=${{ fontSize: 11 }}>
                                ${s.examNumber ? `No. ${s.examNumber}` : ""}${s.examNumber && s.examRoom ? " • " : ""}${s.examRoom || ""}
                              </div>
                            `}
                            <div style=${{ display: "flex", flexWrap: "wrap", alignItems: "center", gap: 6, marginTop: 6 }}>
                              ${s.linkedUid
                                ? html`<span className="pill ok" title="Akun Google sudah tertaut">${s.linkedEmail || "Tertaut"}</span>`
                                : s.linkedEmail
                                ? html`<span className="badge TERLAMBAT" title="Siap auto-login saat siswa masuk dengan email ini">Siap: ${s.linkedEmail}</span>`
                                : html`<span className="muted" style=${{ fontSize: 11 }}>Akun belum diatur</span>`}
                              <button className="btn sm" onClick=${() => setAccountModal(s)}>Atur Akun</button>
                            </div>
                          </div>
                        </div>
                      </td>
                      <td>${s.className}</td>
                      <td className="mono">
                        <div>${s.nis}</div>
                        ${s.nisn && html`<div className="muted" style=${{ fontSize: 11 }}>NISN: ${s.nisn}</div>`}
                      </td>
                      <td>
                        <div className="btn-row">
                          <button className="btn sm soft" onClick=${() => onShowQr(s)}>QR</button>
                          ${onShowExamCard && html`<button className="btn sm outline" onClick=${() => onShowExamCard(s, "Semua")}>Kartu Ujian</button>`}
                          <button className="btn sm outline" onClick=${() => setStuModal({ existing: s })}>Ubah / Foto</button>
                          <button className="btn sm danger" onClick=${() => onDeleteStudent(s)}>Hapus</button>
                        </div>
                      </td>
                    </tr>
                  `)}
                  ${!filteredStudents.length && html`<tr><td colSpan="4" className="muted">Tidak ada data siswa.</td></tr>`}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      `}

      ${tab === "teachers" && html`
        <div className="card">
          <div className="btn-row" style=${{ marginBottom: 12 }}>
            <button className="btn sm" onClick=${() => setTchModal({ existing: null })}>+ Tambah Guru</button>
            <label className="btn sm outline" style=${{ cursor: "pointer" }}>
              Impor CSV
              <input type="file" accept=".csv,text/csv,text/plain" hidden onChange=${async (e) => {
                const f = e.target.files?.[0];
                e.target.value = "";
                if (f) onImportTeachers(parseTeachersCsv(await f.text()));
              }} />
            </label>
            <button className="btn sm soft" disabled=${!teachers.length} onClick=${() => { downloadText("data_guru_hadirku.csv", exportTeachersCsv(teachers)); onNotify("CSV guru diunduh."); }}>Ekspor CSV</button>
            ${onSyncTeacherEmailInvites && html`
              <button
                className="btn sm outline"
                disabled=${busy || !teachers.some((t) => String(t.email || "").includes("@"))}
                onClick=${onSyncTeacherEmailInvites}
              >
                Sinkron Akun Guru
              </button>
            `}
          </div>
          <div className="table-wrap">
            <table>
              <thead><tr><th>NIP</th><th>Nama Guru</th><th>Peran</th><th>Mapel / Kelas Binaan</th><th>Kontak</th><th>Aksi</th></tr></thead>
              <tbody>
                ${teachers.map((t) => html`
                  <tr key=${t.id}>
                    <td className="mono">${t.nip}</td>
                    <td><strong>${t.name}</strong></td>
                    <td>${t.role}</td>
                    <td>
                      ${t.subject ? html`<div>${t.subject}</div>` : null}
                      <span className="muted" style=${{ fontSize: 12 }}>${formatClassList(t.homeroomClass) || "-"}</span>
                    </td>
                    <td className="mono">
                      ${t.email || "-"}
                      ${t.phone ? html`<div className="muted" style=${{ fontSize: 11 }}>${t.phone}</div>` : null}
                    </td>
                    <td>
                      <div className="btn-row">
                        <button className="btn sm outline" onClick=${() => setTchModal({ existing: t })}>Ubah</button>
                        <button className="btn sm danger" onClick=${() => onDeleteTeacher(t)}>Hapus</button>
                      </div>
                    </td>
                  </tr>
                `)}
                ${!teachers.length && html`<tr><td colSpan="6" className="muted">Belum ada data guru.</td></tr>`}
              </tbody>
            </table>
          </div>
        </div>
      `}

      ${tab === "subjects" && html`
        <${SubjectsManager}
          subjects=${subjects}
          teachers=${teachers}
          classes=${classes.filter((c) => c !== "Semua")}
          busy=${busy}
          onSaveSubject=${onSaveSubject}
          onDeleteSubject=${onDeleteSubject}
        />
      `}

      ${tab === "exams" && html`
        <${ExamSchedulesManager}
          settings=${settings}
          students=${students}
          teachers=${teachers}
          subjects=${subjects}
          examSchedules=${examSchedules}
          classes=${classes.filter((c) => c !== "Semua")}
          busy=${busy}
          onSaveSettings=${onSaveSettings}
          onBulkAssignExamRoom=${onBulkAssignExamRoom}
          onBulkDistributeExamRooms=${onBulkDistributeExamRooms}
          onSaveExamSchedule=${onSaveExamSchedule}
          onDeleteExamSchedule=${onDeleteExamSchedule}
          onShowExamCard=${onShowExamCard}
          onNotify=${onNotify}
        />
      `}

      ${tab === "calendar" && html`
        <${CalendarManager}
          settings=${settings}
          busy=${busy}
          onSaveSettings=${onSaveSettings}
          onNotify=${onNotify}
        />
      `}

      ${tab === "pkl" && html`
        <${PklSettingsManager}
          settings=${settings}
          availableClasses=${classes.filter((c) => c !== "Semua")}
          busy=${busy}
          onSaveSettings=${onSaveSettings}
          onNotify=${onNotify}
        />
      `}

      ${tab === "messages" && html`
        <${MessagesManager}
          presences=${presences}
          messages=${messages}
          currentUid=${currentUid}
          busy=${busy}
          onSendMessage=${onSendMessage}
          onReplyMessage=${onReplyMessage}
          onMarkRead=${onMarkReadMessage}
          onDeleteMessage=${onDeleteMessage}
          onNotify=${onNotify}
        />
      `}

      ${tab === "officers" && html`
        <div>
          <div className="card soft-primary">
            <h3>Kode Sekolah Real-Time</h3>
            <p className="muted" style=${{ fontSize: 13, marginTop: 0 }}>
              Bagikan kode ini ke Petugas (Ketua/Wakil/Sekretaris/Walas) dan Siswa. Siswa bergabung memakai tab <strong>Siswa</strong> (Kode + NIPD + NISN).
            </p>
            <div className="btn-row">
              <span className="code-box">${ws.schoolCode || "BELUM ADA"}</span>
              ${ws.isOwner && html`<button className="btn sm" disabled=${busy} onClick=${onRegenerateCode}>${ws.schoolCode ? "Buat Kode Baru" : "Buat Kode"}</button>`}
              ${ws.schoolCode && html`
                <button className="btn sm outline" onClick=${async () => { await navigator.clipboard.writeText(ws.schoolCode); onNotify("Kode Sekolah disalin."); }}>Salin</button>
              `}
            </div>
          </div>

          <div className="card">
            <h3 style=${{ marginTop: 0 }}>Petugas Kelas & Hak Akses</h3>
            <p className="muted" style=${{ fontSize: 12, marginTop: -4, marginBottom: 12 }}>
              <strong>Petugas Kelas</strong> (Ketua, Wakil, Sekretaris, Pengurus) & <strong>Wali Kelas</strong> otomatis login ke kelas tugasnya dan dapat melakukan <strong>Scan QR</strong> serta <strong>Absen Manual Sekaligus</strong> untuk siswa yang belum absen di kelasnya masing-masing.
            </p>
            <div className="btn-row" style=${{ marginBottom: 12 }}>
              <button className="btn sm" onClick=${() => setOffModal(true)}>+ Tambah Petugas Kelas</button>
              ${onBulkSaveOfficers && html`
                <label className="btn sm outline" style=${{ cursor: "pointer" }} title="Format CSV: Nama, Email, Jabatan, Kelas">
                  Impor Petugas (CSV)
                  <input type="file" accept=".csv,text/csv,text/plain" hidden onChange=${async (e) => {
                    const f = e.target.files?.[0];
                    e.target.value = "";
                    if (f) onBulkSaveOfficers(parseOfficersCsv(await f.text()));
                  }} />
                </label>
                <button className="btn sm soft" onClick=${() => {
                  const sampleClass = classes.find((c) => c !== "Semua") || "XII Asisten Farmasi";
                  const csv = [
                    "Nama,Email,Jabatan,Kelas",
                    `Budi Santoso,budi.walas@gmail.com,WALAS,${sampleClass}`,
                    `Siti Rahma,siti.ketua@gmail.com,KETUA_KELAS,${sampleClass}`,
                    `Rani Putri,rani.petugas@gmail.com,PENGURUS,${sampleClass}`,
                    "Admin Sekolah,admin.sekolah@gmail.com,ADMIN,"
                  ].join("\n");
                  downloadText("contoh_impor_petugas.csv", csv);
                  onNotify("Contoh CSV petugas diunduh.");
                }}>Unduh Contoh CSV</button>
              `}
            </div>
            <p className="muted" style=${{ fontSize: 12, marginTop: -4, marginBottom: 10 }}>
              Format CSV: <span className="mono">Nama, Email, Jabatan, Kelas</span> (Jabatan: ADMIN, WALAS, KETUA_KELAS, WAKIL_KETUA, SEKRETARIS, PENGURUS). Petugas otomatis masuk tanpa Kode Sekolah.
            </p>
            <div className="table-wrap">
              <table>
                <thead><tr><th>Petugas</th><th>Email Google</th><th>Jabatan</th><th>Kelas</th><th>Status</th><th>Aksi</th></tr></thead>
                <tbody>
                  ${officers.map((o) => html`
                    <tr key=${o.id}>
                      <td><strong>${o.name}</strong></td>
                      <td className="mono">${o.email}</td>
                      <td>${TITLE_LABELS[o.title] || o.title}</td>
                      <td>${formatClassList(o.assignedClass) || "Semua"}</td>
                      <td>${o.active ? html`<span className="badge HADIR">Aktif</span>` : html`<span className="badge ALPA">Nonaktif</span>`}</td>
                      <td>
                        <div className="btn-row">
                          <button className="btn sm outline" onClick=${() => onToggleOfficer(o)}>${o.active ? "Nonaktifkan" : "Aktifkan"}</button>
                          <button className="btn sm danger" onClick=${() => onDeleteOfficer(o)}>Hapus</button>
                        </div>
                      </td>
                    </tr>
                  `)}
                  ${!officers.length && html`<tr><td colSpan="6" className="muted">Belum ada petugas terdaftar.</td></tr>`}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      `}

      ${stuModal && html`
        <${StudentFormModal}
          existing=${stuModal.existing}
          onClose=${() => setStuModal(null)}
          onSave=${(data) => onSaveStudent(stuModal.existing, data, () => setStuModal(null))}
        />
      `}
      ${accountModal && html`
        <${StudentAccountModal}
          student=${accountModal}
          schoolName=${settings.schoolName || "Sekolah"}
          schoolCode=${ws.schoolCode || ""}
          busy=${busy}
          onClose=${() => setAccountModal(null)}
          onSaveEmail=${(email) => {
            if (onSetStudentAccountEmail) {
              onSetStudentAccountEmail(accountModal, email, () => setAccountModal(null));
            }
          }}
          onResetLink=${() => {
            const target = accountModal;
            setAccountModal(null);
            onResetStudentLink(target);
          }}
          onNotify=${onNotify}
        />
      `}
      ${tchModal && html`
        <${TeacherFormModal}
          key=${tchModal.existing?.id || "new"}
          existing=${tchModal.existing}
          classes=${classes.filter((c) => c !== "Semua")}
          onClose=${() => setTchModal(null)}
          onSave=${(data) => onSaveTeacher(tchModal.existing, data, () => setTchModal(null))}
        />
      `}
      ${offModal && html`
        <${OfficerFormModal}
          students=${students}
          classes=${classes.filter((c) => c !== "Semua")}
          onClose=${() => setOffModal(false)}
          onSave=${(data) => onSaveOfficer(data, () => setOffModal(false))}
        />
      `}
    </div>
  `;
}

function StudentAccountModal({ student, schoolName, schoolCode, busy, onClose, onSaveEmail, onResetLink, onNotify }) {
  const [email, setEmail] = useState(student?.linkedEmail || "");
  const [err, setErr] = useState("");
  const isLinked = Boolean(student?.linkedUid);
  const hasPrelink = !isLinked && Boolean(student?.linkedEmail);
  const statusLabel = isLinked ? "Akun Google Tertaut" : hasPrelink ? "Siap Auto-Login" : "Belum Diatur";
  const shareText = [
    `Info Login Portal Siswa - ${schoolName} (HadirKu)`,
    `Nama: ${student.name} (${student.className})`,
    `NIPD: ${student.nis}`,
    student.nisn ? `NISN: ${student.nisn}` : "",
    schoolCode ? `Kode Sekolah: ${schoolCode}` : "",
    email.trim().includes("@")
      ? `\nCara Cepat (Auto-Login):\nMasuk dengan Google memakai email: ${email.trim().toLowerCase()}`
      : "\nCara Masuk:\nLogin Google -> Gabung Sekolah -> tab Siswa -> masukkan Kode Sekolah, NIPD, dan NISN."
  ].filter(Boolean).join("\n");

  return html`
    <div className="modal-backdrop" onClick=${() => !busy && onClose()}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>Atur Akun Siswa</h3>
        <div style=${{ marginBottom: 12 }}>
          <strong style=${{ display: "block", fontSize: 15 }}>${student.name}</strong>
          <span className="muted" style=${{ fontSize: 12 }}>${student.className} • NIPD ${student.nis}</span>
          <div style=${{ marginTop: 6 }}>
            <span className=${isLinked ? "pill ok" : hasPrelink ? "badge TERLAMBAT" : "pill"}>${statusLabel}</span>
          </div>
        </div>
        <div className="field">
          <label>Email Google Siswa (Auto-Login)</label>
          <input
            type="email"
            value=${email}
            onInput=${(e) => { setEmail(e.target.value); setErr(""); }}
            placeholder="siswa@gmail.com"
          />
          <small className="muted">
            ${isLinked
              ? "Jika email diubah dan disimpan, tautan Google lama akan diputuskan otomatis dan diganti ke email baru."
              : "Saat siswa login dengan Google memakai email ini, langsung masuk ke Portal Siswa tanpa mengetik Kode Sekolah."}
          </small>
        </div>
        <div className="card soft-primary" style=${{ padding: 12, marginBottom: 12 }}>
          <strong style=${{ display: "block", fontSize: 12, marginBottom: 4 }}>Info Login Alternatif</strong>
          <div className="mono" style=${{ fontSize: 12 }}>
            Kode: ${schoolCode || "-"} • NIPD: ${student.nis}${student.nisn ? ` • NISN: ${student.nisn}` : ""}
          </div>
          <div className="btn-row" style=${{ marginTop: 8 }}>
            <button className="btn sm outline" onClick=${async () => {
              await navigator.clipboard.writeText(shareText);
              onNotify(`Info login ${student.name} disalin.`);
            }}>Salin Info Login</button>
          </div>
        </div>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <div className="btn-row" style=${{ justifyContent: "space-between", flexWrap: "wrap" }}>
          <div>
            ${(isLinked || student.linkedEmail) && html`
              <button className="btn danger sm" disabled=${busy} onClick=${onResetLink}>Putuskan / Reset Akun</button>
            `}
          </div>
          <div className="btn-row">
            <button className="btn outline sm" disabled=${busy} onClick=${onClose}>Tutup</button>
            <button className="btn sm" disabled=${busy} onClick=${() => {
              const clean = email.trim().toLowerCase();
              if (clean && (!clean.includes("@") || clean.length < 5)) {
                return setErr("Format email Google belum valid.");
              }
              onSaveEmail(clean);
            }}>${busy ? "Menyimpan..." : "Simpan Akun"}</button>
          </div>
        </div>
      </div>
    </div>
  `;
}

function StudentFormModal({ existing, onClose, onSave }) {
  const [nis, setNis] = useState(existing?.nis || "");
  const [nisn, setNisn] = useState(existing?.nisn || "");
  const [name, setName] = useState(existing?.name || "");
  const [className, setClassName] = useState(existing?.className || "");
  const [examNumber, setExamNumber] = useState(existing?.examNumber || "");
  const [examRoom, setExamRoom] = useState(existing?.examRoom || "");
  const [linkedEmail, setLinkedEmail] = useState(existing?.linkedEmail || "");
  const [photoUrl, setPhotoUrl] = useState(existing?.photoUrl || "");
  const [err, setErr] = useState("");
  const alreadyLinked = Boolean(existing?.linkedUid);
  const safePhoto = safeLogoSrc(photoUrl);
  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>${existing ? "Ubah Data Siswa" : "Tambah Siswa Baru"}</h3>
        <div style=${{ display: "flex", alignItems: "center", gap: 14, marginBottom: 14, padding: 12, borderRadius: 12, background: "var(--surface-soft, #f1f5f9)" }}>
          ${safePhoto
            ? html`<img src=${safePhoto} alt="Foto profil siswa" style=${{ width: 64, height: 64, borderRadius: "50%", objectFit: "cover", border: "2px solid var(--primary)", flexShrink: 0 }} />`
            : html`<div className="avatar" style=${{ width: 64, height: 64, fontSize: 20, background: "var(--primary)", color: "#fff", flexShrink: 0 }}>${initials(name || existing?.name || "S")}</div>`}
          <div style=${{ flex: 1, minWidth: 0 }}>
            <strong style=${{ display: "block", fontSize: 13, marginBottom: 6 }}>Foto Profil Siswa (opsional)</strong>
            <div className="btn-row" style=${{ marginTop: 0 }}>
              <label className="btn sm soft" style=${{ cursor: "pointer" }}>
                Pilih Foto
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
        <div className="field">
          <label>Atau URL Foto Profil (https://, opsional)</label>
          <input
            value=${photoUrl.startsWith("data:") ? "" : photoUrl}
            onInput=${(e) => { setPhotoUrl(e.target.value.trim()); setErr(""); }}
            placeholder=${photoUrl.startsWith("data:") ? "Foto tersimpan dari galeri/file" : "https://sekolah.sch.id/foto-siswa.jpg"}
          />
        </div>
        <div className="field"><label>NIPD / NIS</label><input value=${nis} onInput=${(e) => setNis(e.target.value)} /></div>
        <div className="field"><label>NISN</label><input value=${nisn} onInput=${(e) => setNisn(e.target.value)} /></div>
        <div className="field"><label>Nama Lengkap</label><input value=${name} onInput=${(e) => setName(e.target.value)} /></div>
        <div className="field"><label>Kelas</label><input value=${className} onInput=${(e) => setClassName(e.target.value)} placeholder="Mis. XII Asisten Farmasi" /></div>
        <div className="field">
          <label>Email Google Siswa (Auto-Login, opsional)</label>
          <input
            type="email"
            disabled=${alreadyLinked}
            value=${linkedEmail}
            onInput=${(e) => setLinkedEmail(e.target.value)}
            placeholder="siswa@gmail.com"
          />
          ${alreadyLinked && html`<small className="muted">Akun sudah tertaut. Gunakan Reset Akun untuk mengganti email.</small>`}
        </div>
        <div className="two-col">
          <div className="field"><label>No. Peserta Ujian (opsional)</label><input value=${examNumber} onInput=${(e) => setExamNumber(e.target.value)} placeholder="Mis. PES-2026-001" /></div>
          <div className="field"><label>Ruang Ujian (opsional)</label><input value=${examRoom} onInput=${(e) => setExamRoom(e.target.value)} placeholder="Mis. Ruang 01" /></div>
        </div>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button className="btn outline sm" onClick=${onClose}>Batal</button>
          <button className="btn sm" onClick=${() => {
            if (!nis.trim() || name.trim().length < 2 || !className.trim()) return setErr("NIPD, nama, dan kelas wajib diisi.");
            if (photoUrl && !photoUrl.startsWith("data:") && !/^https:\/\/[^\s"'<>]+$/.test(photoUrl)) {
              return setErr("URL foto profil harus diawali https://");
            }
            onSave({ nis, nisn, name, className, qrCode: nis.trim(), examNumber, examRoom, linkedEmail: linkedEmail.trim().toLowerCase(), photoUrl });
          }}>Simpan</button>
        </div>
      </div>
    </div>
  `;
}

function TeacherFormModal({ existing, classes, onClose, onSave }) {
  const [nip, setNip] = useState(existing?.nip || "");
  const [name, setName] = useState(existing?.name || "");
  const [role, setRole] = useState(existing?.role || "WALAS");
  const [selectedClasses, setSelectedClasses] = useState(() => {
    const parsed = parseClassList(existing?.homeroomClass);
    return parsed.length ? parsed : classes[0] ? [classes[0]] : [];
  });
  const [customClass, setCustomClass] = useState("");
  const [subject, setSubject] = useState(existing?.subject || "");
  const [phone, setPhone] = useState(existing?.phone || "");
  const [email, setEmail] = useState(existing?.email || "");
  const [err, setErr] = useState("");

  const allOptions = useMemo(() => {
    const set = new Set([...(classes || []), ...selectedClasses]);
    return Array.from(set).filter(Boolean).sort();
  }, [classes, selectedClasses]);

  const toggleClass = (cls) => {
    setSelectedClasses((prev) =>
      prev.includes(cls) ? prev.filter((c) => c !== cls) : [...prev, cls]
    );
    setErr("");
  };

  const addCustomClass = () => {
    const parts = parseClassList(customClass);
    if (!parts.length) return;
    setSelectedClasses((prev) => {
      const merged = new Set(prev);
      parts.forEach((p) => merged.add(p));
      return Array.from(merged);
    });
    setCustomClass("");
    setErr("");
  };

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>${existing ? "Ubah Data Guru" : "Tambah Guru Baru"}</h3>
        <div className="field"><label>NIP / NUPTK</label><input value=${nip} onInput=${(e) => setNip(e.target.value)} placeholder="Mis. 19850101... atau -" /></div>
        <div className="field"><label>Nama Lengkap</label><input value=${name} onInput=${(e) => setName(e.target.value)} /></div>
        <div className="field"><label>Peran</label>
          <select value=${role} onChange=${(e) => setRole(e.target.value)}>
            <option value="WALAS">Wali Kelas</option>
            <option value="GURU">Guru</option>
            <option value="ADMIN">Admin</option>
          </select>
        </div>
        ${role === "WALAS" && html`
          <div className="field">
            <label>Kelas Binaan (bisa pilih lebih dari 1 kelas)</label>
            <div className="chip-row" style=${{ marginBottom: 8 }}>
              ${allOptions.map((cls) => {
                const active = selectedClasses.includes(cls);
                return html`
                  <button
                    key=${cls}
                    type="button"
                    className=${`chip ${active ? "active" : ""}`}
                    onClick=${() => toggleClass(cls)}
                  >${active ? `✓ ${cls}` : cls}</button>
                `;
              })}
            </div>
            <div style=${{ display: "flex", gap: 6 }}>
              <input
                value=${customClass}
                onInput=${(e) => setCustomClass(e.target.value)}
                placeholder="Tambah kelas lain (pisahkan koma jika >1)"
                style=${{ flex: 1 }}
              />
              <button type="button" className="btn sm outline" onClick=${addCustomClass}>Tambah</button>
            </div>
            <div className="muted" style=${{ fontSize: 11, marginTop: 4 }}>
              Terpilih (${selectedClasses.length}): <strong>${selectedClasses.join(", ") || "Belum ada"}</strong>
            </div>
          </div>
        `}
        <div className="field"><label>Mata Pelajaran Diampu (opsional)</label><input value=${subject} onInput=${(e) => setSubject(e.target.value)} placeholder="Mis. Farmakologi Dasar" /></div>
        <div className="two-col">
          <div className="field"><label>Email</label><input value=${email} onInput=${(e) => setEmail(e.target.value)} /></div>
          <div className="field"><label>No. HP (opsional)</label><input value=${phone} onInput=${(e) => setPhone(e.target.value)} /></div>
        </div>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button className="btn outline sm" onClick=${onClose}>Batal</button>
          <button className="btn sm" onClick=${() => {
            if (!nip.trim() || name.trim().length < 2) return setErr("NIP dan nama wajib diisi.");
            const extra = parseClassList(customClass);
            const finalClasses = Array.from(new Set([...selectedClasses, ...extra]));
            onSave({
              nip,
              name,
              role,
              homeroomClass: role === "WALAS" ? normalizeClassList(finalClasses.join(",")) : "",
              subject,
              phone,
              email
            });
          }}>Simpan</button>
        </div>
      </div>
    </div>
  `;
}

function OfficerFormModal({ students, classes, onClose, onSave }) {
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [title, setTitle] = useState("KETUA_KELAS");
  const [assignedClass, setAssignedClass] = useState(classes[0] || "");
  const [walasClasses, setWalasClasses] = useState(classes[0] ? [classes[0]] : []);
  const [studentId, setStudentId] = useState("");
  const [studentSearch, setStudentSearch] = useState("");
  const [err, setErr] = useState("");

  const filteredOfficerStudents = useMemo(() => {
    const q = studentSearch.trim().toLowerCase();
    if (!q) return students;
    return students.filter(
      (s) =>
        (s.name || "").toLowerCase().includes(q) ||
        (s.nis || "").toLowerCase().includes(q) ||
        (s.nisn || "").toLowerCase().includes(q) ||
        (s.className || "").toLowerCase().includes(q)
    );
  }, [students, studentSearch]);

  const isStudentRole = ["KETUA_KELAS", "WAKIL_KETUA", "SEKRETARIS", "PENGURUS"].includes(title);
  const toggleWalasClass = (cls) => {
    setWalasClasses((prev) =>
      prev.includes(cls) ? prev.filter((c) => c !== cls) : [...prev, cls]
    );
    setErr("");
  };

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" onClick=${(e) => e.stopPropagation()}>
        <h3>Tambah Petugas Kelas / Akses</h3>
        <div className="field"><label>Jabatan</label>
          <select value=${title} onChange=${(e) => setTitle(e.target.value)}>
            <option value="PENGURUS">Petugas Kelas (Pengurus)</option>
            <option value="KETUA_KELAS">Ketua Kelas</option>
            <option value="WAKIL_KETUA">Wakil Ketua</option>
            <option value="SEKRETARIS">Sekretaris</option>
            <option value="WALAS">Wali Kelas (bisa >1 kelas)</option>
            <option value="ADMIN">Admin</option>
          </select>
        </div>
        ${isStudentRole && students.length > 0 && html`
          <div className="field">
            <label>Cari & Pilih dari Daftar Siswa (opsional)</label>
            <input
              style=${{ marginBottom: 6 }}
              value=${studentSearch}
              onInput=${(e) => setStudentSearch(e.target.value)}
              placeholder="Cari nama, NIPD, atau kelas..."
            />
            <select value=${studentId} onChange=${(e) => {
              const s = students.find((x) => x.id === e.target.value);
              setStudentId(e.target.value);
              if (s) { setName(s.name); setAssignedClass(s.className); }
            }}>
              <option value="">-- Pilih Siswa Pengurus (${filteredOfficerStudents.length}) --</option>
              ${filteredOfficerStudents.map((s) => html`<option key=${s.id} value=${s.id}>${s.name} (${s.className} • ${s.nis})</option>`)}
            </select>
          </div>
        `}
        <div className="field"><label>Nama Petugas</label><input value=${name} onInput=${(e) => setName(e.target.value)} /></div>
        <div className="field"><label>Email Google Petugas</label><input value=${email} onInput=${(e) => setEmail(e.target.value)} placeholder="nama@gmail.com" /></div>
        ${title === "WALAS" && html`
          <div className="field">
            <label>Kelas Binaan (bisa pilih lebih dari 1 kelas)</label>
            <div className="chip-row" style=${{ marginBottom: 6 }}>
              ${classes.map((c) => {
                const active = walasClasses.includes(c);
                return html`
                  <button
                    key=${c}
                    type="button"
                    className=${`chip ${active ? "active" : ""}`}
                    onClick=${() => toggleWalasClass(c)}
                  >${active ? `✓ ${c}` : c}</button>
                `;
              })}
            </div>
            <div className="muted" style=${{ fontSize: 11 }}>
              Terpilih (${walasClasses.length}): <strong>${walasClasses.join(", ") || "Belum ada"}</strong>
            </div>
          </div>
        `}
        ${title !== "ADMIN" && title !== "WALAS" && html`
          <div className="field">
            <label>Kelas Tugas</label>
            <select value=${assignedClass} onChange=${(e) => setAssignedClass(e.target.value)}>
              ${classes.map((c) => html`<option key=${c} value=${c}>${c}</option>`)}
            </select>
          </div>
        `}
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13 }}>${err}</p>`}
        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button className="btn outline sm" onClick=${onClose}>Batal</button>
          <button className="btn sm" onClick=${() => {
            if (name.trim().length < 2 || !email.includes("@")) return setErr("Nama dan email Google valid wajib diisi.");
            const finalClass =
              title === "ADMIN"
                ? ""
                : title === "WALAS"
                ? normalizeClassList(walasClasses.join(","))
                : assignedClass;
            if (title !== "ADMIN" && !finalClass) return setErr("Pilih minimal 1 kelas tugas.");
            onSave({ name, email, title, assignedClass: finalClass, studentId });
          }}>Simpan</button>
        </div>
      </div>
    </div>
  `;
}
