package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ExamSchedule
import com.example.data.SchoolMessage
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.UserPresence
import com.example.ui.components.AttendanceProgressRing
import com.example.ui.components.BannerImageView
import com.example.ui.components.ExamCardBody
import com.example.ui.components.InboxSummaryCard
import com.example.ui.components.LoginGreetingBanner
import com.example.ui.components.OnlinePresenceSummaryCard
import com.example.ui.components.SchoolLogoView
import com.example.ui.components.StatusBadge
import com.example.ui.components.StudentAvatarView
import com.example.ui.components.StudentPklCard
import com.example.ui.components.TodayScheduleBanner
import com.example.ui.components.VerificationSummaryRow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.PklScheduleUtils
import com.example.util.QrAndGeoUtils
import java.util.Locale

@Composable
fun StudentHomeTab(
    student: Student,
    schoolName: String,
    schoolCode: String,
    records: List<AttendanceRecord>,
    onOpenQr: () -> Unit,
    onOpenProfile: () -> Unit,
    onLeaveSchool: () -> Unit,
    settings: SchoolSettings? = null,
    onOpenExamCard: () -> Unit = {},
    presences: List<UserPresence> = emptyList(),
    currentUid: String = "",
    welcomeTitle: String? = null,
    welcomeSubtitle: String? = null,
    onDismissWelcome: () -> Unit = {},
    onOpenPresence: () -> Unit = {},
    messages: List<SchoolMessage> = emptyList(),
    onOpenInbox: () -> Unit = {},
    onOpenScanQr: () -> Unit = {},
    onOpenPklCheckIn: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sorted = remember(records) {
        records.sortedWith(compareByDescending<AttendanceRecord> { it.dateKey }.thenByDescending { it.timeText })
    }
    val hadirCount = remember(records) { records.count { it.parsedStatus == AttendanceStatus.HADIR } }
    val terlambatCount = remember(records) { records.count { it.parsedStatus == AttendanceStatus.TERLAMBAT } }
    val izinCount = remember(records) { records.count { it.parsedStatus == AttendanceStatus.IZIN } }
    val sakitCount = remember(records) { records.count { it.parsedStatus == AttendanceStatus.SAKIT } }
    val alpaCount = remember(records) { records.count { it.parsedStatus == AttendanceStatus.ALPA } }
    val totalRecords = records.size
    val presentRatio = if (totalRecords == 0) 0f else (hadirCount + terlambatCount).toFloat() / totalRecords.toFloat()
    val presentPercentText = String.format(Locale.US, "%.1f%%", presentRatio * 100f)

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary
                            )
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
                ) {
                    BannerImageView(
                        imageUrl = settings?.homeBannerUrl,
                        fallbackResId = R.drawable.img_smk_students_banner_1797995896628,
                        contentDescription = "Siswa SMK di halaman sekolah",
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                                    )
                                )
                            )
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp)
                ) {
                    StudentAvatarView(
                        photoUrl = student.photoUrl,
                        name = student.name,
                        sizeDp = 52.dp,
                        containerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        borderColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "AKUN SISWA • ${schoolCode.ifBlank { "AKTIF" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${student.className} • NIPD ${student.nis}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val deptText = settings?.departmentList()?.joinToString(" • ").orEmpty()
                        if (deptText.isNotEmpty()) {
                            Text(
                                text = deptText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = schoolName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AttendanceProgressRing(
                        progress = presentRatio,
                        label = "Hadir",
                        size = 86.dp
                    )
                }
            }
        }

        if (!welcomeTitle.isNullOrBlank()) {
            item {
                val holidayGreeting = remember(settings?.weekendDaysOff, settings?.holidaysText) {
                    settings?.let {
                        com.example.util.SchoolCalendarUtils.getHolidayGreeting(
                            QrAndGeoUtils.todayDateKey(),
                            it
                        )
                    }
                }
                LoginGreetingBanner(
                    visible = true,
                    greetingTitle = welcomeTitle,
                    greetingSubtitle = welcomeSubtitle.orEmpty(),
                    onDismiss = onDismissWelcome,
                    holidayGreeting = holidayGreeting
                )
            }
        }

        item {
            OnlinePresenceSummaryCard(
                presences = presences,
                currentUid = currentUid,
                onClick = onOpenPresence
            )
        }

        item {
            InboxSummaryCard(
                messages = messages,
                currentUid = currentUid,
                onClick = onOpenInbox
            )
        }

        if (settings != null) {
            item {
                TodayScheduleBanner(settings = settings)
            }
            if (PklScheduleUtils.isPklActiveForClass(settings, student.className)) {
                item {
                    StudentPklCard(
                        settings = settings,
                        className = student.className,
                        onOpenPklCheckIn = onOpenPklCheckIn
                    )
                }
            }
        }

        val bannerNote = settings?.homeBannerNote?.trim().orEmpty()
        if (bannerNote.isNotEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bannerNote,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onOpenQr,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("student_open_qr_button")
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kartu QR", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onOpenProfile,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("student_open_profile_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ubah Profil", maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onOpenScanQr,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("student_scan_officer_qr_button")
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Scan QR Petugas", maxLines = 1, softWrap = false)
            }
            if (settings?.examCardPublished == true) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenExamCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("student_open_exam_card_button")
                ) {
                    Icon(Icons.Rounded.EventNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kartu & Jadwal Ujian", maxLines = 1, softWrap = false)
                }
            }
        }

        item {
            Text(
                text = "Rekap Kehadiran Pribadi ($presentPercentText)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StudentStatTile(
                        label = "Hadir",
                        count = hadirCount,
                        icon = Icons.Rounded.CheckCircle,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    StudentStatTile(
                        label = "Terlambat",
                        count = terlambatCount,
                        icon = Icons.Rounded.Schedule,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StudentStatTile(
                        label = "Izin",
                        count = izinCount,
                        icon = Icons.Rounded.Badge,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    StudentStatTile(
                        label = "Sakit",
                        count = sakitCount,
                        icon = Icons.Rounded.MedicalServices,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    StudentStatTile(
                        label = "Alpa",
                        count = alpaCount,
                        icon = Icons.Rounded.EventBusy,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Riwayat Absensi Saya",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "$totalRecords catatan",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (sorted.isEmpty()) {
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
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Belum ada riwayat absensi",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Tunjukkan Kartu QR kamu saat presensi agar catatan hadir langsung muncul di sini secara real-time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(sorted, key = { it.id }) { record ->
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    text = record.dateKey,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = buildString {
                                        append("Pukul ${record.timeText} • ${record.parsedMethod.label}")
                                        if (!record.pklShiftName.isNullOrBlank()) {
                                            append(" • PKL ${record.pklShiftName}")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(status = record.parsedStatus)
                        }
                        if (record.qrVerified || record.locationVerified || record.faceVerified) {
                            VerificationSummaryRow(
                                qrVerified = record.qrVerified,
                                locationVerified = record.locationVerified,
                                faceVerified = record.faceVerified
                            )
                        }
                        if (!record.notes.isNullOrBlank()) {
                            Text(
                                text = record.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = onLeaveSchool,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Ganti / Keluar dari Sekolah")
            }
        }
    }
}

@Composable
private fun StudentStatTile(
    label: String,
    count: Int,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun StudentQrTab(
    student: Student,
    schoolName: String,
    settings: SchoolSettings? = null,
    onNotify: (String) -> Unit,
    onOpenScanQr: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val effectiveSchoolName = settings?.schoolName ?: schoolName
    val logoDataUrl = settings?.logoDataUrl.orEmpty()
    val foundationLogoDataUrl = settings?.foundationLogoDataUrl.orEmpty()
    val departments = settings?.departments.orEmpty()
    val deptText = settings?.departmentList()?.joinToString(" • ").orEmpty()
    val letterheadHeader = settings?.letterheadHeader.orEmpty()
    val letterheadAddress = settings?.letterheadAddress.orEmpty()
    val qrValue = remember(student.qrCode, student.nis) {
        QrAndGeoUtils.effectiveQrCode(student.qrCode, student.nis)
    }
    val qrBitmap = remember(qrValue) {
        QrAndGeoUtils.generateQrBitmap(qrValue, 620)
    }
    val safeFileName = remember(student.nis) {
        "QR_${student.nis.replace(Regex("[^A-Za-z0-9_-]"), "_")}.png"
    }

    val savePngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            try {
                val printable = QrAndGeoUtils.generatePrintableQrCardBitmap(
                    studentName = student.name,
                    nipd = student.nis,
                    nisn = student.nisn,
                    className = student.className,
                    qrPayload = qrValue,
                    schoolName = effectiveSchoolName,
                    logoDataUrl = logoDataUrl,
                    letterheadHeader = letterheadHeader,
                    letterheadAddress = letterheadAddress,
                    foundationLogoDataUrl = foundationLogoDataUrl,
                    departments = departments
                )
                if (printable == null) {
                    onNotify("Gagal membuat gambar Kartu QR.")
                } else {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        printable.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    onNotify("Kartu QR berhasil diunduh ($safeFileName).")
                }
            } catch (e: Exception) {
                onNotify("Gagal menyimpan Kartu QR: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Kartu QR Saya",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Unduh ulang kartu QR PNG ini atau tunjukkan langsung ke petugas saat absensi.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = onOpenScanQr,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("student_qr_tab_scan_button")
        ) {
            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Scan QR dari Layar Petugas", maxLines = 1, softWrap = false)
        }

        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(vertical = 16.dp, horizontal = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (logoDataUrl.isNotBlank()) {
                            SchoolLogoView(
                                logoDataUrl = logoDataUrl,
                                schoolName = effectiveSchoolName,
                                sizeDp = 42.dp
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            if (letterheadHeader.isNotBlank()) {
                                Text(
                                    text = letterheadHeader,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = effectiveSchoolName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (deptText.isNotEmpty()) {
                                Text(
                                    text = deptText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (letterheadAddress.isNotBlank()) {
                                Text(
                                    text = letterheadAddress,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "KARTU ABSENSI SISWA • HADIRKU",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                        if (foundationLogoDataUrl.isNotBlank()) {
                            SchoolLogoView(
                                logoDataUrl = foundationLogoDataUrl,
                                schoolName = "Yayasan",
                                sizeDp = 42.dp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(236.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White)
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(22.dp)
                        )
                        .padding(14.dp)
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_qr_code),
                            modifier = Modifier.size(208.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = stringResource(R.string.cd_qr_code),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(120.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = student.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Text(
                    text = student.className,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "NIPD: ${student.nis}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!student.nisn.isNullOrBlank()) {
                            Text(
                                text = "NISN: ${student.nisn}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        Button(
            onClick = { savePngLauncher.launch(safeFileName) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("student_download_qr_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = stringResource(R.string.cd_download_qr),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Download Kartu QR (PNG)")
        }

        OutlinedButton(
            onClick = {
                val shareText = "Kartu Absensi HadirKu\nSekolah: $schoolName\nNama: ${student.name}\nKelas: ${student.className}\nNIPD: ${student.nis}\nNISN: ${student.nisn.orEmpty()}\nKode QR (NIPD): $qrValue"
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, "Bagikan Kartu QR"))
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("student_share_qr_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = stringResource(R.string.cd_share_qr),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Bagikan Data Kartu QR")
        }
    }
}

@Composable
fun StudentExamCardTab(
    student: Student,
    settings: SchoolSettings,
    examSchedules: List<ExamSchedule>,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Kartu Ujian Saya",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = "Berisi identitas peserta, ruang ujian, QR code, serta jadwal ujian kelasmu.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!settings.examCardPublished) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exam_card_locked_notice")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Kartu Ujian Belum Dimunculkan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Admin sekolah belum memunculkan Kartu Ujian untuk siswa. Kartu dan tombol unduh akan otomatis muncul setelah diterbitkan oleh Admin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            ExamCardBody(
                student = student,
                settings = settings,
                examSchedules = examSchedules,
                onNotify = onNotify
            )
        }
    }
}

@Composable
fun StudentProfileTab(
    student: Student,
    userEmail: String,
    schoolName: String,
    isBusy: Boolean,
    onSaveProfile: (
        name: String,
        phone: String?,
        parentPhone: String?,
        address: String?,
        bio: String?,
        photoUrl: String?
    ) -> Unit,
    onLeaveSchool: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var name by remember(student.id, student.name) { mutableStateOf(student.name) }
    var phone by remember(student.id, student.phone) { mutableStateOf(student.phone.orEmpty()) }
    var parentPhone by remember(student.id, student.parentPhone) { mutableStateOf(student.parentPhone.orEmpty()) }
    var address by remember(student.id, student.address) { mutableStateOf(student.address.orEmpty()) }
    var bio by remember(student.id, student.bio) { mutableStateOf(student.bio.orEmpty()) }
    var photoUrl by remember(student.id, student.photoUrl) { mutableStateOf(student.photoUrl.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = QrAndGeoUtils.encodeLogoDataUrl(context, uri)
            if (encoded != null) {
                photoUrl = encoded
                errorMsg = null
            } else {
                errorMsg = "Foto terlalu besar atau tidak valid. Gunakan gambar JPG/PNG/WebP yang lebih kecil."
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Profil Siswa",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = "Perbarui foto profil, informasi kontak & biodata kamu. NIPD, NISN, dan kelas dikelola oleh Admin.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Header avatar + immutable identity
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                StudentAvatarView(
                    photoUrl = photoUrl,
                    name = name.ifBlank { student.name },
                    sizeDp = 64.dp,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    borderColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${student.className} • $schoolName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append("NIPD ${student.nis}")
                            if (!student.nisn.isNullOrBlank()) append(" • NISN ${student.nisn}")
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("student_pick_photo_button")
                        ) {
                            Text(if (photoUrl.isBlank()) "Pilih Foto" else "Ganti Foto")
                        }
                        if (photoUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = { photoUrl = ""; errorMsg = null },
                                modifier = Modifier.testTag("student_remove_photo_button")
                            ) {
                                Text("Hapus")
                            }
                        }
                    }
                }
            }
        }

        // Read-only Google email card
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Email,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text("Akun Google Tertaut", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = userEmail.ifBlank { student.linkedEmail.orEmpty() },
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Editable profile fields
        OutlinedTextField(
            value = if (photoUrl.startsWith("data:")) "" else photoUrl,
            onValueChange = { photoUrl = it.trim().take(200); errorMsg = null },
            label = { Text("URL Foto Profil (https://, opsional)") },
            placeholder = {
                Text(
                    if (photoUrl.startsWith("data:")) "Foto tersimpan dari galeri"
                    else "https://sekolah.sch.id/foto-kamu.jpg"
                )
            },
            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_profile_photo_url_input")
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(100); errorMsg = null },
            label = { Text("Nama Lengkap") },
            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_profile_name_input")
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it.take(30) },
            label = { Text("No. HP / WhatsApp Siswa") },
            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_profile_phone_input")
        )
        OutlinedTextField(
            value = parentPhone,
            onValueChange = { parentPhone = it.take(30) },
            label = { Text("No. HP Orang Tua / Wali") },
            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_profile_parent_phone_input")
        )
        OutlinedTextField(
            value = address,
            onValueChange = { address = it.take(240) },
            label = { Text("Alamat Rumah") },
            leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null) },
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_profile_address_input")
        )
        OutlinedTextField(
            value = bio,
            onValueChange = { bio = it.take(240) },
            label = { Text("Bio / Catatan Pribadi") },
            placeholder = { Text("Mis. Cita-cita, ekskul, atau catatan untuk wali kelas") },
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_profile_bio_input")
        )

        if (errorMsg != null) {
            Text(
                text = errorMsg!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = {
                val cleanName = name.trim()
                val cleanPhoto = photoUrl.trim()
                when {
                    cleanName.length < 2 -> errorMsg = "Nama lengkap minimal 2 karakter."
                    cleanPhoto.isNotEmpty() && !cleanPhoto.startsWith("data:") && !cleanPhoto.startsWith("https://") ->
                        errorMsg = "URL foto profil harus diawali https://"
                    else -> onSaveProfile(
                        cleanName,
                        phone.trim().ifBlank { null },
                        parentPhone.trim().ifBlank { null },
                        address.trim().ifBlank { null },
                        bio.trim().ifBlank { null },
                        cleanPhoto
                    )
                }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("student_save_profile_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Simpan Profil")
            }
        }

        Spacer(Modifier.height(6.dp))

        OutlinedButton(
            onClick = { confirmLeave = true },
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("student_leave_school_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Keluar dari Sekolah")
        }

        Button(
            onClick = onSignOut,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("student_sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.sign_out))
        }

        Spacer(Modifier.height(12.dp))
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Keluar dari Sekolah?") },
            text = {
                Text("Tampilan akan kembali ke ruang pribadi kamu. Untuk masuk kembali sebagai siswa, kamu perlu memasukkan Kode Sekolah, NIPD, dan NISN lagi.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmLeave = false
                        onLeaveSchool()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Keluar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}
