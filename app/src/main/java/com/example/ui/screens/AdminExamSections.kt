package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExamSchedule
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.Subject
import com.example.data.Teacher
import com.example.ui.components.ExamBeritaAcaraDialog
import com.example.ui.components.ExamCardDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.CsvAndReportUtils
import com.example.util.ExamCardHtmlUtils
import com.example.util.QrAndGeoUtils
import com.example.util.showDateKeyPicker

@Composable
fun AdminSubjectsSection(
    subjects: List<Subject>,
    teachers: List<Teacher>,
    availableClasses: List<String>,
    isBusy: Boolean,
    onSaveSubject: (
        existingId: String?,
        code: String,
        name: String,
        className: String?,
        teacherName: String?,
        kkm: Int,
        notes: String?,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteSubject: (Subject) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Subject?>(null) }
    var deleteTarget by remember { mutableStateOf<Subject?>(null) }

    val filtered = remember(subjects, search) {
        val q = search.trim().lowercase()
        subjects.filter { m ->
            q.isEmpty() ||
                m.code.lowercase().contains(q) ||
                m.name.lowercase().contains(q) ||
                (m.className?.lowercase()?.contains(q) == true) ||
                (m.teacherName?.lowercase()?.contains(q) == true)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        Button(
            onClick = { editing = null; showForm = true },
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_add_subject_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Tambah Mata Pelajaran")
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Cari kode, nama mapel, kelas, atau guru…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_search_clear))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (filtered.isEmpty()) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(24.dp)
                ) {
                    Icon(Icons.Rounded.Book, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Belum ada mata pelajaran", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Tambahkan daftar mata pelajaran agar cepat dipilih saat membuat jadwal ujian.",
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
                items(filtered, key = { it.id }) { m ->
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = m.code,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "KKM ${m.kkm}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = m.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(m.className?.takeIf { it.isNotBlank() } ?: "Semua Kelas")
                                        if (!m.teacherName.isNullOrBlank()) append(" • ${m.teacherName}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!m.notes.isNullOrBlank()) {
                                    Text(
                                        text = m.notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { editing = m; showForm = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit_subject), modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deleteTarget = m }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_subject), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        SubjectFormDialog(
            initial = editing,
            teachers = teachers,
            availableClasses = availableClasses,
            onDismiss = { showForm = false },
            onSave = { code, name, cls, teacher, kkm, notes ->
                onSaveSubject(editing?.id, code, name, cls, teacher, kkm, notes) {
                    showForm = false
                }
            }
        )
    }

    deleteTarget?.let { m ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus Mata Pelajaran?") },
            text = { Text("Mata pelajaran \"${m.name}\" (${m.code}) akan dihapus.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteSubject(m); deleteTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.btn_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.btn_cancel)) }
            }
        )
    }
}

@Composable
private fun SubjectFormDialog(
    initial: Subject?,
    teachers: List<Teacher>,
    availableClasses: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, String?, String?, Int, String?) -> Unit
) {
    var code by remember(initial) { mutableStateOf(initial?.code ?: "") }
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var className by remember(initial) { mutableStateOf(initial?.className ?: "") }
    var teacherName by remember(initial) { mutableStateOf(initial?.teacherName ?: "") }
    var kkm by remember(initial) { mutableStateOf((initial?.kkm ?: 75L).toString()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Tambah Mata Pelajaran" else "Ubah Mata Pelajaran")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().take(20); err = null },
                        label = { Text("Kode") },
                        placeholder = { Text("FAR-101") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("subject_code_input")
                    )
                    OutlinedTextField(
                        value = kkm,
                        onValueChange = { kkm = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("KKM") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80); err = null },
                    label = { Text("Nama Mata Pelajaran") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("subject_name_input")
                )
                OutlinedTextField(
                    value = className,
                    onValueChange = { className = it.take(40) },
                    label = { Text("Kelas / Jurusan (kosong = Semua)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (availableClasses.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = className == cls,
                                onClick = { className = cls },
                                label = { Text(cls, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = teacherName,
                    onValueChange = { teacherName = it.take(80) },
                    label = { Text("Guru Pengampu (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (teachers.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(teachers.take(12), key = { it.id }) { t ->
                            FilterChip(
                                selected = teacherName == t.name,
                                onClick = { teacherName = t.name },
                                label = { Text(t.name, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text("Catatan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(err!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanCode = code.trim()
                    val cleanName = name.trim()
                    val safeKkm = kkm.toIntOrNull()?.coerceIn(0, 100) ?: 75
                    when {
                        cleanCode.isEmpty() -> err = "Kode mata pelajaran wajib diisi."
                        cleanName.length < 2 -> err = "Nama mata pelajaran minimal 2 karakter."
                        else -> onSave(cleanCode, cleanName, className.trim().ifBlank { null }, teacherName.trim().ifBlank { null }, safeKkm, notes.trim().ifBlank { null })
                    }
                },
                modifier = Modifier.testTag("save_subject_button")
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
        }
    )
}

@Composable
fun AdminExamSchedulesSection(
    settings: SchoolSettings,
    students: List<Student>,
    teachers: List<Teacher>,
    subjects: List<Subject>,
    examSchedules: List<ExamSchedule>,
    availableClasses: List<String>,
    isBusy: Boolean,
    onSaveExamSchedule: (
        existingId: String?,
        examTitle: String,
        subjectCode: String?,
        subjectName: String,
        className: String,
        dateKey: String,
        startTime: String,
        endTime: String,
        room: String,
        proctorName: String?,
        notes: String?,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteExamSchedule: (ExamSchedule) -> Unit,
    onNotify: (String) -> Unit,
    onSaveSettings: ((SchoolSettings) -> Unit)? = null,
    onBulkAssignExamRoom: ((List<Student>, String) -> Unit)? = null,
    onBulkDistributeExamRooms: ((Map<String, String>, String) -> Unit)? = null
) {
    val context = LocalContext.current
    var titleFilter by remember { mutableStateOf("Semua") }
    var classFilter by remember { mutableStateOf("Semua") }
    var roomFilter by remember { mutableStateOf("Semua") }
    var printScope by remember { mutableStateOf("Semua Kelas") } // "Satuan", "Per Kelas", "Semua Kelas"
    var cardsPerPageText by remember { mutableStateOf("1") }
    var cardWidthMmText by remember { mutableStateOf("0") }
    var paperOrientation by remember { mutableStateOf("portrait") }
    var showScheduleInCard by remember { mutableStateOf(true) }
    var dateFrom by remember { mutableStateOf("") }
    var dateTo by remember { mutableStateOf("") }
    var studentQuery by remember { mutableStateOf("") }
    var showExamConfig by remember { mutableStateOf(true) }
    var cfgExamTitle by remember(settings.defaultExamTitle) {
        mutableStateOf(settings.defaultExamTitle.ifBlank { ExamCardHtmlUtils.EXAM_TYPE_PRESETS.first() })
    }
    var cfgAcademicYear by remember(settings.academicYear) { mutableStateOf(settings.academicYear) }
    var cfgDefaultRoom by remember(settings.defaultExamRoom) {
        mutableStateOf(settings.defaultExamRoom.ifBlank { "Ruang 1" })
    }
    var autoCapText by remember { mutableStateOf("30") }
    var autoStartRoomText by remember { mutableStateOf("1") }
    var autoMode by remember { mutableStateOf(ExamCardHtmlUtils.RoomDistributionMode.MIX_CLASSES) }
    var autoShuffleWithin by remember { mutableStateOf(true) }
    var autoSeed by remember { mutableStateOf(1) }
    var autoRatios by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var selectedSingleStudentId by remember { mutableStateOf<String?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ExamSchedule?>(null) }
    var deleteTarget by remember { mutableStateOf<ExamSchedule?>(null) }
    var previewStudent by remember { mutableStateOf<Student?>(null) }
    var showBeritaAcara by remember { mutableStateOf(false) }
    var beritaAcaraSchedule by remember { mutableStateOf<ExamSchedule?>(null) }

    val cardsPerPage = cardsPerPageText.toIntOrNull()?.coerceIn(1, 16) ?: 1
    val cardWidthMm = cardWidthMmText.toIntOrNull()?.let { if (it in 50..285) it else 0 } ?: 0

    val titles = remember(examSchedules) {
        (listOf("Semua") + ExamCardHtmlUtils.EXAM_TYPE_PRESETS + examSchedules.map { it.examTitle }.filter { it.isNotBlank() }).distinct()
    }
    val classes = remember(availableClasses) { listOf("Semua") + availableClasses }
    val roomChoices = remember(examSchedules, students, cfgDefaultRoom) {
        ExamCardHtmlUtils.buildRoomOptions(
            extraRooms = examSchedules.map { it.room } + students.mapNotNull { it.examRoom } + listOf(cfgDefaultRoom),
            includeAllOption = false
        )
    }
    val rooms = remember(roomChoices) { listOf("Semua") + roomChoices }

    val hasFilter = titleFilter != "Semua" ||
        classFilter != "Semua" ||
        roomFilter != "Semua" ||
        dateFrom.isNotBlank() ||
        dateTo.isNotBlank() ||
        studentQuery.isNotBlank()

    val filtered = remember(examSchedules, titleFilter, classFilter, roomFilter, dateFrom, dateTo) {
        val rawFrom = dateFrom.trim()
        val rawTo = dateTo.trim()
        val (fromKey, toKey) = if (rawFrom.isNotEmpty() && rawTo.isNotEmpty() && rawFrom > rawTo) rawTo to rawFrom else rawFrom to rawTo
        examSchedules.filter { sc ->
            val okT = titleFilter == "Semua" || sc.examTitle == titleFilter
            val okC = classFilter == "Semua" || sc.className == classFilter || sc.className == "Semua Kelas"
            val okR = roomFilter == "Semua" || sc.room.equals(roomFilter, ignoreCase = true)
            val okD = (fromKey.isEmpty() || sc.dateKey >= fromKey) && (toKey.isEmpty() || sc.dateKey <= toKey)
            okT && okC && okR && okD
        }
    }
    val studentsInFilter = remember(students, classFilter, roomFilter, studentQuery, printScope, selectedSingleStudentId) {
        val q = studentQuery.trim().lowercase()
        val base = students.filter { st ->
            val okC = when (printScope) {
                "Semua Kelas" -> true
                else -> classFilter == "Semua" || st.className == classFilter
            }
            val okR = roomFilter == "Semua" || st.examRoom.orEmpty().trim().equals(roomFilter, ignoreCase = true)
            val okQ = q.isEmpty() || st.name.lowercase().contains(q) || st.nis.lowercase().contains(q) || st.nisn.orEmpty().lowercase().contains(q)
            okC && okR && okQ
        }
        if (printScope == "Satuan") {
            val chosen = base.firstOrNull { it.id == selectedSingleStudentId } ?: base.firstOrNull()
            if (chosen != null) listOf(chosen) else emptyList()
        } else base
    }
    val classesInDistribute = remember(studentsInFilter) {
        studentsInFilter.map { it.className.trim().ifBlank { "Tanpa Kelas" } }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)
    }
    val parsedRatios = remember(classesInDistribute, autoRatios) {
        classesInDistribute.associateWith { cls ->
            autoRatios[cls]?.toIntOrNull()?.coerceIn(0, 50) ?: 1
        }
    }
    val autoPreview = remember(studentsInFilter, autoCapText, autoStartRoomText, autoMode, parsedRatios, autoShuffleWithin, autoSeed) {
        val cap = autoCapText.toIntOrNull()?.coerceIn(1, 500) ?: 30
        val start = autoStartRoomText.toIntOrNull()?.coerceIn(1, 200) ?: 1
        ExamCardHtmlUtils.distributeStudentsToRooms(
            students = studentsInFilter,
            capacityPerRoom = cap,
            startRoomNumber = start,
            mode = autoMode,
            ratioByClass = parsedRatios,
            shuffleWithinClass = autoShuffleWithin,
            seed = autoSeed
        )
    }
    val totalSheets = remember(studentsInFilter.size, cardsPerPage) {
        if (studentsInFilter.isEmpty()) 0 else (studentsInFilter.size + cardsPerPage - 1) / cardsPerPage
    }

    val batchFileName = remember(printScope, classFilter, studentsInFilter, cardsPerPage) {
        val label = when {
            printScope == "Satuan" && studentsInFilter.isNotEmpty() -> studentsInFilter.first().nis.replace(Regex("[^A-Za-z0-9_-]"), "_")
            printScope == "Semua Kelas" || classFilter == "Semua" -> "semua_kelas"
            else -> classFilter.replace(Regex("[^A-Za-z0-9_-]"), "_")
        }
        "kartu_ujian_${label}_${cardsPerPage}perhal.html"
    }
    val exportBatchLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) {
            try {
                val html = ExamCardHtmlUtils.exportExamCardsHtml(
                    students = studentsInFilter,
                    schedules = examSchedules,
                    settings = settings,
                    examTitleFilter = titleFilter,
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    roomFilter = roomFilter,
                    academicYear = cfgAcademicYear,
                    defaultRoom = cfgDefaultRoom,
                    cardsPerPage = cardsPerPage,
                    examTitleOverride = if (titleFilter == "Semua") cfgExamTitle else "",
                    cardWidthMm = cardWidthMm,
                    paperOrientation = paperOrientation,
                    showSchedule = showScheduleInCard
                )
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(html) }
                onNotify("Kartu Ujian HTML untuk ${studentsInFilter.size} siswa ($totalSheets lembar A4) disimpan.")
            } catch (e: Exception) {
                onNotify("Gagal ekspor Kartu Ujian: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (onSaveSettings != null) {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = if (settings.examCardPublished) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Munculkan Kartu Ujian ke Siswa",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (settings.examCardPublished) {
                                "Aktif: siswa bisa melihat & mengunduh Kartu Ujian."
                            } else {
                                "Tersembunyi: kartu & tombol unduh belum tampil di akun siswa."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.examCardPublished,
                        enabled = !isBusy,
                        onCheckedChange = { checked ->
                            onSaveSettings(settings.copy(examCardPublished = checked))
                        },
                        modifier = Modifier.testTag("toggle_exam_card_published")
                    )
                }
            }
        }
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cetak Kartu Ujian (${studentsInFilter.size} Siswa • $totalSheets Lembar A4)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${cfgExamTitle.ifBlank { "Ujian Sekolah" }} • TP ${cfgAcademicYear.ifBlank { "-" }}${if (cfgDefaultRoom.isNotBlank()) " • $cfgDefaultRoom" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    TextButton(onClick = { showExamConfig = !showExamConfig }) {
                        Text(if (showExamConfig) "Tutup" else "Atur Ujian")
                    }
                }

                if (showExamConfig) {
                    Text(
                        text = "Jenis Ujian (ASTS / ASAS / ASAT)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ExamCardHtmlUtils.EXAM_TYPE_PRESETS) { preset ->
                            FilterChip(
                                selected = cfgExamTitle.equals(preset, ignoreCase = true),
                                onClick = { cfgExamTitle = preset },
                                label = { Text(preset, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = cfgExamTitle,
                        onValueChange = { cfgExamTitle = it.take(80) },
                        label = { Text("Jenis Ujian (Default / Custom)") },
                        placeholder = { Text("Asesmen Tengah Semester (ASTS)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = cfgAcademicYear,
                            onValueChange = { cfgAcademicYear = it.take(30) },
                            label = { Text("Tahun Pelajaran") },
                            placeholder = { Text("2026/2027") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cfgDefaultRoom,
                            onValueChange = { cfgDefaultRoom = it.take(40) },
                            label = { Text("Ruang Pilihan") },
                            placeholder = { Text("Ruang 1") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "Pilih Ruang Cepat (geser untuk Ruang 1–20):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(roomChoices) { rm ->
                            FilterChip(
                                selected = cfgDefaultRoom.equals(rm, ignoreCase = true),
                                onClick = { cfgDefaultRoom = rm },
                                label = { Text(rm, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (onSaveSettings != null) {
                            Button(
                                onClick = {
                                    onSaveSettings(
                                        settings.copy(
                                            defaultExamTitle = cfgExamTitle.trim(),
                                            academicYear = cfgAcademicYear.trim(),
                                            defaultExamRoom = cfgDefaultRoom.trim(),
                                            examCardPublished = settings.examCardPublished
                                        )
                                    )
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Simpan", maxLines = 1, softWrap = false)
                            }
                        }
                        if (onBulkAssignExamRoom != null) {
                            OutlinedButton(
                                onClick = { onBulkAssignExamRoom(studentsInFilter, cfgDefaultRoom.trim()) },
                                enabled = !isBusy && studentsInFilter.isNotEmpty() && cfgDefaultRoom.isNotBlank(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1.3f).height(48.dp)
                            ) {
                                Text("Set ${cfgDefaultRoom.ifBlank { "Ruang" }} (${studentsInFilter.size})", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    if (onBulkDistributeExamRooms != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Text(
                                    text = "Bagi Otomatis ke Ruang 1, 2, 3, dst.",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Mode Pembagian:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(ExamCardHtmlUtils.RoomDistributionMode.entries) { m ->
                                        FilterChip(
                                            selected = autoMode == m,
                                            onClick = { autoMode = m },
                                            label = { Text(m.label, maxLines = 1, softWrap = false) }
                                        )
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(listOf("20", "25", "30", "32", "36")) { cap ->
                                        FilterChip(
                                            selected = autoCapText == cap,
                                            onClick = { autoCapText = cap },
                                            label = { Text("$cap siswa/ruang", maxLines = 1, softWrap = false) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = autoCapText,
                                        onValueChange = { autoCapText = it.filter { ch -> ch.isDigit() }.take(3) },
                                        label = { Text("Siswa / Ruang") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = autoStartRoomText,
                                        onValueChange = { autoStartRoomText = it.filter { ch -> ch.isDigit() }.take(3) },
                                        label = { Text("Mulai Ruang Ke-") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (autoMode == ExamCardHtmlUtils.RoomDistributionMode.MIX_CLASSES && classesInDistribute.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Rasio / Jatah Tiap Kelas per Putaran",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            TextButton(onClick = {
                                                autoRatios = classesInDistribute.associateWith { "1" }
                                            }) {
                                                Text("Rasio 1:1")
                                            }
                                        }
                                        Text(
                                            text = "Isi bobot per kelas (mis. X=2, XI=1 berarti tiap 2 siswa X masuk 1 siswa XI; 0 = isi sisa).",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        classesInDistribute.chunked(2).forEach { pair ->
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                pair.forEach { cls ->
                                                    OutlinedTextField(
                                                        value = autoRatios[cls] ?: "1",
                                                        onValueChange = { raw ->
                                                            val clean = raw.filter { it.isDigit() }.take(2)
                                                            autoRatios = autoRatios + (cls to clean)
                                                        },
                                                        label = { Text(cls, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                        singleLine = true,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                                            }
                                        }
                                        FilterChip(
                                            selected = autoShuffleWithin,
                                            onClick = { autoShuffleWithin = !autoShuffleWithin },
                                            label = {
                                                Text(
                                                    text = if (autoShuffleWithin) "Urutan dalam kelas: Acak" else "Urutan dalam kelas: Abjad",
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        )
                                    }
                                }

                                if (autoPreview.summary.isNotBlank()) {
                                    Text(
                                        text = autoPreview.summary,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (autoPreview.breakdown.isNotEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.padding(8.dp)
                                        ) {
                                            autoPreview.breakdown.take(6).forEach { line ->
                                                Text(
                                                    text = "• $line",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (autoPreview.breakdown.size > 6) {
                                                Text(
                                                    text = "... +${autoPreview.breakdown.size - 6} ruang lainnya",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (autoMode != ExamCardHtmlUtils.RoomDistributionMode.ORDERED) {
                                        OutlinedButton(
                                            onClick = { autoSeed++ },
                                            enabled = !isBusy && studentsInFilter.isNotEmpty(),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Acak Ulang", maxLines = 1, softWrap = false)
                                        }
                                    }
                                    Button(
                                        onClick = { onBulkDistributeExamRooms(autoPreview.assignments, autoPreview.summary) },
                                        enabled = !isBusy && autoPreview.assignments.isNotEmpty(),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Text("Terapkan (${studentsInFilter.size} Siswa)", maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Satuan", "Per Kelas", "Semua Kelas")) { sc ->
                        FilterChip(
                            selected = printScope == sc,
                            onClick = {
                                printScope = sc
                                if (sc == "Per Kelas" && classFilter == "Semua" && availableClasses.isNotEmpty()) {
                                    classFilter = availableClasses.first()
                                }
                            },
                            label = { Text(sc, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Text(
                    text = "Jumlah Kartu per Kertas & Lebar Kartu:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExamCardHtmlUtils.CARD_COUNT_PRESETS) { n ->
                        FilterChip(
                            selected = cardsPerPage == n,
                            onClick = { cardsPerPageText = n.toString() },
                            label = { Text("$n / Kertas", maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = cardsPerPageText,
                        onValueChange = { cardsPerPageText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Kartu / Hal") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = cardWidthMmText,
                        onValueChange = { cardWidthMmText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Lebar mm (0=Auto)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0 to "Lebar Auto", 190 to "190mm", 93 to "93mm", 61 to "61mm")) { (w, lbl) ->
                        FilterChip(
                            selected = cardWidthMm == w,
                            onClick = { cardWidthMmText = w.toString() },
                            label = { Text(lbl, maxLines = 1, softWrap = false) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = paperOrientation == "portrait",
                            onClick = { paperOrientation = "portrait" },
                            label = { Text("Potret", maxLines = 1, softWrap = false) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = paperOrientation == "landscape",
                            onClick = { paperOrientation = "landscape" },
                            label = { Text("Lanskap", maxLines = 1, softWrap = false) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = showScheduleInCard,
                            onClick = { showScheduleInCard = !showScheduleInCard },
                            label = { Text(if (showScheduleInCard) "Jadwal: Tampil" else "Jadwal: Ringkas", maxLines = 1, softWrap = false) }
                        )
                    }
                }
                if (printScope == "Satuan" && students.isNotEmpty()) {
                    val quickList = students.filter {
                        val q = studentQuery.trim().lowercase()
                        (classFilter == "Semua" || it.className == classFilter) &&
                            (q.isEmpty() || it.name.lowercase().contains(q) || it.nis.lowercase().contains(q))
                    }.take(15)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickList, key = { it.id }) { stu ->
                            FilterChip(
                                selected = selectedSingleStudentId == stu.id || (selectedSingleStudentId == null && stu == quickList.firstOrNull()),
                                onClick = { selectedSingleStudentId = stu.id },
                                label = { Text("${stu.name} (${stu.nis})", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { exportBatchLauncher.launch(batchFileName) },
                        enabled = studentsInFilter.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_batch_exam_cards_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Unduh ($cardsPerPage/Kertas)", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { previewStudent = studentsInFilter.firstOrNull() },
                        enabled = studentsInFilter.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pratinjau", maxLines = 1, softWrap = false)
                    }
                }
                OutlinedButton(
                    onClick = { beritaAcaraSchedule = null; showBeritaAcara = true },
                    enabled = students.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_berita_acara_button")
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cetak Daftar Hadir & Berita Acara Ujian", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Button(
            onClick = { editing = null; showForm = true },
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_add_exam_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Tambah Jadwal Ujian")
        }

        if (titles.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(titles) { t ->
                    FilterChip(
                        selected = titleFilter == t,
                        onClick = { titleFilter = t },
                        label = { Text(if (t == "Semua") "Semua Ujian" else t, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }
        if (classes.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(classes) { cls ->
                    FilterChip(
                        selected = classFilter == cls,
                        onClick = { classFilter = cls },
                        label = { Text(cls, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }
        if (rooms.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(rooms) { rm ->
                    FilterChip(
                        selected = roomFilter == rm,
                        onClick = { roomFilter = rm },
                        label = { Text(if (rm == "Semua") "Semua Ruang" else rm, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = { showDateKeyPicker(context, dateFrom.ifBlank { QrAndGeoUtils.todayDateKey() }) { dateFrom = it } },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("exam_date_from_button")
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (dateFrom.isBlank()) "Dari Tgl" else CsvAndReportUtils.formatShortDateId(dateFrom),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = { showDateKeyPicker(context, dateTo.ifBlank { QrAndGeoUtils.todayDateKey() }) { dateTo = it } },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("exam_date_to_button")
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (dateTo.isBlank()) "Sampai Tgl" else CsvAndReportUtils.formatShortDateId(dateTo),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = studentQuery,
                onValueChange = { studentQuery = it },
                placeholder = { Text("Cari siswa (cetak massal)...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (studentQuery.isNotEmpty()) {
                        IconButton(onClick = { studentQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("exam_student_search_input")
            )
            if (hasFilter) {
                IconButton(
                    onClick = {
                        titleFilter = "Semua"
                        classFilter = "Semua"
                        roomFilter = "Semua"
                        dateFrom = ""
                        dateTo = ""
                        studentQuery = ""
                    },
                    modifier = Modifier.testTag("exam_reset_filter_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset filter")
                }
            }
        }

        if (filtered.isEmpty()) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(24.dp)
                ) {
                    Icon(Icons.Rounded.EventNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Belum ada jadwal ujian", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Tambahkan jadwal ujian agar otomatis tampil pada Kartu Ujian siswa.",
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
                items(filtered, key = { it.id }) { sc ->
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = sc.examTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = sc.room,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(sc.subjectName)
                                        if (!sc.subjectCode.isNullOrBlank()) append(" (${sc.subjectCode})")
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${ExamCardHtmlUtils.formatExamDateId(sc.dateKey)} • ${sc.startTime}–${sc.endTime}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = buildString {
                                        append(sc.className)
                                        if (!sc.proctorName.isNullOrBlank()) append(" • Pengawas: ${sc.proctorName}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { beritaAcaraSchedule = sc; showBeritaAcara = true }) {
                                Icon(Icons.Rounded.Description, contentDescription = "Cetak Berita Acara", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { editing = sc; showForm = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit_exam), modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deleteTarget = sc }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_exam), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        ExamScheduleFormDialog(
            initial = editing,
            subjects = subjects,
            teachers = teachers,
            availableClasses = availableClasses,
            onDismiss = { showForm = false },
            onSave = { title, code, subjName, cls, date, start, end, room, proctor, notes ->
                onSaveExamSchedule(
                    editing?.id, title, code, subjName, cls, date, start, end, room, proctor, notes
                ) {
                    showForm = false
                }
            }
        )
    }

    previewStudent?.let { stu ->
        ExamCardDialog(
            student = stu,
            settings = settings,
            examSchedules = examSchedules,
            initialTitleFilter = titleFilter,
            onNotify = onNotify,
            onDismiss = { previewStudent = null }
        )
    }

    if (showBeritaAcara) {
        ExamBeritaAcaraDialog(
            settings = settings,
            students = students,
            teachers = teachers,
            subjects = subjects,
            examSchedules = examSchedules,
            initialSchedule = beritaAcaraSchedule,
            onDismiss = { showBeritaAcara = false },
            onNotify = onNotify
        )
    }

    deleteTarget?.let { sc ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus Jadwal Ujian?") },
            text = { Text("Jadwal \"${sc.subjectName}\" (${sc.dateKey}) akan dihapus.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteExamSchedule(sc); deleteTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.btn_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.btn_cancel)) }
            }
        )
    }
}

@Composable
private fun ExamScheduleFormDialog(
    initial: ExamSchedule?,
    subjects: List<Subject>,
    teachers: List<Teacher>,
    availableClasses: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String?, String, String, String, String, String, String, String?, String?) -> Unit
) {
    var examTitle by remember(initial) { mutableStateOf(initial?.examTitle ?: ExamCardHtmlUtils.EXAM_TYPE_PRESETS.first()) }
    var subjectCode by remember(initial) { mutableStateOf(initial?.subjectCode ?: "") }
    var subjectName by remember(initial) { mutableStateOf(initial?.subjectName ?: "") }
    var className by remember(initial) { mutableStateOf(initial?.className ?: "Semua Kelas") }
    var dateKey by remember(initial) { mutableStateOf(initial?.dateKey ?: QrAndGeoUtils.todayDateKey()) }
    var startTime by remember(initial) { mutableStateOf(initial?.startTime ?: "07:30") }
    var endTime by remember(initial) { mutableStateOf(initial?.endTime ?: "09:30") }
    var room by remember(initial) { mutableStateOf(initial?.room ?: "Ruang 1") }
    var proctorName by remember(initial) { mutableStateOf(initial?.proctorName ?: "") }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Jadwal Ujian" else "Ubah Jadwal Ujian") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExamCardHtmlUtils.EXAM_TYPE_PRESETS) { preset ->
                        FilterChip(
                            selected = examTitle.equals(preset, ignoreCase = true),
                            onClick = { examTitle = preset; err = null },
                            label = { Text(preset, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = examTitle,
                    onValueChange = { examTitle = it.take(80); err = null },
                    label = { Text("Nama / Jenis Ujian") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("exam_title_input")
                )
                if (subjects.isNotEmpty()) {
                    Text("Pilih dari Mapel (opsional):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjects, key = { it.id }) { m ->
                            FilterChip(
                                selected = subjectCode == m.code && subjectName == m.name,
                                onClick = {
                                    subjectCode = m.code
                                    subjectName = m.name
                                    if (!m.className.isNullOrBlank()) className = m.className
                                    if (!m.teacherName.isNullOrBlank() && proctorName.isBlank()) proctorName = m.teacherName
                                },
                                label = { Text("${m.code} - ${m.name}", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subjectCode,
                        onValueChange = { subjectCode = it.uppercase().take(20) },
                        label = { Text("Kode") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = subjectName,
                        onValueChange = { subjectName = it.take(80); err = null },
                        label = { Text("Mata Pelajaran") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f).testTag("exam_subject_input")
                    )
                }
                OutlinedTextField(
                    value = className,
                    onValueChange = { className = it.take(40) },
                    label = { Text("Kelas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Semua Kelas") + availableClasses) { cls ->
                        FilterChip(
                            selected = className == cls,
                            onClick = { className = cls },
                            label = { Text(cls, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateKey,
                        onValueChange = { dateKey = it.trim().take(10); err = null },
                        label = { Text("Tanggal (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it.take(40); err = null },
                        label = { Text("Ruang") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("exam_room_input")
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExamCardHtmlUtils.DEFAULT_EXAM_ROOMS) { rm ->
                        FilterChip(
                            selected = room.equals(rm, ignoreCase = true),
                            onClick = { room = rm; err = null },
                            label = { Text(rm, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it.trim().take(5); err = null },
                        label = { Text("Mulai (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it.trim().take(5); err = null },
                        label = { Text("Selesai (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = proctorName,
                    onValueChange = { proctorName = it.take(80) },
                    label = { Text("Pengawas / Guru (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (teachers.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(teachers.take(12), key = { it.id }) { t ->
                            FilterChip(
                                selected = proctorName == t.name,
                                onClick = { proctorName = t.name },
                                label = { Text(t.name, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text("Catatan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(err!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = examTitle.trim()
                    val cleanSubj = subjectName.trim()
                    val cleanDate = dateKey.trim()
                    val cleanStart = startTime.trim()
                    val cleanEnd = endTime.trim()
                    val cleanRoom = room.trim()
                    when {
                        cleanTitle.length < 2 -> err = "Nama ujian minimal 2 karakter."
                        cleanSubj.length < 2 -> err = "Nama mata pelajaran wajib diisi."
                        !cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) -> err = "Format tanggal harus YYYY-MM-DD."
                        !cleanStart.matches(Regex("^\\d{2}:\\d{2}$")) || !cleanEnd.matches(Regex("^\\d{2}:\\d{2}$")) -> err = "Format jam harus HH:MM."
                        cleanRoom.isEmpty() -> err = "Ruang ujian wajib diisi."
                        else -> onSave(
                            cleanTitle,
                            subjectCode.trim().ifBlank { null },
                            cleanSubj,
                            className.trim().ifBlank { "Semua Kelas" },
                            cleanDate,
                            cleanStart,
                            cleanEnd,
                            cleanRoom,
                            proctorName.trim().ifBlank { null },
                            notes.trim().ifBlank { null }
                        )
                    }
                },
                modifier = Modifier.testTag("save_exam_button")
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
        }
    )
}
