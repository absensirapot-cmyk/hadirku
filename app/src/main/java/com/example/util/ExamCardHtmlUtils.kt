package com.example.util

import android.graphics.Bitmap
import android.util.Base64
import com.example.data.ExamSchedule
import com.example.data.SchoolSettings
import com.example.data.Student
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

object ExamCardHtmlUtils {

    private val idLocale = Locale("id", "ID")

    private fun htmlEscape(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

    fun formatExamDateId(dateKey: String): String {
        if (!dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return dateKey
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            SimpleDateFormat("EEE, dd MMM yyyy", idLocale).format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun getSchedulesForStudent(
        schedules: List<ExamSchedule>,
        student: Student,
        examTitleFilter: String = "Semua",
        dateFrom: String = "",
        dateTo: String = "",
        roomFilter: String = "Semua"
    ): List<ExamSchedule> {
        val stuClass = student.className.trim().lowercase()
        val rawFrom = dateFrom.trim()
        val rawTo = dateTo.trim()
        val (fromKey, toKey) = if (rawFrom.isNotEmpty() && rawTo.isNotEmpty() && rawFrom > rawTo) {
            rawTo to rawFrom
        } else {
            rawFrom to rawTo
        }
        val cleanRoom = roomFilter.trim()
        return schedules.filter { sc ->
            val scClass = sc.className.trim().lowercase()
            val classMatches = scClass.isEmpty() || scClass == "semua kelas" || scClass == stuClass
            val titleMatches = examTitleFilter == "Semua" || examTitleFilter.isBlank() || sc.examTitle == examTitleFilter
            val dateMatches = (fromKey.isEmpty() || sc.dateKey >= fromKey) && (toKey.isEmpty() || sc.dateKey <= toKey)
            val roomMatches = cleanRoom.isEmpty() || cleanRoom == "Semua" || sc.room.equals(cleanRoom, ignoreCase = true)
            classMatches && titleMatches && dateMatches && roomMatches
        }.sortedWith(compareBy({ it.dateKey }, { it.startTime }, { it.subjectName.lowercase() }))
    }

    fun deriveStudentExamRoom(
        student: Student,
        stuSchedules: List<ExamSchedule>,
        defaultRoom: String = ""
    ): String {
        val explicit = student.examRoom?.trim().orEmpty()
        if (explicit.isNotEmpty()) return explicit
        val cleanDefault = defaultRoom.trim()
        if (cleanDefault.isNotEmpty()) return cleanDefault
        val rooms = stuSchedules.map { it.room.trim() }.filter { it.isNotEmpty() }.distinct()
        return if (rooms.isNotEmpty()) rooms.joinToString(", ") else "-"
    }

    fun deriveStudentExamNumber(student: Student): String {
        val explicit = student.examNumber?.trim().orEmpty()
        if (explicit.isNotEmpty()) return explicit
        return "PES-${student.nis}"
    }

    private fun buildQrDataUrl(payload: String, sizePx: Int = 220): String {
        val bmp = QrAndGeoUtils.generateQrBitmap(payload, sizePx) ?: return ""
        return try {
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            "data:image/png;base64,$encoded"
        } catch (_: Exception) {
            ""
        }
    }

    fun exportExamCardsHtml(
        students: List<Student>,
        schedules: List<ExamSchedule>,
        settings: SchoolSettings,
        examTitleFilter: String = "Semua",
        dateFrom: String = "",
        dateTo: String = "",
        roomFilter: String = "Semua",
        academicYear: String = settings.academicYear,
        defaultRoom: String = settings.defaultExamRoom,
        cardsPerPage: Int = 1,
        examTitleOverride: String = ""
    ): String {
        val perPage = cardsPerPage.coerceIn(1, 3)
        val cleanYear = academicYear.trim()
        val cleanTitleOverride = examTitleOverride.trim()
        val logoSrc = QrAndGeoUtils.safeLogoUrl(settings.logoDataUrl)
        val foundationSrc = QrAndGeoUtils.safeLogoUrl(settings.foundationLogoDataUrl)
        val deptText = settings.departmentList().joinToString(" • ")
        // Always Logo Sekolah on LEFT, Logo Yayasan on RIGHT
        val leftLogo = logoSrc.ifEmpty { foundationSrc }
        val leftAlt = if (logoSrc.isNotEmpty()) settings.schoolName else "Yayasan"
        val rightLogo = if (logoSrc.isNotEmpty() && foundationSrc.isNotEmpty()) foundationSrc else ""
        val needSpacer = leftLogo.isNotEmpty() && rightLogo.isEmpty()

        val fontStack = when (settings.fontFamily.trim().uppercase()) {
            "SERIF" -> """Georgia,"Times New Roman",Times,serif"""
            "MONO" -> """ui-monospace,SFMono-Regular,Menlo,Monaco,Consolas,monospace"""
            "ROUNDED" -> """"Nunito","Quicksand",ui-rounded,system-ui,sans-serif"""
            else -> """system-ui,-apple-system,"Segoe UI",Roboto,sans-serif"""
        }
        val fontPct = settings.fontScaleInt()
        val printedDate = QrAndGeoUtils.formatGreetingDate()

        val kopHtml = buildString {
            append("""<div class="kop">""")
            if (leftLogo.isNotEmpty()) {
                append("""<img src="${htmlEscape(leftLogo)}" alt="Logo ${htmlEscape(leftAlt)}">""")
            }
            append("""<div class="kop-body">""")
            if (settings.letterheadHeader.isNotBlank()) {
                append("""<div class="kop-header">${htmlEscape(settings.letterheadHeader)}</div>""")
            }
            append("""<div class="kop-name">${htmlEscape(settings.schoolName)}</div>""")
            if (deptText.isNotEmpty()) {
                append("""<div class="kop-dept">${htmlEscape(deptText)}</div>""")
            }
            if (settings.letterheadAddress.isNotBlank()) {
                append("""<p class="kop-meta">${htmlEscape(settings.letterheadAddress)}</p>""")
            }
            if (settings.letterheadContact.isNotBlank()) {
                append("""<p class="kop-meta">${htmlEscape(settings.letterheadContact)}</p>""")
            }
            append("""</div>""")
            when {
                rightLogo.isNotEmpty() -> append("""<img src="${htmlEscape(rightLogo)}" alt="Logo Yayasan">""")
                needSpacer -> append("""<div class="kop-spacer"></div>""")
            }
            append("""</div>""")
        }

        val filterParts = buildList {
            if (cleanTitleOverride.isNotEmpty()) add("Ujian: $cleanTitleOverride")
            else if (examTitleFilter != "Semua" && examTitleFilter.isNotBlank()) add("Ujian: $examTitleFilter")
            if (cleanYear.isNotEmpty()) add("TP: $cleanYear")
            if (roomFilter != "Semua" && roomFilter.isNotBlank()) add("Ruang: $roomFilter")
            else if (defaultRoom.isNotBlank()) add("Ruang: ${defaultRoom.trim()}")
            add("Tata Letak: $perPage Kartu / Lembar A4")
            val rf = dateFrom.trim()
            val rt = dateTo.trim()
            if (rf.isNotEmpty() || rt.isNotEmpty()) {
                val rangeText = when {
                    rf.isNotEmpty() && rt.isNotEmpty() -> "${formatExamDateId(rf)} – ${formatExamDateId(rt)}"
                    rf.isNotEmpty() -> "Mulai ${formatExamDateId(rf)}"
                    else -> "Sampai ${formatExamDateId(rt)}"
                }
                add("Tanggal: $rangeText")
            }
        }
        val filterInfoText = filterParts.joinToString(" • ")

        val singleCards = students.map { student ->
            val stuSchedules = getSchedulesForStudent(
                schedules = schedules,
                student = student,
                examTitleFilter = examTitleFilter,
                dateFrom = dateFrom,
                dateTo = dateTo,
                roomFilter = roomFilter
            )
            val room = deriveStudentExamRoom(student, stuSchedules, defaultRoom)
            val examNo = deriveStudentExamNumber(student)
            val qrValue = QrAndGeoUtils.effectiveQrCode(student.qrCode, student.nis)
            val qrImg = buildQrDataUrl(qrValue)
            val rawBannerTitle = when {
                cleanTitleOverride.isNotEmpty() -> cleanTitleOverride
                examTitleFilter != "Semua" && examTitleFilter.isNotBlank() -> examTitleFilter
                stuSchedules.isNotEmpty() -> stuSchedules.first().examTitle
                settings.defaultExamTitle.isNotBlank() -> settings.defaultExamTitle
                else -> "UJIAN SEKOLAH"
            }
            val bannerSubtitle = if (cleanYear.isNotEmpty()) "$rawBannerTitle • Tahun Pelajaran $cleanYear" else rawBannerTitle

            val visibleScheds = if (perPage == 3 && stuSchedules.size > 6) stuSchedules.take(6) else stuSchedules
            val rowsHtml = if (visibleScheds.isEmpty()) {
                """<tr><td colspan="5" style="text-align:center;color:#526a71;">Belum ada jadwal ujian untuk kelas ${htmlEscape(student.className)}.</td></tr>"""
            } else {
                visibleScheds.joinToString("\n") { sc ->
                    val subjLabel = buildString {
                        append(sc.subjectName)
                        if (!sc.subjectCode.isNullOrBlank()) append(" (${sc.subjectCode})")
                    }
                    """<tr>
                        <td class="mono">${htmlEscape(formatExamDateId(sc.dateKey))}</td>
                        <td class="mono">${htmlEscape(sc.startTime)}–${htmlEscape(sc.endTime)}</td>
                        <td><strong>${htmlEscape(subjLabel)}</strong></td>
                        <td>${htmlEscape(sc.room)}</td>
                        <td>${htmlEscape(sc.proctorName.orEmpty().ifBlank { "-" })}</td>
                    </tr>"""
                }
            }

            """<section class="exam-card">
  $kopHtml
  <div class="exam-banner">
    <div class="t1">KARTU PESERTA UJIAN</div>
    <div class="t2">${htmlEscape(bannerSubtitle)}</div>
  </div>
  <div class="id-grid">
    <div class="id-info">
      <div class="id-line"><span>Nama Lengkap</span><strong>${htmlEscape(student.name)}</strong></div>
      <div class="id-line"><span>No. Peserta</span><strong class="mono">${htmlEscape(examNo)}</strong></div>
      <div class="id-line"><span>NIPD / NISN</span><span class="mono">${htmlEscape(student.nis)}${if (!student.nisn.isNullOrBlank()) " / ${htmlEscape(student.nisn)}" else ""}</span></div>
      <div class="id-line"><span>Kelas</span><span>${htmlEscape(student.className)}</span></div>
      <div class="id-line"><span>Ruang Ujian</span><span class="room-pill">${htmlEscape(room)}</span></div>
    </div>
    <div class="qr-wrap">
      ${if (qrImg.isNotEmpty()) """<img src="$qrImg" alt="QR ${htmlEscape(qrValue)}">""" else ""}
      <div class="mono qr-lbl">${htmlEscape(qrValue)}</div>
    </div>
  </div>
  <h4 class="sec-title">JADWAL UJIAN</h4>
  <table class="sch-table">
    <thead><tr><th>Tanggal</th><th>Waktu</th><th>Mata Pelajaran</th><th>Ruang</th><th>Pengawas</th></tr></thead>
    <tbody>$rowsHtml</tbody>
  </table>
  <div class="card-foot">
    <div class="rules">
      <strong>Tata Tertib Singkat:</strong>
      <ol>
        <li>Peserta wajib hadir 15 menit sebelum ujian dimulai.</li>
        <li>Kartu ujian wajib dibawa dan ditunjukkan kepada pengawas.</li>
        <li>Dilarang membawa alat komunikasi atau catatan terlarang.</li>
      </ol>
    </div>
    <div class="sign">
      <div>${htmlEscape(printedDate)}</div>
      <div>Ketua Panitia Ujian,</div>
      <div class="sign-line"></div>
      <div class="muted">${htmlEscape(settings.schoolName)}</div>
    </div>
  </div>
</section>"""
        }

        val totalPages = if (singleCards.isEmpty()) 0 else (singleCards.size + perPage - 1) / perPage
        val pagesHtml = singleCards.chunked(perPage).joinToString("\n") { chunk ->
            """<div class="print-page per-page-$perPage">${chunk.joinToString("\n")}</div>"""
        }

        return """<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Kartu Ujian — ${htmlEscape(settings.schoolName)}</title>
<style>
  @page{size:A4 portrait;margin:6mm;}
  *{box-sizing:border-box;}
  body{font-family:$fontStack;font-size:${fontPct}%;background:#f2f6f8;color:#102227;margin:0;padding:14px;}
  .toolbar{max-width:794px;margin:0 auto 12px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;}
  .btn-print{background:#0f5c6e;color:#fff;border:0;padding:10px 18px;border-radius:10px;font-weight:700;cursor:pointer;}
  .print-page{max-width:794px;margin:0 auto 18px;display:flex;flex-direction:column;gap:10px;page-break-after:always;break-after:page;}
  .print-page:last-of-type{page-break-after:auto;break-after:auto;}
  .exam-card{background:#fff;border:1.5px solid #0f5c6e;border-radius:12px;padding:16px 20px;page-break-inside:avoid;break-inside:avoid;position:relative;}
  .kop{display:flex;align-items:center;gap:12px;border-bottom:2.5px double #102227;padding-bottom:8px;margin-bottom:10px;}
  .kop img{width:58px;height:58px;object-fit:contain;flex-shrink:0;}
  .kop-spacer{width:58px;flex-shrink:0;}
  .kop-body{flex:1;text-align:center;}
  .kop-header{font-size:0.72em;font-weight:700;color:#0f5c6e;text-transform:uppercase;letter-spacing:.4px;}
  .kop-name{font-size:1.2em;font-weight:800;color:#102227;margin:1px 0;}
  .kop-dept{font-size:0.72em;font-weight:700;color:#b45309;}
  .kop-meta{font-size:0.68em;color:#41585f;margin:1px 0 0;}
  .exam-banner{background:#0f5c6e;color:#fff;text-align:center;border-radius:8px;padding:7px 10px;margin-bottom:10px;}
  .exam-banner .t1{font-weight:800;font-size:1em;letter-spacing:.7px;}
  .exam-banner .t2{font-size:0.78em;opacity:.95;}
  .id-grid{display:flex;gap:12px;align-items:center;justify-content:space-between;margin-bottom:10px;}
  .id-info{flex:1;display:flex;flex-direction:column;gap:4px;font-size:0.84em;}
  .id-line{display:flex;gap:8px;align-items:center;border-bottom:1px dashed #d5e2e6;padding-bottom:2px;}
  .id-line span:first-child{width:102px;color:#526a71;font-weight:600;flex-shrink:0;}
  .room-pill{background:#dcfce7;color:#15803d;padding:1px 8px;border-radius:999px;font-weight:700;}
  .qr-wrap{border:1.5px solid #cdeff4;border-radius:8px;padding:5px;text-align:center;flex-shrink:0;background:#fff;}
  .qr-wrap img{width:86px;height:86px;display:block;margin:0 auto;}
  .qr-lbl{font-size:9px;color:#526a71;margin-top:2px;}
  .sec-title{font-size:0.74em;letter-spacing:.4px;color:#0f5c6e;margin:6px 0 4px;}
  .sch-table{width:100%;border-collapse:collapse;font-size:0.74em;}
  .sch-table th,.sch-table td{border:1px solid #d5e2e6;padding:4px 6px;text-align:left;}
  .sch-table th{background:#e6f6f8;color:#062c35;}
  .mono{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;}
  .card-foot{display:flex;justify-content:space-between;gap:14px;margin-top:10px;font-size:0.71em;align-items:flex-end;}
  .rules{flex:1;color:#41585f;}
  .rules ol{margin:3px 0 0;padding-left:15px;}
  .sign{width:175px;text-align:center;flex-shrink:0;}
  .sign-line{height:34px;border-bottom:1px solid #102227;margin:2px 8px;}
  .muted{color:#526a71;}

  /* 2 kartu per halaman A4 */
  .per-page-2 .exam-card{padding:10px 14px;border-radius:8px;}
  .per-page-2 .exam-card + .exam-card{margin-top:2px;}
  .per-page-2 .kop{gap:8px;padding-bottom:5px;margin-bottom:6px;border-bottom-width:2px;}
  .per-page-2 .kop img,.per-page-2 .kop-spacer{width:40px;height:40px;}
  .per-page-2 .kop-name{font-size:1em;}
  .per-page-2 .kop-header,.per-page-2 .kop-dept{font-size:0.65em;}
  .per-page-2 .kop-meta{font-size:0.6em;}
  .per-page-2 .exam-banner{padding:4px 8px;margin-bottom:6px;}
  .per-page-2 .exam-banner .t1{font-size:0.86em;}
  .per-page-2 .exam-banner .t2{font-size:0.68em;}
  .per-page-2 .id-grid{gap:10px;margin-bottom:6px;}
  .per-page-2 .id-info{gap:2px;font-size:0.73em;}
  .per-page-2 .id-line span:first-child{width:84px;}
  .per-page-2 .qr-wrap img{width:62px;height:62px;}
  .per-page-2 .sec-title{font-size:0.66em;margin:4px 0 3px;}
  .per-page-2 .sch-table{font-size:0.65em;}
  .per-page-2 .sch-table th,.per-page-2 .sch-table td{padding:3px 5px;}
  .per-page-2 .card-foot{margin-top:6px;font-size:0.62em;}
  .per-page-2 .sign-line{height:22px;}

  /* 3 kartu per halaman A4 */
  .per-page-3{gap:6px;}
  .per-page-3 .exam-card{padding:7px 11px;border-radius:6px;border-width:1px;}
  .per-page-3 .exam-card:not(:last-child)::after{content:"";display:block;border-bottom:1px dashed #94a3b8;position:absolute;left:0;right:0;bottom:-4px;}
  .per-page-3 .kop{gap:6px;padding-bottom:3px;margin-bottom:4px;border-bottom:1.5px solid #102227;}
  .per-page-3 .kop img,.per-page-3 .kop-spacer{width:30px;height:30px;}
  .per-page-3 .kop-name{font-size:0.86em;}
  .per-page-3 .kop-header,.per-page-3 .kop-dept{font-size:0.58em;}
  .per-page-3 .kop-meta{font-size:0.54em;margin:0;}
  .per-page-3 .exam-banner{padding:3px 6px;margin-bottom:4px;border-radius:5px;}
  .per-page-3 .exam-banner .t1{font-size:0.75em;letter-spacing:.4px;}
  .per-page-3 .exam-banner .t2{font-size:0.6em;}
  .per-page-3 .id-grid{gap:8px;margin-bottom:4px;}
  .per-page-3 .id-info{gap:1px;font-size:0.64em;}
  .per-page-3 .id-line{padding-bottom:1px;}
  .per-page-3 .id-line span:first-child{width:76px;}
  .per-page-3 .qr-wrap{padding:3px;}
  .per-page-3 .qr-wrap img{width:46px;height:46px;}
  .per-page-3 .qr-lbl{font-size:7px;}
  .per-page-3 .sec-title{display:none;}
  .per-page-3 .sch-table{font-size:0.57em;}
  .per-page-3 .sch-table th,.per-page-3 .sch-table td{padding:2px 4px;}
  .per-page-3 .card-foot{margin-top:4px;font-size:0.54em;}
  .per-page-3 .rules ol{margin:1px 0 0;padding-left:12px;}
  .per-page-3 .sign{width:135px;}
  .per-page-3 .sign-line{height:14px;}

  @media print{
    body{background:#fff;padding:0;}
    .toolbar{display:none;}
    .print-page{max-width:none;margin:0;}
  }
</style>
</head>
<body>
  <div class="toolbar">
    <div>
      <strong>Kartu Peserta Ujian (${students.size} Siswa • $totalPages Lembar A4)</strong>
      ${if (filterInfoText.isNotEmpty()) """<div style="font-size:12px;color:#526a71;margin-top:2px;">${htmlEscape(filterInfoText)}</div>""" else ""}
    </div>
    <button class="btn-print" onclick="window.print()">Cetak / Simpan PDF</button>
  </div>
  $pagesHtml
</body>
</html>"""
    }
}
