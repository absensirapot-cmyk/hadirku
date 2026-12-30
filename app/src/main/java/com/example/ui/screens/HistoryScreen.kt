package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Student
import com.example.ui.components.StatusBadge
import com.example.ui.components.VerificationSummaryRow
import com.example.util.QrAndGeoUtils

@Composable
fun HistoryScreen(
    records: List<AttendanceRecord>,
    onDeleteRecord: (AttendanceRecord) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    students: List<Student> = emptyList(),
    currentUid: String = "",
    isAdmin: Boolean = true,
    isWalas: Boolean = false,
    assignedClass: String? = null,
    onEditRecord: ((AttendanceRecord, String, String, AttendanceStatus, String, () -> Unit) -> Unit)? = null,
    onDeleteAllRecords: ((List<AttendanceRecord>) -> Unit)? = null,
    onBulkRecordAttendance: ((List<Student>, Map<String, AttendanceStatus>, String, String, String, Boolean, () -> Unit) -> Unit)? = null
) {
    val todayKey = remember { QrAndGeoUtils.todayDateKey() }
    val yesterdayKey = remember { QrAndGeoUtils.yesterdayDateKey() }

    var dateFilter by remember { mutableStateOf("Semua") }
    var statusFilter by remember { mutableStateOf<AttendanceStatus?>(null) }
    var classFilter by remember { mutableStateOf("Semua") }
    var searchQuery by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf<AttendanceRecord?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<AttendanceRecord?>(null) }
    var showBulkDialog by remember { mutableStateOf(false) }

    val assignedClassList = remember(assignedClass) {
        QrAndGeoUtils.parseClassList(assignedClass)
    }
    val availableClasses = remember(records, assignedClassList, isAdmin) {
        if (!isAdmin && assignedClassList.isNotEmpty()) {
            if (assignedClassList.size > 1) listOf("Semua") + assignedClassList.sorted()
            else assignedClassList
        } else {
            listOf("Semua") + records.map { it.className }.filter { it.isNotBlank() }.distinct().sorted()
        }
    }

    val canModifyRecord: (AttendanceRecord) -> Boolean = remember(isAdmin, isWalas, assignedClass, currentUid) {
        { rec ->
            isAdmin ||
                (isWalas && !assignedClass.isNullOrBlank() && QrAndGeoUtils.matchesAssignedClass(assignedClass, rec.className)) ||
                (currentUid.isNotBlank() && rec.recordedByUid == currentUid)
        }
    }

    val filtered = remember(records, dateFilter, statusFilter, classFilter, searchQuery, todayKey, yesterdayKey) {
        val q = searchQuery.trim().lowercase()
        records.filter { rec ->
            val matchDate = when (dateFilter) {
                "Hari Ini" -> rec.dateKey == todayKey
                "Kemarin" -> rec.dateKey == yesterdayKey
                else -> true
            }
            val matchStatus = statusFilter == null || rec.parsedStatus == statusFilter
            val matchClass = classFilter == "Semua" || rec.className == classFilter
            val matchQuery = q.isEmpty() ||
                rec.studentName.lowercase().contains(q) ||
                rec.studentNis.lowercase().contains(q) ||
                rec.className.lowercase().contains(q) ||
                (rec.notes?.lowercase()?.contains(q) == true) ||
                (rec.pklShiftName?.lowercase()?.contains(q) == true)
            matchDate && matchStatus && matchClass && matchQuery
        }
    }
    val deletableFiltered = remember(filtered, isAdmin, isWalas, assignedClass, currentUid) {
        filtered.filter(canModifyRecord)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Riwayat Absensi",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${filtered.size} catatan • ${deletableFiltered.size} dapat dihapus",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("history_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (onBulkRecordAttendance != null || onDeleteAllRecords != null) {
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (onBulkRecordAttendance != null && students.isNotEmpty()) {
                    Button(
                        onClick = { showBulkDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("history_bulk_attendance_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistAddCheck,
                            contentDescription = stringResource(R.string.cd_bulk_attendance),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Absen Sekaligus",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (onDeleteAllRecords != null) {
                    OutlinedButton(
                        onClick = { confirmDeleteAll = true },
                        enabled = deletableFiltered.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("history_delete_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = stringResource(R.string.cd_delete_all_records),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Hapus Semua (${deletableFiltered.size})",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Cari nama siswa, NIPD, kelas, catatan, PKL…") },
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
                .testTag("history_search_input")
        )

        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Hari Ini", "Kemarin", "Semua")) { label ->
                FilterChip(
                    selected = dateFilter == label,
                    onClick = { dateFilter = label },
                    label = { Text(label, maxLines = 1, softWrap = false) }
                )
            }
        }

        if (availableClasses.size > 2) {
            Spacer(Modifier.height(2.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableClasses) { cls ->
                    FilterChip(
                        selected = classFilter == cls,
                        onClick = { classFilter = cls },
                        label = { Text(if (cls == "Semua") "Semua Kelas" else cls, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        Spacer(Modifier.height(2.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    onClick = { statusFilter = if (statusFilter == st) null else st },
                    label = { Text(st.label, maxLines = 1, softWrap = false) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Belum ada riwayat",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Catatan absensi akan muncul di sini secara real-time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { rec ->
                    val allowModify = canModifyRecord(rec)
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rec.studentName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${rec.className} • NIS ${rec.studentNis}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(rec.parsedStatus)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                VerificationSummaryRow(
                                    qrVerified = rec.qrVerified,
                                    locationVerified = rec.locationVerified,
                                    faceVerified = rec.faceVerified
                                )
                                Text(
                                    text = buildString {
                                        append("${rec.dateKey} • ${rec.timeText}")
                                        if (rec.distanceMeters != null) {
                                            append(" • ${QrAndGeoUtils.formatDistance(rec.distanceMeters.toInt())}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!rec.recordedByName.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = buildString {
                                        append("Dicatat oleh: ${rec.recordedByName}")
                                        if (!rec.recordedByRole.isNullOrBlank()) append(" (${rec.recordedByRole})")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!rec.notes.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Catatan: ${rec.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (allowModify) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (onEditRecord != null) {
                                        TextButton(
                                            onClick = { editingRecord = rec },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit")
                                        }
                                    }
                                    TextButton(
                                        onClick = { confirmDelete = rec },
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Hapus")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingRecord?.let { rec ->
        EditAttendanceDialog(
            record = rec,
            onDismiss = { editingRecord = null },
            onSave = { dKey, tText, st, nts ->
                onEditRecord?.invoke(rec, dKey, tText, st, nts) {
                    editingRecord = null
                }
            }
        )
    }

    if (showBulkDialog && onBulkRecordAttendance != null) {
        BulkManualAttendanceDialog(
            students = students,
            isAdmin = isAdmin,
            assignedClass = assignedClass,
            defaultClass = if (classFilter != "Semua") classFilter else if (assignedClassList.size == 1) assignedClassList.first() else "ALL",
            records = records,
            onDismiss = { showBulkDialog = false },
            onSubmit = { targets, statusMap, dKey, tText, nts, onlyUnchecked ->
                onBulkRecordAttendance(targets, statusMap, dKey, tText, nts, onlyUnchecked) {
                    showBulkDialog = false
                }
            }
        )
    }

    confirmDelete?.let { rec ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Hapus Riwayat?") },
            text = { Text("Catatan absensi ${rec.studentName} pada ${rec.dateKey} (${rec.timeText}) akan dihapus.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRecord(rec)
                        confirmDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.btn_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }

    if (confirmDeleteAll && onDeleteAllRecords != null) {
        val scopeLabel = buildList {
            add("Tanggal: $dateFilter")
            if (classFilter != "Semua") add("Kelas: $classFilter")
            statusFilter?.let { add("Status: ${it.label}") }
        }.joinToString(" • ")
        DeleteAllAttendanceDialog(
            count = deletableFiltered.size,
            scopeLabel = scopeLabel,
            onDismiss = { confirmDeleteAll = false },
            onConfirm = {
                onDeleteAllRecords(deletableFiltered)
                confirmDeleteAll = false
            }
        )
    }
}
