package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.DeviceLocationState
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.ui.components.QrScannerView
import com.example.ui.components.SchoolLogoView
import com.example.ui.components.TodayScheduleBanner
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.QrAndGeoUtils
import kotlinx.coroutines.delay

private enum class KioskTone { OK, LATE, ALREADY, ERROR }

private data class KioskFeedback(
    val tone: KioskTone,
    val title: String,
    val subtitle: String,
    val timeText: String
)

@Composable
fun KioskScreen(
    settings: SchoolSettings,
    students: List<Student>,
    records: List<AttendanceRecord>,
    locationState: DeviceLocationState,
    assignedClassFilter: String? = null,
    onRecordKiosk: (
        student: Student,
        status: AttendanceStatus,
        locationVerified: Boolean,
        onResult: (ok: Boolean, message: String?) -> Unit
    ) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onExit() }

    val context = LocalContext.current
    var useFrontCamera by remember { mutableStateOf(false) }
    var clockText by remember { mutableStateOf(QrAndGeoUtils.currentTimeText()) }
    var manualNipd by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<KioskFeedback?>(null) }
    val cooldownMap = remember { mutableStateMapOf<String, Long>() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90) }.getOrNull()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { toneGenerator?.release() }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = QrAndGeoUtils.currentTimeText()
            delay(15000L)
        }
    }

    LaunchedEffect(feedback) {
        if (feedback != null) {
            delay(2800L)
            feedback = null
        }
    }

    val todayKey = remember(clockText) { QrAndGeoUtils.todayDateKey() }
    val todayRecords = remember(records, todayKey) {
        records.filter { it.dateKey == todayKey }
    }
    val todayCheckedInIds = remember(todayRecords) {
        todayRecords.map { it.studentId }.toSet()
    }

    fun playBeep(tone: KioskTone) {
        val id = when (tone) {
            KioskTone.OK -> ToneGenerator.TONE_PROP_ACK
            KioskTone.LATE -> ToneGenerator.TONE_PROP_BEEP2
            KioskTone.ALREADY -> ToneGenerator.TONE_PROP_BEEP
            KioskTone.ERROR -> ToneGenerator.TONE_PROP_NACK
        }
        runCatching { toneGenerator?.startTone(id, 180) }
    }

    fun handleScan(rawInput: String) {
        val normalized = QrAndGeoUtils.normalizeScannedQr(rawInput)
        if (normalized.isBlank()) return
        val now = System.currentTimeMillis()
        val last = cooldownMap[normalized.lowercase()] ?: 0L
        if (now - last < 3000L) return
        cooldownMap[normalized.lowercase()] = now

        val student = students.firstOrNull {
            it.nis.equals(normalized, ignoreCase = true) ||
                it.qrCode.equals(rawInput.trim(), ignoreCase = true) ||
                it.qrCode.equals(normalized, ignoreCase = true)
        }
        val nowTime = QrAndGeoUtils.currentTimeText()
        if (student == null) {
            playBeep(KioskTone.ERROR)
            feedback = KioskFeedback(
                tone = KioskTone.ERROR,
                title = "QR Tidak Dikenal",
                subtitle = "NIPD \"$normalized\" belum terdaftar.",
                timeText = nowTime
            )
            return
        }
        if (!assignedClassFilter.isNullOrBlank() && !QrAndGeoUtils.matchesAssignedClass(assignedClassFilter, student.className)) {
            playBeep(KioskTone.ERROR)
            feedback = KioskFeedback(
                tone = KioskTone.ERROR,
                title = "Kelas Berbeda",
                subtitle = "${student.name} (${student.className}) di luar tugas ${QrAndGeoUtils.formatClassList(assignedClassFilter)}.",
                timeText = nowTime
            )
            return
        }
        if (todayCheckedInIds.contains(student.id)) {
            playBeep(KioskTone.ALREADY)
            feedback = KioskFeedback(
                tone = KioskTone.ALREADY,
                title = "Sudah Absen Hari Ini",
                subtitle = "${student.name} • ${student.className}",
                timeText = nowTime
            )
            return
        }

        val status = QrAndGeoUtils.computeAttendanceStatus(settings)
        val tone = if (status == AttendanceStatus.TERLAMBAT) KioskTone.LATE else KioskTone.OK
        onRecordKiosk(student, status, locationState.withinRadius) { ok, err ->
            if (ok) {
                playBeep(tone)
                feedback = KioskFeedback(
                    tone = tone,
                    title = if (status == AttendanceStatus.TERLAMBAT) "TERLAMBAT" else "HADIR",
                    subtitle = "${student.name} • ${student.className}",
                    timeText = nowTime
                )
            } else {
                playBeep(KioskTone.ERROR)
                feedback = KioskFeedback(
                    tone = KioskTone.ERROR,
                    title = "Gagal Mencatat",
                    subtitle = err ?: "Coba scan ulang.",
                    timeText = nowTime
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A2A33))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Kiosk Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (settings.logoDataUrl.isNotBlank()) {
                    SchoolLogoView(
                        logoDataUrl = settings.logoDataUrl,
                        schoolName = settings.schoolName,
                        sizeDp = 40.dp
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF155E75))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "MODE KIOS • ${settings.schoolName}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF99F6E4),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$clockText • ${todayCheckedInIds.size}/${students.size} hadir",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = { useFrontCamera = !useFrontCamera },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .testTag("kiosk_switch_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = "Ganti kamera",
                        tint = Color.White
                    )
                }
                Button(
                    onClick = onExit,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("kiosk_exit_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Keluar Mode Kios",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Keluar", maxLines = 1, softWrap = false)
                }
            }
        }

        TodayScheduleBanner(
            settings = settings,
            noteSuffix = "Kios tetap aktif bila ada kegiatan khusus"
        )

        // Camera Scanner Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(28.dp))
                .background(Color.Black)
        ) {
            if (!hasCameraPermission) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = Color(0xFF99F6E4),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Izin Kamera Diperlukan",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Aktifkan kamera agar siswa dapat memindai kartu QR secara cepat di Mode Kios.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Izinkan Kamera")
                    }
                }
            } else {
                key(useFrontCamera) {
                    QrScannerView(
                        onQrDetected = { code -> handleScan(code) },
                        useFrontCamera = useFrontCamera,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Flash feedback overlay
            androidx.compose.animation.AnimatedVisibility(
                visible = feedback != null,
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                feedback?.let { fb ->
                    val bg = when (fb.tone) {
                        KioskTone.OK -> Color(0xFF15803D)
                        KioskTone.LATE -> Color(0xFFD97706)
                        KioskTone.ALREADY -> Color(0xFF0284C7)
                        KioskTone.ERROR -> Color(0xFFB91C1C)
                    }
                    val icon = when (fb.tone) {
                        KioskTone.OK, KioskTone.LATE -> Icons.Rounded.CheckCircle
                        KioskTone.ALREADY -> Icons.Rounded.Info
                        KioskTone.ERROR -> Icons.Rounded.ErrorOutline
                    }
                    Surface(
                        color = bg.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(28.dp),
                        shadowElevation = 10.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = fb.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = fb.subtitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.94f),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Pukul ${fb.timeText}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        // Manual NIPD fallback row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = manualNipd,
                onValueChange = { manualNipd = it },
                placeholder = { Text("Ketik NIPD manual lalu tekan Enter", color = Color.White.copy(alpha = 0.6f)) },
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFF99F6E4))
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(
                    onGo = {
                        if (manualNipd.isNotBlank()) {
                            handleScan(manualNipd)
                            manualNipd = ""
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF5EEAD4),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                    cursorColor = Color(0xFF5EEAD4)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("kiosk_manual_nipd_input")
            )
            Button(
                onClick = {
                    if (manualNipd.isNotBlank()) {
                        handleScan(manualNipd)
                        manualNipd = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF14B8A6),
                    contentColor = Color(0xFF042F2E)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("kiosk_manual_submit_button")
            ) {
                Text("Absen", fontWeight = FontWeight.Bold)
            }
        }

        // Recent scans strip
        if (todayRecords.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(todayRecords.take(8), key = { it.id }) { rec ->
                    val badgeColor = if (rec.parsedStatus == AttendanceStatus.TERLAMBAT) {
                        Color(0xFFF59E0B)
                    } else {
                        Color(0xFF34D399)
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor)
                            )
                            Column {
                                Text(
                                    text = rec.studentName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${rec.timeText} • ${rec.className}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
