package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ExamSchedule
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.CsvAndReportUtils
import com.example.util.ExamCardHtmlUtils
import com.example.util.QrAndGeoUtils
import com.example.util.showDateKeyPicker

@Composable
fun ExamCardDialog(
    student: Student,
    settings: SchoolSettings,
    examSchedules: List<ExamSchedule>,
    initialTitleFilter: String = "Semua",
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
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
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = "Kartu Ujian Siswa",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    ExamCardBody(
                        student = student,
                        settings = settings,
                        examSchedules = examSchedules,
                        initialTitleFilter = initialTitleFilter,
                        onNotify = onNotify
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
fun ExamCardBody(
    student: Student,
    settings: SchoolSettings,
    examSchedules: List<ExamSchedule>,
    initialTitleFilter: String = "Semua",
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val titles = remember(examSchedules) {
        (listOf("Semua") + ExamCardHtmlUtils.EXAM_TYPE_PRESETS + examSchedules.map { it.examTitle }.filter { it.isNotBlank() }).distinct()
    }
    val rooms = remember(examSchedules, student.examRoom, settings.defaultExamRoom) {
        ExamCardHtmlUtils.buildRoomOptions(
            extraRooms = examSchedules.map { it.room } + listOfNotNull(student.examRoom, settings.defaultExamRoom),
            includeAllOption = true
        )
    }
    var selectedTitle by remember(initialTitleFilter, titles) {
        mutableStateOf(if (titles.contains(initialTitleFilter)) initialTitleFilter else "Semua")
    }
    var showFilter by remember { mutableStateOf(false) }
    var dateFrom by remember { mutableStateOf("") }
    var dateTo by remember { mutableStateOf("") }
    var roomFilter by remember { mutableStateOf("Semua") }
    var cardsPerPage by remember { mutableStateOf(1) }
    var cardWidthMm by remember { mutableStateOf(0) }
    var orientation by remember { mutableStateOf("portrait") }
    val hasExtraFilter = dateFrom.isNotBlank() || dateTo.isNotBlank() || roomFilter != "Semua"

    val stuSchedules = remember(examSchedules, student, selectedTitle, dateFrom, dateTo, roomFilter) {
        ExamCardHtmlUtils.getSchedulesForStudent(
            schedules = examSchedules,
            student = student,
            examTitleFilter = selectedTitle,
            dateFrom = dateFrom,
            dateTo = dateTo,
            roomFilter = roomFilter
        )
    }
    val room = remember(student, stuSchedules, settings.defaultExamRoom) {
        ExamCardHtmlUtils.deriveStudentExamRoom(student, stuSchedules, settings.defaultExamRoom)
    }
    val examNo = remember(student) {
        ExamCardHtmlUtils.deriveStudentExamNumber(student)
    }
    val qrValue = remember(student.qrCode, student.nis) {
        QrAndGeoUtils.effectiveQrCode(student.qrCode, student.nis)
    }
    val qrBitmap = remember(qrValue) {
        QrAndGeoUtils.generateQrBitmap(qrValue, 320)
    }
    val baseBannerTitle = when {
        selectedTitle != "Semua" -> selectedTitle
        stuSchedules.isNotEmpty() -> stuSchedules.first().examTitle
        settings.defaultExamTitle.isNotBlank() -> settings.defaultExamTitle
        else -> "UJIAN SEKOLAH"
    }
    val bannerTitle = if (settings.academicYear.isNotBlank()) "$baseBannerTitle • TP ${settings.academicYear}" else baseBannerTitle
    val safeFileName = remember(student.nis) {
        "kartu_ujian_${student.nis.replace(Regex("[^A-Za-z0-9_-]"), "_")}.html"
    }

    val saveHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) {
            try {
                val html = ExamCardHtmlUtils.exportExamCardsHtml(
                    students = listOf(student),
                    schedules = examSchedules,
                    settings = settings,
                    examTitleFilter = selectedTitle,
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    roomFilter = roomFilter,
                    academicYear = settings.academicYear,
                    defaultRoom = settings.defaultExamRoom,
                    cardsPerPage = cardsPerPage,
                    examTitleOverride = if (selectedTitle == "Semua" && settings.defaultExamTitle.isNotBlank()) settings.defaultExamTitle else "",
                    cardWidthMm = cardWidthMm,
                    paperOrientation = orientation
                )
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(html) }
                onNotify("Kartu Ujian HTML disimpan ($safeFileName). Buka file lalu pilih Cetak / Simpan PDF.")
            } catch (e: Exception) {
                onNotify("Gagal menyimpan Kartu Ujian: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        if (titles.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(titles) { title ->
                    FilterChip(
                        selected = selectedTitle == title,
                        onClick = { selectedTitle = title },
                        label = {
                            Text(
                                text = if (title == "Semua") "Semua Jadwal" else title,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = showFilter || hasExtraFilter,
                onClick = { showFilter = !showFilter },
                leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = {
                    Text(
                        text = if (hasExtraFilter) "Filter Tanggal & Ruang (Aktif)" else "Filter Tanggal & Ruang",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            )
            if (hasExtraFilter) {
                TextButton(
                    onClick = {
                        dateFrom = ""
                        dateTo = ""
                        roomFilter = "Semua"
                    }
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
            }
        }

        if (showFilter) {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { showDateKeyPicker(context, dateFrom.ifBlank { QrAndGeoUtils.todayDateKey() }) { dateFrom = it } },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (dateFrom.isBlank()) "Dari Tgl" else CsvAndReportUtils.formatShortDateId(dateFrom),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showDateKeyPicker(context, dateTo.ifBlank { QrAndGeoUtils.todayDateKey() }) { dateTo = it } },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (dateTo.isBlank()) "Sampai Tgl" else CsvAndReportUtils.formatShortDateId(dateTo),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                }
            }
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                SchoolLetterheadCard(
                    schoolName = settings.schoolName,
                    logoDataUrl = settings.logoDataUrl,
                    foundationLogoDataUrl = settings.foundationLogoDataUrl,
                    letterheadHeader = settings.letterheadHeader,
                    letterheadAddress = settings.letterheadAddress,
                    letterheadContact = settings.letterheadContact,
                    departments = settings.departments
                )

                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
                    ) {
                        Text(
                            text = "KARTU PESERTA UJIAN",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = bannerTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        ExamIdentityRow("Nama", student.name, bold = true)
                        ExamIdentityRow("No. Peserta", examNo, mono = true, bold = true)
                        ExamIdentityRow(
                            "NIPD/NISN",
                            buildString {
                                append(student.nis)
                                if (!student.nisn.isNullOrBlank()) append(" / ${student.nisn}")
                            },
                            mono = true
                        )
                        ExamIdentityRow("Kelas", student.className)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Ruang",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(68.dp)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = room,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .border(1.5.dp, MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp))
                            .padding(6.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = stringResource(R.string.cd_qr_code),
                                    modifier = Modifier.size(84.dp)
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(84.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCode2,
                                        contentDescription = stringResource(R.string.cd_qr_code),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(56.dp)
                                    )
                                }
                            }
                            Text(
                                text = qrValue,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Jadwal Ujian (${stuSchedules.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (stuSchedules.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Belum ada jadwal ujian untuk kelas ${student.className}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        stuSchedules.forEach { sc ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = buildString {
                                                append(sc.subjectName)
                                                if (!sc.subjectCode.isNullOrBlank()) append(" (${sc.subjectCode})")
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${ExamCardHtmlUtils.formatExamDateId(sc.dateKey)} • ${sc.startTime}–${sc.endTime}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!sc.proctorName.isNullOrBlank()) {
                                            Text(
                                                text = "Pengawas: ${sc.proctorName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = sc.room,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Text("Kartu per Kertas A4:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ExamCardHtmlUtils.CARD_COUNT_PRESETS) { n ->
                    FilterChip(
                        selected = cardsPerPage == n,
                        onClick = { cardsPerPage = n },
                        label = { Text("$n / Kertas", maxLines = 1, softWrap = false) }
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(0 to "Lebar Auto", 190 to "190mm", 93 to "93mm", 61 to "61mm")) { (w, lbl) ->
                    FilterChip(
                        selected = cardWidthMm == w,
                        onClick = { cardWidthMm = w },
                        label = { Text(lbl, maxLines = 1, softWrap = false) }
                    )
                }
                item {
                    FilterChip(
                        selected = orientation == "portrait",
                        onClick = { orientation = "portrait" },
                        label = { Text("Potret", maxLines = 1, softWrap = false) }
                    )
                }
                item {
                    FilterChip(
                        selected = orientation == "landscape",
                        onClick = { orientation = "landscape" },
                        label = { Text("Lanskap", maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        Button(
            onClick = { saveHtmlLauncher.launch(safeFileName) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("download_exam_card_button")
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Unduh / Cetak Kartu ($cardsPerPage/Kertas)")
        }

        OutlinedButton(
            onClick = {
                val lines = stuSchedules.joinToString("\n") {
                    "- ${it.dateKey} ${it.startTime}-${it.endTime} | ${it.subjectName} | ${it.room}"
                }
                val txt = "KARTU PESERTA UJIAN - ${settings.schoolName}\n" +
                    "Ujian: $bannerTitle\n" +
                    "Nama: ${student.name}\n" +
                    "No. Peserta: $examNo\n" +
                    "NIPD: ${student.nis}\n" +
                    "Kelas: ${student.className}\n" +
                    "Ruang: $room\n\n" +
                    "Jadwal:\n${lines.ifBlank { "(Belum ada jadwal)" }}"
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, txt)
                }
                context.startActivity(Intent.createChooser(intent, "Bagikan Kartu Ujian"))
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("share_exam_card_button")
        ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Bagikan Ringkasan Kartu Ujian")
        }
    }
}

@Composable
private fun ExamIdentityRow(
    label: String,
    value: String,
    mono: Boolean = false,
    bold: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(68.dp)
        )
        Text(
            text = value,
            fontFamily = if (mono) JetBrainsMonoFontFamily else null,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
