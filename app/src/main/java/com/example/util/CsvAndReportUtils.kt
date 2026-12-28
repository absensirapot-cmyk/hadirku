package com.example.util

import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ClassReportSummary
import com.example.data.ReportRange
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.StudentEmailSeedRow
import com.example.data.StudentReportRow
import com.example.data.StudentSeedRow
import com.example.data.OfficerSeedRow
import com.example.data.OfficerTitle
import com.example.data.Teacher
import com.example.data.TeacherRole
import com.example.data.TeacherSeedRow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object CsvAndReportUtils {

    private fun csvEscape(value: String): String {
        val safe = value.replace("\"", "\"\"")
        return if (safe.contains(',') || safe.contains(';') || safe.contains('"') || safe.contains('\n')) {
            "\"$safe\""
        } else {
            safe
        }
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        result.add(sb.toString().trim())
        return result
    }

    private fun detectDelimiter(firstLine: String): Char {
        val semi = firstLine.count { it == ';' }
        val comma = firstLine.count { it == ',' }
        val tab = firstLine.count { it == '\t' }
        return when {
            tab >= semi && tab >= comma && tab > 0 -> '\t'
            semi > comma -> ';'
            else -> ','
        }
    }

    fun exportStudentsCsv(students: List<Student>): String {
        val sb = StringBuilder()
        sb.appendLine("NIPD,NISN,Nama Siswa,Kelas,Kode QR,Wajah Terdaftar")
        students.forEach { s ->
            sb.appendLine(
                listOf(
                    csvEscape(s.nis),
                    csvEscape(s.nisn.orEmpty()),
                    csvEscape(s.name),
                    csvEscape(s.className),
                    csvEscape(QrAndGeoUtils.effectiveQrCode(s.qrCode, s.nis)),
                    if (s.faceEnrolled) "YA" else "BELUM"
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun parseStudentsCsv(raw: String): List<StudentSeedRow> {
        val lines = raw.lineSequence()
            .map { it.trim().removePrefix("\uFEFF") }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectDelimiter(lines.first())
        val firstCols = splitCsvLine(lines.first(), delimiter).map { it.lowercase() }
        val hasHeader = firstCols.any {
            it.contains("nipd") || it.contains("nis") || it.contains("nama") || it.contains("kelas")
        }
        val dataLines = if (hasHeader) lines.drop(1) else lines

        return dataLines.mapNotNull { line ->
            val cols = splitCsvLine(line, delimiter)
            when {
                cols.size >= 4 -> {
                    val nipd = cols[0].take(30)
                    val nisn = cols[1].take(30)
                    val name = cols[2].take(80)
                    val cls = cols[3].take(40)
                    val emailRaw = cols.getOrNull(4)?.trim()?.lowercase()?.take(100)
                    val email = emailRaw?.takeIf { it.contains("@") && it.length >= 5 }
                    if (nipd.isNotEmpty() && name.length >= 2 && cls.isNotEmpty()) {
                        StudentSeedRow(nipd, nisn, name, cls, email)
                    } else null
                }
                cols.size == 3 -> {
                    val nipd = cols[0].take(30)
                    val name = cols[1].take(80)
                    val cls = cols[2].take(40)
                    if (nipd.isNotEmpty() && name.length >= 2 && cls.isNotEmpty()) {
                        StudentSeedRow(nipd, "", name, cls)
                    } else null
                }
                else -> null
            }
        }
    }

    fun parseStudentEmailsCsv(raw: String): List<StudentEmailSeedRow> {
        val lines = raw.lineSequence()
            .map { it.trim().removePrefix("\uFEFF") }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectDelimiter(lines.first())
        val firstCols = splitCsvLine(lines.first(), delimiter).map { it.lowercase() }
        val hasHeader = firstCols.any {
            it.contains("nipd") || it.contains("nis") || it.contains("email")
        }
        val dataLines = if (hasHeader) lines.drop(1) else lines

        return dataLines.mapNotNull { line ->
            val cols = splitCsvLine(line, delimiter)
            if (cols.size >= 2) {
                val nipd = cols[0].trim().take(30)
                val emailCol = cols.drop(1).firstOrNull { it.contains("@") }?.trim()?.lowercase()?.take(100)
                if (nipd.isNotEmpty() && !emailCol.isNullOrBlank() && emailCol.length >= 5) {
                    StudentEmailSeedRow(nipd, emailCol)
                } else null
            } else null
        }
    }

    fun parseOfficersCsv(raw: String): List<OfficerSeedRow> {
        val lines = raw.lineSequence()
            .map { it.trim().removePrefix("\uFEFF") }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectDelimiter(lines.first())
        val firstCols = splitCsvLine(lines.first(), delimiter).map { it.lowercase() }
        val hasHeader = firstCols.any {
            it.contains("nama") || it.contains("email") || it.contains("jabatan") || it.contains("role")
        }
        val dataLines = if (hasHeader) lines.drop(1) else lines

        return dataLines.mapNotNull { line ->
            val cols = splitCsvLine(line, delimiter)
            if (cols.size >= 2) {
                val name = cols[0].trim().take(80)
                val email = cols[1].trim().lowercase().take(100)
                val rawTitle = cols.getOrNull(2)?.trim()?.uppercase()?.replace(' ', '_').orEmpty()
                val title = when {
                    rawTitle.contains("ADMIN") -> OfficerTitle.ADMIN
                    rawTitle.contains("WALAS") || rawTitle.contains("WALI") -> OfficerTitle.WALAS
                    rawTitle.contains("KETUA") && !rawTitle.contains("WAKIL") -> OfficerTitle.KETUA_KELAS
                    rawTitle.contains("WAKIL") -> OfficerTitle.WAKIL_KETUA
                    rawTitle.contains("SEKRE") -> OfficerTitle.SEKRETARIS
                    else -> OfficerTitle.PENGURUS
                }
                val assignedClass = QrAndGeoUtils.normalizeClassList(cols.getOrNull(3)).ifBlank { null }
                if (name.length >= 2 && email.contains("@") && email.length >= 5) {
                    OfficerSeedRow(name, email, title, if (title.requiresClass) assignedClass else null)
                } else null
            } else null
        }
    }

    fun exportTeachersCsv(teachers: List<Teacher>): String {
        val sb = StringBuilder()
        sb.appendLine("NIP,Nama Guru,Role,Kelas Binaan,Email")
        teachers.forEach { t ->
            sb.appendLine(
                listOf(
                    csvEscape(t.nip),
                    csvEscape(t.name),
                    csvEscape(t.role),
                    csvEscape(t.homeroomClass.orEmpty()),
                    csvEscape(t.email.orEmpty())
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun parseTeachersCsv(raw: String): List<TeacherSeedRow> {
        val lines = raw.lineSequence()
            .map { it.trim().removePrefix("\uFEFF") }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectDelimiter(lines.first())
        val firstCols = splitCsvLine(lines.first(), delimiter).map { it.lowercase() }
        val hasHeader = firstCols.any {
            it.contains("nip") || it.contains("nama") || it.contains("role") || it.contains("walas")
        }
        val dataLines = if (hasHeader) lines.drop(1) else lines

        return dataLines.mapNotNull { line ->
            val cols = splitCsvLine(line, delimiter)
            if (cols.size >= 2) {
                val nip = cols[0].take(40)
                val name = cols[1].take(80)
                val roleRaw = cols.getOrNull(2)
                val homeroom = QrAndGeoUtils.normalizeClassList(cols.getOrNull(3)).ifBlank { null }
                val email = cols.getOrNull(4)?.take(100)?.ifBlank { null }
                if (nip.isNotEmpty() && name.length >= 2) {
                    TeacherSeedRow(nip, name, TeacherRole.fromRaw(roleRaw), homeroom, email)
                } else null
            } else null
        }
    }

    fun formatShortDateId(dateKey: String): String {
        if (!dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return dateKey
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun buildRangeLabel(
        range: ReportRange,
        customStart: String = "",
        customEnd: String = ""
    ): String {
        if (range != ReportRange.CUSTOM) return range.label
        val s = customStart.trim()
        val e = customEnd.trim()
        return when {
            s.isNotEmpty() && e.isNotEmpty() -> "${formatShortDateId(s)} – ${formatShortDateId(e)}"
            s.isNotEmpty() -> "Mulai ${formatShortDateId(s)}"
            e.isNotEmpty() -> "Sampai ${formatShortDateId(e)}"
            else -> "Rentang Tanggal"
        }
    }

    fun filterRecordsByRange(
        records: List<AttendanceRecord>,
        range: ReportRange,
        customStart: String = "",
        customEnd: String = ""
    ): List<AttendanceRecord> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        return when (range) {
            ReportRange.TODAY -> {
                val today = fmt.format(cal.time)
                records.filter { it.dateKey == today }
            }
            ReportRange.WEEK -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                val startKey = fmt.format(cal.time)
                records.filter { it.dateKey >= startKey }
            }
            ReportRange.MONTH -> {
                val monthPrefix = SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
                records.filter { it.dateKey.startsWith(monthPrefix) }
            }
            ReportRange.CUSTOM -> {
                val rawStart = customStart.trim()
                val rawEnd = customEnd.trim()
                val (start, end) = if (rawStart.isNotEmpty() && rawEnd.isNotEmpty() && rawStart > rawEnd) {
                    rawEnd to rawStart
                } else {
                    rawStart to rawEnd
                }
                records.filter { r ->
                    val okStart = start.isEmpty() || r.dateKey >= start
                    val okEnd = end.isEmpty() || r.dateKey <= end
                    okStart && okEnd
                }
            }
            ReportRange.ALL -> records
        }
    }

    fun filterRecordsByStatus(
        records: List<AttendanceRecord>,
        statusFilter: AttendanceStatus?
    ): List<AttendanceRecord> =
        if (statusFilter == null) records else records.filter { it.parsedStatus == statusFilter }

    fun buildStudentReportRows(
        students: List<Student>,
        records: List<AttendanceRecord>
    ): List<StudentReportRow> {
        val grouped = records.groupBy { it.studentId }
        return students.map { student ->
            val recs = grouped[student.id].orEmpty()
            StudentReportRow(
                student = student,
                hadir = recs.count { it.parsedStatus == AttendanceStatus.HADIR },
                terlambat = recs.count { it.parsedStatus == AttendanceStatus.TERLAMBAT },
                izin = recs.count { it.parsedStatus == AttendanceStatus.IZIN },
                sakit = recs.count { it.parsedStatus == AttendanceStatus.SAKIT },
                alpa = recs.count { it.parsedStatus == AttendanceStatus.ALPA }
            )
        }
    }

    fun buildClassSummaries(
        students: List<Student>,
        records: List<AttendanceRecord>
    ): List<ClassReportSummary> {
        val allClasses = (students.map { it.className } + records.map { it.className })
            .distinct()
            .sorted()
        return allClasses.map { cls ->
            val studentCount = students.count { it.className == cls }
            val clsRecords = records.filter { it.className == cls }
            ClassReportSummary(
                className = cls,
                studentCount = studentCount,
                hadir = clsRecords.count { it.parsedStatus == AttendanceStatus.HADIR },
                terlambat = clsRecords.count { it.parsedStatus == AttendanceStatus.TERLAMBAT },
                izin = clsRecords.count { it.parsedStatus == AttendanceStatus.IZIN },
                sakit = clsRecords.count { it.parsedStatus == AttendanceStatus.SAKIT },
                alpa = clsRecords.count { it.parsedStatus == AttendanceStatus.ALPA }
            )
        }
    }

    fun exportReportCsv(
        range: ReportRange,
        rows: List<StudentReportRow>,
        rangeLabelOverride: String? = null,
        filterSummary: String? = null
    ): String {
        val label = rangeLabelOverride?.takeIf { it.isNotBlank() } ?: range.label
        val sb = StringBuilder()
        sb.appendLine("Periode: $label")
        if (!filterSummary.isNullOrBlank()) {
            sb.appendLine("Filter: $filterSummary")
        }
        sb.appendLine("NIPD,NISN,Nama Siswa,Kelas,Hadir,Terlambat,Izin,Sakit,Alpa,Total Catatan,Persentase Hadir (%)")
        rows.forEach { r ->
            sb.appendLine(
                listOf(
                    csvEscape(r.student.nis),
                    csvEscape(r.student.nisn.orEmpty()),
                    csvEscape(r.student.name),
                    csvEscape(r.student.className),
                    r.hadir.toString(),
                    r.terlambat.toString(),
                    r.izin.toString(),
                    r.sakit.toString(),
                    r.alpa.toString(),
                    r.total.toString(),
                    String.format(Locale.US, "%.1f", r.attendancePercent)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun htmlEscape(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

    /**
     * Generates a clean, self-contained HTML web report that opens directly
     * in any laptop/PC browser without requiring a separate backend server.
     */
    fun exportReportHtml(
        settings: SchoolSettings,
        range: ReportRange,
        classSummaries: List<ClassReportSummary>,
        rows: List<StudentReportRow>,
        rangeLabelOverride: String? = null,
        filterSummary: String? = null
    ): String {
        val label = rangeLabelOverride?.takeIf { it.isNotBlank() } ?: range.label
        val totalH = rows.sumOf { it.hadir }
        val totalT = rows.sumOf { it.terlambat }
        val totalI = rows.sumOf { it.izin }
        val totalS = rows.sumOf { it.sakit }
        val totalA = rows.sumOf { it.alpa }
        val totalAll = totalH + totalT + totalI + totalS + totalA
        val overallPct = if (totalAll == 0) 0.0 else ((totalH + totalT) * 100.0 / totalAll)
        val generated = QrAndGeoUtils.formatGreetingDate()

        val classCards = classSummaries.joinToString("\n") { c ->
            """<div class="cls-card">
                <div class="cls-head"><strong>${htmlEscape(c.className)}</strong><span>${String.format(Locale.US, "%.1f%%", c.attendancePercent)}</span></div>
                <div class="bar"><div class="fill" style="width:${c.attendancePercent.coerceIn(0f, 100f)}%"></div></div>
                <div class="cls-meta">${c.studentCount} siswa • H:${c.hadir} T:${c.terlambat} I:${c.izin} S:${c.sakit} A:${c.alpa}</div>
            </div>"""
        }

        val tableRows = rows.joinToString("\n") { r ->
            """<tr>
                <td class="mono">${htmlEscape(r.student.nis)}</td>
                <td class="mono">${htmlEscape(r.student.nisn.orEmpty())}</td>
                <td>${htmlEscape(r.student.name)}</td>
                <td>${htmlEscape(r.student.className)}</td>
                <td class="num">${r.hadir}</td>
                <td class="num">${r.terlambat}</td>
                <td class="num">${r.izin}</td>
                <td class="num">${r.sakit}</td>
                <td class="num">${r.alpa}</td>
                <td class="num pct">${String.format(Locale.US, "%.1f%%", r.attendancePercent)}</td>
            </tr>"""
        }

        val logoSrc = QrAndGeoUtils.safeLogoUrl(settings.logoDataUrl)
        val foundationSrc = QrAndGeoUtils.safeLogoUrl(settings.foundationLogoDataUrl)
        val deptText = settings.departmentList().joinToString(" • ")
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
        val hasKop = logoSrc.isNotEmpty() ||
            foundationSrc.isNotEmpty() ||
            settings.letterheadHeader.isNotBlank() ||
            deptText.isNotEmpty() ||
            settings.letterheadAddress.isNotBlank() ||
            settings.letterheadContact.isNotBlank()
        val kopHtml = if (!hasKop) "" else buildString {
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
                needSpacer -> append("""<div style="width:84px;flex-shrink:0;"></div>""")
            }
            append("""</div>""")
        }

        return """<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Laporan Absensi — ${htmlEscape(settings.schoolName)}</title>
<style>
  body{font-family:$fontStack;font-size:${fontPct}%;background:#f6f9fa;color:#102227;margin:0;padding:24px;}
  .wrap{max-width:1120px;margin:0 auto;}
  .kop{background:#fff;border-radius:16px;padding:20px 26px;margin-bottom:16px;display:flex;align-items:center;gap:20px;border-bottom:4px double #102227;box-shadow:0 1px 3px rgba(0,0,0,.05);}
  .kop img{width:84px;height:84px;object-fit:contain;flex-shrink:0;}
  .kop-body{flex:1;text-align:center;}
  .kop-header{font-size:0.82em;font-weight:700;letter-spacing:.6px;color:#0f5c6e;text-transform:uppercase;}
  .kop-name{font-size:1.5em;font-weight:800;color:#102227;margin:2px 0;}
  .kop-dept{font-size:0.8em;font-weight:700;color:#b45309;margin:2px 0;}
  .kop-meta{font-size:0.75em;color:#41585f;margin:2px 0 0;}
  header{background:#0f5c6e;color:#fff;padding:18px 24px;border-radius:16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;}
  header h1{margin:0;font-size:1.25em;}
  header p{margin:4px 0 0;opacity:.88;font-size:0.82em;}
  .badge{background:#fef3c7;color:#522d00;padding:8px 14px;border-radius:999px;font-weight:700;font-size:0.94em;}
  .kpis{display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:12px;margin:18px 0;}
  .kpi{background:#fff;border-radius:14px;padding:16px;box-shadow:0 1px 3px rgba(0,0,0,.06);}
  .kpi .v{font-size:1.75em;font-weight:700;color:#0f5c6e;}
  .kpi .l{font-size:0.82em;color:#41585f;}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;margin-bottom:20px;}
  .cls-card{background:#fff;border-radius:14px;padding:14px;box-shadow:0 1px 3px rgba(0,0,0,.06);}
  .cls-head{display:flex;justify-content:space-between;margin-bottom:8px;font-size:0.88em;}
  .bar{height:8px;background:#e2ecef;border-radius:99px;overflow:hidden;margin-bottom:8px;}
  .fill{height:100%;background:#15803d;border-radius:99px;}
  .cls-meta{font-size:0.75em;color:#41585f;}
  table{width:100%;border-collapse:collapse;background:#fff;border-radius:14px;overflow:hidden;box-shadow:0 1px 3px rgba(0,0,0,.06);}
  th,td{padding:10px 12px;text-align:left;border-bottom:1px solid #e7eff2;font-size:0.82em;}
  th{background:#cdeff4;color:#062c35;font-weight:600;}
  .mono{font-family:ui-monospace,monospace;font-size:0.92em;}
  .num{text-align:center;}
  .pct{font-weight:700;color:#0f5c6e;}
  .print-bar{display:flex;justify-content:flex-end;align-items:center;gap:10px;margin-bottom:12px;}
  .btn-print{background:#0f5c6e;color:#fff;border:0;padding:10px 18px;border-radius:10px;font-weight:700;cursor:pointer;}
  .filter-note{font-size:0.78em;opacity:.92;margin-top:4px;}
  @media print{body{background:#fff;padding:0;}button,.print-bar{display:none;}.kop{box-shadow:none;border-radius:0;}}
</style>
</head>
<body>
<div class="wrap">
  <div class="print-bar">
    <button class="btn-print" onclick="window.print()">Cetak / Simpan PDF</button>
  </div>
  $kopHtml
  <header>
    <div>
      <h1>Laporan Absensi Siswa — HadirKu</h1>
      <p>${htmlEscape(settings.schoolName)} • Periode: ${htmlEscape(label)} • Dicetak: ${htmlEscape(generated)}</p>
      ${if (!filterSummary.isNullOrBlank()) """<p class="filter-note">Filter: ${htmlEscape(filterSummary)}</p>""" else ""}
    </div>
    <div class="badge">Kehadiran ${String.format(Locale.US, "%.1f%%", overallPct)}</div>
  </header>
  <div class="kpis">
    <div class="kpi"><div class="v">${rows.size}</div><div class="l">Total Siswa</div></div>
    <div class="kpi"><div class="v">$totalH</div><div class="l">Hadir</div></div>
    <div class="kpi"><div class="v">$totalT</div><div class="l">Terlambat</div></div>
    <div class="kpi"><div class="v">${totalI + totalS}</div><div class="l">Izin / Sakit</div></div>
    <div class="kpi"><div class="v">$totalA</div><div class="l">Alpa</div></div>
  </div>
  <h2>Persentase per Kelas</h2>
  <div class="grid">$classCards</div>
  <h2>Rekapitulasi per Siswa</h2>
  <table>
    <thead><tr><th>NIPD</th><th>NISN</th><th>Nama Siswa</th><th>Kelas</th><th>H</th><th>T</th><th>I</th><th>S</th><th>A</th><th>%</th></tr></thead>
    <tbody>$tableRows</tbody>
  </table>
</div>
</body>
</html>"""
    }
}
