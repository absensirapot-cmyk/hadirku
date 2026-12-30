package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Officer
import com.example.data.OfficerSeedRow
import com.example.data.OfficerTitle
import com.example.data.Student
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.CsvAndReportUtils
import com.example.util.QrAndGeoUtils

@Composable
fun AdminOfficersSection(
    schoolName: String,
    schoolCode: String,
    isOwner: Boolean,
    students: List<Student>,
    officers: List<Officer>,
    availableClasses: List<String>,
    isBusy: Boolean,
    onEnsureSchoolCode: () -> Unit,
    onRegenerateSchoolCode: () -> Unit,
    onAddOfficer: (
        name: String,
        email: String,
        title: OfficerTitle,
        assignedClass: String?,
        studentId: String?,
        onDone: () -> Unit
    ) -> Unit,
    onBulkImportOfficers: (List<OfficerSeedRow>) -> Unit,
    onToggleActive: (Officer) -> Unit,
    onDeleteOfficer: (Officer) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Officer?>(null) }

    val importOfficersLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val rows = CsvAndReportUtils.parseOfficersCsv(text)
                onBulkImportOfficers(rows)
            } catch (e: Exception) {
                onNotify("Gagal membaca CSV petugas: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    val templateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val sampleClass = availableClasses.firstOrNull().orEmpty().ifBlank { "XII Asisten Farmasi" }
                val csv = buildString {
                    appendLine("Nama,Email,Jabatan,Kelas")
                    appendLine("Budi Santoso,budi.walas@gmail.com,WALAS,$sampleClass")
                    appendLine("Siti Rahma,siti.ketua@gmail.com,KETUA_KELAS,$sampleClass")
                    appendLine("Rani Putri,rani.petugas@gmail.com,PENGURUS,$sampleClass")
                    appendLine("Admin Sekolah,admin.sekolah@gmail.com,ADMIN,")
                }
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
                onNotify("Contoh template CSV petugas disimpan.")
            } catch (e: Exception) {
                onNotify("Gagal menyimpan contoh CSV: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    LaunchedEffect(isOwner, schoolCode) {
        if (isOwner && schoolCode.isBlank()) {
            onEnsureSchoolCode()
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // School Join Code card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Kode Sekolah Real-Time",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = "Bagikan kode ini ke Petugas (Ketua/Wakil/Sekretaris/Walas) dan Siswa. Siswa masuk lewat tab Siswa memakai Kode Sekolah + NIPD + NISN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = schoolCode.ifBlank { "MEMUAT..." },
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = {
                                if (schoolCode.isNotBlank()) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Kode Sekolah", schoolCode))
                                    onNotify("Kode Sekolah $schoolCode disalin.")
                                }
                            },
                            enabled = schoolCode.isNotBlank()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Salin Kode Sekolah",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        IconButton(
                            onClick = {
                                if (schoolCode.isNotBlank()) {
                                    val text = "Gabung Petugas Absensi $schoolName (HadirKu)\n" +
                                        "1. Login dengan akun Google yang sudah didaftarkan Admin.\n" +
                                        "2. Di Beranda, ketuk Gabung Sekolah.\n" +
                                        "3. Masukkan Kode Sekolah: $schoolCode"
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Bagikan Kode Sekolah"))
                                }
                            },
                            enabled = schoolCode.isNotBlank()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Bagikan Kode Sekolah",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (isOwner) {
                            IconButton(
                                onClick = onRegenerateSchoolCode,
                                enabled = !isBusy
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Buat Ulang Kode Sekolah",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { showForm = true },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .weight(1.25f)
                    .height(48.dp)
                    .testTag("admin_add_officer_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Petugas Kelas", maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = {
                    importOfficersLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain"))
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("admin_import_officers_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Impor CSV", maxLines = 1, softWrap = false)
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Format CSV: Nama, Email, Jabatan, Kelas. Email otomatis masuk tanpa Kode Sekolah.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = { templateLauncher.launch("contoh_impor_petugas.csv") },
                modifier = Modifier.testTag("admin_download_officers_template_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Contoh CSV", maxLines = 1, softWrap = false)
            }
        }

        if (officers.isEmpty()) {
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
                        imageVector = Icons.Rounded.GroupAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Belum ada petugas terdaftar", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Tunjuk Ketua Kelas, Wakil, Sekretaris, atau Wali Kelas dengan email Google mereka agar dapat mengabsen secara real-time di HP masing-masing.",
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
                items(officers, key = { it.id }) { officer ->
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = if (officer.active) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (officer.parsedTitle.isAdmin) MaterialTheme.colorScheme.primaryContainer
                                        else if (officer.parsedTitle.isWalas) MaterialTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.tertiaryContainer
                                    )
                            ) {
                                Text(
                                    text = QrAndGeoUtils.initials(officer.name),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (officer.parsedTitle.isAdmin) MaterialTheme.colorScheme.onPrimaryContainer
                                    else if (officer.parsedTitle.isWalas) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = officer.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(officer.parsedTitle.label)
                                        if (!officer.assignedClass.isNullOrBlank()) append(" • ${QrAndGeoUtils.formatClassList(officer.assignedClass)}")
                                        if (!officer.active) append(" (Nonaktif)")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (officer.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = officer.email,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = officer.active,
                                onCheckedChange = { onToggleActive(officer) },
                                enabled = !isBusy
                            )
                            IconButton(onClick = { deleteTarget = officer }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus petugas",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        OfficerFormDialog(
            students = students,
            availableClasses = availableClasses,
            onDismiss = { showForm = false },
            onSave = { name, email, title, assignedClass, studentId ->
                onAddOfficer(name, email, title, assignedClass, studentId) { showForm = false }
            }
        )
    }

    deleteTarget?.let { officer ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus Petugas?") },
            text = { Text("Akses \"${officer.name}\" (${officer.email}) akan langsung dicabut.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteOfficer(officer); deleteTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.btn_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.btn_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfficerFormDialog(
    students: List<Student>,
    availableClasses: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, OfficerTitle, String?, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var title by remember { mutableStateOf(OfficerTitle.KETUA_KELAS) }
    var assignedClass by remember { mutableStateOf(availableClasses.firstOrNull().orEmpty()) }
    var selectedClasses by remember {
        mutableStateOf(availableClasses.firstOrNull()?.let { listOf(it) } ?: emptyList())
    }
    var customClassInput by remember { mutableStateOf("") }
    val allClassOptions = remember(availableClasses, selectedClasses) {
        (availableClasses + selectedClasses)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()
    }
    var studentId by remember { mutableStateOf<String?>(null) }
    var showStudentPicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Petugas Kelas / Akses") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (students.isNotEmpty() && title.isStudentOfficer) {
                    OutlinedButton(
                        onClick = { showStudentPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (studentId != null) "Ganti Siswa Terpilih" else "Pilih dari Daftar Siswa")
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Nama Petugas") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("officer_name_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorMsg = null },
                    label = { Text("Email Google Petugas") },
                    placeholder = { Text("nama@gmail.com") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("officer_email_input")
                )
                Text("Jabatan Petugas", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OfficerTitle.entries.filter { !it.isStudent }) { t ->
                        FilterChip(
                            selected = title == t,
                            onClick = { title = t; errorMsg = null },
                            label = { Text(t.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                if (title.requiresClass) {
                    if (title == OfficerTitle.WALAS) {
                        Text("Kelas Binaan (bisa pilih lebih dari 1 kelas)", style = MaterialTheme.typography.labelLarge)
                        if (allClassOptions.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                allClassOptions.forEach { cls ->
                                    val isSelected = selectedClasses.any { it.equals(cls, ignoreCase = true) }
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedClasses = if (isSelected) {
                                                selectedClasses.filterNot { it.equals(cls, ignoreCase = true) }
                                            } else {
                                                selectedClasses + cls
                                            }
                                            errorMsg = null
                                        },
                                        label = { Text(cls, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = customClassInput,
                                onValueChange = { customClassInput = it },
                                label = { Text("Tambah kelas lain") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    val extras = QrAndGeoUtils.parseClassList(customClassInput)
                                    if (extras.isNotEmpty()) {
                                        selectedClasses = QrAndGeoUtils.parseClassList(
                                            (selectedClasses + extras).joinToString(",")
                                        )
                                        customClassInput = ""
                                        errorMsg = null
                                    }
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Tambah")
                            }
                        }
                        Text(
                            text = if (selectedClasses.isNotEmpty()) {
                                "Terpilih (${selectedClasses.size}): ${selectedClasses.joinToString(", ")}"
                            } else {
                                "Belum ada kelas dipilih."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selectedClasses.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text("Kelas Tugas", style = MaterialTheme.typography.labelLarge)
                        if (availableClasses.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(availableClasses) { cls ->
                                    FilterChip(
                                        selected = assignedClass == cls,
                                        onClick = { assignedClass = cls; errorMsg = null },
                                        label = { Text(cls, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = assignedClass,
                                onValueChange = { assignedClass = it; errorMsg = null },
                                label = { Text("Nama Kelas") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Akses penuh semua kelas & pengaturan sekolah.",
                                style = MaterialTheme.typography.bodySmall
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
                    val cleanEmail = email.trim().lowercase()
                    val cleanClass = if (!title.requiresClass) {
                        null
                    } else if (title == OfficerTitle.WALAS) {
                        QrAndGeoUtils.normalizeClassList(
                            (selectedClasses + QrAndGeoUtils.parseClassList(customClassInput)).joinToString(",")
                        ).ifBlank { null }
                    } else {
                        assignedClass.trim().ifBlank { null }
                    }
                    when {
                        cleanName.length < 2 -> errorMsg = "Nama petugas minimal 2 karakter."
                        !cleanEmail.contains("@") -> errorMsg = "Masukkan email Google yang valid."
                        title.requiresClass && cleanClass == null -> errorMsg = "Pilih minimal 1 kelas tugas."
                        else -> onSave(cleanName, cleanEmail, title, cleanClass, studentId)
                    }
                },
                modifier = Modifier.testTag("save_officer_button")
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
        }
    )

    if (showStudentPicker) {
        var pickerQuery by remember { mutableStateOf("") }
        val filteredStudents = remember(students, pickerQuery) {
            val q = pickerQuery.trim().lowercase()
            if (q.isEmpty()) students
            else students.filter { s ->
                s.name.lowercase().contains(q) ||
                    s.nis.lowercase().contains(q) ||
                    (s.nisn?.lowercase()?.contains(q) == true) ||
                    s.className.lowercase().contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showStudentPicker = false },
            title = { Text("Pilih Siswa Pengurus") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = { Text("Cari nama, NIPD, atau kelas…") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredStudents.isEmpty()) {
                        Text(
                            text = "Siswa tidak ditemukan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.height(300.dp)
                        ) {
                            items(filteredStudents, key = { it.id }) { s ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            name = s.name
                                            assignedClass = s.className
                                            studentId = s.id
                                            showStudentPicker = false
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${s.className} • NIPD ${s.nis}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStudentPicker = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
fun JoinSchoolDialog(
    userEmail: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onJoin: (code: String) -> Unit,
    onJoinAsStudent: (code: String, nipd: String, nisn: String) -> Unit,
    onCheckAutoJoin: () -> Unit = {}
) {
    var isStudentMode by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var nipd by remember { mutableStateOf("") }
    var nisn by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Gabung Sekolah") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedButton(
                    onClick = onCheckAutoJoin,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("check_auto_join_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cek Undangan Email Otomatis", maxLines = 1, softWrap = false)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = !isStudentMode,
                        onClick = { isStudentMode = false; errorMsg = null },
                        label = { Text("Petugas", maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("join_mode_officer_chip")
                    )
                    FilterChip(
                        selected = isStudentMode,
                        onClick = { isStudentMode = true; errorMsg = null },
                        label = { Text("Siswa", maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("join_mode_student_chip")
                    )
                }

                Text(
                    text = if (isStudentMode) {
                        "Masukkan Kode Sekolah, NIPD, dan NISN kamu untuk menautkan akun Google ($userEmail) ke profil siswa."
                    } else {
                        "Masukkan 6 karakter Kode Sekolah dari Admin. Akun Google Anda ($userEmail) harus sudah didaftarkan sebagai petugas."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12)
                        errorMsg = null
                    },
                    label = { Text("Kode Sekolah") },
                    placeholder = { Text("Mis. HK7M2P") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_school_code_input")
                )

                if (isStudentMode) {
                    OutlinedTextField(
                        value = nipd,
                        onValueChange = { nipd = it.trim(); errorMsg = null },
                        label = { Text("NIPD") },
                        placeholder = { Text("Mis. 24.25.10.001") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_student_nipd_input")
                    )
                    OutlinedTextField(
                        value = nisn,
                        onValueChange = { nisn = it.trim(); errorMsg = null },
                        label = { Text("NISN") },
                        placeholder = { Text("Mis. 0094701443") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_student_nisn_input")
                    )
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
                    val cleanCode = code.trim().uppercase()
                    if (isStudentMode) {
                        val cleanNipd = nipd.trim()
                        val cleanNisn = nisn.trim()
                        when {
                            cleanCode.length < 4 -> errorMsg = "Kode sekolah minimal 4 karakter."
                            cleanNipd.length < 3 -> errorMsg = "NIPD wajib diisi."
                            cleanNisn.length < 4 -> errorMsg = "NISN wajib diisi."
                            else -> onJoinAsStudent(cleanCode, cleanNipd, cleanNisn)
                        }
                    } else {
                        if (cleanCode.length < 4) {
                            errorMsg = "Kode sekolah minimal 4 karakter."
                        } else {
                            onJoin(cleanCode)
                        }
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("confirm_join_school_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Gabung")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(stringResource(R.string.btn_cancel))
            }
        }
    )
}
