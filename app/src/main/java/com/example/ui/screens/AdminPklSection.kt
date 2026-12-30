package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PklShift
import com.example.data.SchoolSettings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.PklScheduleUtils
import com.example.util.QrAndGeoUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPklSection(
    settings: SchoolSettings,
    availableClasses: List<String>,
    isBusy: Boolean,
    onSaveSettings: (SchoolSettings) -> Unit,
    onNotify: (String) -> Unit
) {
    var pklEnabled by remember(settings.pklEnabled) { mutableStateOf(settings.pklEnabled) }
    var pklStartDate by remember(settings.pklStartDate) { mutableStateOf(settings.pklStartDate) }
    var pklEndDate by remember(settings.pklEndDate) { mutableStateOf(settings.pklEndDate) }
    var targetClasses by remember(settings.pklTargetClasses) {
        mutableStateOf(QrAndGeoUtils.parseClassList(settings.pklTargetClasses).toSet())
    }
    var allowSelfCheckIn by remember(settings.pklAllowStudentSelfCheckIn) {
        mutableStateOf(settings.pklAllowStudentSelfCheckIn)
    }
    var shifts by remember(settings.pklShiftsJson) {
        mutableStateOf(PklScheduleUtils.parsePklShifts(settings.pklShiftsJson))
    }

    var showShiftDialog by remember { mutableStateOf(false) }
    var editingShiftIndex by remember { mutableStateOf<Int?>(null) }
    var deleteShiftIndex by remember { mutableStateOf<Int?>(null) }

    val serializedClasses = remember(targetClasses) {
        QrAndGeoUtils.normalizeClassList(targetClasses.sorted().joinToString(","))
    }
    val serializedShifts = remember(shifts) {
        PklScheduleUtils.serializePklShifts(shifts)
    }

    val isDirty = pklEnabled != settings.pklEnabled ||
        pklStartDate.trim() != settings.pklStartDate.trim() ||
        pklEndDate.trim() != settings.pklEndDate.trim() ||
        serializedClasses != QrAndGeoUtils.normalizeClassList(settings.pklTargetClasses) ||
        allowSelfCheckIn != settings.pklAllowStudentSelfCheckIn ||
        serializedShifts != PklScheduleUtils.serializePklShifts(PklScheduleUtils.parsePklShifts(settings.pklShiftsJson))

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = if (pklEnabled) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkHistory,
                    contentDescription = null,
                    tint = if (pklEnabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aktifkan Absensi & Shift PKL",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (pklEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(
                        text = if (pklEnabled) {
                            "Aturan waktu dan shift PKL sedang aktif dan tersinkron ke semua akun."
                        } else {
                            "Atur terlebih dahulu shift dan kelas PKL, lalu aktifkan saat PKL dimulai."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (pklEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Switch(
                    checked = pklEnabled,
                    onCheckedChange = { pklEnabled = it },
                    modifier = Modifier.testTag("admin_pkl_enabled_switch")
                )
            }
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Text("Periode & Kelas Sasaran PKL", style = MaterialTheme.typography.titleSmall)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = pklStartDate,
                        onValueChange = { pklStartDate = it.trim().take(10) },
                        label = { Text("Tanggal Mulai") },
                        placeholder = { Text("2027-01-10") },
                        supportingText = { Text("Opsional (YYYY-MM-DD)") },
                        singleLine = true,
                        isError = !PklScheduleUtils.isValidDateOrEmpty(pklStartDate),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_pkl_start_date_input")
                    )
                    OutlinedTextField(
                        value = pklEndDate,
                        onValueChange = { pklEndDate = it.trim().take(10) },
                        label = { Text("Tanggal Selesai") },
                        placeholder = { Text("2027-04-30") },
                        supportingText = { Text("Opsional (YYYY-MM-DD)") },
                        singleLine = true,
                        isError = !PklScheduleUtils.isValidDateOrEmpty(pklEndDate),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_pkl_end_date_input")
                    )
                }

                Text(
                    text = if (targetClasses.isEmpty()) {
                        "Kelas PKL: Semua Kelas (pilih chip di bawah untuk membatasi)"
                    } else {
                        "Kelas PKL: ${targetClasses.sorted().joinToString(", ")}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (availableClasses.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = targetClasses.isEmpty(),
                            onClick = { targetClasses = emptySet() },
                            label = { Text("Semua Kelas", maxLines = 1) }
                        )
                        availableClasses.forEach { cls ->
                            val selected = targetClasses.any { it.equals(cls, ignoreCase = true) }
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    targetClasses = if (selected) {
                                        targetClasses.filterNot { it.equals(cls, ignoreCase = true) }.toSet()
                                    } else {
                                        targetClasses + cls
                                    }
                                },
                                label = { Text(cls, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Izinkan Siswa Absen Mandiri PKL",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Jika aktif, siswa kelas PKL dapat memilih shift aktif dan mencatat absensi mandiri dari portal siswa (lengkap dengan lokasi GPS & catatan tempat PKL).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = allowSelfCheckIn,
                    onCheckedChange = { allowSelfCheckIn = it },
                    modifier = Modifier.testTag("admin_pkl_self_checkin_switch")
                )
            }
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daftar Shift & Waktu PKL (${shifts.size})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Mendukung shift reguler maupun shift malam lintas hari (mis. 21:00–05:00).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            editingShiftIndex = null
                            showShiftDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_pkl_add_shift_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tambah Shift", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = {
                            shifts = PklScheduleUtils.defaultPresets()
                            onNotify("Preset Shift Pagi, Siang & Malam dimuat. Jangan lupa Simpan.")
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_pkl_load_presets_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Muat Preset", maxLines = 1, softWrap = false)
                    }
                }

                if (shifts.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Belum ada shift PKL",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Tekan \"Muat Preset\" untuk contoh Shift Pagi / Siang / Malam, atau tambahkan shift sesuai jadwal instansi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    shifts.forEachIndexed { index, shift ->
                        val isOvernight = PklScheduleUtils.timeToMinutes(shift.endTime) <=
                            PklScheduleUtils.timeToMinutes(shift.startTime)
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = shift.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isOvernight) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.NightsStay,
                                                            contentDescription = "Shift malam",
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                        Spacer(Modifier.width(3.dp))
                                                        Text(
                                                            text = "Malam",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Masuk ${shift.startTime} • Terlambat > ${shift.lateAfterTime} • Pulang ${shift.endTime}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = buildString {
                                                append(PklScheduleUtils.formatShiftDays(shift.activeDays))
                                                val cls = shift.classes.trim()
                                                if (cls.isNotEmpty() && !cls.equals("ALL", ignoreCase = true)) {
                                                    append(" • $cls")
                                                } else {
                                                    append(" • Semua kelas PKL")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Switch(
                                        checked = shift.enabled,
                                        onCheckedChange = { checked ->
                                            shifts = shifts.toMutableList().apply {
                                                this[index] = shift.copy(enabled = checked)
                                            }
                                        }
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.End,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    IconButton(
                                        onClick = {
                                            editingShiftIndex = index
                                            showShiftDialog = true
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit shift ${shift.name}"
                                        )
                                    }
                                    IconButton(
                                        onClick = { deleteShiftIndex = index }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Hapus shift ${shift.name}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isDirty) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Ada perubahan pengaturan PKL yang belum disimpan.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        Button(
            onClick = {
                val startClean = pklStartDate.trim()
                val endClean = pklEndDate.trim()
                if (!PklScheduleUtils.isValidDateOrEmpty(startClean) || !PklScheduleUtils.isValidDateOrEmpty(endClean)) {
                    onNotify("Format tanggal harus YYYY-MM-DD (mis. 2027-01-10) atau dikosongkan.")
                    return@Button
                }
                if (startClean.isNotEmpty() && endClean.isNotEmpty() && startClean > endClean) {
                    onNotify("Tanggal mulai tidak boleh lebih besar dari tanggal selesai.")
                    return@Button
                }
                onSaveSettings(
                    settings.copy(
                        pklEnabled = pklEnabled,
                        pklStartDate = startClean,
                        pklEndDate = endClean,
                        pklTargetClasses = serializedClasses,
                        pklAllowStudentSelfCheckIn = allowSelfCheckIn,
                        pklShiftsJson = serializedShifts
                    )
                )
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("admin_pkl_save_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Simpan Pengaturan PKL")
            }
        }
    }

    if (showShiftDialog) {
        val editingShift = editingShiftIndex?.let { shifts.getOrNull(it) }
        PklShiftFormDialog(
            initial = editingShift,
            availableClasses = availableClasses,
            onDismiss = {
                showShiftDialog = false
                editingShiftIndex = null
            },
            onSave = { saved ->
                val idx = editingShiftIndex
                shifts = if (idx != null && idx in shifts.indices) {
                    shifts.toMutableList().apply { this[idx] = saved }
                } else {
                    shifts + saved
                }
                showShiftDialog = false
                editingShiftIndex = null
            }
        )
    }

    deleteShiftIndex?.let { idx ->
        val target = shifts.getOrNull(idx)
        if (target != null) {
            AlertDialog(
                onDismissRequest = { deleteShiftIndex = null },
                title = { Text("Hapus Shift PKL?") },
                text = { Text("Shift \"${target.name}\" akan dihapus dari daftar. Tekan Simpan Pengaturan PKL untuk menerapkan.") },
                confirmButton = {
                    Button(
                        onClick = {
                            shifts = shifts.toMutableList().apply { removeAt(idx) }
                            deleteShiftIndex = null
                        }
                    ) { Text("Hapus") }
                },
                dismissButton = {
                    TextButton(onClick = { deleteShiftIndex = null }) { Text("Batal") }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PklShiftFormDialog(
    initial: PklShift?,
    availableClasses: List<String>,
    onDismiss: () -> Unit,
    onSave: (PklShift) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var startTime by remember(initial) { mutableStateOf(initial?.startTime ?: "07:00") }
    var lateAfterTime by remember(initial) { mutableStateOf(initial?.lateAfterTime ?: "07:15") }
    var endTime by remember(initial) { mutableStateOf(initial?.endTime ?: "15:00") }
    var selectedDays by remember(initial) {
        mutableStateOf(PklScheduleUtils.parseActiveDays(initial?.activeDays ?: "1,2,3,4,5,6"))
    }
    var selectedClasses by remember(initial) {
        mutableStateOf(QrAndGeoUtils.parseClassList(initial?.classes).toSet())
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Shift PKL" else "Edit Shift PKL") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60); errorMsg = null },
                    label = { Text("Nama Shift") },
                    placeholder = { Text("Mis. Shift Pagi / RS / Apotek") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it.trim().take(5); errorMsg = null },
                        label = { Text("Mulai") },
                        placeholder = { Text("07:00") },
                        singleLine = true,
                        isError = !PklScheduleUtils.isValidTime(startTime),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lateAfterTime,
                        onValueChange = { lateAfterTime = it.trim().take(5); errorMsg = null },
                        label = { Text("Terlambat") },
                        placeholder = { Text("07:15") },
                        singleLine = true,
                        isError = !PklScheduleUtils.isValidTime(lateAfterTime),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it.trim().take(5); errorMsg = null },
                        label = { Text("Pulang") },
                        placeholder = { Text("15:00") },
                        singleLine = true,
                        isError = !PklScheduleUtils.isValidTime(endTime),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "Format jam 24 jam (HH:mm). Jika jam pulang <= jam mulai, dianggap shift malam lintas hari.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Hari Aktif", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PklScheduleUtils.allDayEntries.forEach { (dayNum, dayLabel) ->
                        val active = dayNum in selectedDays
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedDays = if (active && selectedDays.size > 1) {
                                    selectedDays - dayNum
                                } else {
                                    selectedDays + dayNum
                                }
                            },
                            label = { Text(dayLabel, maxLines = 1) }
                        )
                    }
                }
                if (availableClasses.isNotEmpty()) {
                    Text(
                        text = if (selectedClasses.isEmpty()) "Khusus Kelas (kosong = semua kelas PKL)" else "Kelas: ${selectedClasses.sorted().joinToString(", ")}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        FilterChip(
                            selected = selectedClasses.isEmpty(),
                            onClick = { selectedClasses = emptySet() },
                            label = { Text("Semua") }
                        )
                        availableClasses.forEach { cls ->
                            val isSel = selectedClasses.any { it.equals(cls, ignoreCase = true) }
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedClasses = if (isSel) {
                                        selectedClasses.filterNot { it.equals(cls, ignoreCase = true) }.toSet()
                                    } else {
                                        selectedClasses + cls
                                    }
                                },
                                label = { Text(cls, maxLines = 1) }
                            )
                        }
                    }
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isEmpty()) {
                        errorMsg = "Nama shift wajib diisi."
                        return@Button
                    }
                    if (!PklScheduleUtils.isValidTime(startTime) ||
                        !PklScheduleUtils.isValidTime(lateAfterTime) ||
                        !PklScheduleUtils.isValidTime(endTime)
                    ) {
                        errorMsg = "Format jam harus HH:mm (contoh 07:00, 14:15, 21:00)."
                        return@Button
                    }
                    onSave(
                        PklShift(
                            id = initial?.id?.ifBlank { PklScheduleUtils.sanitizeShiftId(cleanName) }
                                ?: PklScheduleUtils.sanitizeShiftId(cleanName),
                            name = cleanName,
                            startTime = startTime.trim(),
                            lateAfterTime = lateAfterTime.trim(),
                            endTime = endTime.trim(),
                            activeDays = PklScheduleUtils.serializeActiveDays(selectedDays),
                            classes = QrAndGeoUtils.normalizeClassList(selectedClasses.sorted().joinToString(",")),
                            enabled = initial?.enabled ?: true
                        )
                    )
                }
            ) { Text("Simpan Shift") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
