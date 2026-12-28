package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Student
import com.example.ui.components.StatusBadge
import com.example.ui.components.StudentAvatarView
import com.example.util.QrAndGeoUtils
import com.example.util.showDateKeyPicker
import java.util.Locale

private fun showTimeTextPicker(
    context: android.content.Context,
    initialTime: String,
    onPicked: (String) -> Unit
) {
    val parts = initialTime.split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
    val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    TimePickerDialog(
        context,
        { _, h, m -> onPicked(String.format(Locale.US, "%02d:%02d", h, m)) },
        hour,
        minute,
        true
    ).show()
}

@Composable
fun EditAttendanceDialog(
    record: AttendanceRecord,
    onDismiss: () -> Unit,
    onSave: (dateKey: String, timeText: String, status: AttendanceStatus, notes: String) -> Unit
) {
    val context = LocalContext.current
    var dateKey by remember(record) { mutableStateOf(record.dateKey) }
    var timeText by remember(record) { mutableStateOf(record.timeText) }
    var status by remember(record) { mutableStateOf(record.parsedStatus) }
    var notes by remember(record) { mutableStateOf(record.notes ?: "") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Catatan Absensi") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(record.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${record.className} • NIPD ${record.studentNis}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showDateKeyPicker(context, dateKey) { dateKey = it; err = null } },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(dateKey, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showTimeTextPicker(context, timeText) { timeText = it; err = null } },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(0.85f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(timeText, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }

                Text("Status Kehadiran", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AttendanceStatus.entries) { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text("Keterangan (opsional)") },
                    placeholder = { Text("Mis. Surat dokter, koreksi jam masuk...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_attendance_notes_input")
                )

                if (err != null) {
                    Text(err!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanDate = dateKey.trim()
                    val cleanTime = timeText.trim()
                    when {
                        !cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) -> err = "Format tanggal harus YYYY-MM-DD."
                        !cleanTime.matches(Regex("^\\d{2}:\\d{2}$")) -> err = "Format jam harus HH:MM."
                        else -> onSave(cleanDate, cleanTime, status, notes.trim())
                    }
                },
                modifier = Modifier.testTag("save_edit_attendance_button")
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
        }
    )
}

private data class HsiaOption(
    val code: String,
    val status: AttendanceStatus,
    val label: String
)

private val hsiaOptions = listOf(
    HsiaOption("H", AttendanceStatus.HADIR, "Hadir"),
    HsiaOption("S", AttendanceStatus.SAKIT, "Sakit"),
    HsiaOption("I", AttendanceStatus.IZIN, "Izin"),
    HsiaOption("A", AttendanceStatus.ALPA, "Alpa")
)

