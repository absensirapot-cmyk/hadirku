package com.example.util

import com.example.data.SchoolSettings
import com.example.data.Student
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.random.Random

object ExamBeritaAcaraUtils {

    val DEFAULT_CONDITION_PRESETS = listOf(
        "Ujian berlangsung dengan tertib, aman, dan lancar.",
        "Ujian berjalan lancar dengan beberapa peserta datang terlambat.",
        "Terdapat kendala teknis ringan dan telah ditangani pengawas."
    )

    data class BeritaAcaraConfig(
        val examTitle: String,
        val academicYear: String,
        val dateKey: String,
        val startTime: String,
        val endTime: String,
        val subjectName: String,
        val subjectCode: String = "",
        val classLabel: String = "",
        val selectedRoom: String = "Semua", // "Semua" = 1 page per assigned room
        val proctorName: String = "",
        val teacherName: String = "",
        val presentCount: String = "", // blank = printable dotted line
        val absentCount: String = "",
        val absentNotes: String = "",
        val conditionNotes: String = "", // blank = printable dotted lines for manual writing
        val shuffleOrder: Boolean = true,
        val seed: Int = 1
    )

    private val idLocale = Locale("id", "ID")

    private fun htmlEscape(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

    fun formatDayNameId(dateKey: String): String {
        if (!dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return "-"
        return try {
            val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: return "-"
            SimpleDateFormat("EEEE", idLocale).format(d)
        } catch (_: Exception) {
            "-"
        }
    }

    fun formatFullDateId(dateKey: String): String {
        if (!dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return dateKey.ifBlank { "-" }
        return try {
            val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: return dateKey
            SimpleDateFormat("dd MMMM yyyy", idLocale).format(d)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun extractYear(dateKey: String, academicYear: String): String {
        val cleanKey = dateKey.trim()
        if (cleanKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            val yr = cleanKey.substring(0, 4)
            return if (academicYear.isNotBlank()) "$yr (TP $academicYear)" else yr
        }
        return academicYear.ifBlank { "-" }
    }

    fun groupStudentsByRoom(
        students: List<Student>,
        selectedRoom: String,
        defaultRoom: String,
        shuffleOrder: Boolean,
        seed: Int
    ): Map<String, List<Student>> {
        val cleanSel = selectedRoom.trim()
        val withRoom = students.map { stu ->
            val rm = stu.examRoom?.trim().orEmpty().ifBlank { defaultRoom.trim().ifBlank { "Ruang 1" } }
            rm to stu
        }.filter { (rm, _) ->
            cleanSel.isEmpty() || cleanSel.equals("Semua", ignoreCase = true) || rm.equals(cleanSel, ignoreCase = true)
        }

        val sortedRoomKeys = withRoom.map { it.first }.distinct().sortedWith(
            compareBy<String>(
                { !it.startsWith("Ruang ", ignoreCase = true) },
                { Regex("\\d+").find(it)?.value?.toIntOrNull() ?: Int.MAX_VALUE },
                { it.lowercase() }
            )
        )

        val result = LinkedHashMap<String, List<Student>>()
        sortedRoomKeys.forEachIndexed { rIdx, roomKey ->
            val base = withRoom.filter { it.first.equals(roomKey, ignoreCase = true) }
                .map { it.second }
                .sortedWith(compareBy({ it.className.lowercase() }, { it.name.lowercase() }, { it.nis }))
            val ordered = if (shuffleOrder) {
                base.shuffled(Random(seed.toLong() * 97L + rIdx.toLong() * 17L + base.size.toLong()))
            } else {
                base
            }
            result[roomKey] = ordered
        }
        return result
    }

    fun exportBeritaAcaraHtml(
        students: List<Student>,
        settings: SchoolSettings,
        config: BeritaAcaraConfig
    ): String {
        val logoSrc = QrAndGeoUtils.safeLogoUrl(settings.logoDataUrl)
        val foundationSrc = QrAndGeoUtils.safeLogoUrl(settings.foundationLogoDataUrl)
        val leftLogo = logoSrc.ifEmpty { foundationSrc }
        val leftAlt = if (logoSrc.isNotEmpty()) settings.schoolName else "Yayasan"
        val rightLogo = if (logoSrc.isNotEmpty() && foundationSrc.isNotEmpty()) foundationSrc else ""
        val needSpacer = leftLogo.isNotEmpty() && rightLogo.isEmpty()
        val deptText = settings.departmentList().joinToString(" • ")

        val fontStack = when (settings.fontFamily.trim().uppercase()) {
            "SERIF" -> """Georgia,"Times New Roman",Times,serif"""
            "MONO" -> """ui-monospace,SFMono-Regular,Menlo,Monaco,Consolas,monospace"""
            "ROUNDED" -> """"Nunito","Quicksand",ui-rounded,system-ui,sans-serif"""
            else -> """system-ui,-apple-system,"Segoe UI",Roboto,sans-serif"""
        }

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

        val grouped = groupStudentsByRoom(
            students = students,
            selectedRoom = config.selectedRoom,
            defaultRoom = settings.defaultExamRoom,
            shuffleOrder = config.shuffleOrder,
            seed = config.seed
        )

        val dayName = if (config.dateKey.isNotBlank()) formatDayNameId(config.dateKey).takeIf { it != "-" } ?: "………………" else "………………"
        val fullDate = if (config.dateKey.isNotBlank()) formatFullDateId(config.dateKey).takeIf { it != "-" } ?: "………………………………" else "………………………………"
        val yearText = extractYear(config.dateKey, config.academicYear).takeIf { it != "-" } ?: "………………"
        val timeText = if (config.startTime.isNotBlank() && config.endTime.isNotBlank()) {
            "${config.startTime} – ${config.endTime} WIB"
        } else {
            "……… s.d. ……… WIB"
        }
        val mapelText = if (config.subjectName.isNotBlank()) {
            buildString {
                append(config.subjectName)
                if (config.subjectCode.isNotBlank()) append(" (${config.subjectCode})")
            }
        } else {
            "……………………………………"
        }
        val examTitle = config.examTitle.ifBlank { ExamCardHtmlUtils.EXAM_TYPE_PRESETS.first() }
        val isMultiRoom = grouped.size > 1
        val printedDate = fullDate

        val pagesHtml = grouped.entries.joinToString("\n") { (roomName, stuList) ->
            val distinctClasses = stuList.map { it.className.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
            val classText = config.classLabel.trim().takeIf { it.isNotEmpty() && !it.equals("Semua", ignoreCase = true) }
                ?: distinctClasses.joinToString(", ").ifBlank { "………………………" }
            val presentDisp = if (!isMultiRoom && config.presentCount.isNotBlank()) config.presentCount.trim() else "_____"
            val absentDisp = if (!isMultiRoom && config.absentCount.isNotBlank()) config.absentCount.trim() else "_____"
            val condText = config.conditionNotes.trim()

            val rowsHtml = if (stuList.isEmpty()) {
                """<tr><td colspan="7" style="text-align:center;color:#526a71;padding:12px;">Belum ada siswa terdaftar di ruang ini.</td></tr>"""
            } else {
                stuList.mapIndexed { idx, stu ->
                    val no = idx + 1
                    val examNo = ExamCardHtmlUtils.deriveStudentExamNumber(stu)
                    val sigCell = if (no % 2 == 1) {
                        """<td class="sig-left">$no. …………………</td>"""
                    } else {
                        """<td class="sig-right">$no. …………………</td>"""
                    }
                    """<tr>
                        <td class="center">$no</td>
                        <td class="mono">${htmlEscape(examNo)}</td>
                        <td class="mono">${htmlEscape(stu.nis)}</td>
                        <td><strong>${htmlEscape(stu.name)}</strong></td>
                        <td class="center">${htmlEscape(stu.className)}</td>
                        $sigCell
                        <td></td>
                    </tr>"""
                }.joinToString("\n")
            }

            """<section class="sheet">
  $kopHtml
  <div class="doc-title">
    <h1>DAFTAR HADIR &amp; BERITA ACARA UJIAN</h1>
    <div class="sub">${htmlEscape(examTitle)}${if (config.academicYear.isNotBlank()) " • Tahun Pelajaran ${htmlEscape(config.academicYear)}" else ""}</div>
  </div>

  <table class="meta-grid">
    <tr>
      <td class="lbl">Hari Ujian</td><td>: ${htmlEscape(dayName)}</td>
      <td class="lbl">Ruang Ujian</td><td>: <strong>${htmlEscape(roomName)}</strong></td>
    </tr>
    <tr>
      <td class="lbl">Tanggal</td><td>: ${htmlEscape(fullDate)}</td>
      <td class="lbl">Kelas</td><td>: ${htmlEscape(classText)}</td>
    </tr>
    <tr>
      <td class="lbl">Tahun</td><td>: ${htmlEscape(yearText)}</td>
      <td class="lbl">Mata Pelajaran</td><td>: <strong>${htmlEscape(mapelText)}</strong></td>
    </tr>
    <tr>
      <td class="lbl">Jenis Ujian</td><td>: ${htmlEscape(examTitle)}</td>
      <td class="lbl">Waktu Ujian</td><td>: <span class="mono">${htmlEscape(timeText)}</span></td>
    </tr>
  </table>

  <div class="ba-box">
    <div class="ba-head">BERITA ACARA PELAKSANAAN UJIAN</div>
    <p class="ba-prose">
      Pada hari ini <strong>${htmlEscape(dayName)}</strong>, tanggal <strong>${htmlEscape(fullDate)}</strong>,
      bertempat di <strong>${htmlEscape(settings.schoolName)}</strong> (${htmlEscape(roomName)}),
      telah dilaksanakan <strong>${htmlEscape(examTitle)}</strong> mata pelajaran <strong>${htmlEscape(mapelText)}</strong>
      pukul <strong>${htmlEscape(timeText)}</strong> dengan rincian kehadiran sebagai berikut:
    </p>
    <div class="stat-row">
      <div>Jumlah Peserta Terdaftar : <strong>${stuList.size}</strong> siswa</div>
      <div>Jumlah Hadir : <strong>${htmlEscape(presentDisp)}</strong> siswa</div>
      <div>Jumlah Tidak Hadir : <strong>${htmlEscape(absentDisp)}</strong> siswa</div>
    </div>
    <div class="ba-field"><strong>Nomor / Nama Siswa Tidak Hadir :</strong> ${if (!isMultiRoom && config.absentNotes.isNotBlank()) htmlEscape(config.absentNotes) else "<span class=\"dots\"></span>"}</div>
    <div class="ba-field"><strong>Keterangan / Kondisi Ujian :</strong>${if (condText.isNotEmpty()) " <span class=\"cond-text\">${htmlEscape(condText)}</span>" else "<span class=\"dots\" style=\"width:68%;\"></span>"}</div>
    <div class="ba-lines"><div></div><div></div><div></div></div>
  </div>

  <div class="tbl-title">
    DAFTAR HADIR PESERTA UJIAN (${if (config.shuffleOrder) "URUTAN ACAK" else "URUT ABJAD"} — ${htmlEscape(roomName)})
  </div>
  <table class="att-table">
    <thead>
      <tr>
        <th style="width:30px;">No</th>
        <th style="width:94px;">No. Peserta</th>
        <th style="width:68px;">NIPD</th>
        <th>Nama Lengkap Siswa</th>
        <th style="width:82px;">Kelas</th>
        <th style="width:136px;">Tanda Tangan</th>
        <th style="width:52px;">Ket.</th>
      </tr>
    </thead>
    <tbody>$rowsHtml</tbody>
  </table>

  <div class="sign-date">${htmlEscape(printedDate)}</div>
  <table class="sign-grid">
    <tr>
      <td>
        <div class="sign-role">Guru Mata Pelajaran,</div>
        <div class="sign-space"></div>
        <div class="sign-name">${if (config.teacherName.isNotBlank()) htmlEscape(config.teacherName) else "( ____________________________ )"}</div>
        <div class="sign-nip">NIP/NUPTK. ……………………………</div>
      </td>
      <td>
        <div class="sign-role">Pengawas Ruang,</div>
        <div class="sign-space"></div>
        <div class="sign-name">${if (config.proctorName.isNotBlank()) htmlEscape(config.proctorName) else "( ____________________________ )"}</div>
        <div class="sign-nip">NIP/NUPTK. ……………………………</div>
      </td>
    </tr>
  </table>
</section>"""
        }

        val orderBadge = if (config.shuffleOrder) "Acak Tiap Ruang" else "Urut Abjad"
        return """<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Daftar Hadir & Berita Acara — ${htmlEscape(examTitle)}</title>
<style>
  @page{size:A4 portrait;margin:10mm 12mm;}
  *{box-sizing:border-box;}
  body{font-family:$fontStack;font-size:12px;background:#eef3f5;color:#111827;margin:0;padding:14px;}
  .toolbar{max-width:794px;margin:0 auto 12px;background:#fff;border:1px solid #cbd5e1;border-radius:10px;padding:10px 14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;}
  .toolbar button{background:#0f5c6e;color:#fff;border:0;border-radius:8px;padding:9px 16px;font-weight:700;cursor:pointer;}
  .sheet{max-width:794px;margin:0 auto 18px;background:#fff;padding:16px 20px;box-shadow:0 2px 10px rgba(0,0,0,.06);page-break-after:always;break-after:page;}
  .sheet:last-of-type{page-break-after:auto;break-after:auto;}
  .kop{display:flex;align-items:center;gap:12px;border-bottom:3px double #111827;padding-bottom:8px;margin-bottom:10px;}
  .kop img{width:56px;height:56px;object-fit:contain;flex-shrink:0;}
  .kop-spacer{width:56px;flex-shrink:0;}
  .kop-body{flex:1;text-align:center;}
  .kop-header{font-size:10.5px;font-weight:700;color:#0f5c6e;text-transform:uppercase;letter-spacing:.4px;}
  .kop-name{font-size:16px;font-weight:800;margin:1px 0;}
  .kop-dept{font-size:10px;font-weight:700;color:#b45309;}
  .kop-meta{font-size:9.5px;color:#334155;margin:1px 0 0;}
  .doc-title{text-align:center;margin-bottom:10px;}
  .doc-title h1{font-size:14px;letter-spacing:.6px;margin:0;text-decoration:underline;}
  .doc-title .sub{font-size:11px;color:#334155;margin-top:2px;font-weight:600;}
  .meta-grid{width:100%;border-collapse:collapse;font-size:11px;margin-bottom:10px;}
  .meta-grid td{padding:2.5px 4px;vertical-align:top;}
  .meta-grid .lbl{width:105px;font-weight:700;color:#334155;}
  .ba-box{border:1.2px solid #0f5c6e;border-radius:6px;padding:8px 10px;margin-bottom:10px;background:#f8fafc;}
  .ba-head{font-size:10.5px;font-weight:800;color:#0f5c6e;letter-spacing:.4px;margin-bottom:4px;}
  .ba-prose{margin:0 0 6px;font-size:10.8px;line-height:1.45;text-align:justify;}
  .stat-row{display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;background:#fff;border:1px solid #cbd5e1;border-radius:5px;padding:5px 8px;font-size:10.8px;margin-bottom:6px;}
  .ba-field{font-size:10.8px;margin-top:4px;}
  .dots{display:inline-block;border-bottom:1px dotted #475569;width:62%;height:11px;}
  .ba-lines div{border-bottom:1px dotted #94a3b8;height:14px;}
  .tbl-title{font-size:10.5px;font-weight:800;color:#0f5c6e;margin:6px 0 4px;letter-spacing:.3px;}
  .att-table{width:100%;border-collapse:collapse;font-size:10.2px;}
  .att-table th,.att-table td{border:1px solid #334155;padding:4px 5px;vertical-align:middle;}
  .att-table th{background:#e2f2f5;color:#062c35;text-align:center;font-weight:700;}
  .att-table tr{page-break-inside:avoid;break-inside:avoid;}
  .center{text-align:center;}
  .mono{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;}
  .sig-left{text-align:left;padding-left:6px !important;font-size:9.5px;color:#475569;height:22px;}
  .sig-right{text-align:right;padding-right:6px !important;font-size:9.5px;color:#475569;height:22px;}
  .sign-date{text-align:right;font-size:10.8px;margin-top:12px;padding-right:18px;}
  .sign-grid{width:100%;border-collapse:collapse;margin-top:4px;font-size:10.8px;page-break-inside:avoid;}
  .sign-grid td{width:50%;text-align:center;vertical-align:top;padding:0 10px;}
  .sign-role{font-weight:700;}
  .sign-space{height:50px;}
  .sign-name{font-weight:700;text-decoration:underline;}
  .sign-nip{font-size:9.8px;color:#334155;margin-top:2px;}
  @media print{
    body{background:#fff;padding:0;}
    .toolbar{display:none;}
    .sheet{max-width:none;margin:0;padding:0;box-shadow:none;}
  }
</style>
</head>
<body>
  <div class="toolbar">
    <div>
      <strong>Daftar Hadir &amp; Berita Acara Ujian (${grouped.size} Ruang • ${grouped.values.sumOf { it.size }} Siswa)</strong>
      <div style="font-size:11px;color:#526a71;">${htmlEscape(examTitle)} • ${htmlEscape(orderBadge)} • ${htmlEscape(fullDate)}</div>
    </div>
    <button onclick="window.print()">Cetak / Simpan PDF</button>
  </div>
  $pagesHtml
</body>
</html>"""
    }
}
