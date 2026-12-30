package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.DeviceLocationState
import com.example.data.FaceTelemetry
import com.example.data.PklShift
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.ui.components.CampusMapView
import com.example.ui.components.FaceDetectorView
import com.example.ui.components.OfficerPklShiftSelectorRow
import com.example.ui.components.QrScannerView
import com.example.ui.components.StatusBadge
import com.example.ui.components.TodayScheduleBanner
import com.example.ui.components.VerificationSummaryRow
import com.example.util.LocationHelper
import com.example.util.PklScheduleUtils
import com.example.util.QrAndGeoUtils

private data class ScanBannerState(
    val name: String,
    val subtitle: String,
    val status: AttendanceStatus,
    val alreadyCheckedIn: Boolean
)

@Composable
fun CheckInScreen(
    settings: SchoolSettings,
    students: List<Student>,
    locationState: DeviceLocationState,
    isBusy: Boolean,
    onRequestLocation: () -> Unit,
    onSaveAttendance: (
        student: Student,
        status: AttendanceStatus,
        qrVerified: Boolean,
        locationVerified: Boolean,
        faceVerified: Boolean,
        notes: String?,
        onDone: () -> Unit
    ) -> Unit,
    onOpenStudents: () -> Unit,
    onOpenKiosk: (() -> Unit)? = null,
    onOpenShowQr: (() -> Unit)? = null,
    assignedClassFilter: String? = null,
    records: List<AttendanceRecord> = emptyList(),
    onSaveAttendanceWithPkl: ((
        student: Student,
        status: AttendanceStatus,
        qrVerified: Boolean,
        locationVerified: Boolean,
        faceVerified: Boolean,
        notes: String?,
        pklShiftId: String?,
        pklShiftName: String?,
        attendanceType: String?,
        onDone: () -> Unit
    ) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) } // 0=QR, 1=Peta, 2=Wajah
    var selectedStudent by remember {
        mutableStateOf<Student?>(null)
    }
    var qrVerified by remember { mutableStateOf(false) }
    var lastQrCode by remember { mutableStateOf<String?>(null) }
    var qrMismatchMsg by remember { mutableStateOf<String?>(null) }
    var faceVerified by remember { mutableStateOf(false) }
    var faceTelemetry by remember { mutableStateOf(FaceTelemetry()) }
    var showStudentPicker by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var autoSaveInFlight by remember { mutableStateOf(false) }
    var lastAutoSavedStudentId by remember { mutableStateOf<String?>(null) }
    var lastAutoSavedTime by remember { mutableStateOf(0L) }
    var lastSavedBanner by remember { mutableStateOf<ScanBannerState?>(null) }
    var selectedPklShift by remember(settings.pklEnabled, settings.pklShiftsJson) { mutableStateOf<PklShift?>(null) }

    val availablePklShifts = remember(settings.pklEnabled, settings.pklShiftsJson) {
        if (!settings.pklEnabled) emptyList()
        else PklScheduleUtils.parsePklShifts(settings.pklShiftsJson).filter { it.enabled }
    }

    val saveAttendanceDispatch: (
        Student, AttendanceStatus, Boolean, Boolean, Boolean, String?, () -> Unit
    ) -> Unit = { stu, st, qrOk, locOk, faceOk, nts, done ->
        val shift = selectedPklShift
        val mergedNotes = if (shift != null) {
            buildString {
                append("PKL ${shift.name} (${shift.startTime}–${shift.endTime})")
                if (!nts.isNullOrBlank()) append(" • $nts")
            }.take(200)
        } else nts
        if (onSaveAttendanceWithPkl != null) {
            onSaveAttendanceWithPkl(
                stu,
                st,
                qrOk,
                locOk,
                faceOk,
                mergedNotes,
                shift?.id,
                shift?.name,
                if (shift != null) "PKL" else null,
                done
            )
        } else {
            onSaveAttendance(stu, st, qrOk, locOk, faceOk, mergedNotes, done)
        }
    }

    val todayKey = remember(records) { QrAndGeoUtils.todayDateKey() }
    val todayRecordsByStudent = remember(records, todayKey) {
        records.filter { it.dateKey == todayKey }.associateBy { it.studentId }
    }

    LaunchedEffect(isBusy) {
        if (!isBusy) {
            autoSaveInFlight = false
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasLocationPermission by remember {
        mutableStateOf(LocationHelper.hasLocationPermission(context))
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) onRequestLocation()
    }

    LaunchedEffect(activeTab, hasLocationPermission) {
        if (activeTab == 1 && hasLocationPermission && locationState.latitude == null && !locationState.locating) {
            onRequestLocation()
        }
    }

    val locationVerified = locationState.withinRadius
    val computedStatus = remember(settings, selectedPklShift) {
        val shift = selectedPklShift
        if (shift != null) PklScheduleUtils.computePklStatus(shift)
        else QrAndGeoUtils.computeAttendanceStatus(settings)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Absensi Siswa",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Verifikasi lewat QR, peta GPS, dan deteksi wajah",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onOpenKiosk != null) {
                    OutlinedButton(
                        onClick = onOpenKiosk,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("checkin_open_kiosk_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Mode Kios",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Kios")
                    }
                }
                OutlinedButton(
                    onClick = { showManualDialog = true },
                    enabled = students.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("manual_status_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Izin")
                }
            }
        }

        TodayScheduleBanner(
            settings = settings,
            noteSuffix = "Absensi tetap dapat dicatat bila ada kegiatan khusus"
        )

        if (availablePklShifts.isNotEmpty()) {
            OfficerPklShiftSelectorRow(
                shifts = availablePklShifts,
                selectedShift = selectedPklShift,
                onSelectShift = { selectedPklShift = it }
            )
        }

        if (onOpenShowQr != null) {
            OutlinedButton(
                onClick = onOpenShowQr,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("checkin_show_qr_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Tampilkan QR untuk Di-scan Siswa", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Active Student Selector Card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    if (students.isEmpty()) onOpenStudents() else showStudentPicker = true
                }
                .testTag("select_student_card")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (selectedStudent != null) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer
                        )
                ) {
                    if (selectedStudent != null) {
                        Text(
                            text = QrAndGeoUtils.initials(selectedStudent!!.name),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedStudent?.name ?: if (students.isEmpty()) {
                            "Belum ada data siswa"
                        } else {
                            "Pilih siswa atau scan QR"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = selectedStudent?.let { "${it.className} • NIS ${it.nis}" }
                            ?: if (students.isEmpty()) "Ketuk untuk tambah siswa"
                            else "Ketuk untuk memilih secara manual",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedStudent != null) {
                    StatusBadge(computedStatus)
                }
            }
        }

        // 3-Layer Verification Step Tabs
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            StepTabButton(
                title = "QR Code",
                icon = Icons.Rounded.QrCodeScanner,
                selected = activeTab == 0,
                verified = qrVerified,
                onClick = { activeTab = 0 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_qr_button")
            )
            StepTabButton(
                title = "Peta GPS",
                icon = Icons.Rounded.LocationOn,
                selected = activeTab == 1,
                verified = locationVerified,
                onClick = { activeTab = 1 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_map_button")
            )
            StepTabButton(
                title = "Wajah",
                icon = Icons.Rounded.Face,
                selected = activeTab == 2,
                verified = faceVerified,
                onClick = { activeTab = 2 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_face_button")
            )
        }

        // Active Verification Panel
        when (activeTab) {
            0 -> {
                if (!hasCameraPermission) {
                    PermissionPromptCard(
                        icon = Icons.Rounded.CameraAlt,
                        title = "Izin Kamera Diperlukan",
                        description = "Aktifkan kamera untuk memindai QR Code pada kartu siswa secara langsung.",
                        onGrant = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                    )
                } else {
                    QrScannerView(
                        onQrDetected = { code ->
                            val normalized = QrAndGeoUtils.normalizeScannedQr(code)
                            lastQrCode = normalized
                            val match = students.firstOrNull {
                                it.nis.equals(normalized, ignoreCase = true) ||
                                    it.qrCode.equals(code.trim(), ignoreCase = true) ||
                                    it.qrCode.equals(normalized, ignoreCase = true)
                            }
                            if (match != null) {
                                if (!assignedClassFilter.isNullOrBlank() && !QrAndGeoUtils.matchesAssignedClass(assignedClassFilter, match.className)) {
                                    qrVerified = false
                                    selectedStudent = null
                                    lastSavedBanner = null
                                    qrMismatchMsg = "${match.name} berasal dari ${match.className}. Tugas Anda: ${QrAndGeoUtils.formatClassList(assignedClassFilter)}."
                                } else {
                                    val now = System.currentTimeMillis()
                                    val onCooldown = match.id == lastAutoSavedStudentId && now - lastAutoSavedTime < 4000L
                                    if (!onCooldown && !autoSaveInFlight && !isBusy) {
                                        val existingToday = todayRecordsByStudent[match.id]
                                        if (existingToday != null) {
                                            lastAutoSavedStudentId = match.id
                                            lastAutoSavedTime = now
                                            qrVerified = false
                                            faceVerified = false
                                            lastQrCode = null
                                            selectedStudent = null
                                            qrMismatchMsg = null
                                            lastSavedBanner = ScanBannerState(
                                                name = match.name,
                                                subtitle = "${match.className} • Tercatat pukul ${existingToday.timeText}",
                                                status = existingToday.parsedStatus,
                                                alreadyCheckedIn = true
                                            )
                                        } else {
                                            lastAutoSavedStudentId = match.id
                                            lastAutoSavedTime = now
                                            autoSaveInFlight = true
                                            selectedStudent = match
                                            qrVerified = true
                                            qrMismatchMsg = null
                                            val shiftNow = selectedPklShift
                                            val autoStatus = if (shiftNow != null) {
                                                PklScheduleUtils.computePklStatus(shiftNow)
                                            } else {
                                                QrAndGeoUtils.computeAttendanceStatus(settings)
                                            }
                                            saveAttendanceDispatch(
                                                match,
                                                autoStatus,
                                                true,
                                                locationVerified,
                                                faceVerified,
                                                null
                                            ) {
                                                autoSaveInFlight = false
                                                lastSavedBanner = ScanBannerState(
                                                    name = match.name,
                                                    subtitle = "${match.className} • NIPD ${match.nis}",
                                                    status = autoStatus,
                                                    alreadyCheckedIn = false
                                                )
                                                qrVerified = false
                                                faceVerified = false
                                                lastQrCode = null
                                                selectedStudent = null
                                            }
                                        }
                                    }
                                }
                            } else {
                                lastSavedBanner = null
                                qrMismatchMsg = "QR NIPD \"$normalized\" tidak ditemukan di daftar siswa."
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp)
                    )
                    Text(
                        text = "Barcode/QR yang terbaca benar otomatis langsung tersimpan tanpa klik tombol Simpan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (lastSavedBanner != null) {
                        val banner = lastSavedBanner!!
                        val containerColor = if (banner.alreadyCheckedIn) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        }
                        val contentColor = if (banner.alreadyCheckedIn) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        }
                        Surface(
                            color = containerColor,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = contentColor
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (banner.alreadyCheckedIn) {
                                            "Sudah Absen Hari Ini: ${banner.name}"
                                        } else {
                                            "Tersimpan Otomatis: ${banner.name}"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = contentColor
                                    )
                                    Text(
                                        text = banner.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = contentColor.copy(alpha = 0.85f)
                                    )
                                }
                                StatusBadge(status = banner.status)
                            }
                        }
                    } else if (qrVerified && selectedStudent != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "QR Terverifikasi: ${selectedStudent!!.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = "NIPD: ${lastQrCode ?: selectedStudent!!.nis}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    } else if (qrMismatchMsg != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = qrMismatchMsg!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            1 -> {
                CampusMapView(
                    schoolLat = settings.latitude,
                    schoolLon = settings.longitude,
                    schoolName = settings.schoolName,
                    radiusMeters = settings.radiusInt(),
                    userLat = locationState.latitude,
                    userLon = locationState.longitude,
                    withinRadius = locationState.withinRadius,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                )

                if (!hasLocationPermission) {
                    PermissionPromptCard(
                        icon = Icons.Rounded.LocationOn,
                        title = "Izin Lokasi Diperlukan",
                        description = "Izinkan akses lokasi GPS agar jarak ke radius geofence sekolah dapat dihitung.",
                        onGrant = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    )
                } else {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = if (locationState.withinRadius) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = if (locationState.withinRadius) Icons.Rounded.CheckCircle
                                else Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = if (locationState.withinRadius) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        locationState.locating -> "Mencari koordinat GPS…"
                                        locationState.errorMessage != null -> locationState.errorMessage!!
                                        locationState.distanceToSchoolMeters == null -> "Ketuk segarkan untuk cek lokasi"
                                        locationState.withinRadius -> "Dalam radius sekolah (${QrAndGeoUtils.formatDistance(locationState.distanceToSchoolMeters)})"
                                        else -> "Di luar radius (${QrAndGeoUtils.formatDistance(locationState.distanceToSchoolMeters)} / ${settings.radiusInt()}m)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (locationState.withinRadius) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                if (locationState.latitude != null && locationState.longitude != null) {
                                    Text(
                                        text = "%.5f, %.5f".format(locationState.latitude, locationState.longitude),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (locationState.locating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                IconButton(
                                    onClick = onRequestLocation,
                                    modifier = Modifier.testTag("refresh_location_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.cd_refresh_location)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (!hasCameraPermission) {
                    PermissionPromptCard(
                        icon = Icons.Rounded.Face,
                        title = "Izin Kamera Diperlukan",
                        description = "Aktifkan kamera depan untuk deteksi wajah dan pengecekan keaktifan langsung.",
                        onGrant = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                    )
                } else {
                    FaceDetectorView(
                        telemetry = faceTelemetry,
                        onTelemetryChanged = { t ->
                            faceTelemetry = t
                            if (t.readyToVerify && t.smiling && !faceVerified) {
                                faceVerified = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp)
                    )
                    Button(
                        onClick = { faceVerified = true },
                        enabled = faceTelemetry.readyToVerify || faceVerified,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("confirm_face_button")
                    ) {
                        Icon(
                            imageVector = if (faceVerified) Icons.Rounded.CheckCircle else Icons.Rounded.Face,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (faceVerified) "Wajah Terverifikasi"
                            else if (faceTelemetry.readyToVerify) "Konfirmasi Wajah Sekarang"
                            else "Posisikan Wajah & Buka Mata"
                        )
                    }
                }
            }
        }

        // Bottom Summary & Save CTA
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Status Verifikasi",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    VerificationSummaryRow(
                        qrVerified = qrVerified,
                        locationVerified = locationVerified,
                        faceVerified = faceVerified
                    )
                }
                Button(
                    onClick = {
                        val student = selectedStudent ?: return@Button
                        val existingToday = todayRecordsByStudent[student.id]
                        if (existingToday != null) {
                            lastSavedBanner = ScanBannerState(
                                name = student.name,
                                subtitle = "${student.className} • Tercatat pukul ${existingToday.timeText}",
                                status = existingToday.parsedStatus,
                                alreadyCheckedIn = true
                            )
                            qrVerified = false
                            faceVerified = false
                            lastQrCode = null
                            selectedStudent = null
                            return@Button
                        }
                        saveAttendanceDispatch(
                            student,
                            computedStatus,
                            qrVerified,
                            locationVerified,
                            faceVerified,
                            null
                        ) {
                            qrVerified = false
                            faceVerified = false
                            lastQrCode = null
                            selectedStudent = null
                        }
                    },
                    enabled = selectedStudent != null && !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_attendance_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (selectedStudent != null) {
                                "Simpan Absensi • ${computedStatus.label}"
                            } else {
                                stringResource(R.string.btn_save_attendance)
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }

    if (showStudentPicker) {
        var pickerQuery by remember { mutableStateOf("") }
        val filteredPicker = remember(students, pickerQuery) {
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
            title = { Text("Pilih Siswa") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = { Text("Cari nama, NIPD, NISN, atau kelas…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (pickerQuery.isNotEmpty()) {
                                IconButton(onClick = { pickerQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkin_picker_search_input")
                    )
                    if (filteredPicker.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            Text(
                                text = "Siswa tidak ditemukan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.height(300.dp)
                        ) {
                            items(filteredPicker, key = { it.id }) { s ->
                                Surface(
                                    color = if (selectedStudent?.id == s.id) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedStudent = s
                                            showStudentPicker = false
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = s.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${s.className} • NIPD ${s.nis}",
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

    if (showManualDialog && students.isNotEmpty()) {
        var manualStudent by remember { mutableStateOf(selectedStudent ?: students.first()) }
        var manualQuery by remember { mutableStateOf("") }
        var manualStatus by remember { mutableStateOf(AttendanceStatus.IZIN) }
        var notes by remember { mutableStateOf("") }
        val filteredManualStudents = remember(students, manualQuery) {
            val q = manualQuery.trim().lowercase()
            if (q.isEmpty()) students
            else students.filter { s ->
                s.name.lowercase().contains(q) ||
                    s.nis.lowercase().contains(q) ||
                    (s.nisn?.lowercase()?.contains(q) == true) ||
                    s.className.lowercase().contains(q)
            }
        }

        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("Catat Status Manual") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Siswa: ${manualStudent.name} (${manualStudent.className})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = manualQuery,
                        onValueChange = { manualQuery = it },
                        placeholder = { Text("Cari nama, NIPD, atau kelas…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (manualQuery.isNotEmpty()) {
                                IconButton(onClick = { manualQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_dialog_search_input")
                    )
                    if (manualQuery.isNotBlank()) {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.height(140.dp)
                        ) {
                            if (filteredManualStudents.isEmpty()) {
                                item {
                                    Text(
                                        text = "Siswa tidak ditemukan.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            } else {
                                items(filteredManualStudents.take(20), key = { it.id }) { s ->
                                    Surface(
                                        color = if (manualStudent.id == s.id) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                manualStudent = s
                                                manualQuery = ""
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                            Text(
                                                text = s.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${s.className} • NIPD ${s.nis}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            AttendanceStatus.IZIN,
                            AttendanceStatus.SAKIT,
                            AttendanceStatus.ALPA
                        ).forEach { st ->
                            FilterChip(
                                selected = manualStatus == st,
                                onClick = { manualStatus = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(200) },
                        label = { Text("Catatan (opsional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        saveAttendanceDispatch(
                            manualStudent,
                            manualStatus,
                            false,
                            false,
                            false,
                            notes.ifBlank { null }
                        ) {
                            showManualDialog = false
                        }
                    }
                ) {
                    Text(stringResource(R.string.btn_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun StepTabButton(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    verified: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val bg = when {
        selected -> cs.primary
        verified -> cs.tertiaryContainer
        else -> cs.surfaceContainerLow
    }
    val fg = when {
        selected -> cs.onPrimary
        verified -> cs.onTertiaryContainer
        else -> cs.onSurfaceVariant
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(56.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = if (verified && !selected) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                color = fg,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun PermissionPromptCard(
    icon: ImageVector,
    title: String,
    description: String,
    onGrant: () -> Unit
) {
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
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onGrant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("grant_permission_button")
            ) {
                Text(stringResource(R.string.btn_grant_permission))
            }
        }
    }
}