@Composable
fun BulkManualAttendanceDialog(
    students: List<Student>,
    isAdmin: Boolean,
    assignedClass: String?,
    defaultClass: String? = null,
    records: List<AttendanceRecord> = emptyList(),
    onDismiss: () -> Unit,
    onSubmit: (
        targetStudents: List<Student>,
        statusByStudentId: Map<String, AttendanceStatus>,
        dateKey: String,
        timeText: String,
        notes: String,
        onlyUnchecked: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val assignedClassList = remember(assignedClass) {
        QrAndGeoUtils.parseClassList(assignedClass)
    }
    val classScopedStudents = remember(students, isAdmin, assignedClass) {
        if (!isAdmin && !assignedClass.isNullOrBlank()) {
            students.filter { QrAndGeoUtils.matchesAssignedClass(assignedClass, it.className) }
        } else students
    }
    val availableClasses = remember(classScopedStudents, isAdmin, assignedClassList) {
        if (!isAdmin && assignedClassList.isNotEmpty()) {
            assignedClassList.sorted()
        } else {
            classScopedStudents.map { it.className }.filter { it.isNotBlank() }.distinct().sorted()
        }
    }

    var selectedClass by remember(availableClasses, defaultClass, assignedClassList, isAdmin) {
        mutableStateOf(
            when {
                !defaultClass.isNullOrBlank() && defaultClass != "ALL" && availableClasses.contains(defaultClass) -> defaultClass
                !isAdmin && assignedClassList.size == 1 -> assignedClassList.first()
                isAdmin || assignedClassList.size > 1 -> "ALL"
                else -> availableClasses.firstOrNull() ?: ""
            }
        )
    }
    var dateKey by remember { mutableStateOf(QrAndGeoUtils.todayDateKey()) }
    var timeText by remember { mutableStateOf(QrAndGeoUtils.currentTimeText()) }
    var notes by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var onlyUnchecked by remember { mutableStateOf(true) }
    var statusByStudentId by remember { mutableStateOf<Map<String, AttendanceStatus>>(emptyMap()) }

    val recordedByStudent = remember(records, dateKey) {
        records.filter { it.dateKey == dateKey }.associateBy { it.studentId }
    }

    val classFiltered = remember(classScopedStudents, selectedClass) {
        when {
            selectedClass == "ALL" -> classScopedStudents
            else -> classScopedStudents.filter { it.className == selectedClass }
        }
    }

    val visibleStudents = remember(classFiltered, search, onlyUnchecked, recordedByStudent) {
        val q = search.trim().lowercase()
        classFiltered.filter { stu ->
            val okQ = q.isEmpty() ||
                stu.name.lowercase().contains(q) ||
                stu.nis.lowercase().contains(q) ||
                (stu.nisn?.lowercase()?.contains(q) == true) ||
                stu.className.lowercase().contains(q)
            val okUnchecked = !onlyUnchecked || !recordedByStudent.containsKey(stu.id)
            okQ && okUnchecked
        }
    }

    val uncheckedCount = remember(classFiltered, recordedByStudent) {
        classFiltered.count { !recordedByStudent.containsKey(it.id) }
    }

    val selectedTargets = remember(classScopedStudents, statusByStudentId, onlyUnchecked, recordedByStudent) {
        classScopedStudents.filter { stu ->
            if (!statusByStudentId.containsKey(stu.id)) return@filter false
            if (onlyUnchecked && recordedByStudent.containsKey(stu.id)) return@filter false
            true
        }
    }

    val hCount = remember(selectedTargets, statusByStudentId) {
        selectedTargets.count { statusByStudentId[it.id] == AttendanceStatus.HADIR }
    }
    val sCount = remember(selectedTargets, statusByStudentId) {
        selectedTargets.count { statusByStudentId[it.id] == AttendanceStatus.SAKIT }
    }
    val iCount = remember(selectedTargets, statusByStudentId) {
        selectedTargets.count { statusByStudentId[it.id] == AttendanceStatus.IZIN }
    }
    val aCount = remember(selectedTargets, statusByStudentId) {
        selectedTargets.count { statusByStudentId[it.id] == AttendanceStatus.ALPA }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Absen Manual Sekaligus",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isAdmin) {
                                "Klik H, S, I, atau A pada masing-masing siswa lalu simpan."
                            } else {
                                "Terkunci untuk kelas ${QrAndGeoUtils.formatClassList(assignedClass).ifBlank { selectedClass }}. Klik H, S, I, atau A."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_back))
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = onlyUnchecked,
                            onClick = { onlyUnchecked = true },
                            label = { Text("Hanya Belum Absen ($uncheckedCount)", maxLines = 1, softWrap = false) }
                        )
                    }
                    if (isAdmin) {
                        item {
                            FilterChip(
                                selected = !onlyUnchecked,
                                onClick = { onlyUnchecked = false },
                                label = { Text("Semua (${classFiltered.size})", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }

                if (availableClasses.isNotEmpty() && (isAdmin || availableClasses.size > 1)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isAdmin || availableClasses.size > 1) {
                            item {
                                FilterChip(
                                    selected = selectedClass == "ALL",
                                    onClick = { selectedClass = "ALL" },
                                    label = {
                                        Text(
                                            if (isAdmin) "Semua Kelas" else "Semua Kelas Binaan",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                )
                            }
                        }
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = { selectedClass = cls },
                                label = { Text(cls, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showDateKeyPicker(context, dateKey) { dateKey = it } },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(dateKey, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showTimeTextPicker(context, timeText) { timeText = it } },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.weight(0.75f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(timeText, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cari nama, NIPD, NISN, atau kelas...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_search_clear))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("bulk_search_input")
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Text(
                            text = "Isi cepat:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 2.dp)
                        )
                    }
                    items(hsiaOptions) { opt ->
                        FilterChip(
                            selected = false,
                            enabled = visibleStudents.isNotEmpty(),
                            onClick = {
                                val next = statusByStudentId.toMutableMap()
                                visibleStudents.forEach { stu ->
                                    if (onlyUnchecked && recordedByStudent.containsKey(stu.id)) return@forEach
                                    next[stu.id] = opt.status
                                }
                                statusByStudentId = next
                            },
                            label = { Text("Semua ${opt.code}", maxLines = 1, softWrap = false) }
                        )
                    }
                    if (selectedTargets.isNotEmpty()) {
                        item {
                            TextButton(
                                onClick = { statusByStudentId = emptyMap() },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Kosongkan", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (visibleStudents.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (onlyUnchecked) {
                                        "Semua siswa pada daftar ini sudah absen pada $dateKey."
                                    } else {
                                        "Tidak ada data siswa yang cocok dengan pencarian."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(visibleStudents, key = { it.id }) { stu ->
                            val exRec = recordedByStudent[stu.id]
                            val chosen = statusByStudentId[stu.id]
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (chosen != null) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (chosen != null) 1.5.dp else 1.dp,
                                    color = if (chosen != null) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        StudentAvatarView(
                                            photoUrl = stu.photoUrl,
                                            name = stu.name,
                                            sizeDp = 38.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stu.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append("${stu.className} • NIPD ${stu.nis}")
                                                    if (!stu.nisn.isNullOrBlank()) append(" • ${stu.nisn}")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (exRec != null) {
                                            StatusBadge(exRec.parsedStatus)
                                        } else {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        hsiaOptions.forEach { opt ->
                                            val isSelected = chosen == opt.status
                                            val activeBg = when (opt.status) {
                                                AttendanceStatus.HADIR -> MaterialTheme.colorScheme.tertiary
                                                AttendanceStatus.SAKIT -> MaterialTheme.colorScheme.secondary
                                                AttendanceStatus.IZIN -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.error
                                            }
                                            val activeFg = when (opt.status) {
                                                AttendanceStatus.HADIR -> MaterialTheme.colorScheme.onTertiary
                                                AttendanceStatus.SAKIT -> MaterialTheme.colorScheme.onSecondary
                                                AttendanceStatus.IZIN -> MaterialTheme.colorScheme.onPrimary
                                                else -> MaterialTheme.colorScheme.onError
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isSelected) activeBg else MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    width = if (isSelected) 0.dp else 1.dp,
                                                    color = if (isSelected) activeBg else MaterialTheme.colorScheme.outlineVariant
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .semantics {
                                                        contentDescription = "${opt.label} untuk ${stu.name}"
                                                    }
                                                    .testTag("hsia_${stu.id}_${opt.code}")
                                                    .clickable {
                                                        val next = statusByStudentId.toMutableMap()
                                                        if (isSelected) next.remove(stu.id)
                                                        else next[stu.id] = opt.status
                                                        statusByStudentId = next
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = opt.code,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isSelected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "H:$hCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "S:$sCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "I:$iCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "A:$aCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${selectedTargets.size} dipilih",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text("Keterangan (opsional)") },
                    placeholder = { Text("Mis. Absen pagi / Upacara") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("bulk_attendance_notes_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.75f).height(48.dp)
                    ) {
                        Text(stringResource(R.string.btn_cancel))
                    }
                    Button(
                        onClick = {
                            val filteredMap = selectedTargets.associate { it.id to statusByStudentId.getValue(it.id) }
                            onSubmit(selectedTargets, filteredMap, dateKey, timeText, notes.trim(), onlyUnchecked)
                        },
                        enabled = selectedTargets.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.45f).height(48.dp).testTag("submit_bulk_attendance_button")
                    ) {
                        Text("Simpan (${selectedTargets.size} Siswa)", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteAllAttendanceDialog(
    count: Int,
    scopeLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hapus Semua Riwayat?") },
        text = {
            Text(
                "Sebanyak $count catatan absensi ($scopeLabel) akan dihapus permanen. Tindakan ini tidak dapat dibatalkan."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_all_attendance_button")
            ) {
                Text("Hapus $count Data")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
        }
    )
}
