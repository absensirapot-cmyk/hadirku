package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExamSchedule
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.Subject
import com.example.data.Teacher
import com.example.util.ExamBeritaAcaraUtils
import com.example.util.ExamCardHtmlUtils
import com.example.util.QrAndGeoUtils
import com.example.util.showDateKeyPicker

@Composable
fun ExamBeritaAcaraDialog(
    settings: SchoolSettings,
    students: List<Student>,
    teachers: List<Teacher>,
    subjects: List<Subject>,
    examSchedules: List<ExamSchedule>,
    initialSchedule: ExamSchedule? = null,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var examTitle by remember(initialSchedule) {
        mutableStateOf(
            initialSchedule?.examTitle?.ifBlank { null }
                ?: settings.defaultExamTitle.ifBlank { ExamCardHtmlUtils.EXAM_TYPE_PRESETS.first() }
        )
    }
    var academicYear by remember { mutableStateOf(settings.academicYear.ifBlank { "2026/2027" }) }
    var dateKey by remember(initialSchedule) { mutableStateOf(initialSchedule?.dateKey ?: QrAndGeoUtils.todayDateKey()) }
    var startTime by remember(initialSchedule) { mutableStateOf(initialSchedule?.startTime ?: "07:30") }
    var endTime by remember(initialSchedule) { mutableStateOf(initialSchedule?.endTime ?: "09:30") }
    var subjectName by remember(initialSchedule) { mutableStateOf(initialSchedule?.subjectName ?: "") }
    var subjectCode by remember(initialSchedule) { mutableStateOf(initialSchedule?.subjectCode ?: "") }
    var classLabel by remember(initialSchedule) {
        mutableStateOf(initialSchedule?.className?.takeIf { it != "Semua Kelas" } ?: "")
    }
    var selectedRoom by remember(initialSchedule) { mutableStateOf(initialSchedule?.room ?: "Semua") }
    var proctorName by remember(initialSchedule) { mutableStateOf(initialSchedule?.proctorName ?: "") }
    var teacherName by remember(initialSchedule) {
        val matched = subjects.firstOrNull {
            it.name == initialSchedule?.subjectName ||
                (!initialSchedule?.subjectCode.isNullOrBlank() && it.code == initialSchedule?.subjectCode)
        }
        mutableStateOf(matched?.teacherName ?: "")
    }
    var presentCount by remember { mutableStateOf("") }
    var absentCount by remember { mutableStateOf("") }
    var absentNotes by remember { mutableStateOf("") }
    var conditionNotes by remember { mutableStateOf(ExamBeritaAcaraUtils.DEFAULT_CONDITION_PRESETS.first()) }
    var shuffleOrder by remember { mutableStateOf(true) }
    var seed by remember { mutableStateOf(1) }

    val rooms = remember(examSchedules, students, settings.defaultExamRoom) {
        ExamCardHtmlUtils.buildRoomOptions(
            extraRooms = examSchedules.map { it.room } + students.mapNotNull { it.examRoom } + listOf(settings.defaultExamRoom),
            includeAllOption = true
        )
    }

    val groupedPreview = remember(students, selectedRoom, settings.defaultExamRoom, shuffleOrder, seed) {
        ExamBeritaAcaraUtils.groupStudentsByRoom(
            students = students,
            selectedRoom = selectedRoom,
            defaultRoom = settings.defaultExamRoom,
            shuffleOrder = shuffleOrder,
            seed = seed
        )
    }
    val totalInScope = groupedPreview.values.sumOf { it.size }
    val dayName = remember(dateKey) { ExamBeritaAcaraUtils.formatDayNameId(dateKey) }
    val fullDate = remember(dateKey) { ExamBeritaAcaraUtils.formatFullDateId(dateKey) }

    val fileName = remember(selectedRoom, dateKey) {
        val rmSlug = if (selectedRoom == "Semua") "semua_ruang" else selectedRoom.replace(Regex("[^A-Za-z0-9_-]"), "_")
        "berita_acara_${rmSlug}_${dateKey.replace(Regex("[^0-9-]"), "")}.html"
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) {
            try {
                val html = ExamBeritaAcaraUtils.exportBeritaAcaraHtml(
                    students = students,
                    settings = settings,
                    config = ExamBeritaAcaraUtils.BeritaAcaraConfig(
                        examTitle = examTitle.trim(),
                        academicYear = academicYear.trim(),
                        dateKey = dateKey.trim(),
                        startTime = startTime.trim(),
                        endTime = endTime.trim(),
                        subjectName = subjectName.trim(),
                        subjectCode = subjectCode.trim(),
                        classLabel = classLabel.trim(),
                        selectedRoom = selectedRoom,
                        proctorName = proctorName.trim(),
                        teacherName = teacherName.trim(),
                        presentCount = presentCount.trim(),
                        absentCount = absentCount.trim(),
                        absentNotes = absentNotes.trim(),
                        conditionNotes = conditionNotes.trim(),
                        shuffleOrder = shuffleOrder,
                        seed = seed
                    )
                )
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(html) }
                onNotify("Daftar Hadir & Berita Acara (${groupedPreview.size} ruang • $totalInScope siswa) disimpan.")
                onDismiss()
            } catch (e: Exception) {
                onNotify("Gagal menyimpan Berita Acara: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daftar Hadir & Berita Acara") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "${groupedPreview.size} Ruang • $totalInScope Siswa • ${groupedPreview.size} Lembar A4",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "$dayName, $fullDate • Urutan: ${if (shuffleOrder) "Acak tiap ruang" else "Urut abjad"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }

                if (examSchedules.isNotEmpty()) {
                    Text("Isi cepat dari Jadwal Ujian:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(examSchedules, key = { it.id }) { sc ->
                            FilterChip(
                                selected = dateKey == sc.dateKey && subjectName == sc.subjectName && selectedRoom == sc.room,
                                onClick = {
                                    examTitle = sc.examTitle.ifBlank { examTitle }
                                    dateKey = sc.dateKey
                                    startTime = sc.startTime
                                    endTime = sc.endTime
                                    subjectName = sc.subjectName
                                    subjectCode = sc.subjectCode.orEmpty()
                                    classLabel = if (sc.className == "Semua Kelas") "" else sc.className
                                    selectedRoom = sc.room
                                    proctorName = sc.proctorName.orEmpty()
                                    val subjMatch = subjects.firstOrNull {
                                        it.name == sc.subjectName || (!sc.subjectCode.isNullOrBlank() && it.code == sc.subjectCode)
                                    }
                                    if (!subjMatch?.teacherName.isNullOrBlank()) teacherName = subjMatch?.teacherName.orEmpty()
                                },
                                label = { Text("${sc.subjectName} (${sc.room})", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExamCardHtmlUtils.EXAM_TYPE_PRESETS) { preset ->
                        FilterChip(
                            selected = examTitle.equals(preset, ignoreCase = true),
                            onClick = { examTitle = preset },
                            label = { Text(preset, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = examTitle,
                    onValueChange = { examTitle = it.take(80) },
                    label = { Text("Jenis Ujian") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = academicYear,
                        onValueChange = { academicYear = it.take(30) },
                        label = { Text("Tahun Pelajaran") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { showDateKeyPicker(context, dateKey.ifBlank { QrAndGeoUtils.todayDateKey() }) { dateKey = it } },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(56.dp)
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(dateKey, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it.trim().take(5) },
                        label = { Text("Mulai (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it.trim().take(5) },
                        label = { Text("Selesai (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subjectName,
                        onValueChange = { subjectName = it.take(80) },
                        label = { Text("Mata Pelajaran") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = subjectCode,
                        onValueChange = { subjectCode = it.uppercase().take(20) },
                        label = { Text("Kode") },
                        singleLine = true,
                        modifier = Modifier.weight(0.6f)
                    )
                }
                Text("Ruang yang Dicetak:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(rooms) { rm ->
                        FilterChip(
                            selected = selectedRoom == rm,
                            onClick = { selectedRoom = rm },
                            label = { Text(if (rm == "Semua") "Semua Ruang" else rm, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = classLabel,
                    onValueChange = { classLabel = it.take(60) },
                    label = { Text("Label Kelas (kosong = otomatis)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = teacherName,
                    onValueChange = { teacherName = it.take(80) },
                    label = { Text("Guru Mapel (TTD Kiri)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = proctorName,
                    onValueChange = { proctorName = it.take(80) },
                    label = { Text("Pengawas Ruang (TTD Kanan)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (teachers.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(teachers.take(12), key = { it.id }) { t ->
                            FilterChip(
                                selected = proctorName == t.name,
                                onClick = { proctorName = t.name },
                                label = { Text("Pengawas: ${t.name}", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = presentCount,
                        onValueChange = { presentCount = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Hadir (opsional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = absentCount,
                        onValueChange = { absentCount = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Tdk Hadir (opsional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = absentNotes,
                    onValueChange = { absentNotes = it.take(160) },
                    label = { Text("No./Nama Tidak Hadir (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Keterangan / Kondisi Ujian:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExamBeritaAcaraUtils.DEFAULT_CONDITION_PRESETS) { c ->
                        FilterChip(
                            selected = conditionNotes == c,
                            onClick = { conditionNotes = c },
                            label = { Text(c.take(26) + "…", maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = conditionNotes,
                    onValueChange = { conditionNotes = it.take(240) },
                    label = { Text("Kondisi Ujian") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = shuffleOrder,
                        onClick = { shuffleOrder = !shuffleOrder },
                        label = { Text(if (shuffleOrder) "Urutan: Acak" else "Urutan: Abjad", maxLines = 1, softWrap = false) }
                    )
                    if (shuffleOrder) {
                        TextButton(onClick = { seed++ }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Acak Ulang")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { exportLauncher.launch(fileName) },
                enabled = totalInScope > 0,
                modifier = Modifier.testTag("download_berita_acara_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Unduh / Cetak")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
