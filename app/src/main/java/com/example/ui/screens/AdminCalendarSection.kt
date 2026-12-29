package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.SchoolSettings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.CalendarDayCategory
import com.example.util.QrAndGeoUtils
import com.example.util.SchoolCalendarEntry
import com.example.util.SchoolCalendarUtils
import com.example.util.showDateKeyPicker
import java.util.UUID

@Composable
fun AdminCalendarSection(
    settings: SchoolSettings,
    isBusy: Boolean,
    onSaveSettings: (SchoolSettings) -> Unit,
    onNotify: (String) -> Unit
) {
    var weekendDays by remember(settings.weekendDaysOff) {
        mutableStateOf(SchoolCalendarUtils.parseWeekendDaysOff(settings.weekendDaysOff))
    }
    var entries by remember(settings.holidaysText) {
        mutableStateOf(SchoolCalendarUtils.parseCalendarEntries(settings.holidaysText))
    }
    var filterCat by remember { mutableStateOf<CalendarDayCategory?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var formInitialCategory by remember { mutableStateOf(CalendarDayCategory.LIBUR_SEMESTER) }
    var editingEntry by remember { mutableStateOf<SchoolCalendarEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<SchoolCalendarEntry?>(null) }

    val previewSettings = remember(settings, weekendDays, entries) {
        settings.copy(
            weekendDaysOff = SchoolCalendarUtils.serializeWeekendDaysOff(weekendDays),
            holidaysText = SchoolCalendarUtils.serializeCalendarEntries(entries)
        )
    }
    val todayKey = remember { QrAndGeoUtils.todayDateKey() }
    val todayStatus = remember(todayKey, previewSettings) {
        SchoolCalendarUtils.evaluateDayStatus(todayKey, previewSettings)
    }
    val monthCounts = remember(todayKey, previewSettings) {
        SchoolCalendarUtils.countEffectiveAndHolidayDays(
            startDateKey = "${todayKey.take(7)}-01",
            endDateKey = todayKey,
            settings = previewSettings
        )
    }
    val filteredEntries = remember(entries, filterCat) {
        if (filterCat == null) entries else entries.filter { it.category == filterCat }
    }
    val hasChanges = remember(settings.weekendDaysOff, settings.holidaysText, previewSettings) {
        previewSettings.weekendDaysOff != settings.weekendDaysOff ||
            previewSettings.holidaysText != settings.holidaysText
    }

    fun persist(nextWeekend: Set<Int> = weekendDays, nextEntries: List<SchoolCalendarEntry> = entries) {
        val nextSettings = settings.copy(
            weekendDaysOff = SchoolCalendarUtils.serializeWeekendDaysOff(nextWeekend),
            holidaysText = SchoolCalendarUtils.serializeCalendarEntries(nextEntries)
        )
        onSaveSettings(nextSettings)
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Today Status Summary
        item {
            val cs = MaterialTheme.colorScheme
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = if (todayStatus.isHoliday) cs.secondaryContainer else cs.tertiaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = if (todayStatus.isHoliday) Icons.Rounded.BeachAccess else Icons.Rounded.EventAvailable,
                        contentDescription = null,
                        tint = if (todayStatus.isHoliday) cs.onSecondaryContainer else cs.onTertiaryContainer,
                        modifier = Modifier.size(30.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Status Hari Ini ($todayKey)",
                            style = MaterialTheme.typography.labelSmall,
                            color = (if (todayStatus.isHoliday) cs.onSecondaryContainer else cs.onTertiaryContainer).copy(alpha = 0.85f)
                        )
                        Text(
                            text = todayStatus.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (todayStatus.isHoliday) cs.onSecondaryContainer else cs.onTertiaryContainer
                        )
                        Text(
                            text = "${todayStatus.subtitle} • Bulan ini s/d hari ini: ${monthCounts.first} hari efektif, ${monthCounts.second} hari libur",
                            style = MaterialTheme.typography.bodySmall,
                            color = (if (todayStatus.isHoliday) cs.onSecondaryContainer else cs.onTertiaryContainer).copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // Weekly Routine Weekend Off Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Hari Libur Rutin Mingguan",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Default Sabtu & Minggu libur. Ketuk hari untuk mengaktifkan/menonaktifkan status libur rutin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SchoolCalendarUtils.WEEKDAY_ITEMS) { (iso, shortLabel) ->
                            val isOff = weekendDays.contains(iso)
                            FilterChip(
                                selected = isOff,
                                onClick = {
                                    weekendDays = if (isOff) weekendDays - iso else weekendDays + iso
                                },
                                label = {
                                    Text(
                                        text = if (isOff) "$shortLabel • Libur" else shortLabel,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("calendar_weekend_chip_$iso")
                            )
                        }
                    }
                    Text(
                        text = "Libur rutin: ${SchoolCalendarUtils.formatWeekendSummary(SchoolCalendarUtils.serializeWeekendDaysOff(weekendDays))}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            OutlinedButton(
                                onClick = { weekendDays = setOf(6, 7) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) { Text("Sabtu & Minggu Libur", maxLines = 1) }
                        }
                        item {
                            OutlinedButton(
                                onClick = { weekendDays = setOf(7) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) { Text("Minggu Saja", maxLines = 1) }
                        }
                        item {
                            OutlinedButton(
                                onClick = { weekendDays = emptySet() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) { Text("Semua Aktif", maxLines = 1) }
                        }
                    }
                }
            }
        }

        // Save button when weekly days changed
        if (hasChanges) {
            item {
                Button(
                    onClick = { persist(weekendDays, entries) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("calendar_save_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Simpan Pengaturan Hari Libur")
                    }
                }
            }
        }

        // Action row to add holidays / effective days
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        editingEntry = null
                        formInitialCategory = CalendarDayCategory.LIBUR_SEMESTER
                        showForm = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("calendar_add_entry_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tambah Hari Libur / Hari Efektif")
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CalendarDayCategory.entries) { cat ->
                        OutlinedButton(
                            onClick = {
                                editingEntry = null
                                formInitialCategory = cat
                                showForm = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("+ ${cat.shortLabel}", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Filter row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = filterCat == null,
                        onClick = { filterCat = null },
                        label = { Text("Semua (${entries.size})", maxLines = 1, softWrap = false) }
                    )
                }
                items(CalendarDayCategory.entries) { cat ->
                    val count = entries.count { it.category == cat }
                    FilterChip(
                        selected = filterCat == cat,
                        onClick = { filterCat = cat },
                        label = { Text("${cat.shortLabel} ($count)", maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        if (filteredEntries.isEmpty()) {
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
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Belum ada jadwal libur / hari efektif khusus",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tambahkan libur semester, hari besar nasional, libur sekolah, atau hari efektif khusus (mis. masuk di hari Sabtu).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredEntries, key = { it.id }) { entry ->
                val cs = MaterialTheme.colorScheme
                val badgeBg = when (entry.category) {
                    CalendarDayCategory.HARI_EFEKTIF -> cs.tertiaryContainer
                    CalendarDayCategory.LIBUR_SEMESTER -> cs.secondaryContainer
                    CalendarDayCategory.LIBUR_BESAR -> cs.errorContainer
                    CalendarDayCategory.LIBUR_KHUSUS -> cs.primaryContainer
                }
                val badgeFg = when (entry.category) {
                    CalendarDayCategory.HARI_EFEKTIF -> cs.onTertiaryContainer
                    CalendarDayCategory.LIBUR_SEMESTER -> cs.onSecondaryContainer
                    CalendarDayCategory.LIBUR_BESAR -> cs.onErrorContainer
                    CalendarDayCategory.LIBUR_KHUSUS -> cs.onPrimaryContainer
                }
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = cs.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                                Text(
                                    text = entry.category.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeFg,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = SchoolCalendarUtils.formatEntryDateRange(entry),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                editingEntry = entry
                                formInitialCategory = entry.category
                                showForm = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Ubah jadwal",
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(onClick = { deleteTarget = entry }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus jadwal",
                                tint = cs.error,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        CalendarEntryFormDialog(
            initial = editingEntry,
            defaultCategory = formInitialCategory,
            onDismiss = { showForm = false },
            onSave = { saved ->
                val nextList = if (editingEntry != null) {
                    entries.map { if (it.id == editingEntry!!.id) saved else it }
                } else {
                    entries + saved
                }.sortedWith(compareBy({ it.startDate }, { it.endDate }))
                entries = nextList
                showForm = false
                persist(weekendDays, nextList)
                onNotify("Jadwal \"${saved.label}\" disimpan.")
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus Jadwal Kalender?") },
            text = { Text("Hapus \"${target.label}\" (${SchoolCalendarUtils.formatEntryDateRange(target)})?") },
            confirmButton = {
                Button(
                    onClick = {
                        val nextList = entries.filterNot { it.id == target.id }
                        entries = nextList
                        deleteTarget = null
                        persist(weekendDays, nextList)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.btn_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun CalendarEntryFormDialog(
    initial: SchoolCalendarEntry?,
    defaultCategory: CalendarDayCategory,
    onDismiss: () -> Unit,
    onSave: (SchoolCalendarEntry) -> Unit
) {
    val context = LocalContext.current
    val today = remember { QrAndGeoUtils.todayDateKey() }
    var category by remember(initial, defaultCategory) { mutableStateOf(initial?.category ?: defaultCategory) }
    var label by remember(initial) { mutableStateOf(initial?.label.orEmpty()) }
    var startDate by remember(initial) { mutableStateOf(initial?.startDate ?: today) }
    var endDate by remember(initial) { mutableStateOf(initial?.endDate ?: today) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Tambah Kalender Sekolah" else "Ubah Kalender Sekolah")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Jenis Hari", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CalendarDayCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(500); errorText = null },
                    label = { Text("Keterangan") },
                    placeholder = {
                        Text(
                            when (category) {
                                CalendarDayCategory.LIBUR_SEMESTER -> "Mis. Libur Semester Ganjil, masuk kembali tanggal..."
                                CalendarDayCategory.LIBUR_BESAR -> "Mis. Hari Raya / Tahun Baru beserta info penting lainnya"
                                CalendarDayCategory.LIBUR_KHUSUS -> "Mis. Rapat Guru / Libur Khusus beserta keterangan lengkap"
                                CalendarDayCategory.HARI_EFEKTIF -> "Mis. Masuk Khusus / Classmeeting beserta jadwal"
                            }
                        )
                    },
                    supportingText = { Text("${label.length}/500 karakter") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_label_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            showDateKeyPicker(context, startDate) { picked ->
                                startDate = picked
                                if (endDate < picked) endDate = picked
                                errorText = null
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Mulai", style = MaterialTheme.typography.labelSmall)
                            Text(startDate, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            showDateKeyPicker(context, endDate) { picked ->
                                endDate = picked
                                errorText = null
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Selesai", style = MaterialTheme.typography.labelSmall)
                            Text(endDate, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text(
                    text = if (category == CalendarDayCategory.HARI_EFEKTIF) {
                        "Override Hari Efektif menandai tanggal ini sebagai hari masuk sekolah meskipun jatuh di hari libur rutin (Sabtu/Minggu)."
                    } else {
                        "Untuk libur 1 hari, biarkan tanggal Mulai dan Selesai sama."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanLabel = label.trim()
                    when {
                        cleanLabel.length < 2 -> errorText = "Keterangan minimal 2 karakter."
                        !SchoolCalendarUtils.isValidDateKey(startDate) || !SchoolCalendarUtils.isValidDateKey(endDate) ->
                            errorText = "Format tanggal tidak valid."
                        endDate < startDate -> errorText = "Tanggal selesai tidak boleh sebelum tanggal mulai."
                        else -> onSave(
                            SchoolCalendarEntry(
                                id = initial?.id ?: UUID.randomUUID().toString(),
                                startDate = startDate,
                                endDate = endDate,
                                category = category,
                                label = cleanLabel
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("calendar_form_save_button")
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel))
            }
        }
    )
}
