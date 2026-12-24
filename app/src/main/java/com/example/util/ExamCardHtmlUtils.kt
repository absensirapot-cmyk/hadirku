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

    val EXAM_TYPE_PRESETS = listOf(
        "Asesmen Tengah Semester (ASTS)",
        "Asesmen Akhir Semester (ASAS)",
        "Asesmen Akhir Tahun (ASAT)"
    )

    val DEFAULT_EXAM_ROOMS: List<String> = (1..20).map { "Ruang $it" }

    val CARD_COUNT_PRESETS = listOf(1, 2, 3, 4, 6, 8)

    private val idLocale = Locale("id", "ID")

    private fun htmlEscape(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

    fun buildRoomOptions(extraRooms: Collection<String> = emptyList(), includeAllOption: Boolean = false): List<String> {
        val merged = LinkedHashSet<String>()
        DEFAULT_EXAM_ROOMS.forEach { merged.add(it) }
        extraRooms.map { it.trim() }.filter { it.isNotEmpty() && !it.equals("Semua", ignoreCase = true) }.forEach { merged.add(it) }
        val sorted = merged.sortedWith(
            compareBy<String>(
                { !it.startsWith("Ruang ", ignoreCase = true) },
                { Regex("\\d+").find(it)?.value?.toIntOrNull() ?: Int.MAX_VALUE },
                { it.lowercase() }
            )
        )
        return if (includeAllOption) listOf("Semua") + sorted else sorted
    }

    enum class RoomDistributionMode(val label: String) {
        ORDERED("Urut Kelas"),
        SHUFFLE("Acak Penuh"),
        MIX_CLASSES("Campur Lintas Kelas")
    }

    data class RoomDistributionResult(
        val assignments: Map<String, String>,
        val summary: String,
        val breakdown: List<String>
    )

    fun distributeStudentsToRooms(
        students: List<Student>,
        capacityPerRoom: Int,
        startRoomNumber: Int = 1,
        mode: RoomDistributionMode = RoomDistributionMode.ORDERED,
        ratioByClass: Map<String, Int> = emptyMap(),
        shuffleWithinClass: Boolean = true,
        seed: Int = 1
    ): RoomDistributionResult {
        val safeCap = capacityPerRoom.coerceIn(1, 500)
        val safeStart = startRoomNumber.coerceIn(1, 200)
        val rng = kotlin.random.Random(seed.toLong() * 31L + students.size.toLong() + safeCap.toLong())
        val map = LinkedHashMap<String, String>()
        val roomMembers = LinkedHashMap<String, MutableList<Student>>()

        fun placeIntoRoom(roomNo: Int, stu: Student) {
            val label = "Ruang $roomNo"
            map[stu.id] = label
            roomMembers.getOrPut(label) { mutableListOf() }.add(stu)
        }

        when (mode) {
            RoomDistributionMode.ORDERED -> {
                val ordered = students.sortedWith(compareBy({ it.className.lowercase() }, { it.name.lowercase() }, { it.nis }))
                ordered.forEachIndexed { idx, stu ->
                    placeIntoRoom(safeStart + (idx / safeCap), stu)
                }
            }
            RoomDistributionMode.SHUFFLE -> {
                val shuffled = students
                    .sortedWith(compareBy({ it.className.lowercase() }, { it.name.lowercase() }, { it.nis }))
                    .shuffled(rng)
                shuffled.forEachIndexed { idx, stu ->
                    placeIntoRoom(safeStart + (idx / safeCap), stu)
                }
            }
            RoomDistributionMode.MIX_CLASSES -> {
                val grouped = students
                    .groupBy { it.className.trim().ifBlank { "Tanpa Kelas" } }
                    .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                    .mapValues { (_, list) ->
                        val base = list.sortedWith(compareBy({ it.name.lowercase() }, { it.nis }))
                        if (shuffleWithinClass) base.shuffled(rng).toMutableList() else base.toMutableList()
                    }
                    .toMutableMap()

                var roomNo = safeStart
                while (grouped.values.any { it.isNotEmpty() }) {
                    var roomCount = 0
                    val activeClasses = grouped.entries.filter { it.value.isNotEmpty() }
                    val positiveWeighted = activeClasses.filter { (cls, _) -> (ratioByClass[cls] ?: 1) > 0 }
                    var progress = true

                    while (roomCount < safeCap && grouped.values.any { it.isNotEmpty() } && progress) {
                        progress = false
                        val cycleList = if (positiveWeighted.any { it.value.isNotEmpty() }) {
                            positiveWeighted
                        } else {
                            grouped.entries.filter { it.value.isNotEmpty() }
                        }
                        for ((cls, queue) in cycleList) {
                            if (roomCount >= safeCap) break
                            if (queue.isEmpty()) continue
                            val rawWeight = ratioByClass[cls] ?: 1
                            val takeCount = if (rawWeight > 0) rawWeight else 1
                            var taken = 0
                            while (taken < takeCount && roomCount < safeCap && queue.isNotEmpty()) {
                                placeIntoRoom(roomNo, queue.removeAt(0))
                                taken++
                                roomCount++
                                progress = true
                            }
                        }
                    }
                    roomNo++
                }
            }
        }

        val breakdown = roomMembers.entries.map { (roomLabel, list) ->
            val perClass = list
                .groupingBy { it.className.trim().ifBlank { "-" } }
                .eachCount()
                .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                .entries
                .joinToString(", ") { (cls, cnt) -> "$cls: $cnt" }
            "$roomLabel (${list.size}): $perClass"
        }

        val summary = if (roomMembers.isEmpty()) {
            ""
        } else {
            val first = roomMembers.keys.first()
            val last = roomMembers.keys.last()
            val rangeTxt = if (first == last) first else "$first s.d. $last"
            val modeLabel = when (mode) {
                RoomDistributionMode.ORDERED -> "urut kelas"
                RoomDistributionMode.SHUFFLE -> "acak penuh"
                RoomDistributionMode.MIX_CLASSES -> "campur lintas kelas"
            }
            "${map.size} siswa dibagi ($modeLabel) ke $rangeTxt ($safeCap siswa/ruang)."
        }
        return RoomDistributionResult(map, summary, breakdown)
    }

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
        examTitleOverride: String = "",
        cardWidthMm: Int = 0,
        paperOrientation: String = "portrait",
        showSchedule: Boolean = true
    ): String {
        val safePerPage = cardsPerPage.coerceIn(1, 12)
        val safeWidthMm = if (cardWidthMm in 50..285) cardWidthMm else 0
        val safeOrient = if (paperOrientation.equals("landscape", ignoreCase = true)) "landscape" else "portrait"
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

        val initialSchedMode = when {
            !showSchedule -> "hide"
            safePerPage >= 4 -> "compact"
            else -> "full"
        }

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
                else -> EXAM_TYPE_PRESETS.first()
            }
            val bannerSubtitle = if (cleanYear.isNotEmpty()) "$rawBannerTitle • Tahun Pelajaran $cleanYear" else rawBannerTitle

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
  <div class="sched-wrap">
    <h4 class="sec-title">JADWAL UJIAN</h4>
    <table class="sch-table">
      <thead><tr><th>Tanggal</th><th>Waktu</th><th>Mata Pelajaran</th><th>Ruang</th><th>Pengawas</th></tr></thead>
      <tbody>$rowsHtml</tbody>
    </table>
  </div>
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

        val allCardsHtml = singleCards.joinToString("\n")
        val filterParts = buildList {
            if (cleanTitleOverride.isNotEmpty()) add("Ujian: $cleanTitleOverride")
            else if (examTitleFilter != "Semua" && examTitleFilter.isNotBlank()) add("Ujian: $examTitleFilter")
            if (cleanYear.isNotEmpty()) add("TP: $cleanYear")
            if (roomFilter != "Semua" && roomFilter.isNotBlank()) add("Ruang: $roomFilter")
            else if (defaultRoom.isNotBlank()) add("Ruang: ${defaultRoom.trim()}")
        }
        val filterInfoText = filterParts.joinToString(" • ")

        return """<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Kartu Ujian — ${htmlEscape(settings.schoolName)}</title>
<style id="page-style">@page{size:A4 $safeOrient;margin:6mm;}</style>
<style>
  *{box-sizing:border-box;}
  body{font-family:$fontStack;font-size:${fontPct}%;background:#e9f0f3;color:#102227;margin:0;padding:12px;}
  .toolbar{max-width:1120px;margin:0 auto 12px;background:#fff;border:1px solid #cbd5e1;border-radius:12px;padding:10px 14px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;box-shadow:0 2px 8px rgba(0,0,0,.04);}
  .tb-info strong{display:block;font-size:0.95em;}
  .tb-sub{font-size:0.78em;color:#526a71;}
  .tb-controls{display:flex;align-items:center;gap:8px;flex-wrap:wrap;font-size:0.8em;}
  .tb-controls label{display:inline-flex;align-items:center;gap:4px;background:#f1f5f9;padding:4px 8px;border-radius:8px;font-weight:600;color:#1e293b;}
  .tb-controls input[type="number"],.tb-controls select{border:1px solid #cbd5e1;border-radius:6px;padding:3px 6px;font-size:1em;background:#fff;}
  .tb-controls input[type="number"]{width:62px;}
  .btn-print{background:#0f5c6e;color:#fff;border:0;padding:9px 16px;border-radius:9px;font-weight:700;cursor:pointer;}
  #pages-root{display:flex;flex-direction:column;align-items:center;gap:14px;}
  .print-page{background:#fff;box-shadow:0 2px 12px rgba(0,0,0,.08);padding:6mm;display:grid;align-content:start;justify-content:center;gap:3mm;page-break-after:always;break-after:page;}
  .print-page:last-of-type{page-break-after:auto;break-after:auto;}
  .exam-card{background:#fff;border:1.5px solid #0f5c6e;border-radius:8px;padding:10px 13px;page-break-inside:avoid;break-inside:avoid;overflow:hidden;min-width:0;}
  .cut-dashed .exam-card{border:1.2px dashed #64748b;}
  .kop{display:flex;align-items:center;gap:8px;border-bottom:2px double #102227;padding-bottom:6px;margin-bottom:7px;}
  .kop img{width:46px;height:46px;object-fit:contain;flex-shrink:0;}
  .kop-spacer{width:46px;flex-shrink:0;}
  .kop-body{flex:1;text-align:center;min-width:0;}
  .kop-header{font-size:0.68em;font-weight:700;color:#0f5c6e;text-transform:uppercase;letter-spacing:.35px;}
  .kop-name{font-size:1.08em;font-weight:800;color:#102227;margin:1px 0;}
  .kop-dept{font-size:0.66em;font-weight:700;color:#b45309;}
  .kop-meta{font-size:0.62em;color:#41585f;margin:1px 0 0;}
  .exam-banner{background:#0f5c6e;color:#fff;text-align:center;border-radius:6px;padding:5px 8px;margin-bottom:7px;}
  .exam-banner .t1{font-weight:800;font-size:0.9em;letter-spacing:.5px;}
  .exam-banner .t2{font-size:0.7em;opacity:.95;}
  .id-grid{display:flex;gap:8px;align-items:center;justify-content:space-between;margin-bottom:7px;}
  .id-info{flex:1;display:flex;flex-direction:column;gap:2px;font-size:0.76em;min-width:0;}
  .id-line{display:flex;gap:5px;align-items:center;border-bottom:1px dashed #d5e2e6;padding-bottom:1px;}
  .id-line span:first-child{width:84px;color:#526a71;font-weight:600;flex-shrink:0;}
  .room-pill{background:#dcfce7;color:#15803d;padding:0 7px;border-radius:999px;font-weight:700;}
  .qr-wrap{border:1px solid #cdeff4;border-radius:6px;padding:3px;text-align:center;flex-shrink:0;background:#fff;}
  .qr-wrap img{width:68px;height:68px;display:block;margin:0 auto;}
  .qr-lbl{font-size:8px;color:#526a71;margin-top:1px;}
  .sec-title{font-size:0.68em;letter-spacing:.35px;color:#0f5c6e;margin:3px 0 2px;}
  .sch-table{width:100%;border-collapse:collapse;font-size:0.67em;}
  .sch-table th,.sch-table td{border:1px solid #cbd5e1;padding:2px 4px;text-align:left;}
  .sch-table th{background:#e6f6f8;color:#062c35;}
  .mono{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;}
  .card-foot{display:flex;justify-content:space-between;gap:10px;margin-top:7px;font-size:0.64em;align-items:flex-end;}
  .rules{flex:1;color:#41585f;}
  .rules ol{margin:2px 0 0;padding-left:14px;}
  .sign{width:150px;text-align:center;flex-shrink:0;}
  .sign-line{height:24px;border-bottom:1px solid #102227;margin:2px 6px;}
  .muted{color:#526a71;}

  /* Density scale modifiers */
  .density-md .exam-card{padding:7px 9px;border-radius:6px;}
  .density-md .kop{gap:6px;padding-bottom:4px;margin-bottom:5px;}
  .density-md .kop img,.density-md .kop-spacer{width:32px;height:32px;}
  .density-md .kop-name{font-size:0.86em;}
  .density-md .kop-header,.density-md .kop-dept{font-size:0.56em;}
  .density-md .kop-meta{font-size:0.52em;}
  .density-md .exam-banner{padding:3px 5px;margin-bottom:5px;}
  .density-md .exam-banner .t1{font-size:0.74em;}
  .density-md .exam-banner .t2{font-size:0.58em;}
  .density-md .id-info{font-size:0.64em;gap:1px;}
  .density-md .id-line span:first-child{width:68px;}
  .density-md .qr-wrap img{width:48px;height:48px;}
  .density-md .sch-table{font-size:0.55em;}
  .density-md .card-foot{font-size:0.53em;margin-top:4px;}
  .density-md .sign{width:120px;}
  .density-md .sign-line{height:15px;}

  .density-sm .exam-card{padding:5px 7px;border-radius:5px;}
  .density-sm .kop{gap:4px;padding-bottom:3px;margin-bottom:3px;border-bottom-width:1px;}
  .density-sm .kop img,.density-sm .kop-spacer{width:24px;height:24px;}
  .density-sm .kop-name{font-size:0.72em;}
  .density-sm .kop-header,.density-sm .kop-dept,.density-sm .kop-meta{font-size:0.48em;}
  .density-sm .exam-banner{padding:2px 4px;margin-bottom:3px;border-radius:4px;}
  .density-sm .exam-banner .t1{font-size:0.66em;}
  .density-sm .exam-banner .t2{font-size:0.52em;}
  .density-sm .id-grid{gap:5px;margin-bottom:3px;}
  .density-sm .id-info{font-size:0.56em;gap:1px;}
  .density-sm .id-line span:first-child{width:56px;}
  .density-sm .qr-wrap{padding:2px;}
  .density-sm .qr-wrap img{width:38px;height:38px;}
  .density-sm .qr-lbl{display:none;}
  .density-sm .sec-title{display:none;}
  .density-sm .sch-table{font-size:0.49em;}
  .density-sm .sch-table th,.density-sm .sch-table td{padding:1px 3px;}
  .density-sm .rules{display:none;}
  .density-sm .card-foot{justify-content:flex-end;margin-top:3px;font-size:0.5em;}
  .density-sm .sign{width:110px;}
  .density-sm .sign-line{height:12px;}

  .sched-hide .sched-wrap{display:none;}
  .sched-compact .sec-title{display:none;}
  .sched-compact .sch-table tbody tr:nth-child(n+5){display:none;}

  @media print{
    body{background:#fff;padding:0;}
    .toolbar{display:none;}
    #pages-root{gap:0;}
    .print-page{box-shadow:none;padding:0;margin:0;}
  }
</style>
</head>
<body>
  <div class="toolbar">
    <div class="tb-info">
      <strong id="tb-summary">Kartu Peserta Ujian (${students.size} Siswa)</strong>
      <div class="tb-sub">${htmlEscape(filterInfoText.ifBlank { settings.schoolName })}</div>
    </div>
    <div class="tb-controls">
      <label>Orientasi
        <select id="ctrl-orient">
          <option value="portrait"${if (safeOrient == "portrait") " selected" else ""}>Potret (A4)</option>
          <option value="landscape"${if (safeOrient == "landscape") " selected" else ""}>Lanskap (A4)</option>
        </select>
      </label>
      <label>Kartu/Kertas
        <input id="ctrl-per-page" type="number" min="1" max="16" value="$safePerPage">
      </label>
      <label>Lebar Kartu (mm, 0=Auto)
        <input id="ctrl-width" type="number" min="0" max="285" step="5" value="$safeWidthMm">
      </label>
      <label>Jadwal
        <select id="ctrl-sched">
          <option value="full"${if (initialSchedMode == "full") " selected" else ""}>Penuh</option>
          <option value="compact"${if (initialSchedMode == "compact") " selected" else ""}>Ringkas</option>
          <option value="hide"${if (initialSchedMode == "hide") " selected" else ""}>Sembunyi</option>
        </select>
      </label>
      <label><input id="ctrl-dashed" type="checkbox" checked> Garis Potong</label>
      <button class="btn-print" onclick="window.print()">Cetak / Simpan PDF</button>
    </div>
  </div>
  <div id="pages-root"></div>
  <div id="cards-pool" style="display:none;">$allCardsHtml</div>
  <script>
    (function(){
      var pool = Array.from(document.querySelectorAll('#cards-pool > .exam-card'));
      var root = document.getElementById('pages-root');
      var summary = document.getElementById('tb-summary');
      var pageStyle = document.getElementById('page-style');
      var cOrient = document.getElementById('ctrl-orient');
      var cPer = document.getElementById('ctrl-per-page');
      var cWidth = document.getElementById('ctrl-width');
      var cSched = document.getElementById('ctrl-sched');
      var cDash = document.getElementById('ctrl-dashed');

      function render(){
        var orient = cOrient.value === 'landscape' ? 'landscape' : 'portrait';
        var pageW = orient === 'landscape' ? 285 : 198;
        var gapMm = 3;
        var reqWidth = parseInt(cWidth.value, 10) || 0;
        var perPage = Math.max(1, Math.min(16, parseInt(cPer.value, 10) || 1));
        var cols = 1;
        if (reqWidth >= 50) {
          cols = Math.max(1, Math.floor((pageW + gapMm) / (reqWidth + gapMm)));
        } else {
          if (perPage === 1) cols = 1;
          else if (perPage === 2) cols = orient === 'landscape' ? 2 : 1;
          else if (perPage === 3) cols = orient === 'landscape' ? 3 : 1;
          else if (perPage === 4) cols = 2;
          else if (perPage <= 6) cols = orient === 'landscape' ? 3 : 2;
          else cols = orient === 'landscape' ? 4 : 2;
        }
        var colTrack = reqWidth >= 50 ? (reqWidth + 'mm') : '1fr';
        var densityClass = (perPage >= 6 || (reqWidth >= 50 && reqWidth <= 75)) ? 'density-sm' : (perPage >= 3 || (reqWidth >= 50 && reqWidth <= 115)) ? 'density-md' : '';
        var schedClass = cSched.value === 'hide' ? 'sched-hide' : (cSched.value === 'compact' ? 'sched-compact' : '');
        var dashClass = cDash.checked ? 'cut-dashed' : '';

        pageStyle.textContent = '@page{size:A4 ' + orient + ';margin:6mm;}';
        root.className = [densityClass, schedClass, dashClass].filter(Boolean).join(' ');
        root.innerHTML = '';

        var totalPages = pool.length ? Math.ceil(pool.length / perPage) : 0;
        for (var i = 0; i < pool.length; i += perPage) {
          var page = document.createElement('div');
          page.className = 'print-page';
          page.style.width = pageW + 'mm';
          page.style.gridTemplateColumns = 'repeat(' + cols + ', ' + colTrack + ')';
          page.style.gap = gapMm + 'mm';
          var slice = pool.slice(i, i + perPage);
          slice.forEach(function(node){
            page.appendChild(node.cloneNode(true));
          });
          root.appendChild(page);
        }
        summary.textContent = 'Kartu Peserta Ujian (' + pool.length + ' Siswa • ' + totalPages + ' Lembar A4 • ' + cols + ' Kolom)';
      }

      [cOrient, cPer, cWidth, cSched, cDash].forEach(function(el){
        el.addEventListener('change', render);
        el.addEventListener('input', render);
      });
      render();
    })();
  </script>
</body>
</html>"""
    }
}
