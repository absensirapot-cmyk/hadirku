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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ReportRange
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.StudentReportRow
import com.example.ui.components.AttendanceProgressRing
import com.example.ui.components.PercentBarCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.CsvAndReportUtils
import com.example.util.QrAndGeoUtils
import com.example.util.SchoolCalendarUtils
import com.example.util.firstDayOfMonthKey
import com.example.util.showDateKeyPicker
import java.util.Locale

private enum class ReportSortMode(val label: String) {
    TOTAL("Total"),
    PERCENT_DESC("Tertinggi %"),
    PERCENT_ASC("Terendah %"),
    NAME_ASC("Nama A–Z")
}

@Composable
fun ReportsScreen(
    settings: SchoolSettings,
    students: List<Student>,
    records: List<AttendanceRecord>,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var range by remember { mutableStateOf(ReportRange.MONTH) }
    var customStart by remember { mutableStateOf(firstDayOfMonthKey()) }
    var customEnd by remember { mutableStateOf(QrAndGeoUtils.todayDateKey()) }
    var selectedClass by remember { mutableStateOf("Semua") }
    var statusFilter by remember { mutableStateOf<AttendanceStatus?>(null) }
    var sortMode by remember { mutableStateOf(ReportSortMode.TOTAL) }
    var searchQuery by remember { mutableStateOf("") }

    val classes = remember(students) {
        listOf("Semua") + students.map { it.className }.distinct().sorted()
    }

    val rangeLabel = remember(range, customStart, customEnd) {
        CsvAndReportUtils.buildRangeLabel(range, customStart, customEnd)
    }
    val dayCounts = remember(range, customStart, customEnd, settings.weekendDaysOff, settings.holidaysText) {
        SchoolCalendarUtils.countForReportRange(range, customStart, customEnd, settings)
    }
    val filterSummary = remember(selectedClass, statusFilter, searchQuery) {
        buildList {
            if (selectedClass != "Semua") add("Kelas: $selectedClass")
            statusFilter?.let { add("Status: ${it.label}") }
            val q = searchQuery.trim()
            if (q.isNotEmpty()) add("Cari: \"$q\"")
        }.joinToString(" • ")
    }
    val hasActiveFilter = range == ReportRange.CUSTOM ||
        selectedClass != "Semua" ||
        statusFilter != null ||
        searchQuery.isNotBlank() ||
        sortMode != ReportSortMode.TOTAL

    val rangeRecords = remember(records, range, customStart, customEnd) {
        CsvAndReportUtils.filterRecordsByRange(records, range, customStart, customEnd)
    }
    val statusRecords = remember(rangeRecords, statusFilter) {
        CsvAndReportUtils.filterRecordsByStatus(rangeRecords, statusFilter)
    }

    val scopedStudents = remember(students, selectedClass, searchQuery) {
        val byClass = if (selectedClass == "Semua") students else students.filter { it.className == selectedClass }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) byClass else byClass.filter {
            it.name.lowercase().contains(q) ||
                it.nis.lowercase().contains(q) ||
                it.nisn.orEmpty().lowercase().contains(q)
        }
    }
    val scopedRecords = remember(statusRecords, selectedClass, scopedStudents, searchQuery) {
        val byClass = if (selectedClass == "Semua") statusRecords else statusRecords.filter { it.className == selectedClass }
        if (searchQuery.isBlank()) byClass else {
            val allowedIds = scopedStudents.map { it.id }.toSet()
            byClass.filter { allowedIds.contains(it.studentId) }
        }
    }

    val classSummaries = remember(scopedStudents, scopedRecords) {
        CsvAndReportUtils.buildClassSummaries(scopedStudents, scopedRecords)
    }
    val studentRows = remember(scopedStudents, scopedRecords, sortMode) {
        val raw = CsvAndReportUtils.buildStudentReportRows(scopedStudents, scopedRecords)
        when (sortMode) {
            ReportSortMode.TOTAL -> raw.sortedWith(compareByDescending<StudentReportRow> { it.total }.thenBy { it.student.name })
            ReportSortMode.PERCENT_DESC -> raw.sortedWith(compareByDescending<StudentReportRow> { it.attendancePercent }.thenBy { it.student.name })
            ReportSortMode.PERCENT_ASC -> raw.sortedWith(compareBy<StudentReportRow> { it.attendancePercent }.thenBy { it.student.name })
            ReportSortMode.NAME_ASC -> raw.sortedBy { it.student.name.lowercase() }
        }
    }

    val totalH = studentRows.sumOf { it.hadir }
    val totalT = studentRows.sumOf { it.terlambat }
    val totalI = studentRows.sumOf { it.izin }
    val totalS = studentRows.sumOf { it.sakit }
    val totalA = studentRows.sumOf { it.alpa }
    val totalAll = totalH + totalT + totalI + totalS + totalA
    val overallPct = if (totalAll == 0) 0f else (totalH + totalT).toFloat() / totalAll.toFloat()

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = CsvAndReportUtils.exportReportCsv(
                    range = range,
                    rows = studentRows,
                    rangeLabelOverride = rangeLabel,
                    filterSummary = filterSummary.ifBlank { null }
                )
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
                onNotify("Laporan absensi berhasil diekspor ke CSV.")
            } catch (e: Exception) {
                onNotify("Gagal ekspor CSV: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    val exportHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) {
            try {
                val html = CsvAndReportUtils.exportReportHtml(
                    settings = settings,
                    range = range,
                    classSummaries = classSummaries,
                    rows = studentRows,
                    rangeLabelOverride = rangeLabel,
                    filterSummary = filterSummary.ifBlank { null }
                )
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(html) }
                onNotify("Laporan Web (HTML) siap dibuka/dicetak di laptop/PC atau HP.")
            } catch (e: Exception) {
                onNotify("Gagal ekspor HTML: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text(
                    text = "Laporan & Persentase",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Rekapitulasi kehadiran per kelas & ekspor CSV / Web HTML",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Filter & Rentang Cetak",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (hasActiveFilter) {
                            TextButton(
                                onClick = {
                                    range = ReportRange.MONTH
                                    customStart = firstDayOfMonthKey()
                                    customEnd = QrAndGeoUtils.todayDateKey()
                                    selectedClass = "Semua"
                                    statusFilter = null
                                    sortMode = ReportSortMode.TOTAL
                                    searchQuery = ""
                                },
                                modifier = Modifier.testTag("reports_reset_filter_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ReportRange.entries) { r ->
                            FilterChip(
                                selected = range == r,
                                onClick = { range = r },
                                label = { Text(r.label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    if (dayCounts != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Kalender periode: ${dayCounts.first} hari efektif • ${dayCounts.second} hari libur (rutin: ${SchoolCalendarUtils.formatWeekendSummary(settings.weekendDaysOff)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (range == ReportRange.CUSTOM) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { showDateKeyPicker(context, customStart) { customStart = it } },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("reports_date_from_button")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Dari: ${CsvAndReportUtils.formatShortDateId(customStart)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { showDateKeyPicker(context, customEnd) { customEnd = it } },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("reports_date_to_button")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Sampai: ${CsvAndReportUtils.formatShortDateId(customEnd)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (classes.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(classes) { cls ->
                                FilterChip(
                                    selected = selectedClass == cls,
                                    onClick = { selectedClass = cls },
                                    label = { Text(cls, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = statusFilter == null,
                                onClick = { statusFilter = null },
                                label = { Text("Semua Status", maxLines = 1, softWrap = false) }
                            )
                        }
                        items(AttendanceStatus.entries) { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(st.label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ReportSortMode.entries) { mode ->
                            FilterChip(
                                selected = sortMode == mode,
                                onClick = { sortMode = mode },
                                label = { Text("Urut: ${mode.label}", maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari nama, NIPD, atau NISN siswa...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reports_search_input")
                    )
                }
            }
        }

        // Overall summary card
        item {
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
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Persentase Kehadiran ($rangeLabel)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f)
                        )
                        if (filterSummary.isNotBlank()) {
                            Text(
                                text = filterSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = String.format(Locale.US, "%.1f%%", overallPct * 100f),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "H:$totalH  •  T:$totalT  •  I:$totalI  •  S:$totalS  •  A:$totalA",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                        )
                    }
                    AttendanceProgressRing(
                        progress = overallPct,
                        label = "$totalAll cat",
                        size = 82.dp
                    )
                }
            }
        }

        // Export buttons (CSV + Web HTML for PC/laptop)
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { exportCsvLauncher.launch("laporan_absensi_${range.name.lowercase()}.csv") },
                    enabled = studentRows.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_report_csv_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ekspor CSV", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = { exportHtmlLauncher.launch("laporan_web_hadirku_${range.name.lowercase()}.html") },
                    enabled = studentRows.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_report_html_button")
                ) {
                    Icon(Icons.Rounded.Html, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Web (HTML)", maxLines = 1, softWrap = false)
                }
            }
        }

        // Class percentage breakdown
        if (classSummaries.isNotEmpty()) {
            item {
                Text(
                    text = "Persentase per Kelas",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(classSummaries, key = { it.className }) { c ->
                PercentBarCard(
                    title = c.className,
                    subtitle = "${c.studentCount} siswa • H:${c.hadir}  T:${c.terlambat}  I:${c.izin}  S:${c.sakit}  A:${c.alpa}",
                    percent = c.attendancePercent
                )
            }
        }

        // Per-student recap
        item {
            Text(
                text = "Rekap per Siswa (${studentRows.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (studentRows.isEmpty()) {
            item {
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
                        Icon(
                            imageVector = Icons.Rounded.Assessment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Belum ada data untuk dilaporkan", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else {
            items(studentRows, key = { it.student.id }) { row ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.student.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${row.student.className} • ${row.student.nis}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "H:${row.hadir}  T:${row.terlambat}  I:${row.izin}  S:${row.sakit}  A:${row.alpa}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = if (row.attendancePercent >= 80f) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else if (row.total == 0) {
                                MaterialTheme.colorScheme.surfaceContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.0f%%", row.attendancePercent),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (row.attendancePercent >= 80f) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else if (row.total == 0) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
