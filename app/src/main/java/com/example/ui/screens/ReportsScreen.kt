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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.ReportRange
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.ui.components.AttendanceProgressRing
import com.example.ui.components.PercentBarCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.CsvAndReportUtils
import java.util.Locale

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
    var selectedClass by remember { mutableStateOf("Semua") }

    val classes = remember(students) {
        listOf("Semua") + students.map { it.className }.distinct().sorted()
    }

    val rangeRecords = remember(records, range) {
        CsvAndReportUtils.filterRecordsByRange(records, range)
    }

    val scopedStudents = remember(students, selectedClass) {
        if (selectedClass == "Semua") students else students.filter { it.className == selectedClass }
    }
    val scopedRecords = remember(rangeRecords, selectedClass) {
        if (selectedClass == "Semua") rangeRecords else rangeRecords.filter { it.className == selectedClass }
    }

    val classSummaries = remember(students, rangeRecords) {
        CsvAndReportUtils.buildClassSummaries(students, rangeRecords)
    }
    val studentRows = remember(scopedStudents, scopedRecords) {
        CsvAndReportUtils.buildStudentReportRows(scopedStudents, scopedRecords)
            .sortedWith(compareByDescending<com.example.data.StudentReportRow> { it.total }.thenBy { it.student.name })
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
                val csv = CsvAndReportUtils.exportReportCsv(range, studentRows)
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
                val html = CsvAndReportUtils.exportReportHtml(settings, range, classSummaries, studentRows)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(html) }
                onNotify("Laporan Web (HTML) siap dibuka di laptop/PC.")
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportRange.entries) { r ->
                    FilterChip(
                        selected = range == r,
                        onClick = { range = r },
                        label = { Text(r.label, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        if (classes.size > 1) {
            item {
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
                            text = "Persentase Kehadiran (${range.label})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f)
                        )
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
