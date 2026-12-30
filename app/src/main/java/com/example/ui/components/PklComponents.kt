package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DeviceLocationState
import com.example.data.PklShift
import com.example.data.SchoolSettings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.PklScheduleUtils
import com.example.util.QrAndGeoUtils

@Composable
fun StudentPklCard(
    settings: SchoolSettings,
    className: String,
    onOpenPklCheckIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayKey = remember { QrAndGeoUtils.todayDateKey() }
    val activeShifts = remember(settings, className, todayKey) {
        PklScheduleUtils.getAvailableShiftsForClass(settings, className, todayKey)
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkHistory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Jadwal PKL Aktif",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    if (settings.pklStartDate.isNotBlank() || settings.pklEndDate.isNotBlank()) {
                        val rangeText = listOfNotNull(
                            settings.pklStartDate.takeIf { it.isNotBlank() },
                            settings.pklEndDate.takeIf { it.isNotBlank() }
                        ).joinToString(" s.d. ")
                        Text(
                            text = "Periode: $rangeText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            if (activeShifts.isEmpty()) {
                Text(
                    text = "Tidak ada shift PKL aktif untuk hari ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            } else {
                activeShifts.forEach { shift ->
                    val statusLabel = PklScheduleUtils.getShiftStatusLabel(shift)
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = shift.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${shift.startTime}–${shift.endTime} • Batas ${shift.lateAfterTime}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (settings.pklAllowStudentSelfCheckIn && activeShifts.isNotEmpty()) {
                Button(
                    onClick = onOpenPklCheckIn,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("student_open_pkl_checkin_button")
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Absen PKL (Pilih Shift)")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentPklCheckInDialog(
    settings: SchoolSettings,
    className: String,
    locationState: DeviceLocationState,
    isBusy: Boolean,
    onRequestLocation: () -> Unit,
    onSubmit: (PklShift, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val shifts = remember(settings, className) {
        PklScheduleUtils.getAvailableShiftsForClass(settings, className, QrAndGeoUtils.todayDateKey())
    }
    var selectedShift by remember(shifts) { mutableStateOf(shifts.firstOrNull()) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Absensi Mandiri PKL") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (shifts.isEmpty()) {
                    Text(
                        text = "Tidak ada shift PKL aktif untuk kelas $className hari ini.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text("Pilih Shift PKL", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        shifts.forEach { shift ->
                            FilterChip(
                                selected = selectedShift?.id == shift.id,
                                onClick = { selectedShift = shift },
                                label = { Text("${shift.name} (${shift.startTime})", maxLines = 1) }
                            )
                        }
                    }

                    selectedShift?.let { shift ->
                        val status = PklScheduleUtils.computePklStatus(shift)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = shift.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${shift.startTime}–${shift.endTime} • Batas ${shift.lateAfterTime}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(status = status)
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (locationState.latitude != null) Icons.Rounded.CheckCircle else Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = when {
                                    locationState.locating -> "Mengambil lokasi GPS..."
                                    locationState.latitude != null -> "GPS siap (${"%.4f".format(locationState.latitude)}, ${"%.4f".format(locationState.longitude)})"
                                    else -> locationState.errorMessage ?: "Lokasi GPS belum tersedia (opsional)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onRequestLocation) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Perbarui lokasi GPS")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(140) },
                        label = { Text("Tempat PKL / Catatan (opsional)") },
                        placeholder = { Text("Mis. Apotek Sehat / Klinik Harapan") },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val shift = selectedShift ?: return@Button
                    onSubmit(shift, notes.trim().ifBlank { null })
                },
                enabled = selectedShift != null && !isBusy,
                modifier = Modifier.testTag("student_submit_pkl_checkin_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Simpan Absen PKL")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun OfficerPklShiftSelectorRow(
    shifts: List<PklShift>,
    selectedShift: PklShift?,
    onSelectShift: (PklShift?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (shifts.isEmpty()) return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkHistory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Mode / Shift PKL",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedShift == null,
                        onClick = { onSelectShift(null) },
                        label = { Text("Reguler", maxLines = 1) }
                    )
                }
                items(shifts, key = { it.id }) { shift ->
                    FilterChip(
                        selected = selectedShift?.id == shift.id,
                        onClick = { onSelectShift(shift) },
                        label = { Text("${shift.name} (${shift.startTime}–${shift.endTime})", maxLines = 1) }
                    )
                }
            }
        }
    }
}
