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

    fun deriveStudentExamRoom(student: Student, stuSchedules: List<ExamSchedule>): String {
        val explicit = student.examRoom?.trim().orEmpty()
        if (explicit.isNotEmpty()) return explicit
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
        roomFilter: String = "Semua"
    ): String {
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
            if (examTitleFilter != "Semua" && examTitleFilter.isNotBlank()) add("Ujian: $examTitleFilter")
            if (roomFilter != "Semua" && roomFilter.isNotBlank()) add("Ruang: $roomFilter")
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
        val filterInfoText = if (filterParts.isEmpty()) "" else filterParts.joinToString(" • ")

        val cardsHtml = students.joinToString("\n") { student ->
            val stuSchedules = getSchedulesForStudent(
                schedules = schedules,
                student = student,
                examTitleFilter = examTitleFilter,
                dateFrom = dateFrom,
                dateTo = dateTo,
                roomFilter = roomFilter
            )
            val room = deriveStudentExamRoom(student, stuSchedules)
            val examNo = deriveStudentExamNumber(student)
            val qrValue = QrAndGeoUtils.effectiveQrCode(student.qrCode, student.nis)
            val qrImg = buildQrDataUrl(qrValue)
            val bannerTitle = when {
                examTitleFilter != "Semua" && examTitleFilter.isNotBlank() -> examTitleFilter
                stuSchedules.isNotEmpty() -> stuSchedules.first().examTitle
                else -> "UJIAN SEKOLAH"
            }
            val rowsHtml = if (stuSchedules.isEmpty()) {
                """<tr><td colspan="5" style="text-align:center;color:#526a71;">Belum ada jadwal ujian untuk kelas ${htmlEscape(student.className)}.</td></tr>"""
            } else {
                stuSchedules.joinToString("\n") { sc ->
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
    <div class="t2">${htmlEscape(bannerTitle)}</div>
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
      <div class="mono" style="font-size:10px;color:#526a71;">${htmlEscape(qrValue)}</div>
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
      <div style="margin-top:4px;">Ketua Panitia Ujian,</div>
      <div class="sign-line"></div>
      <div class="muted">${htmlEscape(settings.schoolName)}</div>
    </div>
  </div>
</section>"""
        }

        return """<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Kartu Ujian — ${htmlEscape(settings.schoolName)}</title>
<style>
  *{box-sizing:border-box;}
  body{font-family:$fontStack;font-size:${fontPct}%;background:#f2f6f8;color:#102227;margin:0;padding:18px;}
  .toolbar{max-width:794px;margin:0 auto 14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;}
  .btn-print{background:#0f5c6e;color:#fff;border:0;padding:10px 18px;border-radius:10px;font-weight:700;cursor:pointer;}
  .exam-card{max-width:794px;margin:0 auto 18px;background:#fff;border:1.5px solid #0f5c6e;border-radius:14px;padding:18px 22px;page-break-inside:avoid;break-inside:avoid;page-break-after:always;}
  .exam-card:last-of-type{page-break-after:auto;}
  .kop{display:flex;align-items:center;gap:14px;border-bottom:3px double #102227;padding-bottom:10px;margin-bottom:12px;}
  .kop img{width:64px;height:64px;object-fit:contain;flex-shrink:0;}
  .kop-spacer{width:64px;flex-shrink:0;}
  .kop-body{flex:1;text-align:center;}
  .kop-header{font-size:0.75em;font-weight:700;color:#0f5c6e;text-transform:uppercase;letter-spacing:.5px;}
  .kop-name{font-size:1.25em;font-weight:800;color:#102227;margin:2px 0;}
  .kop-dept{font-size:0.74em;font-weight:700;color:#b45309;}
  .kop-meta{font-size:0.7em;color:#41585f;margin:2px 0 0;}
  .exam-banner{background:#0f5c6e;color:#fff;text-align:center;border-radius:10px;padding:8px 12px;margin-bottom:12px;}
  .exam-banner .t1{font-weight:800;font-size:1.05em;letter-spacing:.8px;}
  .exam-banner .t2{font-size:0.8em;opacity:.92;}
  .id-grid{display:flex;gap:14px;align-items:center;justify-content:space-between;margin-bottom:12px;}
  .id-info{flex:1;display:flex;flex-direction:column;gap:5px;font-size:0.85em;}
  .id-line{display:flex;gap:8px;align-items:center;border-bottom:1px dashed #d5e2e6;padding-bottom:3px;}
  .id-line span:first-child{width:105px;color:#526a71;font-weight:600;flex-shrink:0;}
  .room-pill{background:#dcfce7;color:#15803d;padding:2px 9px;border-radius:999px;font-weight:700;}
  .qr-wrap{border:1.5px solid #cdeff4;border-radius:10px;padding:6px;text-align:center;flex-shrink:0;background:#fff;}
  .qr-wrap img{width:96px;height:96px;display:block;margin:0 auto;}
  .sec-title{font-size:0.78em;letter-spacing:.5px;color:#0f5c6e;margin:8px 0 6px;}
  .sch-table{width:100%;border-collapse:collapse;font-size:0.78em;}
  .sch-table th,.sch-table td{border:1px solid #d5e2e6;padding:6px 8px;text-align:left;}
  .sch-table th{background:#e6f6f8;color:#062c35;}
  .mono{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;}
  .card-foot{display:flex;justify-content:space-between;gap:16px;margin-top:14px;font-size:0.74em;align-items:flex-end;}
  .rules{flex:1;color:#41585f;}
  .rules ol{margin:4px 0 0;padding-left:16px;}
  .sign{width:190px;text-align:center;flex-shrink:0;}
  .sign-line{height:44px;border-bottom:1px solid #102227;margin:4px 10px;}
  .muted{color:#526a71;}
  @media print{
    body{background:#fff;padding:0;}
    .toolbar{display:none;}
    .exam-card{margin:0 0 8px;border:1.5px solid #0f5c6e;}
  }
</style>
</head>
<body>
  <div class="toolbar">
    <div>
      <strong>Kartu Peserta Ujian (${students.size} Siswa)</strong>
      ${if (filterInfoText.isNotEmpty()) """<div style="font-size:12px;color:#526a71;margin-top:2px;">Filter: ${htmlEscape(filterInfoText)}</div>""" else ""}
    </div>
    <button class="btn-print" onclick="window.print()">Cetak / Simpan PDF</button>
  </div>
  $cardsHtml
</body>
</html>"""
    }
}
