package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.ExamSchedule
import com.example.data.Officer
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.Subject
import com.example.data.Teacher
import com.example.util.BackupUtils
import com.example.util.SchoolBackupData

@Composable
fun AdminBackupCard(
    ownerId: String,
    settings: SchoolSettings,
    students: List<Student>,
    teachers: List<Teacher>,
    subjects: List<Subject>,
    examSchedules: List<ExamSchedule>,
    officers: List<Officer>,
    attendance: List<AttendanceRecord>,
    isBusy: Boolean,
    onRestoreBackup: (SchoolBackupData, Boolean, Boolean, () -> Unit) -> Unit,
    onRefreshData: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var lastBackupLabel by remember(ownerId) {
        mutableStateOf(BackupUtils.loadLastBackupLabel(context, ownerId))
    }
    var pendingBackup by remember { mutableStateOf<SchoolBackupData?>(null) }
    var includeSettings by remember { mutableStateOf(true) }
    var includeAttendance by remember { mutableStateOf(true) }

    val backupSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val json = BackupUtils.buildBackupJson(
                settings = settings,
                students = students,
                teachers = teachers,
                subjects = subjects,
                examSchedules = examSchedules,
                officers = officers,
                attendance = attendance
            )
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Tidak dapat membuka lokasi file tujuan.")
            BackupUtils.saveLastBackupTimestamp(context, ownerId)
            lastBackupLabel = BackupUtils.loadLastBackupLabel(context, ownerId)
            val total = students.size + teachers.size + subjects.size + examSchedules.size + officers.size + attendance.size
            onNotify("Backup berhasil disimpan ($total data + pengaturan).")
        }.onFailure { err ->
            onNotify("Gagal menyimpan backup: ${err.message ?: "kesalahan tidak diketahui"}")
        }
    }

    val backupPickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Tidak dapat membaca file backup.")
            BackupUtils.parseBackupJson(raw).getOrThrow()
        }.onSuccess { parsed ->
            includeSettings = parsed.settings != null
            includeAttendance = parsed.attendance.isNotEmpty()
            pendingBackup = parsed
        }.onFailure { err ->
            onNotify(err.message ?: "File backup tidak valid.")
        }
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Backup & Update Data",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Cadangkan seluruh data ke file JSON atau perbarui/pulihkan dari file backup (kompatibel Android & Web).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Data saat ini: ${students.size} siswa • ${teachers.size} guru • ${subjects.size} mapel • ${examSchedules.size} ujian • ${officers.size} petugas • ${attendance.size} absensi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Backup terakhir: ${lastBackupLabel ?: "Belum pernah"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { backupSaveLauncher.launch(BackupUtils.buildFileName(settings.schoolName)) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_backup_button")
                ) {
                    Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Backup", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { backupPickLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_update_backup_button")
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Update", maxLines = 1)
                }
            }

            OutlinedButton(
                onClick = onRefreshData,
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_sync_update_button")
            ) {
                Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Update / Segarkan Data dari Server")
            }
        }
    }

    pendingBackup?.let { data ->
        AlertDialog(
            onDismissRequest = { if (!isBusy) pendingBackup = null },
            title = { Text("Konfirmasi Update dari Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sekolah: ${data.schoolName.ifBlank { "-" }}" +
                            (if (data.exportedAt.isNotBlank()) "\nTanggal backup: ${data.exportedAt.take(16).replace("T", " ")}" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = buildString {
                                append("• ${data.students.size} siswa\n")
                                append("• ${data.teachers.size} guru\n")
                                append("• ${data.subjects.size} mata pelajaran\n")
                                append("• ${data.examSchedules.size} jadwal ujian\n")
                                append("• ${data.officers.size} petugas\n")
                                append("• ${data.attendance.size} riwayat absensi\n")
                                append("• Pengaturan sekolah: ${if (data.settings != null) "Tersedia" else "Tidak ada"}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    if (data.settings != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = includeSettings,
                                onCheckedChange = { includeSettings = it }
                            )
                            Text("Perbarui pengaturan sekolah (logo, kop, libur, dll.)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (data.attendance.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = includeAttendance,
                                onCheckedChange = { includeAttendance = it }
                            )
                            Text("Perbarui riwayat absensi (${data.attendance.size})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(
                        text = "Mode aman: data yang sudah ada akan diperbarui & data baru ditambahkan tanpa menghapus data lain.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = data
                        val incSet = includeSettings && target.settings != null
                        val incAtt = includeAttendance && target.attendance.isNotEmpty()
                        onRestoreBackup(target, incSet, incAtt) {
                            pendingBackup = null
                        }
                    },
                    enabled = !isBusy
                ) {
                    Text("Update Sekarang")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingBackup = null },
                    enabled = !isBusy
                ) {
                    Text("Batal")
                }
            }
        )
    }
}
