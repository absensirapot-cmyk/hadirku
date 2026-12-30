package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ExamSchedule
import com.example.data.InitialStudentData
import com.example.data.ReportRange
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.Teacher
import com.example.data.TeacherRole
import com.example.ui.components.AttendanceProgressRing
import com.example.ui.components.ExamCardDialog
import com.example.ui.components.QrCardDialog
import com.example.ui.components.StatusBadge
import com.example.util.CsvAndReportUtils
import com.example.util.QrAndGeoUtils
import com.example.util.firstDayOfMonthKey
import com.example.util.showDateKeyPicker
import java.util.Locale

@Composable
fun WalasScreen(
    settings: SchoolSettings,
    students: List<Student>,
    teachers: List<Teacher>,
    records: List<AttendanceRecord>,
    selectedClass: String,
    onSelectClass: (String) -> Unit,
    onQuickMark: (Student, AttendanceStatus) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
    examSchedules: List<ExamSchedule> = emptyList(),
    assignedClasses: List<String>? = null,
    onBulkMark: ((List<Student>, Map<String, AttendanceStatus>, String, String, String, Boolean, () -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val todayKey = remember { QrAndGeoUtils.todayDateKey() }
    var qrStudent by remember { mutableStateOf<Student?>(null) }
    var examCardStudent by remember { mutableStateOf<Student?>(null) }
    var showBulkDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val classes = remember(students, assignedClasses) {
        if (!assignedClasses.isNullOrEmpty()) {
            assignedClasses.distinct().sorted()
        } else {
            (InitialStudentData.distinctClasses + students.map { it.className }).distinct().sorted()
        }
    }
    val activeClass = if (classes.contains(selectedClass)) selectedClass else classes.firstOrNull().orEmpty()
    val classStudents = remember(students, activeClass) {
        students.filter { it.className == activeClass }
    }
    val displayedStudents = remember(classStudents, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) classStudents
        else classStudents.filter { s ->
            s.name.lowercase().contains(q) ||
                s.nis.lowercase().contains(q) ||
                (s.nisn?.lowercase()?.contains(q) == true)
        }
    }
    val todayClassRecords = remember(records, activeClass, todayKey) {
        records.filter { it.className == activeClass && it.dateKey == todayKey }
    }
    val statusByStudent = remember(todayClassRecords) {
        todayClassRecords.associateBy { it.studentId }
    }
    val assignedWalas = remember(teachers, activeClass) {
        teachers.firstOrNull {
            it.parsedRole == TeacherRole.WALAS &&
                QrAndGeoUtils.matchesAssignedClass(it.homeroomClass, activeClass)
        }
    }

    val hadir = todayClassRecords.count { it.parsedStatus == AttendanceStatus.HADIR }
    val terlambat = todayClassRecords.count { it.parsedStatus == AttendanceStatus.TERLAMBAT }
    val izinSakit = todayClassRecords.count {
        it.parsedStatus == AttendanceStatus.IZIN || it.parsedStatus == AttendanceStatus.SAKIT
    }
    val alpa = todayClassRecords.count { it.parsedStatus == AttendanceStatus.ALPA }
    val presentPct = if (classStudents.isEmpty()) 0f else ((hadir + terlambat).toFloat() / classStudents.size.toFloat())

    var exportRange by remember { mutableStateOf(ReportRange.MONTH) }
    var customStart by remember { mutableStateOf(firstDayOfMonthKey()) }
    var customEnd by remember { mutableStateOf(QrAndGeoUtils.todayDateKey()) }
    var exportStatus by remember { mutableStateOf<AttendanceStatus?>(null) }

    val rangeLabel = remember(exportRange, customStart, customEnd) {
        CsvAndReportUtils.buildRangeLabel(exportRange, customStart, customEnd)
    }
    val filterSummary = remember(activeClass, exportStatus) {
        buildList {
            add("Kelas: $activeClass")
            exportStatus?.let { add("Status: ${it.label}") }
        }.joinToString(" • ")
    }

    val filteredExportRecords = remember(records, activeClass, exportRange, customStart, customEnd, exportStatus) {
        val byRange = CsvAndReportUtils.filterRecordsByRange(
            records.filter { it.className == activeClass },
            exportRange,
            customStart,
            customEnd
        )
        CsvAndReportUtils.filterRecordsByStatus(byRange, exportStatus)
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val rows = CsvAndReportUtils.buildStudentReportRows(classStudents, filteredExportRecords)
                val csv = CsvAndReportUtils.exportReportCsv(
                    range = exportRange,
                    rows = rows,
                    rangeLabelOverride = rangeLabel,
                    filterSummary = filterSummary
                )
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
                onNotify("Laporan kelas $activeClass diekspor ke CSV.")
            } catch (e: Exception) {
                onNotify("Gagal ekspor CSV kelas: ${e.localizedMessage ?: "error"}")
            }
        }
    }
    val exportHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) {
            try {
                val rows = CsvAndReportUtils.buildStudentReportRows(classStudents, filteredExportRecords)
                val summary = CsvAndReportUtils.buildClassSummaries(classStudents, filteredExportRecords)
                val html = CsvAndReportUtils.exportReportHtml(
                    settings = settings,
                    range = exportRange,
                    classSummaries = summary,
                    rows = rows,
                    rangeLabelOverride = rangeLabel,
                    filterSummary = filterSummary
                )
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(html) }
                onNotify("Laporan Web kelas $activeClass diekspor ke HTML.")
            } catch (e: Exception) {
                onNotify("Gagal ekspor HTML kelas: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Panel Wali Kelas",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = assignedWalas?.let { "Wali Kelas: ${it.name}" } ?: "Pilih kelas binaan Anda",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(classes) { cls ->
                FilterChip(
                    selected = cls == activeClass,
                    onClick = { onSelectClass(cls) },
                    label = { Text(cls, maxLines = 1, softWrap = false) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Homeroom summary card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeClass,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${classStudents.size} siswa • Hadir: $hadir • Telat: $terlambat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                    )
                    Text(
                        text = "Izin/Sakit: $izinSakit • Alpa: $alpa",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                    )
                }
                AttendanceProgressRing(
                    progress = presentPct,
                    label = String.format(Locale.US, "%d/%d", hadir + terlambat, classStudents.size),
                    size = 76.dp
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        if (onBulkMark != null && classStudents.isNotEmpty()) {
            Button(
                onClick = { showBulkDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.PlaylistAddCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Absen Massal Kelas $activeClass (${classStudents.size} Siswa)", maxLines = 1, softWrap = false)
            }
            Spacer(Modifier.height(8.dp))
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ReportRange.entries) { r ->
                FilterChip(
                    selected = exportRange == r,
                    onClick = { exportRange = r },
                    label = { Text(r.label, maxLines = 1, softWrap = false) }
                )
            }
        }
        if (exportRange == ReportRange.CUSTOM) {
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { showDateKeyPicker(context, customStart) { customStart = it } },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Dari: ${CsvAndReportUtils.formatShortDateId(customStart)}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { showDateKeyPicker(context, customEnd) { customEnd = it } },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Sampai: ${CsvAndReportUtils.formatShortDateId(customEnd)}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(
                    selected = exportStatus == null,
                    onClick = { exportStatus = null },
                    label = { Text("Semua Status", maxLines = 1, softWrap = false) }
                )
            }
            items(AttendanceStatus.entries) { st ->
                FilterChip(
                    selected = exportStatus == st,
                    onClick = { exportStatus = st },
                    label = { Text(st.label, maxLines = 1, softWrap = false) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = { exportCsvLauncher.launch("laporan_${activeClass.replace(" ", "_")}.csv") },
                enabled = classStudents.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("CSV Kelas", maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = { exportHtmlLauncher.launch("laporan_${activeClass.replace(" ", "_")}.html") },
                enabled = classStudents.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.Html, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Web HTML", maxLines = 1, softWrap = false)
            }
        }

        Spacer(Modifier.height(10.dp))

        if (classStudents.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari nama, NIPD, atau NISN siswa…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_search_clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("walas_search_input")
            )
            Spacer(Modifier.height(8.dp))
        }

        if (displayedStudents.isEmpty()) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) "Siswa tidak ditemukan" else "Belum ada siswa di kelas $activeClass",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (searchQuery.isNotBlank()) "Coba kata kunci nama atau NIPD lain." else "Muat data siswa bawaan atau tambahkan siswa lewat Panel Admin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(displayedStudents, key = { it.id }) { s ->
                    val existingRec = statusByStudent[s.id]
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Text(
                                        text = QrAndGeoUtils.initials(s.name),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = s.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "NIPD ${s.nis}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (existingRec != null) {
                                    StatusBadge(existingRec.parsedStatus)
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "Belum",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = { examCardStudent = s }) {
                                    Icon(
                                        imageVector = Icons.Rounded.CreditCard,
                                        contentDescription = stringResource(R.string.cd_exam_card),
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(onClick = { qrStudent = s }) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCode2,
                                        contentDescription = stringResource(R.string.cd_qr_code),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf(
                                    AttendanceStatus.HADIR,
                                    AttendanceStatus.IZIN,
                                    AttendanceStatus.SAKIT,
                                    AttendanceStatus.ALPA
                                ).forEach { st ->
                                    FilterChip(
                                        selected = existingRec?.parsedStatus == st,
                                        onClick = { onQuickMark(s, st) },
                                        label = { Text(st.label, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    qrStudent?.let { s ->
        QrCardDialog(student = s, schoolName = settings.schoolName, settings = settings, onDismiss = { qrStudent = null })
    }

    examCardStudent?.let { s ->
        ExamCardDialog(
            student = s,
            settings = settings,
            examSchedules = examSchedules,
            onNotify = onNotify,
            onDismiss = { examCardStudent = null }
        )
    }

    if (showBulkDialog && onBulkMark != null) {
        BulkManualAttendanceDialog(
            students = if (!assignedClasses.isNullOrEmpty()) students else classStudents,
            isAdmin = false,
            assignedClass = assignedClasses?.joinToString(",")?.ifBlank { activeClass } ?: activeClass,
            defaultClass = activeClass,
            records = records,
            onDismiss = { showBulkDialog = false },
            onSubmit = { targets, statusMap, dKey, tText, nts, onlyUnchecked ->
                onBulkMark(targets, statusMap, dKey, tText, nts, onlyUnchecked) {
                    showBulkDialog = false
                }
            }
        )
    }
}
