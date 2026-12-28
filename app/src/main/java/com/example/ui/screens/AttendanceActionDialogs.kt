package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Student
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

@Composable
fun BulkManualAttendanceDialog(
    students: List<Student>,
    isAdmin: Boolean,
    assignedClass: String?,
    defaultClass: String? = null,
    records: List<AttendanceRecord> = emptyList(),
    onDismiss: () -> Unit,
    onSubmit: (targetStudents: List<Student>, dateKey: String, timeText: String, status: AttendanceStatus, notes: String) -> Unit
) {
    val context = LocalContext.current
    val availableClasses = remember(students, assignedClass) {
        if (!isAdmin && !assignedClass.isNullOrBlank()) {
            listOf(assignedClass)
        } else {
            students.map { it.className }.filter { it.isNotBlank() }.distinct().sorted()
        }
    }

    // Scope: 0 = Semua (Admin only), 1 = Per Kelas, 2 = Pilih Siswa
    val scopeOptions = remember(isAdmin) {
        if (isAdmin) listOf(0 to "Semua Kelas", 1 to "Per Kelas", 2 to "Pilih Siswa")
        else listOf(1 to "Sekelas", 2 to "Pilih Per Orang")
    }
    var scope by remember(isAdmin, defaultClass) {
        mutableStateOf(
            when {
                !defaultClass.isNullOrBlank() -> 1
                isAdmin -> 1
                else -> 1
            }
        )
    }
    var selectedClass by remember(availableClasses, defaultClass, assignedClass) {
        mutableStateOf(
            when {
                !isAdmin && !assignedClass.isNullOrBlank() -> assignedClass
                !defaultClass.isNullOrBlank() && availableClasses.contains(defaultClass) -> defaultClass
                else -> availableClasses.firstOrNull() ?: ""
            }
        )
    }
    var dateKey by remember { mutableStateOf(QrAndGeoUtils.todayDateKey()) }
    var timeText by remember { mutableStateOf(QrAndGeoUtils.currentTimeText()) }
    var status by remember { mutableStateOf(AttendanceStatus.HADIR) }
    var notes by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var onlyUnchecked by remember { mutableStateOf(true) }

    val classScopedStudents = remember(students, isAdmin, assignedClass) {
        if (!isAdmin && !assignedClass.isNullOrBlank()) {
            students.filter { it.className == assignedClass }
        } else students
    }

    val recordedByStudent = remember(records, dateKey) {
        records.filter { it.dateKey == dateKey }.associateBy { it.studentId }
    }

    val totalUncheckedCount = remember(classScopedStudents, recordedByStudent) {
        classScopedStudents.count { !recordedByStudent.containsKey(it.id) }
    }

    val pickerStudents = remember(classScopedStudents, search, onlyUnchecked, recordedByStudent) {
        val q = search.trim().lowercase()
        classScopedStudents.filter {
            val okQ = q.isEmpty() ||
                it.name.lowercase().contains(q) ||
                it.nis.lowercase().contains(q) ||
                it.className.lowercase().contains(q)
            val okUnchecked = !onlyUnchecked || !recordedByStudent.containsKey(it.id)
            okQ && okUnchecked
        }
    }

    val baseTargets = remember(scope, selectedClass, selectedIds, classScopedStudents, isAdmin) {
        when (scope) {
            0 -> if (isAdmin) classScopedStudents else classScopedStudents.filter { it.className == selectedClass }
            1 -> classScopedStudents.filter { it.className == selectedClass }
            else -> classScopedStudents.filter { selectedIds.contains(it.id) }
        }
    }

    val targets = remember(baseTargets, onlyUnchecked, recordedByStudent) {
        if (onlyUnchecked) baseTargets.filter { !recordedByStudent.containsKey(it.id) } else baseTargets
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
                .padding(horizontal = 14.dp, vertical = 20.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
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
                            text = if (isAdmin) "Admin dapat mengabsen siswa yang belum absen di semua atau per kelas."
                            else "Terkunci untuk kelas ${assignedClass ?: selectedClass}.",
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
                            label = { Text("Hanya Belum Absen ($totalUncheckedCount)", maxLines = 1, softWrap = false) }
                        )
                    }
                    if (isAdmin) {
                        item {
                            FilterChip(
                                selected = !onlyUnchecked,
                                onClick = { onlyUnchecked = false },
                                label = { Text("Semua Termasuk Sudah Absen", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(scopeOptions) { (id, label) ->
                        FilterChip(
                            selected = scope == id,
                            onClick = { scope = id },
                            label = { Text(label, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                if (scope == 1 && availableClasses.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = { selectedClass = cls },
                                label = { Text(cls, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }

                if (scope == 2) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Cari nama, NIPD, atau kelas...") },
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
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "${selectedIds.size} siswa dipilih",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = {
                                selectedIds = pickerStudents.filter { !recordedByStudent.containsKey(it.id) }.map { it.id }.toSet()
                            }) {
                                Text("Pilih Belum Absen")
                            }
                            if (selectedIds.isNotEmpty()) {
                                TextButton(onClick = { selectedIds = emptySet() }) {
                                    Text("Bersihkan")
                                }
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(pickerStudents, key = { it.id }) { stu ->
                            val checked = selectedIds.contains(stu.id)
                            val exRec = recordedByStudent[stu.id]
                            Surface(
                                color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds = if (checked) selectedIds - stu.id else selectedIds + stu.id
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = null,
                                        tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(stu.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${stu.className} • NIPD ${stu.nis}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = exRec?.parsedStatus?.label ?: "Belum",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (exRec != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showDateKeyPicker(context, dateKey) { dateKey = it } },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(dateKey, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showTimeTextPicker(context, timeText) { timeText = it } },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(0.85f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(timeText, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }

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
                    placeholder = { Text("Mis. Upacara / Absen massal pagi") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("bulk_attendance_notes_input")
                )

                Text(
                    text = if (onlyUnchecked) {
                        "${baseTargets.size - targets.size} siswa yang sudah absen pada $dateKey dilewati otomatis agar tidak ganda."
                    } else {
                        "Data pada tanggal $dateKey untuk siswa yang sudah tercatat akan diperbarui otomatis agar tidak ganda."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.8f).height(48.dp)
                    ) {
                        Text(stringResource(R.string.btn_cancel))
                    }
                    Button(
                        onClick = { onSubmit(targets, dateKey, timeText, status, notes.trim()) },
                        enabled = targets.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.4f).height(48.dp).testTag("submit_bulk_attendance_button")
                    ) {
                        Text("Simpan (${targets.size} Siswa)", maxLines = 1, softWrap = false)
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
